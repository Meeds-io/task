/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2027 Meeds Association contact@meeds.io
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
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import org.exoplatform.container.PortalContainer;
import org.exoplatform.container.component.RequestLifeCycle;
import org.exoplatform.services.listener.Event;
import org.exoplatform.services.listener.ListenerService;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;
import org.exoplatform.task.AbstractTest;
import org.exoplatform.task.dao.DAOHandler;
import org.exoplatform.task.dao.TaskQuery;
import org.exoplatform.task.dto.ProjectDto;
import org.exoplatform.task.dto.StatusDto;
import org.exoplatform.task.dto.TaskDto;
import org.exoplatform.task.integration.TaskLoggingListener;
import org.exoplatform.task.service.impl.ProjectServiceImpl;
import org.exoplatform.task.service.impl.TaskServiceImpl;
import org.exoplatform.task.storage.ProjectStorage;
import org.exoplatform.task.storage.TaskStorage;
import org.exoplatform.task.util.TaskUtil;

/**
 * Copies a task and a project through the real services, the platform's change
 * log listener and HSQLDB: a copy keeps its source's creation date, yet it
 * enters its column when it is made.
 */
public class CopiedTasksNotMovedTest extends AbstractTest {

  private static final Instant NOW     = Instant.now().truncatedTo(ChronoUnit.SECONDS);

  private static final Date    CREATED = Date.from(NOW.minus(60, ChronoUnit.DAYS));

  private static final Date    SINCE   = Date.from(NOW.minus(7, ChronoUnit.DAYS));

  private static final Date    LATER   = Date.from(NOW.plus(7, ChronoUnit.DAYS));

  private ConversationState    previousState;

  private TaskService          taskService;

  private ProjectService       projectService;

  private ProjectDto           project;

  private TaskDto              source;

  /**
   * Creates a project whose one task has been in its column for 60 days.
   *
   * @throws Exception never
   */
  @Before
  public void setUp() throws Exception {
    previousState = ConversationState.getCurrent();
    ConversationState.setCurrent(new ConversationState(new Identity("john")));
    PortalContainer container = PortalContainer.getInstance();
    DAOHandler daoHandler = container.getComponentInstanceOfType(DAOHandler.class);
    TaskStorage taskStorage = container.getComponentInstanceOfType(TaskStorage.class);
    StatusService statusService = container.getComponentInstanceOfType(StatusService.class);
    ListenerService listenerService = mock(ListenerService.class);
    taskService = new TaskServiceImpl(taskStorage, daoHandler, listenerService);
    projectService = new ProjectServiceImpl(statusService,
                                            taskService,
                                            daoHandler,
                                            container.getComponentInstanceOfType(ProjectStorage.class),
                                            listenerService);
    TaskLoggingListener changeLog = new TaskLoggingListener(taskService);
    doAnswer(call -> {
      changeLog.onEvent(new Event<>(TaskUtil.TASK_CREATED, taskService, call.getArgument(2)));
      return null;
    }).when(listenerService).broadcast(eq(TaskUtil.TASK_CREATED), any(), any());

    ProjectDto board = new ProjectDto();
    board.setName("Board");
    project = projectService.createProject(board);
    StatusDto column = statusService.createStatus(project, "To validate");
    TaskDto task = new TaskDto();
    task.setTitle("Stuck");
    task.setCreatedBy("john");
    task.setCreatedTime(CREATED);
    task.setStatus(column);
    source = taskStorage.createTask(task);
    RequestLifeCycle.restartTransaction();
  }

  /**
   * Deletes what a test left.
   */
  @After
  public void tearDown() {
    ConversationState.setCurrent(previousState);
    deleteAll();
  }

  /**
   * A task copied today isn't listed beside its source, and tells today once
   * it is. Mutants: the logged creation ignored by the listing; by the date.
   *
   * @throws Exception never
   */
  @Test
  public void aCopiedTaskEntersItsColumnWhenCopied() throws Exception {
    TaskDto copy = taskService.cloneTask(source.getId());
    RequestLifeCycle.restartTransaction();

    checkCopy(copy);
  }

  /**
   * The same for the tasks of a project copied today.
   *
   * @throws Exception never
   */
  @Test
  public void theTasksOfACopiedProjectEnterTheirColumnsWhenCopied() throws Exception {
    ProjectDto copiedProject = projectService.cloneProject(project.getId(), true);
    RequestLifeCycle.restartTransaction();

    TaskQuery query = new TaskQuery();
    query.setProjectIds(List.of(copiedProject.getId()));
    List<TaskDto> copies = taskService.findTasks(query, 0, -1);
    assertEquals(1, copies.size());
    checkCopy(copies.get(0));
  }

  /**
   * @param copy a copy of the source task made by the test
   * @throws Exception never
   */
  private void checkCopy(TaskDto copy) throws Exception {
    assertEquals("the copy keeps its source's creation date", CREATED.getTime(), copy.getCreatedTime().getTime());
    assertEquals(List.of(source.getId()), notMovedSince(SINCE));
    assertEquals(2, notMovedSince(LATER).size());
    Date entered = taskService.getStatusEntryDates(List.of(copy), LATER).get(copy.getId());
    assertTrue("entered " + entered, entered.after(SINCE));
    assertEquals(CREATED.getTime(), taskService.getStatusEntryDates(List.of(source), SINCE).get(source.getId()).getTime());
  }

  /**
   * @param since a date
   * @return the ids of the tasks that have not moved since
   * @throws Exception never
   */
  private List<Long> notMovedSince(Date since) throws Exception {
    TaskQuery query = new TaskQuery();
    query.setNotMovedSince(since);
    return taskService.findLastUpdatedTasks(query, 0, 10).stream().map(TaskDto::getId).toList();
  }

}
