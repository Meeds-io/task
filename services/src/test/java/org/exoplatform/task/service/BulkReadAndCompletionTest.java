/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301, USA.
 */
package org.exoplatform.task.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Answers;
import org.mockito.MockedStatic;

import org.exoplatform.commons.persistence.impl.EntityManagerService;
import org.exoplatform.commons.search.index.IndexingService;
import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.container.PortalContainer;
import org.exoplatform.container.component.RequestLifeCycle;
import org.exoplatform.services.listener.Event;
import org.exoplatform.services.listener.Listener;
import org.exoplatform.services.listener.ListenerService;
import org.exoplatform.services.security.Identity;
import org.exoplatform.services.security.MembershipEntry;
import org.exoplatform.task.AbstractTest;
import org.exoplatform.task.dto.ProjectDto;
import org.exoplatform.task.dto.TaskDto;
import org.exoplatform.task.storage.search.TaskIndexingServiceConnector;
import org.exoplatform.task.util.TaskUtil;

/**
 * {@link TaskService#markCompletedSilently} and
 * {@link ProjectService#getProjects} on the test container's HSQLDB, with a
 * mocked indexing queue. The other engines run the same statements in
 * {@code BulkQueriesIT}.
 */
public class BulkReadAndCompletionTest extends AbstractTest {

  private static final String       JOHN    = "john";

  private static final List<Object> UPDATES = new ArrayList<>();

  /** One registration for the class, since a registered listener cannot be removed. */
  private static boolean            listenerRegistered;

  private TaskService               taskService;

  private ProjectService            projectService;

  private StatusService             statusService;

  private IndexingService           indexingService;

  @Before
  public void init() {
    PortalContainer container = PortalContainer.getInstance();
    ExoContainerContext.setCurrentContainer(container);
    taskService = container.getComponentInstanceOfType(TaskService.class);
    projectService = container.getComponentInstanceOfType(ProjectService.class);
    statusService = container.getComponentInstanceOfType(StatusService.class);
    indexingService = mock(IndexingService.class);
    if (!listenerRegistered) {
      container.getComponentInstanceOfType(ListenerService.class).addListener(TaskUtil.TASK_UPDATED, new Listener<>() {
        @Override
        public void onEvent(Event<Object, Object> event) {
          UPDATES.add(event.getData());
        }
      });
      listenerRegistered = true;
    }
    UPDATES.clear();
  }

  @After
  public void cleanData() {
    deleteAll();
  }

  @Test
  public void openTasksAreCompletedAndReindexedWithoutAnyUpdateEvent() throws Exception {
    long first = createTask();
    long second = createTask();
    long other = createTask();

    markCompletedSilently(List.of(first, second));

    RequestLifeCycle.restartTransaction();
    assertTrue(taskService.getTask(first).isCompleted());
    assertTrue(taskService.getTask(second).isCompleted());
    assertFalse(taskService.getTask(other).isCompleted());
    assertTrue(UPDATES.isEmpty());
    verify(indexingService).reindex(TaskIndexingServiceConnector.TYPE, String.valueOf(first));
    verify(indexingService).reindex(TaskIndexingServiceConnector.TYPE, String.valueOf(second));
    verifyNoMoreInteractions(indexingService);
  }

  /** Mutant: the refresh of the tasks the session holds removed, the later update then reopens the task. */
  @Test
  public void aTaskReadBeforeItsCompletionIsNotReopenedByALaterUpdate() throws Exception {
    long taskId = createTask();
    assertFalse(taskService.getTask(taskId).isCompleted());

    markCompletedSilently(List.of(taskId));
    TaskDto task = taskService.getTask(taskId);
    assertTrue(task.isCompleted());
    task.setTitle("Renamed");
    taskService.updateTask(task);

    RequestLifeCycle.end();
    RequestLifeCycle.begin(PortalContainer.getInstance());
    assertTrue(taskService.getTask(taskId).isCompleted());
  }

  /** Mutant: {@code atomic = true} removed, the statement then has no transaction to run in. */
  @Test
  public void aFailedReindexCompletesNothing() throws Exception {
    long taskId = createTask();
    doThrow(new IllegalStateException("queue")).when(indexingService).reindex(anyString(), anyString());

    assertThrows(IllegalStateException.class, () -> markCompletedSilently(List.of(taskId)));

    RequestLifeCycle.end();
    RequestLifeCycle.begin(PortalContainer.getInstance());
    assertFalse(taskService.getTask(taskId).isCompleted());
  }

  @Test
  public void noTaskIsAcceptedAndDoesNothing() {
    markCompletedSilently(List.of());
    markCompletedSilently(null);

    verifyNoInteractions(indexingService);
  }

  @Test
  public void projectsAreReadWithTheirMembersInOneStatement() throws Exception {
    long first = createProject(Set.of(JOHN, "manager:/spaces/forms"), Set.of("mary", "james"));
    long second = createProject(Set.of(), Set.of());
    createProject(Set.of(JOHN), Set.of());
    RequestLifeCycle.end();
    RequestLifeCycle.begin(PortalContainer.getInstance());
    Statistics statistics = statistics();
    statistics.setStatisticsEnabled(true);
    statistics.clear();

    List<ProjectDto> found = projectService.getProjects(Arrays.asList(first, second, first, second + 1000));

    assertEquals("one statement, whatever the number of projects", 1, statistics.getPrepareStatementCount());
    statistics.setStatisticsEnabled(false);
    assertEquals(2, found.size());
    Map<Long, ProjectDto> byId = found.stream().collect(Collectors.toMap(ProjectDto::getId, Function.identity()));
    assertEquals(Set.of(JOHN, "manager:/spaces/forms"), byId.get(first).getManager());
    assertEquals(Set.of("mary", "james"), byId.get(first).getParticipator());
    assertTrue(byId.get(second).getManager().isEmpty());
    assertTrue(byId.get(second).getParticipator().isEmpty());
    Identity manager = new Identity("paul", Set.of(new MembershipEntry("/spaces/forms", "manager")));
    assertTrue(byId.get(first).canEdit(manager));
    assertFalse(byId.get(second).canEdit(manager));
  }

  /** Mutant: a null set copied as is, the read then fails. */
  @Test
  public void aProjectCreatedWithoutMembersInTheSameSessionIsRead() {
    ProjectDto project = new ProjectDto();
    project.setName("Project");
    long projectId = projectService.createProject(project).getId();

    ProjectDto found = projectService.getProjects(List.of(projectId)).get(0);

    assertTrue(found.getManager().isEmpty());
    assertTrue(found.getParticipator().isEmpty());
  }

  @Test
  public void noProjectIdReadsNothing() {
    assertTrue(projectService.getProjects(List.of()).isEmpty());
    assertTrue(projectService.getProjects(null).isEmpty());
  }

  private void markCompletedSilently(List<Long> taskIds) {
    try (MockedStatic<ExoContainerContext> context = mockStatic(ExoContainerContext.class, Answers.CALLS_REAL_METHODS)) {
      context.when(() -> ExoContainerContext.getService(IndexingService.class)).thenReturn(indexingService);
      taskService.markCompletedSilently(taskIds);
    }
  }

  private Statistics statistics() {
    return PortalContainer.getInstance()
                          .getComponentInstanceOfType(EntityManagerService.class)
                          .getEntityManager()
                          .getEntityManagerFactory()
                          .unwrap(SessionFactory.class)
                          .getStatistics();
  }

  private long createProject(Set<String> managers, Set<String> participants) {
    ProjectDto project = new ProjectDto();
    project.setName("Project");
    project.setManager(new HashSet<>(managers));
    project.setParticipator(new HashSet<>(participants));
    long projectId = projectService.createProject(project).getId();
    RequestLifeCycle.restartTransaction();
    return projectId;
  }

  private long createTask() {
    ProjectDto project = new ProjectDto();
    project.setId(createProject(Set.of(JOHN), Set.of()));
    statusService.createInitialStatuses(project);
    RequestLifeCycle.restartTransaction();
    TaskDto task = new TaskDto();
    task.setTitle("Task");
    task.setAssignee(JOHN);
    task.setCreatedBy(JOHN);
    task.setStatus(statusService.getDefaultStatus(project.getId()));
    long taskId = taskService.createTask(task).getId();
    RequestLifeCycle.restartTransaction();
    UPDATES.clear();
    return taskId;
  }

}
