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
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import jakarta.persistence.EntityManager;
import jakarta.persistence.RollbackException;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import org.exoplatform.commons.persistence.impl.EntityManagerService;
import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.container.PortalContainer;
import org.exoplatform.container.component.RequestLifeCycle;
import org.exoplatform.services.listener.Event;
import org.exoplatform.services.listener.Listener;
import org.exoplatform.services.listener.ListenerService;
import org.exoplatform.services.security.Identity;
import org.exoplatform.task.AbstractTest;
import org.exoplatform.task.dto.ProjectDto;
import org.exoplatform.task.dto.StatusDto;
import org.exoplatform.task.dto.TaskDto;
import org.exoplatform.task.exception.EntityNotFoundException;
import org.exoplatform.task.util.TaskUtil;

/**
 * The events broadcast inside the transaction of the change they tell,
 * {@link TaskUtil#PROJECT_MEMBERS_UPDATED} and
 * {@link TaskUtil#TASK_PROJECT_CHANGED}, on the test container's HSQLDB and a
 * real listener service: a listener's failed write rolls the change back.
 * Mutants: {@code atomic = true} removed from {@code updateProject}, from
 * {@code updateProjectNoReturn} or from the task's update, each leaving the
 * change stored.
 */
public class TransactionalEventsTest extends AbstractTest {

  private static final String       JOHN     = "john";

  private static final String       MARY     = "mary";

  /** What the listeners received, each with whether a transaction was active. */
  private static final List<Object>  RECEIVED = new ArrayList<>();

  private static final List<Boolean> ACTIVE   = new ArrayList<>();

  /** Whether a transaction was active at each {@link TaskUtil#TASK_UPDATED}. */
  private static final List<Boolean> ACTIVE_AT_UPDATE = new ArrayList<>();

  /** What the listeners do once they received an event, nothing by default. */
  private static Runnable            reaction;

  /** One registration for the class, since a registered listener cannot be removed. */
  private static boolean             listenerRegistered;

  private TaskService                taskService;

  private ProjectService             projectService;

  private StatusService              statusService;

  private EntityManagerService       entityManagerService;

  @Before
  public void init() {
    PortalContainer container = PortalContainer.getInstance();
    ExoContainerContext.setCurrentContainer(container);
    taskService = container.getComponentInstanceOfType(TaskService.class);
    projectService = container.getComponentInstanceOfType(ProjectService.class);
    statusService = container.getComponentInstanceOfType(StatusService.class);
    entityManagerService = container.getComponentInstanceOfType(EntityManagerService.class);
    if (!listenerRegistered) {
      EntityManagerService service = entityManagerService;
      Listener<Object, Object> listener = new Listener<>() {
        @Override
        public void onEvent(Event<Object, Object> event) {
          RECEIVED.add(event.getData());
          ACTIVE.add(service.getEntityManager().getTransaction().isActive());
          reaction.run();
        }
      };
      ListenerService listenerService = container.getComponentInstanceOfType(ListenerService.class);
      listenerService.addListener(TaskUtil.PROJECT_MEMBERS_UPDATED, listener);
      listenerService.addListener(TaskUtil.TASK_PROJECT_CHANGED, listener);
      listenerService.addListener(TaskUtil.TASK_UPDATED, new Listener<Object, Object>() {
        @Override
        public void onEvent(Event<Object, Object> event) {
          ACTIVE_AT_UPDATE.add(service.getEntityManager().getTransaction().isActive());
        }
      });
      listenerRegistered = true;
    }
    reset(() -> {
    });
  }

  @After
  public void cleanData() {
    reset(() -> {
    });
    deleteAll();
  }

  @Test
  public void updateProjectTellsAChangeOfMembersInsideItsTransaction() throws Exception {
    long projectId = createProject();
    ProjectDto project = projectService.getProject(projectId);
    project.setParticipator(new HashSet<>(Set.of(JOHN, MARY)));

    projectService.updateProject(project);

    assertMembersUpdated(projectId, Set.of(JOHN), Set.of(JOHN, MARY));
  }

  @Test
  public void updateProjectNoReturnTellsAChangeOfMembersInsideItsTransaction() throws Exception {
    long projectId = createProject();
    ProjectDto project = projectService.getProject(projectId);
    project.setParticipator(new HashSet<>());

    projectService.updateProjectNoReturn(project);

    assertMembersUpdated(projectId, Set.of(JOHN), Set.of());
  }

  @Test
  public void aChangeOfManagersIsTold() throws Exception {
    ProjectDto project = projectService.getProject(createProject());
    project.setManager(new HashSet<>(Set.of(JOHN, MARY)));

    projectService.updateProject(project);

    assertEquals(1, RECEIVED.size());
    ProjectPayload payload = (ProjectPayload) RECEIVED.get(0);
    assertEquals(Set.of(JOHN), payload.before().getManager());
    assertEquals(Set.of(JOHN, MARY), payload.after().getManager());
  }

  @Test
  public void anotherChangeOfAProjectTellsNothing() throws Exception {
    long projectId = createProject();
    ProjectDto project = projectService.getProject(projectId);
    project.setName("Renamed");

    projectService.updateProject(project);
    projectService.updateProjectNoReturn(project);

    assertTrue(RECEIVED.isEmpty());
    assertEquals("Renamed", projectService.getProject(projectId).getName());
  }

  @Test
  public void aListenersFailedWriteRollsBackTheChangeOfMembers() throws Exception {
    long projectId = createProject();
    ProjectDto project = projectService.getProject(projectId);
    project.setParticipator(new HashSet<>(Set.of(MARY)));
    reset(this::failingWrite);

    assertThrows(RollbackException.class, () -> projectService.updateProject(project));
    assertEquals(Set.of(JOHN), projectService.getParticipator(projectId));

    assertThrows(RollbackException.class, () -> projectService.updateProjectNoReturn(project));
    assertEquals(Set.of(JOHN), projectService.getParticipator(projectId));
    assertEquals(2, RECEIVED.size());
  }

  /** The listener service logs a listener's exception: alone, it stops nothing. */
  @Test
  public void aListenersExceptionAloneLeavesTheChange() throws Exception {
    long projectId = createProject();
    ProjectDto project = projectService.getProject(projectId);
    project.setParticipator(new HashSet<>(Set.of(MARY)));
    reset(() -> {
      throw new IllegalStateException("not a write");
    });

    projectService.updateProject(project);

    RequestLifeCycle.restartTransaction();
    assertEquals(Set.of(MARY), projectService.getParticipator(projectId));
  }

  @Test
  public void updateTaskTellsAChangeOfProjectInsideItsTransaction() {
    StatusDto source = defaultStatus(createProject());
    StatusDto target = defaultStatus(createProject());
    long taskId = createTask(null);

    move(taskId, source);
    assertProjectChanged(new TaskProjectPayload(taskId, 0, source.getProject().getId()));

    reset(reaction);
    move(taskId, target);
    assertProjectChanged(new TaskProjectPayload(taskId, source.getProject().getId(), target.getProject().getId()));
  }

  /** An update that gives no status keeps the stored one, so the project too. */
  @Test
  public void anUpdateWithoutStatusKeepsTheProjectAndTellsNothing() throws Exception {
    StatusDto status = defaultStatus(createProject());
    long taskId = createTask(status);

    move(taskId, null);

    assertTrue(RECEIVED.isEmpty());
    assertEquals(status.getId(), taskService.getTask(taskId).getStatus().getId());
  }

  /** Mutant: {@code atomic = true} put on {@code updateTask} itself, the update event then leaves before the commit. */
  @Test
  public void updateTaskSendsItsUpdateEventOnceCommitted() {
    long taskId = createTask(null);
    StatusDto target = defaultStatus(createProject());
    reset(reaction);

    move(taskId, target);

    assertEquals(List.of(true), ACTIVE);
    assertEquals(List.of(false), ACTIVE_AT_UPDATE);
  }

  @Test
  public void moveTasksTellsAChangeOfProjectInsideItsTransaction() throws Exception {
    StatusDto source = defaultStatus(createProject());
    StatusDto target = defaultStatus(createProject());
    long taskId = createTask(source);

    taskService.moveTasks(List.of(taskId), target.getId(), new Identity(JOHN));

    assertProjectChanged(new TaskProjectPayload(taskId, source.getProject().getId(), target.getProject().getId()));
  }

  @Test
  public void anotherChangeOfATaskTellsNothing() throws Exception {
    long projectId = createProject();
    long taskId = createTask(defaultStatus(projectId));
    StatusDto otherColumn = statusService.getStatuses(projectId).get(1);
    TaskDto task = taskService.getTask(taskId);
    task.setTitle("Renamed");

    taskService.updateTask(task);
    move(taskId, otherColumn);

    assertTrue(RECEIVED.isEmpty());
    assertEquals(otherColumn.getId(), taskService.getTask(taskId).getStatus().getId());
  }

  @Test
  public void aListenersFailedWriteRollsBackTheChangeOfProject() throws Exception {
    long taskId = createTask(null);
    StatusDto target = defaultStatus(createProject());
    reset(this::failingWrite);

    assertThrows(RollbackException.class, () -> move(taskId, target));
    assertNull(taskService.getTask(taskId).getStatus());

    assertThrows(RollbackException.class,
                 () -> taskService.moveTasks(List.of(taskId), target.getId(), new Identity(JOHN)));
    assertNull(taskService.getTask(taskId).getStatus());
    assertEquals(2, RECEIVED.size());
  }

  private void assertMembersUpdated(long projectId, Set<String> before, Set<String> after) {
    assertEquals(1, RECEIVED.size());
    ProjectPayload payload = (ProjectPayload) RECEIVED.get(0);
    assertEquals(projectId, payload.before().getId());
    assertEquals(before, payload.before().getParticipator());
    assertEquals(after, payload.after().getParticipator());
    assertEquals(List.of(true), ACTIVE);
  }

  private void assertProjectChanged(TaskProjectPayload payload) {
    assertEquals(List.of(payload), RECEIVED);
    assertEquals(List.of(true), ACTIVE);
  }

  /** A write the database refuses, on the thread's own transaction. */
  private void failingWrite() {
    EntityManager entityManager = entityManagerService.getEntityManager();
    entityManager.createNativeQuery("INSERT INTO TASK_PROJECT_MANAGERS (PROJECT_ID, MANAGER) VALUES (-1, 'nobody')")
                 .executeUpdate();
  }

  private void reset(Runnable nextReaction) {
    reaction = nextReaction;
    RECEIVED.clear();
    ACTIVE.clear();
    ACTIVE_AT_UPDATE.clear();
  }

  private void move(long taskId, StatusDto status) {
    try {
      TaskDto task = taskService.getTask(taskId);
      task.setStatus(status);
      taskService.updateTask(task);
    } catch (EntityNotFoundException e) {
      throw new IllegalStateException(e);
    }
  }

  private long createProject() {
    ProjectDto project = new ProjectDto();
    project.setName("Project");
    project.setManager(new HashSet<>(Set.of(JOHN)));
    project.setParticipator(new HashSet<>(Set.of(JOHN)));
    project = projectService.createProject(project);
    statusService.createInitialStatuses(project);
    RequestLifeCycle.restartTransaction();
    return project.getId();
  }

  private StatusDto defaultStatus(long projectId) {
    return statusService.getDefaultStatus(projectId);
  }

  private long createTask(StatusDto status) {
    TaskDto task = new TaskDto();
    task.setTitle("Task");
    task.setAssignee(JOHN);
    task.setCreatedBy(JOHN);
    task.setStatus(status);
    long taskId = taskService.createTask(task).getId();
    RequestLifeCycle.restartTransaction();
    return taskId;
  }

}
