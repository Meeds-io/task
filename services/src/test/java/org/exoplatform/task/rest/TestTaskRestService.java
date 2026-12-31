/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2025 Meeds Association contact@meeds.io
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
package org.exoplatform.task.rest;

import java.util.Objects;
import org.exoplatform.task.model.TaskListFilter;
import io.meeds.task.service.TaskFilterExtensionService;
import io.meeds.task.service.TaskGroupExtensionService;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

import java.util.*;

import javax.ws.rs.core.Response;
import javax.ws.rs.ext.RuntimeDelegate;

import org.exoplatform.task.TestUtils;
import org.exoplatform.task.dao.TaskQuery;
import org.exoplatform.task.domain.Priority;
import org.exoplatform.task.model.User;
import org.exoplatform.task.rest.model.PaginatedTaskList;
import org.exoplatform.task.rest.model.ViewState;
import org.exoplatform.task.util.CommentUtil;
import org.exoplatform.task.util.UserUtil;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.commons.utils.ListAccess;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.services.rest.impl.RuntimeDelegateImpl;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;
import org.exoplatform.services.security.MembershipEntry;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.space.spi.SpaceService;
import org.exoplatform.social.metadata.favorite.FavoriteService;
import org.exoplatform.social.metadata.model.MetadataItem;
import org.exoplatform.task.dto.*;
import org.exoplatform.task.service.UserService;
import org.exoplatform.task.rest.model.CommentEntity;
import org.exoplatform.task.service.*;

@RunWith(MockitoJUnitRunner.class)
public class TestTaskRestService {

  @Mock
  TaskFilterExtensionService taskFilterExtensionService;

  @Mock
  TaskGroupExtensionService  taskGroupExtensionService;

  @Mock
  TaskService    taskService;

  @Mock
  ProjectService projectService;

  @Mock
  StatusService  statusService;

  @Mock
  UserService    userService;

  @Mock
  SpaceService   spaceService;

  @Mock
  CommentService commentService;

  @Mock
  LabelService   labelService;

  @Mock
  FavoriteService favoriteService;

  @Mock
  IdentityManager identityManager;



  @Before
  public void setup() {
    RuntimeDelegate.setInstance(new RuntimeDelegateImpl());
  }

  @Test
  public void testGetTasks() throws Exception {
    // Given
    TaskRestService taskRestService = new TaskRestService(taskService,
            commentService,
            projectService,
            statusService,
            userService,
            spaceService,
            labelService,
            favoriteService,
            identityManager);
    Identity root = new Identity("root");
    ConversationState.setCurrent(new ConversationState(root));
    TaskDto task1 = new TaskDto();
    TaskDto task2 = new TaskDto();
    TaskDto task3 = new TaskDto();
    TaskDto task4 = new TaskDto();
    List<TaskDto> uncompletedTasks = new ArrayList<TaskDto>();
    task1.setCompleted(true);
    uncompletedTasks.add(task2);
    uncompletedTasks.add(task3);
    uncompletedTasks.add(task4);
    List<TaskDto> overdueTasks = new ArrayList<TaskDto>();
    overdueTasks.add(task1);
    overdueTasks.add(task2);
    List<TaskDto> incomingTasks = new ArrayList<TaskDto>();
    incomingTasks.add(task1);
    incomingTasks.add(task2);

    when(taskService.getUncompletedTasks("root", 20)).thenReturn(uncompletedTasks);
    when(taskService.countUncompletedTasks("root")).thenReturn(Long.valueOf(uncompletedTasks.size()));
    when(taskService.getOverdueTasks("root", 20)).thenReturn(overdueTasks);
    when(taskService.countOverdueTasks("root")).thenReturn(Long.valueOf(overdueTasks.size()));
    when(taskService.getIncomingTasks("root", 0, 20)).thenReturn(incomingTasks);
    when(taskService.countIncomingTasks("root")).thenReturn(incomingTasks.size());
    when(taskService.countTasks(eq("root"), eq("searchTerm"), anyList())).thenReturn(1L);

    // When
    Response response = taskRestService.getTasks("overdue", null, null, null, null, 0, 20, false, false, false);
    Response response1 = taskRestService.getTasks("incoming", null, null, null, null, 0, 20, false, false, false);
    Response response2 = taskRestService.getTasks("", null, null, null, null, 0, 20, false, false, false);
    Response response3 = taskRestService.getTasks("whatever", "searchTerm", null, null, null, 0, 20, true, true, false);

    // Then
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    PaginatedTaskList tasks = (PaginatedTaskList) response.getEntity();
    assertNotNull(tasks);
    assertEquals(2, tasks.getTasksNumber());

    assertEquals(Response.Status.OK.getStatusCode(), response1.getStatus());
    PaginatedTaskList tasks1 = (PaginatedTaskList) response1.getEntity();
    assertNotNull(tasks1);
    assertEquals(2, tasks1.getTasksNumber());

    assertEquals(Response.Status.OK.getStatusCode(), response2.getStatus());
    PaginatedTaskList tasks2 = (PaginatedTaskList) response2.getEntity();
    assertNotNull(tasks2);
    assertEquals(3, tasks2.getTasksNumber());

    assertEquals(Response.Status.OK.getStatusCode(), response3.getStatus());
    PaginatedTaskList tasks3 = (PaginatedTaskList) response3.getEntity();
    assertNotNull(tasks3);
    assertNotNull(tasks3.getTasks());
    assertNotNull(tasks3.getTasksNumber());
    assertEquals(1,tasks3.getTasksNumber());
  }

  @Test
  public void testGetTasksByProjectId() throws Exception {
    // Given
    TaskRestService taskRestService = new TaskRestService(taskService,
            commentService,
            projectService,
            statusService,
            userService,
            spaceService,
            labelService,
            favoriteService,
            identityManager);
    Identity root = new Identity("root");
    ConversationState.setCurrent(new ConversationState(root));
    TaskDto task1 = new TaskDto();
    TaskDto task2 = new TaskDto();
    TaskDto task3 = new TaskDto();
    TaskDto task4 = new TaskDto();
    List<TaskDto>tasks = new ArrayList<TaskDto>();
    tasks.add(task1);
    tasks.add(task2);
    tasks.add(task3);
    tasks.add(task4);
    TaskQuery taskQuery = new TaskQuery();
    List<Long> allProjectIds = new ArrayList<Long>();
    allProjectIds.add((long) 1);
    ProjectDto project1 = new ProjectDto();
    project1.setName("project1");
    when(projectService.getProject(project1.getId())).thenReturn(project1);
    // When
    Response response = taskRestService.getTasksByProjectId(project1.getId(),0,-1,false,false, false, null);
    // Then
    assertEquals(Response.Status.UNAUTHORIZED.getStatusCode(), response.getStatus());

    Set<String> manager = new HashSet<String>();
    manager.add("root");
    project1.setManager(manager);

    // When
    response = taskRestService.getTasksByProjectId(project1.getId(),0,-1,false,false, false, null);
    // Then
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
  }
  @Test
  public void testGetTaskById() throws Exception {
    // Given
    TaskRestService taskRestService = new TaskRestService(taskService,
            commentService,
            projectService,
            statusService,
            userService,
            spaceService,
            labelService,
            favoriteService,
            identityManager);
    Identity root = new Identity("root");
    ConversationState.setCurrent(new ConversationState(root));
    TaskDto task1 = new TaskDto();
    task1.setAssignee("root");
    taskService.createTask(task1);
    when(taskService.getTask(1)).thenReturn(task1);
    org.exoplatform.social.core.identity.model.Identity rootIdentity = mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(rootIdentity.getId()).thenReturn("1");
    when(identityManager.getOrCreateUserIdentity("root")).thenReturn(rootIdentity);
    when(favoriteService.isFavorite(any())).thenReturn(true);
    // When
    Response response = taskRestService.getTaskById((long)1);
    // Then
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    assertTrue(((TaskDto) response.getEntity()).isFavorite());
    assertEquals(Boolean.TRUE, ((TaskDto) response.getEntity()).getEditable());
    assertEquals(Boolean.TRUE, ((TaskDto) response.getEntity()).getCommentable());
  }

  /**
   * The creator of a task whose project belongs to a space they are not a
   * member of is refused the card (EXO-97360). When the task keeps its
   * creator's access, as a process request does for its requester, they get the
   * card read-only with the right to comment on it (US19). Mutant: the comment
   * right told from the edit one alone.
   */
  @Test
  public void testGetTaskByIdLetsACreatorOutsideTheSpaceCommentWithoutEditing() throws Exception {
    TaskRestService taskRestService = new TaskRestService(taskService,
            commentService,
            projectService,
            statusService,
            userService,
            spaceService,
            labelService,
            favoriteService,
            identityManager);
    ProjectDto project = new ProjectDto();
    project.setManager(new HashSet<>(Collections.singletonList("manager:/spaces/forms")));
    project.setParticipator(new HashSet<>(Collections.singletonList("member:/spaces/forms")));
    StatusDto status = new StatusDto();
    status.setProject(project);
    TaskDto task = new TaskDto();
    task.setId(1);
    task.setCreatedBy("john");
    task.setStatus(status);
    when(taskService.getTask(1)).thenReturn(task);
    UserACL userAcl = mock(UserACL.class);
    lenient().when(userAcl.getAdminGroups()).thenReturn("/platform/administrators");
    org.exoplatform.social.core.identity.model.Identity johnIdentity = mock(org.exoplatform.social.core.identity.model.Identity.class);
    lenient().when(johnIdentity.getId()).thenReturn("2");
    lenient().when(identityManager.getOrCreateUserIdentity("john")).thenReturn(johnIdentity);
    try (MockedStatic<CommonsUtils> commonsUtils = mockStatic(CommonsUtils.class)) {
      commonsUtils.when(() -> CommonsUtils.getService(UserACL.class)).thenReturn(userAcl);
      ConversationState.setCurrent(new ConversationState(new Identity("john")));
      assertEquals(Response.Status.NOT_FOUND.getStatusCode(), taskRestService.getTaskById(1L).getStatus());
      when(taskService.isCreatorAccessKept(1)).thenReturn(true);

      Response response = taskRestService.getTaskById(1L);

      assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
      TaskDto card = (TaskDto) response.getEntity();
      assertEquals(Boolean.FALSE, card.getEditable());
      assertEquals(Boolean.TRUE, card.getCommentable());
    } finally {
      ConversationState.setCurrent(null);
    }
  }

  /**
   * The card read is gated on the view rule, not on the edit one: a member
   * of the project's space who is mentioned in a comment, but is not on the
   * board, gets the card marked read-only, and a mentioned person outside the
   * space is refused.
   */
  @Test
  public void testGetTaskByIdOpensReadOnlyToAMentionedSpaceMemberOnly() throws Exception {
    TaskRestService taskRestService = new TaskRestService(taskService,
            commentService,
            projectService,
            statusService,
            userService,
            spaceService,
            labelService,
            favoriteService,
            identityManager);
    ProjectDto project = new ProjectDto();
    project.setManager(new HashSet<>(Collections.singletonList("manager:/spaces/forms")));
    project.setParticipator(new HashSet<>(Collections.singletonList("mary")));
    StatusDto status = new StatusDto();
    status.setProject(project);
    TaskDto task = new TaskDto();
    task.setId(1);
    task.setCreatedBy("mary");
    task.setStatus(status);
    when(taskService.getTask(1)).thenReturn(task);
    when(taskService.getMentionedUsers(1)).thenReturn(new HashSet<>(Collections.singletonList("john")));
    UserACL userAcl = mock(UserACL.class);
    lenient().when(userAcl.getAdminGroups()).thenReturn("/platform/administrators");
    org.exoplatform.social.core.identity.model.Identity johnIdentity = mock(org.exoplatform.social.core.identity.model.Identity.class);
    lenient().when(johnIdentity.getId()).thenReturn("2");
    lenient().when(identityManager.getOrCreateUserIdentity("john")).thenReturn(johnIdentity);
    try (MockedStatic<CommonsUtils> commonsUtils = mockStatic(CommonsUtils.class)) {
      commonsUtils.when(() -> CommonsUtils.getService(UserACL.class)).thenReturn(userAcl);

      ConversationState.setCurrent(new ConversationState(new Identity("john",
                                                                      Collections.singleton(new MembershipEntry("/spaces/forms",
                                                                                                                "member")))));
      Response response = taskRestService.getTaskById(1L);
      assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
      assertEquals(Boolean.FALSE, ((TaskDto) response.getEntity()).getEditable());
      assertEquals(Boolean.FALSE, ((TaskDto) response.getEntity()).getCommentable());

      ConversationState.setCurrent(new ConversationState(new Identity("john")));
      response = taskRestService.getTaskById(1L);
      assertEquals(Response.Status.NOT_FOUND.getStatusCode(), response.getStatus());
    } finally {
      ConversationState.setCurrent(null);
    }
  }

  @Test
  public void testAddTask() throws Exception {
    // Given
    TaskRestService taskRestService = new TaskRestService(taskService,
            commentService,
            projectService,
            statusService,
            userService,
            spaceService,
            labelService,
            favoriteService,
            identityManager);
    Identity john = new Identity("john");
    ConversationState.setCurrent(new ConversationState(john));
    TaskDto task1 = new TaskDto();
    task1.setTitle("task");
    task1.setCreatedBy("john");
    task1.setAssignee("john");

    // When
    Response response = taskRestService.addTask(task1);

    // Then
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());

    ProjectDto project = new ProjectDto();
    project.setId(1);
    StatusDto status = new StatusDto();
    status.setProject(project);
    task1.setStatus(status);

    when(projectService.getProject(1L)).thenReturn(project);
    when(statusService.getDefaultStatus(1L)).thenReturn(status);

    // When
    response = taskRestService.addTask(task1);
    // Then
    assertEquals(Response.Status.UNAUTHORIZED.getStatusCode(), response.getStatus());

    Set<String> participators = new HashSet<String>();
    participators.add("john");
    project.setParticipator(participators);

    // When
    response = taskRestService.addTask(task1);
    // Then
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
  }

  /**
   * The storage files a task under the project of the status whose id is
   * posted, so the permission is checked on that project, never on the
   * project id the client puts next to it.
   */
  @Test
  public void testAddTaskAuthorizesOnTheProjectOfThePostedStatus() throws Exception {
    TaskRestService taskRestService = new TaskRestService(taskService,
            commentService,
            projectService,
            statusService,
            userService,
            spaceService,
            labelService,
            favoriteService,
            identityManager);
    ConversationState.setCurrent(new ConversationState(new Identity("john")));

    ProjectDto allowedProject = new ProjectDto();
    allowedProject.setId(1);
    allowedProject.setParticipator(new HashSet<>(Collections.singletonList("john")));
    ProjectDto forbiddenProject = new ProjectDto();
    forbiddenProject.setId(2);
    forbiddenProject.setParticipator(new HashSet<>(Collections.singletonList("mary")));
    StatusDto allowedStatus = new StatusDto();
    allowedStatus.setId(10L);
    allowedStatus.setProject(allowedProject);
    StatusDto forbiddenStatus = new StatusDto();
    forbiddenStatus.setId(20L);
    forbiddenStatus.setProject(forbiddenProject);
    lenient().when(projectService.getProject(1L)).thenReturn(allowedProject);
    lenient().when(projectService.getProject(2L)).thenReturn(forbiddenProject);
    lenient().when(statusService.getStatus(10L)).thenReturn(allowedStatus);
    lenient().when(statusService.getStatus(20L)).thenReturn(forbiddenStatus);

    // A status of the forbidden project, posted with the allowed project's id
    StatusDto postedStatus = new StatusDto();
    postedStatus.setId(20L);
    postedStatus.setProject(allowedProject);
    TaskDto task = new TaskDto();
    task.setTitle("task");
    task.setStatus(postedStatus);
    Response response = taskRestService.addTask(task);
    assertEquals(Response.Status.UNAUTHORIZED.getStatusCode(), response.getStatus());

    // A status posted with no project at all
    postedStatus = new StatusDto();
    postedStatus.setId(20L);
    task.setStatus(postedStatus);
    response = taskRestService.addTask(task);
    assertEquals(Response.Status.UNAUTHORIZED.getStatusCode(), response.getStatus());

    // A status that does not exist
    postedStatus = new StatusDto();
    postedStatus.setId(30L);
    postedStatus.setProject(allowedProject);
    task.setStatus(postedStatus);
    response = taskRestService.addTask(task);
    assertEquals(Response.Status.BAD_REQUEST.getStatusCode(), response.getStatus());
    verify(taskService, never()).createTask(any());

    // A status of the allowed project, posted with the id of an existing task
    postedStatus = new StatusDto();
    postedStatus.setId(10L);
    postedStatus.setProject(allowedProject);
    task.setStatus(postedStatus);
    task.setId(99);
    response = taskRestService.addTask(task);
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    verify(taskService).createTask(argThat(created -> created.getStatus() == allowedStatus && created.getId() == 0));
  }

  @Test
  public void testUpdateTaskById() throws Exception {
    // Given
    TaskRestService taskRestService = new TaskRestService(taskService,
            commentService,
            projectService,
            statusService,
            userService,
            spaceService,
            labelService,
            favoriteService,
            identityManager);
    Identity john = new Identity("john");
    ConversationState.setCurrent(new ConversationState(john));
    TaskDto task = new TaskDto();
    task.setTitle("updatedTask");
    when(taskService.updateTask(eq(1L), eq(task), eq(john))).thenReturn(task);
    when(taskService.updateTask(eq(2L), any(), any())).thenThrow(new IllegalAccessException());
    when(taskService.updateTask(eq(3L), any(), any())).thenThrow(new ObjectNotFoundException("task"));
    when(taskService.updateTask(eq(4L), any(), any())).thenThrow(new IllegalArgumentException("task.status.notFound"));

    // When
    Response response = taskRestService.updateTaskById(1, null);

    // Then
    assertEquals(Response.Status.BAD_REQUEST.getStatusCode(), response.getStatus());
    verify(taskService, never()).updateTask(anyLong(), any(), any());

    // When
    response = taskRestService.updateTaskById(3, task);

    // Then
    assertEquals(Response.Status.NOT_FOUND.getStatusCode(), response.getStatus());

    // When
    response = taskRestService.updateTaskById(2, task);

    // Then
    assertEquals(Response.Status.FORBIDDEN.getStatusCode(), response.getStatus());

    // When
    response = taskRestService.updateTaskById(4, task);

    // Then
    assertEquals(Response.Status.BAD_REQUEST.getStatusCode(), response.getStatus());
    assertEquals("task.status.notFound", response.getEntity());

    // When
    response = taskRestService.updateTaskById(1, task);

    // Then
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    assertEquals("updatedTask", ((TaskDto) response.getEntity()).getTitle());
    verify(taskService, never()).updateTask(any());
  }

  @Test
  public void deleteTaskById() throws Exception {
      // Given
      TaskRestService taskRestService = new TaskRestService(taskService,
              commentService,
              projectService,
              statusService,
              userService,
              spaceService,
              labelService,
              favoriteService,
              identityManager);
      Identity john = new Identity("john");
      ConversationState.setCurrent(new ConversationState(john));
      TaskDto task = new TaskDto();
      task.setId(1);
      task.setCreatedBy("john");
      task.setAssignee("john");
      taskService.createTask(task);
      when(taskService.getTask(1)).thenReturn(task);
      Response response = taskRestService.deleteTaskById( 1);
      assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    }


    @Test
  public void testGetLabels() throws Exception {
    // Given
    TaskRestService taskRestService = new TaskRestService(taskService,
            commentService,
            projectService,
            statusService,
            userService,
            spaceService,
            labelService,
            favoriteService,
            identityManager);
    Identity root = new Identity("root");
    ConversationState.setCurrent(new ConversationState(root));

    ProjectDto project = new ProjectDto();
    project.setName("project1");

    StatusDto status = new StatusDto();
    status.setName("status1");
    status.setRank(1);
    status.setProject(project);

    TaskDto task = new TaskDto();
    task.setId(1);
    task.setStatus(status);

    LabelDto label1 = new LabelDto();
    label1.setId(1);
    label1.setName("label1");

    LabelDto label2 = new LabelDto();
    label2.setId(2);
    label1.setName("label2");

    LabelDto label3 = new LabelDto();
    label3.setId(3);
    label1.setName("label3");

    List<LabelDto> labels = new ArrayList<LabelDto>();
    labels.add(label1);
    labels.add(label2);
    labels.add(label3);

    when(labelService.findLabelsByUser(root.getUserId(), 0, -1)).thenReturn(labels);
    // When
    Response response = taskRestService.getLabels();

    // Then
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    List<LabelDto> labelList = (List<LabelDto>) response.getEntity();
    assertNotNull(labelList);
    assertEquals(3, labelList.size());
  }

  @Test
  public void getLabelsByTaskId() throws Exception {
    // Given
    TaskRestService taskRestService = new TaskRestService(taskService,
            commentService,
            projectService,
            statusService,
            userService,
            spaceService,
            labelService,
            favoriteService,
            identityManager);
    Identity root = new Identity("root");
    ConversationState.setCurrent(new ConversationState(root));


    ProjectDto project = new ProjectDto();
    project.setName("project1");

    StatusDto status = new StatusDto();
    status.setName("status1");
    status.setRank(1);
    status.setProject(project);

    TaskDto task = new TaskDto();
    task.setId(1);
    task.setAssignee("root");
    task.setStatus(status);

    LabelDto label1 = new LabelDto();
    label1.setId(1);
    label1.setName("label1");

    LabelDto label2 = new LabelDto();
    label2.setId(2);
    label1.setName("label2");

    LabelDto label3 = new LabelDto();
    label3.setId(3);
    label1.setName("label3");

    List<LabelDto> labels = new ArrayList<LabelDto>();
    labels.add(label1);
    labels.add(label2);
    labels.add(label3);

    ListAccess<LabelDto> labelsListAccess = new ListAccess<LabelDto>() {
      @Override
      public LabelDto[] load(int offset, int limit) {
        return new LabelDto[] { labels.get(0), labels.get(1), labels.get(2) };
      }

      @Override
      public int getSize() throws Exception {
        return labels.size();
      }
    };

    when(taskService.getTask(1)).thenReturn(task);
    when(labelService.findLabelsByTask(task, 0, root, 0,-1)).thenReturn(labels);
    // When
    Response response = taskRestService.getLabelsByTaskId(1);

    // Then
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    List<LabelDto> labelList = (List<LabelDto>) response.getEntity();
    assertNotNull(labelList);
    assertEquals(3, labelList.size());

    // A person who may not see the task does not read its labels either: the task is answered as a missing one
    UserACL userAcl = mock(UserACL.class);
    when(userAcl.getAdminGroups()).thenReturn("/platform/administrators");
    try (MockedStatic<CommonsUtils> commonsUtils = mockStatic(CommonsUtils.class)) {
      commonsUtils.when(() -> CommonsUtils.getService(UserACL.class)).thenReturn(userAcl);
      ConversationState.setCurrent(new ConversationState(new Identity("mary")));
      response = taskRestService.getLabelsByTaskId(1);
      assertEquals(Response.Status.NOT_FOUND.getStatusCode(), response.getStatus());
    } finally {
      ConversationState.setCurrent(null);
    }
  }

  /**
   * Every endpoint that takes a task id answers a task the user can't see as
   * it answers a task that does not exist: the same status and no body, so
   * that a caller probing task ids learns nothing from the answer.
   * Mutant: the read of the task with no view check (a hidden task then gets
   * a refusal that differs from the missing one's).
   */
  @Test
  public void everyEndpointRefusesAHiddenTaskAsItRefusesAMissingOne() throws Exception {
    TaskRestService taskRestService = newTaskRestService();
    ConversationState.setCurrent(new ConversationState(new Identity("root")));
    TaskDto marysTask = new TaskDto();
    marysTask.setId(1);
    marysTask.setAssignee("mary");
    marysTask.setCreatedBy("mary");

    doThrow(new org.exoplatform.task.exception.EntityNotFoundException(1, TaskDto.class)).when(taskService).getTask(1);
    Map<String, Response> missing = callsOfTheTaskEndpoints(taskRestService);
    doReturn(marysTask).when(taskService).getTask(1);
    Map<String, Response> hidden = callsOfTheTaskEndpoints(taskRestService);

    assertEquals(missing.keySet(), hidden.keySet());
    missing.forEach((name, response) -> {
      assertEquals(name, Response.Status.NOT_FOUND.getStatusCode(), response.getStatus());
      assertNull(name, response.getEntity());
      assertEquals(name, response.getStatus(), hidden.get(name).getStatus());
      assertNull(name, hidden.get(name).getEntity());
    });
    verify(taskService, never()).removeTask(anyLong());
    verify(taskService, never()).updateTask(any());
    verify(taskService, never()).cloneTask(anyLong());
    verify(commentService, never()).addComment(any(TaskDto.class), anyString(), anyString());
    verify(labelService, never()).addTaskToLabel(any(), anyLong());
    verify(labelService, never()).removeTaskFromLabel(any(), anyLong());
  }

  /**
   * A user who sees a task without being able to edit it keeps the refusal
   * that tells so: the not-found answer is the one of a task the user can't
   * see, never of a task the user sees.
   */
  @Test
  public void aTaskTheUserSeesButCannotEditIsStillRefusedAsForbidden() throws Exception {
    TaskRestService taskRestService = newTaskRestService();
    ConversationState.setCurrent(new ConversationState(new Identity("root")));
    TaskDto mentionedTask = new TaskDto();
    mentionedTask.setId(1);
    mentionedTask.setAssignee("mary");
    mentionedTask.setCreatedBy("mary");
    when(taskService.getTask(1)).thenReturn(mentionedTask);
    when(taskService.getMentionedUsers(1)).thenReturn(Set.of("root"));

    assertEquals(Response.Status.FORBIDDEN.getStatusCode(), taskRestService.deleteTaskById(1).getStatus());
    assertEquals(Response.Status.FORBIDDEN.getStatusCode(), taskRestService.cloneTask(1).getStatus());
    assertEquals(Response.Status.FORBIDDEN.getStatusCode(), taskRestService.updateCompleted(1, true).getStatus());
    verify(taskService, never()).removeTask(anyLong());
  }

  /**
   * The creator of a task reads its comments, though the task is not assigned
   * to the creator and the creator is neither a coworker, a mentioned user nor
   * a member of its project: the read of a task for its comments takes the
   * creator in through the edit right, and a user who is none of these gets
   * the not-found answer of a task the user cannot see.
   * Mutant: the creator clause removed from the edit right of a task read for
   * an identity (TaskUtil.hasEditPermission with three arguments).
   */
  @Test
  public void theCreatorOfATaskReadsItsCommentsWithoutBeingAnythingElseOfIt() throws Exception {
    TaskRestService taskRestService = newTaskRestService();
    TaskDto task = new TaskDto();
    task.setId(1);
    task.setCreatedBy("mary");
    task.setAssignee("john");
    when(taskService.getTask(1)).thenReturn(task);

    ConversationState.setCurrent(new ConversationState(new Identity("mary")));
    Response creatorResponse = taskRestService.getTaskComments(1, 0, 1);
    verify(commentService).getCommentsWithSubs(1, 0, 1);

    ConversationState.setCurrent(new ConversationState(new Identity("paul")));
    Response strangerResponse = taskRestService.getTaskComments(1, 0, 1);

    assertEquals(Response.Status.OK.getStatusCode(), creatorResponse.getStatus());
    assertEquals(Response.Status.NOT_FOUND.getStatusCode(), strangerResponse.getStatus());
    assertNull(strangerResponse.getEntity());
    verify(commentService, times(1)).getCommentsWithSubs(anyLong(), anyInt(), anyInt());
  }

  /** Calls every endpoint that takes the task id 1, and returns each response. */
  private Map<String, Response> callsOfTheTaskEndpoints(TaskRestService taskRestService) {
    Map<String, Response> responses = new LinkedHashMap<>();
    responses.put("GET {id}", taskRestService.getTaskById(1));
    responses.put("POST clone/{taskId}", taskRestService.cloneTask(1));
    responses.put("DELETE {id}", taskRestService.deleteTaskById(1));
    responses.put("GET labels/{id}", taskRestService.getLabelsByTaskId(1));
    responses.put("POST labels/{id}", taskRestService.addTaskToLabel(new LabelDto(), 1));
    responses.put("DELETE labels/{id}/{labelId}", taskRestService.removeTaskFromLabel(5, 1));
    responses.put("GET logs/{id}", taskRestService.getTaskLogs(1, 0, -1));
    responses.put("GET comments/{id}", taskRestService.getTaskComments(1, 0, -1));
    responses.put("POST comments/{id}", taskRestService.addTaskComment("comment", 1));
    responses.put("POST comments/{commentId}/{id}", taskRestService.addTaskSubComment("comment", 7, 1));
    responses.put("PUT updateCompleted/{idTask}", taskRestService.updateCompleted(1, true));
    return responses;
  }

  @Test
  public void testAddTaskToLabel() throws Exception {
    // Given
    TaskRestService taskRestService = new TaskRestService(taskService,
            commentService,
            projectService,
            statusService,
            userService,
            spaceService,
            labelService,
            favoriteService,
            identityManager);
    Identity root = new Identity("root");
    ConversationState.setCurrent(new ConversationState(root));

    ProjectDto project = new ProjectDto();
    project.setId(1);
    Set<String> manager = new HashSet<String>();
    manager.add("root");
    project.setManager(manager);
    StatusDto status = new StatusDto();
    status.setId(Long.valueOf(1));
    status.setName("status 1");
    status.setProject(project);

    TaskDto task = new TaskDto();
    task.setId(1);
    task.setCreatedBy("root");
    task.setAssignee("root");
    task.setStatus(status);
    taskService.createTask(task);

    LabelDto label1 = new LabelDto();
    label1.setId(1);
    label1.setName("label1");
    label1.setProject(project);

    LabelDto label2 = new LabelDto();
    label2.setId(2);
    label2.setName("label1");
    label2.setProject(project);

    LabelDto label3 = new LabelDto();
    label3.setId(0);
    label3.setProject(project);

    when(projectService.getProject(project.getId())).thenReturn(project);
    when(taskService.getTask(1)).thenReturn(task);
    when(labelService.getLabel(1)).thenReturn(label1);

    // When
    Response response = taskRestService.addTaskToLabel(label1, 1);

    // Then
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    LabelDto addedLabel = (LabelDto) response.getEntity();
    assertNotNull(addedLabel);


    // When
    Response response1 = taskRestService.addTaskToLabel(null, 1);

    // Then
    assertEquals(Response.Status.BAD_REQUEST.getStatusCode(), response1.getStatus());


    // When
    Response response2 = taskRestService.addTaskToLabel(label1, 3);

    // Then
    assertEquals(Response.Status.NOT_FOUND.getStatusCode(), response2.getStatus());

    // When
    when(labelService.createLabel(label3)).thenReturn(label1);
    Response response3 = taskRestService.addTaskToLabel(label3, 1);

    // Then
    assertEquals(Response.Status.OK.getStatusCode(), response3.getStatus());

  }

  @Test
  public void testGetTaskLogs() throws Exception {
    // Given
    TaskRestService taskRestService = new TaskRestService(taskService,
            commentService,
            projectService,
            statusService,
            userService,
            spaceService,
            labelService,
            favoriteService,
            identityManager);
    Identity root = new Identity("root");
    ConversationState.setCurrent(new ConversationState(root));

    ProjectDto project = new ProjectDto();
    project.setId(1);
    StatusDto status = new StatusDto();
    status.setId(Long.valueOf(1));
    status.setName("status 1");
    status.setProject(project);

    TaskDto task = new TaskDto();
    task.setId(1);
    task.setCreatedBy("root");
    task.setAssignee("root");
    taskService.createTask(task);
   //When
    Response response = taskRestService.getTaskLogs(task.getId(), 0,1);

    // Then
    assertEquals(Response.Status.NOT_FOUND.getStatusCode(), response.getStatus());

    //When
    when(taskService.getTask(1)).thenReturn(task);

    Response response1 = taskRestService.getTaskLogs(task.getId(), 0,1);

    // Then
    assertEquals(Response.Status.OK.getStatusCode(), response1.getStatus());
   }

  @Test
  public void testRemoveTaskFromLabel() throws Exception {
    // Given
    TaskRestService taskRestService = new TaskRestService(taskService,
            commentService,
            projectService,
            statusService,
            userService,
            spaceService,
            labelService,
            favoriteService,
            identityManager);
    Identity root = new Identity("root");
    ConversationState.setCurrent(new ConversationState(root));
    ProjectDto project = new ProjectDto();
    project.setId(1);
    Set<String> manager = new HashSet<String>();
    manager.add("root");
    project.setManager(manager);
    StatusDto status = new StatusDto();
    status.setId(Long.valueOf(1));
    status.setName("status 1");
    status.setProject(project);

    TaskDto task = new TaskDto();
    task.setId(1);
    task.setCreatedBy("root");
    task.setAssignee("root");
    task.setStatus(status);
    taskService.createTask(task);

    LabelDto label1 = new LabelDto();
    label1.setId(1);
    label1.setName("label1");
    label1.setProject(project);

    LabelDto label2 = new LabelDto();
    label2.setId(2);
    label2.setName("label2");
    label2.setProject(project);


    when(projectService.getProject(project.getId())).thenReturn(project);
    when(taskService.getTask(1)).thenReturn(task);
    when(labelService.getLabel(1)).thenReturn(label1);

    // When
    Response response = taskRestService.addTaskToLabel(label1, 1);

    // Then
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    LabelDto addedLabel = (LabelDto) response.getEntity();
    assertNotNull(addedLabel);

    when(labelService.getLabel(1)).thenReturn(null);
    Response response1 = taskRestService.removeTaskFromLabel(1,1);
    assertEquals(Response.Status.NOT_FOUND.getStatusCode(), response1.getStatus());

    when(labelService.getLabel(1)).thenReturn(label1);
    when(taskService.getTask(1)).thenReturn(task);

    Response response2 = taskRestService.removeTaskFromLabel(1,1);
    assertEquals(Response.Status.OK.getStatusCode(), response2.getStatus());
    TaskDto addedLabel1 = (TaskDto) response1.getEntity();
    assertNull(addedLabel1);
  }

  @Test
  public void testAddLabel() throws Exception {
    // Given
    TaskRestService taskRestService = new TaskRestService(taskService,
            commentService,
            projectService,
            statusService,
            userService,
            spaceService,
            labelService,
            favoriteService,
            identityManager);
    Identity root = new Identity("root");
    ConversationState.setCurrent(new ConversationState(root));
    ProjectDto project = new ProjectDto();
    project.setId(1);
    Set<String> manager = new HashSet<String>();
    manager.add("root");
    project.setManager(manager);

    LabelDto label1 = new LabelDto();
    label1.setId(1);
    label1.setName("label1");
    label1.setProject(project);

    when(projectService.getProject(project.getId())).thenReturn(project);

    // When
    Response response = taskRestService.addLabel(label1);

    // Then
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    LabelDto addedLabel = (LabelDto) response.getEntity();
    assertNotNull(addedLabel);
  }

  @Test
  public void testRemoveLabel() throws Exception {
    // Given
    TaskRestService taskRestService = new TaskRestService(taskService,
            commentService,
            projectService,
            statusService,
            userService,
            spaceService,
            labelService,
            favoriteService,
            identityManager);
    Identity root = new Identity("root");
    ConversationState.setCurrent(new ConversationState(root));
    ProjectDto project = new ProjectDto();
    project.setId(1);
    Set<String> manager = new HashSet<String>();
    manager.add("root");
    project.setManager(manager);

    LabelDto label1 = new LabelDto();
    label1.setId(1);
    label1.setName("label1");
    label1.setProject(project);

    when(projectService.getProject(project.getId())).thenReturn(project);
    when(labelService.getLabel(1)).thenReturn(label1);

    // When
    Response response = taskRestService.addLabel(label1);

    // Then
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    LabelDto addedLabel = (LabelDto) response.getEntity();
    assertNotNull(addedLabel);
    Response response2 = taskRestService.removeLabel(1);
    assertEquals(Response.Status.OK.getStatusCode(), response2.getStatus());

  }

  /**
   * The creator of a task in a space project who is not a member of the space
   * comments on it when the task keeps its creator's access, as a process
   * request does (EXO-94925), and is refused otherwise (EXO-97360), as an
   * outsider is.
   */
  @Test
  public void testAddTaskCommentAsCreatorOutsideTheSpace() throws Exception {
    TaskRestService taskRestService = new TaskRestService(taskService,
            commentService,
            projectService,
            statusService,
            userService,
            spaceService,
            labelService,
            favoriteService,
            identityManager);
    ProjectDto project = new ProjectDto();
    project.setManager(java.util.Set.of("manager:/spaces/hr"));
    project.setParticipator(java.util.Set.of("member:/spaces/hr"));
    StatusDto status = new StatusDto();
    status.setProject(project);
    TaskDto task = new TaskDto();
    task.setId(1);
    task.setCreatedBy("requester");
    task.setStatus(status);
    CommentDto comment = new CommentDto();
    comment.setId(1);
    when(taskService.getTask(1)).thenReturn(task);
    when(commentService.addComment(task, "requester", "commentText")).thenReturn(comment);
    when(commentService.getComment(1L)).thenReturn(comment);

    ConversationState.setCurrent(new ConversationState(new Identity("requester")));
    assertEquals(Response.Status.NOT_FOUND.getStatusCode(), taskRestService.addTaskComment("commentText", 1).getStatus());
    when(taskService.isCreatorAccessKept(1)).thenReturn(true);
    assertEquals(Response.Status.OK.getStatusCode(), taskRestService.addTaskComment("commentText", 1).getStatus());

    ConversationState.setCurrent(new ConversationState(new Identity("outsider")));
    assertEquals(Response.Status.NOT_FOUND.getStatusCode(), taskRestService.addTaskComment("commentText", 1).getStatus());
  }

  /**
   * The creator of a task in a space project who is not a member of the space
   * answers a comment on it when the task keeps its creator's access
   * (EXO-94925), and is refused otherwise (EXO-97360), as an outsider is.
   */
  @Test
  public void testAddTaskSubCommentAsCreatorOutsideTheSpace() throws Exception {
    TaskRestService taskRestService = new TaskRestService(taskService,
            commentService,
            projectService,
            statusService,
            userService,
            spaceService,
            labelService,
            favoriteService,
            identityManager);
    ProjectDto project = new ProjectDto();
    project.setManager(java.util.Set.of("manager:/spaces/hr"));
    project.setParticipator(java.util.Set.of("member:/spaces/hr"));
    StatusDto status = new StatusDto();
    status.setProject(project);
    TaskDto task = new TaskDto();
    task.setId(1);
    task.setCreatedBy("requester");
    task.setStatus(status);
    CommentDto comment = new CommentDto();
    comment.setId(2);
    when(taskService.getTask(1)).thenReturn(task);
    when(commentService.addComment(task, 7L, "requester", "commentText")).thenReturn(comment);
    when(commentService.getComment(2L)).thenReturn(comment);

    ConversationState.setCurrent(new ConversationState(new Identity("requester")));
    assertEquals(Response.Status.NOT_FOUND.getStatusCode(), taskRestService.addTaskSubComment("commentText", 7L, 1).getStatus());
    when(taskService.isCreatorAccessKept(1)).thenReturn(true);
    assertEquals(Response.Status.OK.getStatusCode(), taskRestService.addTaskSubComment("commentText", 7L, 1).getStatus());

    ConversationState.setCurrent(new ConversationState(new Identity("outsider")));
    assertEquals(Response.Status.NOT_FOUND.getStatusCode(), taskRestService.addTaskSubComment("commentText", 7L, 1).getStatus());
  }

  @Test
  public void testAddTaskComment() throws Exception {
    // Given
    TaskRestService taskRestService = new TaskRestService(taskService,
            commentService,
            projectService,
            statusService,
            userService,
            spaceService,
            labelService,
            favoriteService,
            identityManager);
    Identity john = new Identity("john");
    ConversationState.setCurrent(new ConversationState(john));

    TaskDto task = new TaskDto();
    task.setId(1);
    task.setCreatedBy("john");
    task.setAssignee("john");
    taskService.createTask(task);

    CommentDto comment = new CommentDto();
    comment.setId(1);
    List<CommentDto> comments = new ArrayList<CommentDto>();
    comments.add(comment);
    // Sending non empty comment
    when(commentService.addComment(task, john.getUserId(), "commentText")).thenReturn(comment);
    when(taskService.getTask(1)).thenReturn(task);
    Response response = taskRestService.addTaskComment("commentText", 1);
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    CommentEntity commentModel = (CommentEntity) response.getEntity();
    assertNotNull(commentModel);
    assertEquals(commentModel.getFormattedComment(), CommentUtil.formatMention("commentText", Locale.ENGLISH.getLanguage()));

    // Sending an empty comment
    response = taskRestService.addTaskComment("", 1);
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());

    // Sending an encoded comment
    response = taskRestService.addTaskComment("x%20%3C%3D%202", 1);
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    commentModel = (CommentEntity) response.getEntity();
    assertNotNull(commentModel);
    assertEquals(commentModel.getFormattedComment(), CommentUtil.formatMention("x <= 2", Locale.ENGLISH.getLanguage()));

    response = taskRestService.getTaskComments(3, 0, 1);
    assertEquals(Response.Status.NOT_FOUND.getStatusCode(), response.getStatus());

    response = taskRestService.getTaskComments(1, 0, 1);
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
  }

  @Test
  public void testfindUsersToMention() throws Exception {
    // Given
    TaskRestService taskRestService = new TaskRestService(taskService,
            commentService,
            projectService,
            statusService,
            userService,
            spaceService,
            labelService,
            favoriteService,
            identityManager);

    Identity root = new Identity("root");
    ConversationState.setCurrent(new ConversationState(root));

    ProjectDto project1 = new ProjectDto();
    project1.setName("project1");


    final User user = TestUtils.getUser();
    ListAccess<User> lists = new ListAccess<User>() {
      @Override
      public User[] load(int i, int i1) throws Exception, IllegalArgumentException {
        return new User[]{user};
      }

      @Override
      public int getSize() throws Exception {
        return 1;
      }
    };

    when(userService.findUserByName("root", true)).thenReturn(lists);
    when(taskService.isExternal("root")).thenReturn(false);
    Response response = taskRestService.findUsersToMention("root");
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
  }

  @Test
  public void testDeleteComment() throws Exception {
    // Given
    TaskRestService taskRestService = new TaskRestService(taskService,
            commentService,
            projectService,
            statusService,
            userService,
            spaceService,
            labelService,
            favoriteService,
            identityManager);
    Identity john = new Identity("john");
    ConversationState.setCurrent(new ConversationState(john));

    TaskDto task = new TaskDto();
    task.setId(1);
    task.setCreatedBy("john");
    task.setAssignee("john");
    taskService.createTask(task);

    CommentDto comment = new CommentDto();
    comment.setId(1);
    comment.setAuthor(john.getUserId());

    // Sending non empty comment
    when(commentService.addComment(task, john.getUserId(), "commentText")).thenReturn(comment);
    when(taskService.getTask(1)).thenReturn(task);
    Response response = taskRestService.addTaskComment("commentText", 1);
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    CommentEntity commentModel = (CommentEntity) response.getEntity();
    assertNotNull(commentModel);
    assertEquals(commentModel.getFormattedComment(), CommentUtil.formatMention("commentText", Locale.ENGLISH.getLanguage()));

    // Sending an encoded comment
    response = taskRestService.addTaskComment("x%20%3C%3D%202", 1);
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    commentModel = (CommentEntity) response.getEntity();
    assertNotNull(commentModel);
    assertEquals(commentModel.getFormattedComment(), CommentUtil.formatMention("x <= 2", Locale.ENGLISH.getLanguage()));

    when(commentService.getComment(1)).thenReturn(null);
    response = taskRestService.deleteComment( 1);
    assertEquals(Response.Status.NOT_FOUND.getStatusCode(), response.getStatus());

    comment.setAuthor(john.getUserId());
    when(commentService.getComment(1)).thenReturn(comment);
    response = taskRestService.deleteComment( 1);
    assertEquals(Response.Status.NO_CONTENT.getStatusCode(), response.getStatus());
    assertNull("the deleted comment is not answered", response.getEntity());

    when(commentService.getComment(1)).thenReturn(comment);
    ConversationState.setCurrent(new ConversationState(null));
    response = taskRestService.deleteComment( 1);
    assertEquals(Response.Status.FORBIDDEN.getStatusCode(), response.getStatus());

  }

  @Test
  public void testAddTaskSubComment() throws Exception {
    // Given
    TaskRestService taskRestService = new TaskRestService(taskService,
            commentService,
            projectService,
            statusService,
            userService,
            spaceService,
            labelService,
            favoriteService,
            identityManager);
    Identity john = new Identity("john");
    ConversationState.setCurrent(new ConversationState(john));

    TaskDto task = new TaskDto();
    task.setId(1);
    task.setCreatedBy("john");
    task.setAssignee("john");
    taskService.createTask(task);

    CommentDto comment = new CommentDto();
    comment.setId(1);
    comment.setComment("commentText");

    when(commentService.addComment(task, 1, john.getUserId(), "commentText")).thenReturn(comment);
    when(taskService.getTask(1)).thenReturn(task);

    // Sending non empty subcomment
    Response response = taskRestService.addTaskSubComment("commentText", 1, 1);
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    CommentEntity commentModel = (CommentEntity) response.getEntity();
    assertNotNull(commentModel);
    assertEquals(commentModel.getFormattedComment(), CommentUtil.formatMention("commentText", Locale.ENGLISH.getLanguage()));

    // Sending an empty subcomment
    response = taskRestService.addTaskSubComment("", 1, 1);
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());

    // Sending an encoded subcomment
    response = taskRestService.addTaskSubComment("x%20%3C%3D%202", 1, 1);
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    commentModel = (CommentEntity) response.getEntity();
    assertNotNull(commentModel);
    assertEquals(commentModel.getFormattedComment(), CommentUtil.formatMention("x <= 2",Locale.ENGLISH.getLanguage()));

  }

  @Test
  public void testFilterTasks() throws Exception {
    // Given
    TaskRestService taskRestService = new TaskRestService(taskService,
            commentService,
            projectService,
            statusService,
            userService,
            spaceService,
            labelService,
            favoriteService,
            identityManager);
    Identity root = new Identity("root");
    ConversationState.setCurrent(new ConversationState(root));
    TaskDto task1 = new TaskDto();
    TaskDto task2 = new TaskDto();
    TaskDto task3 = new TaskDto();
    task1.setAssignee("root");
    task2.setTitle("exo");
    task3.setPriority(Priority.NORMAL);
    String Id="due@null";
    ViewState viewState=new ViewState(Id);
    viewState.setGroupBy(null);
    viewState.setOrderBy(null);

    ViewState.Filter filter=new ViewState.Filter(Id);
    filter.setAssignees(null);
    filter.setDue(null);
    filter.setKeyword("exo");
    List<Long> labelIDs=new ArrayList<>();
    List<String> assignee=new ArrayList<>();
    List<String> coworkers=new ArrayList<>();
    List<String> watchers=new ArrayList<>();


    TasksList tasksList = new TasksList(Collections.singletonList(task2),1);
    when(taskService.filterTasks(argThat((TaskListFilter f) -> isListFilter(f, "root", null, null)))).thenReturn(tasksList);
    // When
    Response response = taskRestService.filterTasks(null, -2, "exo",null, null, null, null, null, false,false,null,null,null,null,null,null,null,0,0,false,false, null);

    // Then
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    PaginatedTaskList tasks = (PaginatedTaskList) response.getEntity();
    assertNotNull(tasks.getTasks());
    assertEquals(1, tasks.getTasksNumber());

    when(taskService.filterTasks(argThat((TaskListFilter f) -> isListFilter(f, "root", "priority", "project")))).thenReturn(tasksList);

    Response response1 = taskRestService.filterTasks(null, -2, "exo",null, null, null, null, null, false,false,null,null,"project","priority",null,null,null,0,0,false,false, null);

    assertEquals(Response.Status.OK.getStatusCode(), response1.getStatus());


    Identity exo = new Identity(null);
    ConversationState.setCurrent(new ConversationState(exo));
    Response response2 = taskRestService.filterTasks(null, -2, "exo",null, null, null, null, null, false,false,null,null,"project","priority",null,null,null,0,0,false,false, null);

    // Then
    assertEquals(Response.Status.NOT_FOUND.getStatusCode(), response2.getStatus());


  }

  /**
   * A keyword search asked for field matches goes through the keyword search
   * of the service, which answers the rows, their number and the lines; each
   * line reaches only its own task. Asked without field matches, the search
   * stays the plain one. Mutants: the fieldMatches flag ignored, the line set
   * on every row, the number taken from the rows.
   */
  @Test
  public void testKeywordSearchWithFieldMatches() throws Exception {
    TaskRestService taskRestService = new TaskRestService(taskService,
                                                          commentService,
                                                          projectService,
                                                          statusService,
                                                          userService,
                                                          spaceService,
                                                          labelService,
                                                          favoriteService,
                                                          identityManager);
    ConversationState.setCurrent(new ConversationState(new Identity("root")));
    TaskDto matched = new TaskDto();
    matched.setId(10);
    matched.setCreatedBy("root");
    TaskDto other = new TaskDto();
    other.setId(20);
    other.setCreatedBy("root");
    io.meeds.social.search.model.SearchFieldMatches line = new io.meeds.social.search.model.SearchFieldMatches("icon", "tooltip", List.of(), 0, "");
    when(taskService.searchTasksByKeyword(argThat(filter -> filter != null && "Northwind".equals(filter.getTerm())),
                                          any(),
                                          any(),
                                          any())).thenReturn(new org.exoplatform.task.model.TaskKeywordSearchPage(List.of(matched, other),
                                                                                                                   7,
                                                                                                                   Map.of(10L, line)));

    Response response = taskRestService.getTasks("whatever", "Northwind", null, null, null, 0, 20, true, true, true);

    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    PaginatedTaskList page = (PaginatedTaskList) response.getEntity();
    assertEquals(7, page.getTasksNumber());
    assertEquals(2, page.getTasks().size());
    assertSame(line, page.getTasks().stream().filter(row -> row.getTask().getId() == 10).findFirst().orElseThrow().getFieldMatches());
    assertNull(page.getTasks().stream().filter(row -> row.getTask().getId() == 20).findFirst().orElseThrow().getFieldMatches());
    verify(taskService, never()).findTasks(any(org.exoplatform.task.model.TaskSearchFilter.class));

    taskRestService.getTasks("whatever", "Northwind", null, null, null, 0, 20, true, true, false);
    verify(taskService, times(1)).searchTasksByKeyword(any(), any(), any(), any());
    verify(taskService).findTasks(any(org.exoplatform.task.model.TaskSearchFilter.class));
  }

  @Test
  public void testFilterFavoriteTasks() throws Exception {
    // Given
    TaskRestService taskRestService = new TaskRestService(taskService,
            commentService,
            projectService,
            statusService,
            userService,
            spaceService,
            labelService,
            favoriteService,
            identityManager);
    Identity root = new Identity("root");
    ConversationState.setCurrent(new ConversationState(root));

    TaskDto task1 = new TaskDto();
    task1.setId(10);
    TaskDto task2 = new TaskDto();
    task2.setId(20);

    List<Long> labelIDs = new ArrayList<>();
    List<String> assignee = new ArrayList<>();
    List<String> coworkers = new ArrayList<>();
    List<String> watchers = new ArrayList<>();

    TasksList tasksList = new TasksList(Arrays.asList(task1, task2), 2);
    when(taskService.filterTasks(argThat((TaskListFilter f) -> isListFilter(f, "root", null, null)))).thenReturn(tasksList);

    // Current user identity id resolution
    org.exoplatform.social.core.identity.model.Identity userIdentity = mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(userIdentity.getId()).thenReturn("1");
    when(identityManager.getOrCreateUserIdentity("root")).thenReturn(userIdentity);

    // Only task2 (id=20) is a favorite of the current user
    MetadataItem favoriteItem = new MetadataItem();
    favoriteItem.setObjectId("20");
    when(favoriteService.getFavoriteItemsByCreatorAndType("task", 1L, 0, -1)).thenReturn(Collections.singletonList(favoriteItem));

    // When favorite=true
    Response response = taskRestService.filterTasks(null, -2, "exo", null, null, null, null, null, false, true, null, null, null, null, null, null, null, 0, 0, false, false, null);

    // Then only the favorite task is returned, and it carries favorite=true
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    PaginatedTaskList tasks = (PaginatedTaskList) response.getEntity();
    assertNotNull(tasks.getTasks());
    assertEquals(1, tasks.getTasks().size());
    assertEquals(1, tasks.getTasksNumber());
    assertEquals(20, tasks.getTasks().get(0).getTask().getId());
    assertTrue(tasks.getTasks().get(0).getTask().isFavorite());

    // When favorite=false, the favorite filter is not applied and both tasks are returned, but each
    // row still carries its correct favorite flag so the front-end never has to guess it
    Response responseAll = taskRestService.filterTasks(null, -2, "exo", null, null, null, null, null, false, false, null, null, null, null, null, null, null, 0, 0, false, false, null);
    assertEquals(Response.Status.OK.getStatusCode(), responseAll.getStatus());
    PaginatedTaskList allTasks = (PaginatedTaskList) responseAll.getEntity();
    assertEquals(2, allTasks.getTasks().size());
    assertFalse(allTasks.getTasks().stream().anyMatch(t -> t.getTask().getId() == 10 && t.getTask().isFavorite()));
    assertTrue(allTasks.getTasks().stream().anyMatch(t -> t.getTask().getId() == 20 && t.getTask().isFavorite()));
  }

  /**
   * Every row of a list says whether its reader may edit the task, by the
   * card read's rule: the assignee may, and a member of the project's space
   * who reads the task through a mention, without being on its board, may
   * not, so the list offers that reader no completion.
   */
  @Test
  public void testFilterTasksFlagsEachRowWithTheEditRight() throws Exception {
    TaskRestService taskRestService = new TaskRestService(taskService,
            commentService,
            projectService,
            statusService,
            userService,
            spaceService,
            labelService,
            favoriteService,
            identityManager);
    ProjectDto project = new ProjectDto();
    project.setId(5);
    project.setManager(new HashSet<>(Collections.singletonList("manager:/spaces/forms")));
    project.setParticipator(new HashSet<>(Collections.singletonList("mary")));
    StatusDto status = new StatusDto();
    status.setProject(project);
    TaskDto assigned = new TaskDto();
    assigned.setId(10);
    assigned.setAssignee("john");
    assigned.setStatus(status);
    TaskDto mentioned = new TaskDto();
    mentioned.setId(20);
    mentioned.setCreatedBy("mary");
    mentioned.setStatus(status);
    ProjectDto otherSpaceProject = new ProjectDto();
    otherSpaceProject.setId(6);
    otherSpaceProject.setManager(new HashSet<>(Collections.singletonList("manager:/spaces/hr")));
    otherSpaceProject.setParticipator(new HashSet<>(Collections.singletonList("member:/spaces/hr")));
    StatusDto otherSpaceStatus = new StatusDto();
    otherSpaceStatus.setProject(otherSpaceProject);
    TaskDto requested = new TaskDto();
    requested.setId(30);
    requested.setCreatedBy("john");
    requested.setStatus(otherSpaceStatus);
    when(taskService.filterTasks(argThat((TaskListFilter f) -> isListFilter(f, "john", null, null))))
        .thenReturn(new TasksList(Arrays.asList(assigned, mentioned, requested), 3));
    when(taskService.isCreatorAccessKept(30)).thenReturn(true);
    UserACL userAcl = mock(UserACL.class);
    lenient().when(userAcl.getAdminGroups()).thenReturn("/platform/administrators");
    org.exoplatform.social.core.identity.model.Identity johnIdentity = mock(org.exoplatform.social.core.identity.model.Identity.class);
    lenient().when(johnIdentity.getId()).thenReturn("2");
    lenient().when(identityManager.getOrCreateUserIdentity("john")).thenReturn(johnIdentity);
    try (MockedStatic<CommonsUtils> commonsUtils = mockStatic(CommonsUtils.class)) {
      commonsUtils.when(() -> CommonsUtils.getService(UserACL.class)).thenReturn(userAcl);
      commonsUtils.when(() -> CommonsUtils.getService(IdentityManager.class)).thenReturn(identityManager);
      ConversationState.setCurrent(new ConversationState(new Identity("john",
                                                                      Collections.singleton(new MembershipEntry("/spaces/forms",
                                                                                                                "member")))));

      Response response = taskRestService.filterTasks(null, -2, "exo", null, null, null, null, null, false, false, null, null, null, null, null, null, null, 0, 0, false, false, null);

      assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
      List<org.exoplatform.task.rest.model.TaskEntity> rows = ((PaginatedTaskList) response.getEntity()).getTasks();
      assertEquals(3, rows.size());
      assertEquals(Boolean.TRUE, rows.get(0).getTask().getEditable());
      assertEquals(Boolean.FALSE, rows.get(1).getTask().getEditable());
      assertEquals(Boolean.FALSE, rows.get(2).getTask().getEditable());
      assertEquals(Boolean.TRUE, rows.get(0).getTask().getCommentable());
      assertEquals(Boolean.FALSE, rows.get(1).getTask().getCommentable());
      assertEquals(Boolean.TRUE, rows.get(2).getTask().getCommentable());
      // Both rights together cost a row at most one coworker read, none for its assignee
      verify(taskService, never()).getCoworker(10L);
      verify(taskService, times(1)).getCoworker(20L);
      verify(taskService, times(1)).getCoworker(30L);
    } finally {
      ConversationState.setCurrent(null);
    }
  }

  @Test
  public void testUpdateCompleted() throws Exception {
    // Given
    TaskRestService taskRestService = new TaskRestService(taskService,
            commentService,
            projectService,
            statusService,
            userService,
            spaceService,
            labelService,
            favoriteService,
            identityManager);
    Identity root = new Identity("root");
    ConversationState.setCurrent(new ConversationState(root));
    TaskDto task = new TaskDto();
    task.setId(1);
    task.setCreatedBy("root");
    task.setAssignee("root");

    when(taskService.getTask(1)).thenReturn(task);

    // When
    Response response = taskRestService.updateCompleted(1, true);

    // Then
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
  }

  @Test
  public void testSearchDropsTheTasksOfASpaceProjectTheNamedManagerLeft() throws Exception {
    TaskRestService taskRestService = new TaskRestService(taskService,
                                                          commentService,
                                                          projectService,
                                                          statusService,
                                                          userService,
                                                          spaceService,
                                                          labelService,
                                                          favoriteService,
                                                          identityManager);
    ConversationState.setCurrent(new ConversationState(new Identity("john")));
    org.exoplatform.task.dto.ProjectDto project = new org.exoplatform.task.dto.ProjectDto();
    project.setManager(new HashSet<>(Arrays.asList("john", "manager:/spaces/team")));
    org.exoplatform.task.dto.StatusDto status = new org.exoplatform.task.dto.StatusDto();
    status.setProject(project);
    TaskDto task = new TaskDto();
    task.setId(31L);
    task.setStatus(status);
    when(taskService.findTasks(any(org.exoplatform.task.model.TaskSearchFilter.class))).thenReturn(Collections.singletonList(task));
    when(taskService.countTasks(eq("john"), eq("term"), anyList())).thenReturn(1L);

    Response response = taskRestService.getTasks("whatever", "term", null, null, null, 0, 20, true, true, false);

    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    assertTrue(((PaginatedTaskList) response.getEntity()).getTasks().isEmpty());
  }

  @Test
  public void testEditLabelUpdatesTheLabelOfTheAddress() throws Exception {
    TaskRestService taskRestService = newTaskRestService();
    ConversationState.setCurrent(new ConversationState(new Identity("root")));
    ProjectDto project = projectManagedBy(1L, "root");
    LabelDto storedLabel = labelOf(5L, "old", project);
    LabelDto body = labelOf(5L, "renamed", project);
    when(labelService.getLabel(5L)).thenReturn(storedLabel);
    when(projectService.getProject(1L)).thenReturn(project);
    when(labelService.updateLabel(body)).thenReturn(body);

    Response response = taskRestService.editLabel(5L, body);

    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    assertSame(body, response.getEntity());
    verify(labelService).updateLabel(body);
  }

  /**
   * The body's id must be the address's id. The stubs of the address label and
   * of its project make the id mismatch the only reason of the refusal.
   */
  @Test
  public void testEditLabelRefusesABodyWhoseIdIsNotTheAddressOne() throws Exception {
    TaskRestService taskRestService = newTaskRestService();
    ConversationState.setCurrent(new ConversationState(new Identity("root")));
    ProjectDto projectA = projectManagedBy(1L, "root");
    ProjectDto projectB = projectManagedBy(2L, "john");
    lenient().when(labelService.getLabel(5L)).thenReturn(labelOf(5L, "a", projectA));
    lenient().when(labelService.getLabel(7L)).thenReturn(labelOf(7L, "b", projectB));
    lenient().when(projectService.getProject(1L)).thenReturn(projectA);

    Response response = taskRestService.editLabel(5L, labelOf(7L, "renamed", projectA));

    assertEquals(Response.Status.BAD_REQUEST.getStatusCode(), response.getStatus());
    verify(labelService, never()).updateLabel(any(LabelDto.class));
  }

  /**
   * The edit right is read on the stored label's own project, never on the
   * project the body names. The stub of the body's project makes it the only
   * one that would allow the edit.
   */
  @Test
  public void testEditLabelRefusesALabelOfAProjectTheUserCannotEdit() throws Exception {
    TaskRestService taskRestService = newTaskRestService();
    ConversationState.setCurrent(new ConversationState(new Identity("root")));
    ProjectDto projectA = projectManagedBy(1L, "root");
    ProjectDto projectB = projectManagedBy(2L, "john");
    when(labelService.getLabel(6L)).thenReturn(labelOf(6L, "b", projectB));
    when(projectService.getProject(2L)).thenReturn(projectB);
    lenient().when(projectService.getProject(1L)).thenReturn(projectA);

    Response response = taskRestService.editLabel(6L, labelOf(6L, "renamed", projectA));

    assertEquals(Response.Status.FORBIDDEN.getStatusCode(), response.getStatus());
    verify(labelService, never()).updateLabel(any(LabelDto.class));
  }

  /**
   * The user manages both projects, and the body names project B for a label
   * stored in project A. The stub of project B makes the project mismatch the
   * only reason of the refusal.
   */
  @Test
  public void testEditLabelRefusesABodyWhoseProjectIsNotTheStoredOne() throws Exception {
    TaskRestService taskRestService = newTaskRestService();
    ConversationState.setCurrent(new ConversationState(new Identity("root")));
    ProjectDto projectA = projectManagedBy(1L, "root");
    ProjectDto projectB = projectManagedBy(2L, "root");
    when(labelService.getLabel(5L)).thenReturn(labelOf(5L, "a", projectA));
    when(projectService.getProject(1L)).thenReturn(projectA);
    lenient().when(projectService.getProject(2L)).thenReturn(projectB);

    Response response = taskRestService.editLabel(5L, labelOf(5L, "renamed", projectB));

    assertEquals(Response.Status.BAD_REQUEST.getStatusCode(), response.getStatus());
    verify(labelService, never()).updateLabel(any(LabelDto.class));
  }

  @Test
  public void testEditLabelRefusesABodyWithNoProject() throws Exception {
    TaskRestService taskRestService = newTaskRestService();
    ConversationState.setCurrent(new ConversationState(new Identity("root")));
    ProjectDto project = projectManagedBy(1L, "root");
    when(labelService.getLabel(5L)).thenReturn(labelOf(5L, "a", project));
    when(projectService.getProject(1L)).thenReturn(project);

    Response response = taskRestService.editLabel(5L, labelOf(5L, "renamed", null));

    assertEquals(Response.Status.BAD_REQUEST.getStatusCode(), response.getStatus());
    verify(labelService, never()).updateLabel(any(LabelDto.class));
  }

  @Test
  public void testEditLabelRefusesALabelOfNoProject() throws Exception {
    TaskRestService taskRestService = newTaskRestService();
    ConversationState.setCurrent(new ConversationState(new Identity("root")));
    ProjectDto project = projectManagedBy(1L, "root");
    when(labelService.getLabel(5L)).thenReturn(labelOf(5L, "personal", null));

    Response response = taskRestService.editLabel(5L, labelOf(5L, "renamed", project));

    assertEquals(Response.Status.FORBIDDEN.getStatusCode(), response.getStatus());
    verify(labelService, never()).updateLabel(any(LabelDto.class));
  }

  @Test
  public void testEditLabelOfAnUnknownLabelAnswersNotFound() throws Exception {
    TaskRestService taskRestService = newTaskRestService();
    ConversationState.setCurrent(new ConversationState(new Identity("root")));
    ProjectDto project = projectManagedBy(1L, "root");

    Response response = taskRestService.editLabel(9L, labelOf(9L, "renamed", project));

    assertEquals(Response.Status.NOT_FOUND.getStatusCode(), response.getStatus());
    verify(labelService, never()).updateLabel(any(LabelDto.class));
  }

  @Test
  public void testEditLabelRefusesAMissingBody() throws Exception {
    TaskRestService taskRestService = newTaskRestService();
    ConversationState.setCurrent(new ConversationState(new Identity("root")));

    Response response = taskRestService.editLabel(5L, null);

    assertEquals(Response.Status.BAD_REQUEST.getStatusCode(), response.getStatus());
    verify(labelService, never()).updateLabel(nullable(LabelDto.class));
  }

  @Test
  public void testAddTaskToLabelAttachesALabelOfTheTaskProject() throws Exception {
    TaskRestService taskRestService = newTaskRestService();
    ConversationState.setCurrent(new ConversationState(new Identity("root")));
    ProjectDto project = projectManagedBy(1L, "root");
    TaskDto task = taskInProject(7L, project);
    when(taskService.getTask(7L)).thenReturn(task);
    when(projectService.getProject(1L)).thenReturn(project);
    // The stored label's project, as LabelService#getLabel answers it: no managers
    when(labelService.getLabel(5L)).thenReturn(labelOf(5L, "a", projectOfId(1L)));

    Response response = taskRestService.addTaskToLabel(labelOf(5L, "a", project), 7L);

    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    verify(labelService).addTaskToLabel(task, 5L);
  }

  /**
   * The user edits a task of project 1 and names a label stored in project 2,
   * which the user cannot view. The body claims project 1: the stored label's
   * project decides, and the answer is the one of a label that does not exist.
   */
  @Test
  public void testAddTaskToLabelRefusesALabelOfAnotherProject() throws Exception {
    TaskRestService taskRestService = newTaskRestService();
    ConversationState.setCurrent(new ConversationState(new Identity("root")));
    ProjectDto project = projectManagedBy(1L, "root");
    TaskDto task = taskInProject(7L, project);
    when(taskService.getTask(7L)).thenReturn(task);
    when(projectService.getProject(1L)).thenReturn(project);
    when(labelService.getLabel(6L)).thenReturn(labelOf(6L, "b", projectOfId(2L)));

    Response response = taskRestService.addTaskToLabel(labelOf(6L, "b", project), 7L);

    assertEquals(Response.Status.NOT_FOUND.getStatusCode(), response.getStatus());
    assertNull(response.getEntity());
    verify(labelService, never()).addTaskToLabel(nullable(TaskDto.class), nullable(Long.class));
  }

  /**
   * A label id no label has is refused as a label of another project is, for a
   * positive and for a negative id alike.
   */
  @Test
  public void testAddTaskToLabelRefusesALabelThatDoesNotExist() throws Exception {
    TaskRestService taskRestService = newTaskRestService();
    ConversationState.setCurrent(new ConversationState(new Identity("root")));
    ProjectDto project = projectManagedBy(1L, "root");
    TaskDto task = taskInProject(7L, project);
    when(taskService.getTask(7L)).thenReturn(task);
    when(projectService.getProject(1L)).thenReturn(project);

    Response unknown = taskRestService.addTaskToLabel(labelOf(99L, "x", project), 7L);
    Response negative = taskRestService.addTaskToLabel(labelOf(-1L, "x", project), 7L);

    assertEquals(Response.Status.NOT_FOUND.getStatusCode(), unknown.getStatus());
    assertNull(unknown.getEntity());
    assertEquals(Response.Status.NOT_FOUND.getStatusCode(), negative.getStatus());
    assertNull(negative.getEntity());
    verify(labelService, never()).addTaskToLabel(nullable(TaskDto.class), nullable(Long.class));
  }

  @Test
  public void testAddTaskToLabelRefusesALabelOfNoProject() throws Exception {
    TaskRestService taskRestService = newTaskRestService();
    ConversationState.setCurrent(new ConversationState(new Identity("root")));
    ProjectDto project = projectManagedBy(1L, "root");
    TaskDto task = taskInProject(7L, project);
    when(taskService.getTask(7L)).thenReturn(task);
    when(projectService.getProject(1L)).thenReturn(project);
    when(labelService.getLabel(8L)).thenReturn(labelOf(8L, "personal", null));

    Response response = taskRestService.addTaskToLabel(labelOf(8L, "personal", project), 7L);

    assertEquals(Response.Status.NOT_FOUND.getStatusCode(), response.getStatus());
    assertNull(response.getEntity());
    verify(labelService, never()).addTaskToLabel(nullable(TaskDto.class), nullable(Long.class));
  }

  /**
   * A label typed in the task drawer has no id: it is created in the task's own
   * project, whatever project the body names, and attached to the task. No
   * stored label is looked up, as none exists yet.
   */
  @Test
  public void testAddTaskToLabelCreatesATypedLabelInTheTaskProject() throws Exception {
    TaskRestService taskRestService = newTaskRestService();
    ConversationState.setCurrent(new ConversationState(new Identity("root")));
    ProjectDto project = projectManagedBy(1L, "root");
    TaskDto task = taskInProject(7L, project);
    when(taskService.getTask(7L)).thenReturn(task);
    when(projectService.getProject(1L)).thenReturn(project);
    when(labelService.createLabel(any(LabelDto.class))).thenReturn(labelOf(11L, "typed", projectOfId(1L)));

    Response response = taskRestService.addTaskToLabel(labelOf(0L, "typed", projectManagedBy(2L, "root")), 7L);

    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    ArgumentCaptor<LabelDto> created = ArgumentCaptor.forClass(LabelDto.class);
    verify(labelService).createLabel(created.capture());
    assertEquals(1L, created.getValue().getProject().getId());
    assertEquals("root", created.getValue().getUsername());
    verify(labelService).addTaskToLabel(task, 11L);
    verify(labelService, never()).getLabel(anyLong());
  }

  @Test
  public void testRemoveTaskFromLabelDetachesALabelOfTheTaskProject() throws Exception {
    TaskRestService taskRestService = newTaskRestService();
    ConversationState.setCurrent(new ConversationState(new Identity("root")));
    TaskDto task = taskInProject(7L, projectManagedBy(1L, "root"));
    when(taskService.getTask(7L)).thenReturn(task);
    when(labelService.getLabel(5L)).thenReturn(labelOf(5L, "a", projectOfId(1L)));

    Response response = taskRestService.removeTaskFromLabel(5L, 7L);

    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    verify(labelService).removeTaskFromLabel(task, 5L);
  }

  /**
   * The user edits a task of project 1 and names a label stored in project 2:
   * the stored label's project decides, and the answer is the one of a label
   * that does not exist, as when adding a label.
   */
  @Test
  public void testRemoveTaskFromLabelRefusesALabelOfAnotherProject() throws Exception {
    TaskRestService taskRestService = newTaskRestService();
    ConversationState.setCurrent(new ConversationState(new Identity("root")));
    TaskDto task = taskInProject(7L, projectManagedBy(1L, "root"));
    when(taskService.getTask(7L)).thenReturn(task);
    when(labelService.getLabel(6L)).thenReturn(labelOf(6L, "b", projectOfId(2L)));

    Response response = taskRestService.removeTaskFromLabel(6L, 7L);

    assertEquals(Response.Status.NOT_FOUND.getStatusCode(), response.getStatus());
    assertNull(response.getEntity());
    verify(labelService, never()).removeTaskFromLabel(nullable(TaskDto.class), nullable(Long.class));
  }

  @Test
  public void testRemoveTaskFromLabelRefusesALabelThatDoesNotExistOrOfNoProject() throws Exception {
    TaskRestService taskRestService = newTaskRestService();
    ConversationState.setCurrent(new ConversationState(new Identity("root")));
    TaskDto task = taskInProject(7L, projectManagedBy(1L, "root"));
    when(taskService.getTask(7L)).thenReturn(task);
    when(labelService.getLabel(8L)).thenReturn(labelOf(8L, "personal", null));

    Response unknown = taskRestService.removeTaskFromLabel(99L, 7L);
    Response noProject = taskRestService.removeTaskFromLabel(8L, 7L);

    assertEquals(Response.Status.NOT_FOUND.getStatusCode(), unknown.getStatus());
    assertEquals(Response.Status.NOT_FOUND.getStatusCode(), noProject.getStatus());
    verify(labelService, never()).removeTaskFromLabel(nullable(TaskDto.class), nullable(Long.class));
  }

  /**
   * A task in no project has no project labels: any label is answered as one
   * that does not exist, as when adding a label to such a task.
   */
  @Test
  public void testRemoveTaskFromLabelRefusesAnyLabelOfATaskInNoProject() throws Exception {
    TaskRestService taskRestService = newTaskRestService();
    ConversationState.setCurrent(new ConversationState(new Identity("root")));
    TaskDto task = new TaskDto();
    task.setId(7L);
    task.setAssignee("root");
    when(taskService.getTask(7L)).thenReturn(task);
    lenient().when(labelService.getLabel(5L)).thenReturn(labelOf(5L, "a", projectOfId(1L)));

    Response response = taskRestService.removeTaskFromLabel(5L, 7L);

    assertEquals(Response.Status.NOT_FOUND.getStatusCode(), response.getStatus());
    verify(labelService, never()).removeTaskFromLabel(nullable(TaskDto.class), nullable(Long.class));
  }

  /**
   * A user who sees the task without being able to edit it gets 403 before any
   * label is read, so the answer is the same for a label that exists and for
   * one that does not. The user sees the task as a mentioned user: a user who
   * can't see it gets the not-found answer of a missing task.
   */
  @Test
  public void testRemoveTaskFromLabelChecksTheEditRightBeforeReadingTheLabel() throws Exception {
    TaskRestService taskRestService = newTaskRestService();
    ConversationState.setCurrent(new ConversationState(new Identity("mary")));
    TaskDto task = taskInProject(7L, projectManagedBy(1L, "root"));
    when(taskService.getTask(7L)).thenReturn(task);
    when(taskService.getMentionedUsers(7L)).thenReturn(Set.of("mary"));

    Response response;
    try (MockedStatic<UserUtil> userUtil = mockStatic(UserUtil.class)) {
      userUtil.when(() -> UserUtil.isPlatformAdmin(any())).thenReturn(false);
      response = taskRestService.removeTaskFromLabel(5L, 7L);
    }

    assertEquals(Response.Status.FORBIDDEN.getStatusCode(), response.getStatus());
    verify(labelService, never()).getLabel(anyLong());
    verify(labelService, never()).removeTaskFromLabel(nullable(TaskDto.class), nullable(Long.class));
  }

  private TaskRestService newTaskRestService() {
    return new TaskRestService(taskService,
                               commentService,
                               projectService,
                               statusService,
                               userService,
                               spaceService,
                               labelService,
                               favoriteService,
                               identityManager);
  }

  private TaskDto taskInProject(long id, ProjectDto project) {
    StatusDto status = new StatusDto();
    status.setId(1L);
    status.setName("status 1");
    status.setProject(project);
    TaskDto task = new TaskDto();
    task.setId(id);
    task.setCreatedBy("root");
    task.setAssignee("root");
    task.setStatus(status);
    return task;
  }

  private ProjectDto projectOfId(long id) {
    ProjectDto project = new ProjectDto();
    project.setId(id);
    return project;
  }

  private ProjectDto projectManagedBy(long id, String manager) {
    ProjectDto project = new ProjectDto();
    project.setId(id);
    project.setManager(new HashSet<>(Collections.singleton(manager)));
    return project;
  }

  private LabelDto labelOf(long id, String name, ProjectDto project) {
    LabelDto label = new LabelDto();
    label.setId(id);
    label.setName(name);
    label.setProject(project);
    return label;
  }

  /**
   * On a project board the viewer views, the extension filters are resolved
   * for that project and travel to the service inside the list filter.
   */
  @Test
  public void testFilterTasksCarriesExtensionConditions() throws Exception {
    TaskRestService taskRestService = newRestServiceWithExtensions();
    Identity root = new Identity("root");
    ConversationState.setCurrent(new ConversationState(root));
    ProjectDto project = viewableProject(7L);
    when(projectService.getProject(7L)).thenReturn(project);
    org.exoplatform.task.dao.condition.Condition condition = mock(org.exoplatform.task.dao.condition.Condition.class);
    when(taskFilterExtensionService.resolve(7L, "{\"forms.fields\":{}}", root)).thenReturn(List.of(condition));
    when(taskService.filterTasks(any(TaskListFilter.class))).thenReturn(new TasksList(new ArrayList<>(), 0));

    Response response = taskRestService.filterTasks(null, 7, null, null, null, null, null, null, false, false, null, null, null, null, null, null, null, 0, 20, false, false, "{\"forms.fields\":{}}");

    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    org.mockito.ArgumentCaptor<TaskListFilter> sent = org.mockito.ArgumentCaptor.forClass(TaskListFilter.class);
    verify(taskService).filterTasks(sent.capture());
    assertEquals(List.of(condition), sent.getValue().getExtensionConditions());
    assertEquals(7L, sent.getValue().getProjectId());
  }

  /**
   * A refused extension filter answers 400 with its message code, and the
   * tasks are not read.
   */
  @Test
  public void testFilterTasksRefusesInvalidExtensionFilters() throws Exception {
    TaskRestService taskRestService = newRestServiceWithExtensions();
    Identity root = new Identity("root");
    ConversationState.setCurrent(new ConversationState(root));
    when(projectService.getProject(7L)).thenReturn(viewableProject(7L));
    when(taskFilterExtensionService.resolve(7L, "{\"x\":{}}", root)).thenThrow(new IllegalArgumentException("task.extensionFilters.unknown"));

    Response response = taskRestService.filterTasks(null, 7, null, null, null, null, null, null, false, false, null, null, null, null, null, null, null, 0, 20, false, false, "{\"x\":{}}");

    assertEquals(Response.Status.BAD_REQUEST.getStatusCode(), response.getStatus());
    assertEquals("task.extensionFilters.unknown", response.getEntity());
    verify(taskService, never()).filterTasks(any(TaskListFilter.class));
  }

  /**
   * On a project the viewer does not view, the extension filters are never
   * resolved, so no plugin evaluates a payload on it; the list stays the
   * empty one the service returns for such a project.
   */
  @Test
  public void testFilterTasksSkipsExtensionsOnAProjectNotViewed() throws Exception {
    TaskRestService taskRestService = newRestServiceWithExtensions();
    ConversationState.setCurrent(new ConversationState(new Identity("root")));
    ProjectDto hidden = new ProjectDto();
    hidden.setId(8L);
    when(projectService.getProject(8L)).thenReturn(hidden);
    when(taskService.filterTasks(any(TaskListFilter.class))).thenReturn(new TasksList(new ArrayList<>(), 0));

    Response response = taskRestService.filterTasks(null, 8, null, null, null, null, null, null, false, false, null, null, null, null, null, null, null, 0, 20, false, false, "{\"forms.fields\":{}}");

    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    verifyNoInteractions(taskFilterExtensionService);
    org.mockito.ArgumentCaptor<TaskListFilter> sent = org.mockito.ArgumentCaptor.forClass(TaskListFilter.class);
    verify(taskService).filterTasks(sent.capture());
    assertTrue(sent.getValue().isNoProjPermission());
    assertTrue(sent.getValue().getExtensionConditions().isEmpty());
  }

  /**
   * The Gantt fetch resolves the extension filters for its project and adds
   * their conditions to its query; a refused one answers 400.
   */
  @Test
  public void testGetTasksByProjectIdCarriesExtensionConditions() throws Exception {
    TaskRestService taskRestService = newRestServiceWithExtensions();
    Identity root = new Identity("root");
    ConversationState.setCurrent(new ConversationState(root));
    when(projectService.getProject(7L)).thenReturn(viewableProject(7L));
    org.exoplatform.task.dao.condition.Condition condition = mock(org.exoplatform.task.dao.condition.Condition.class);
    when(taskFilterExtensionService.resolve(7L, "{\"forms.fields\":{}}", root)).thenReturn(List.of(condition));

    Response response = taskRestService.getTasksByProjectId(7L, 0, -1, false, false, false, "{\"forms.fields\":{}}");

    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    org.mockito.ArgumentCaptor<TaskQuery> sent = org.mockito.ArgumentCaptor.forClass(TaskQuery.class);
    verify(taskService).findTasks(sent.capture(), anyInt(), anyInt());
    assertTrue(((org.exoplatform.task.dao.condition.AggregateCondition) sent.getValue().getCondition()).getConditions()
                                                                                          .contains(condition));

    when(taskFilterExtensionService.resolve(7L, "bad", root)).thenThrow(new IllegalArgumentException("task.extensionFilters.invalid"));
    response = taskRestService.getTasksByProjectId(7L, 0, -1, false, false, false, "bad");
    assertEquals(Response.Status.BAD_REQUEST.getStatusCode(), response.getStatus());
    assertEquals("task.extensionFilters.invalid", response.getEntity());
  }

  /**
   * A project that does not exist answers as one the viewer may not view: 200
   * with the service's empty list, whatever the grouping, and no exception
   * text. The extension filters are resolved for neither.
   */
  @Test
  public void testFilterTasksAnswersAMissingProjectAsAHiddenOne() throws Exception {
    TaskRestService taskRestService = newRestServiceWithExtensions();
    ConversationState.setCurrent(new ConversationState(new Identity("root")));
    when(projectService.getProject(9L)).thenThrow(new org.exoplatform.task.exception.EntityNotFoundException(9L, ProjectDto.class));
    ProjectDto hidden = new ProjectDto();
    hidden.setId(8L);
    when(projectService.getProject(8L)).thenReturn(hidden);
    when(taskService.filterTasks(any(TaskListFilter.class))).thenReturn(new TasksList(new ArrayList<>(), 0));

    for (String groupBy : Arrays.asList(null, "none", "status")) {
      Response missing = taskRestService.filterTasks(null, 9, null, null, null, null, null, null, false, false, null, null, groupBy, null, null, null, null, 0, 0, false, false, "{\"forms.fields\":{}}");
      Response hiddenAnswer = taskRestService.filterTasks(null, 8, null, null, null, null, null, null, false, false, null, null, groupBy, null, null, null, null, 0, 0, false, false, "{\"forms.fields\":{}}");

      assertEquals(Response.Status.OK.getStatusCode(), missing.getStatus());
      assertEquals(hiddenAnswer.getStatus(), missing.getStatus());
      assertEquals(hiddenAnswer.getEntity().getClass(), missing.getEntity().getClass());
    }
    verifyNoInteractions(taskFilterExtensionService);
    org.mockito.ArgumentCaptor<TaskListFilter> sent = org.mockito.ArgumentCaptor.forClass(TaskListFilter.class);
    verify(taskService, times(6)).filterTasks(sent.capture());
    assertTrue(sent.getAllValues().stream().allMatch(TaskListFilter::isNoProjPermission));
  }

  /**
   * A label that does not exist answers as another user's label: 200 with the
   * service's empty list, never the 500 a null label used to throw.
   */
  @Test
  public void testFilterTasksAnswersAMissingLabelAsAnotherUsersOne() throws Exception {
    TaskRestService taskRestService = newRestServiceWithExtensions();
    ConversationState.setCurrent(new ConversationState(new Identity("root")));
    LabelDto othersLabel = new LabelDto();
    othersLabel.setId(4L);
    othersLabel.setUsername("mary");
    when(labelService.getLabel(4L)).thenReturn(othersLabel);
    when(labelService.getLabel(5L)).thenReturn(null);
    when(taskService.filterTasks(any(TaskListFilter.class))).thenReturn(new TasksList(new ArrayList<>(), 0));

    Response missing = taskRestService.filterTasks(null, -2, null, null, null, null, null, null, false, false, null, null, null, null, null, 5L, null, 0, 0, false, false, null);
    Response others = taskRestService.filterTasks(null, -2, null, null, null, null, null, null, false, false, null, null, null, null, null, 4L, null, 0, 0, false, false, null);

    assertEquals(Response.Status.OK.getStatusCode(), missing.getStatus());
    assertEquals(others.getStatus(), missing.getStatus());
    org.mockito.ArgumentCaptor<TaskListFilter> sent = org.mockito.ArgumentCaptor.forClass(TaskListFilter.class);
    verify(taskService, times(2)).filterTasks(sent.capture());
    assertTrue(sent.getAllValues().get(0).isNoLblPermission());
    assertTrue(sent.getAllValues().get(1).isNoLblPermission());
  }

  /**
   * An unexpected failure answers 500 with a fixed message code: the
   * exception's text, which may name internal paths or users, stays in the
   * log.
   */
  @Test
  public void testFilterTasksKeepsTheExceptionTextOutOfItsBody() throws Exception {
    TaskRestService taskRestService = newRestServiceWithExtensions();
    ConversationState.setCurrent(new ConversationState(new Identity("root")));
    when(taskService.filterTasks(any(TaskListFilter.class))).thenThrow(new IllegalStateException("/internal/path of mary"));

    Response response = taskRestService.filterTasks(null, -2, null, null, null, null, null, null, false, false, null, null, null, null, null, null, null, 0, 0, false, false, null);

    assertEquals(Response.Status.INTERNAL_SERVER_ERROR.getStatusCode(), response.getStatus());
    assertEquals(TaskRestService.FILTER_ERROR_MESSAGE, response.getEntity());
  }

  /**
   * A contributed grouping outside a single project (« My tasks », « All
   * projects ») is treated as none: the page answers ungrouped, the query sees
   * no grouping and no plugin is reached.
   */
  @Test
  public void testFilterTasksIgnoresAnExtensionGroupingOutsideAProject() throws Exception {
    TaskRestService taskRestService = newRestServiceWithExtensions();
    ConversationState.setCurrent(new ConversationState(new Identity("root")));
    when(taskService.filterTasks(any(TaskListFilter.class))).thenReturn(new TasksList(new ArrayList<>(), 0));

    for (long projectId : new long[] { -2, 0 }) {
      Response response = taskRestService.filterTasks(null, projectId, null, null, null, null, null, null, false, false, null, null, "ext:forms.field:3.7", null, null, null, null, 0, 0, false, false, null);
      assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
      assertTrue(response.getEntity() instanceof PaginatedTaskList);
    }
    verifyNoInteractions(taskGroupExtensionService);
    org.mockito.ArgumentCaptor<TaskListFilter> sent = org.mockito.ArgumentCaptor.forClass(TaskListFilter.class);
    verify(taskService, times(2)).filterTasks(sent.capture());
    assertTrue(sent.getAllValues().stream().allMatch(f -> "".equals(f.getGroupBy())));
  }

  /**
   * On a project the viewer views, a contributed grouping answers the groups
   * the registry built, sent private and no-store; when the registry builds
   * none, the page answers ungrouped.
   */
  @Test
  public void testFilterTasksGroupsByAnExtensionGroupingOnAViewableProject() throws Exception {
    TaskRestService taskRestService = newRestServiceWithExtensions();
    Identity root = new Identity("root");
    ConversationState.setCurrent(new ConversationState(root));
    when(projectService.getProject(7L)).thenReturn(viewableProject(7L));
    when(taskService.filterTasks(any(TaskListFilter.class))).thenReturn(new TasksList(new ArrayList<>(), 0));
    Map<org.exoplatform.task.model.GroupKey, List<org.exoplatform.task.rest.model.TaskEntity>> groups = new LinkedHashMap<>();
    groups.put(new org.exoplatform.task.model.GroupKey("Acme", "ext:forms.field:c1", 0), new ArrayList<>());
    when(taskGroupExtensionService.<org.exoplatform.task.rest.model.TaskEntity> group(eq(7L), eq("ext:forms.field:3.7"), anyList(), any(), eq(root), any()))
                                                                                                          .thenReturn(Optional.of(groups))
                                                                                                          .thenReturn(Optional.empty());

    Response grouped = taskRestService.filterTasks(null, 7, null, null, null, null, null, null, false, false, null, null, "ext:forms.field:3.7", null, null, null, null, 0, 0, false, false, null);
    Response ungrouped = taskRestService.filterTasks(null, 7, null, null, null, null, null, null, false, false, null, null, "ext:forms.field:3.7", null, null, null, null, 0, 0, false, false, null);

    assertEquals(Response.Status.OK.getStatusCode(), grouped.getStatus());
    assertTrue(grouped.getEntity() instanceof org.exoplatform.task.rest.model.FiltreTaskList);
    javax.ws.rs.core.CacheControl cacheControl = (javax.ws.rs.core.CacheControl) grouped.getMetadata().getFirst("Cache-Control");
    assertTrue(cacheControl.isNoStore());
    assertTrue(cacheControl.isPrivate());
    assertTrue(ungrouped.getEntity() instanceof PaginatedTaskList);
  }

  /**
   * On a project the viewer does not view, a contributed grouping reaches no
   * plugin: the service's empty list answers ungrouped.
   */
  @Test
  public void testFilterTasksNeverGroupsAHiddenProject() throws Exception {
    TaskRestService taskRestService = newRestServiceWithExtensions();
    ConversationState.setCurrent(new ConversationState(new Identity("root")));
    ProjectDto hidden = new ProjectDto();
    hidden.setId(8L);
    when(projectService.getProject(8L)).thenReturn(hidden);
    when(taskService.filterTasks(any(TaskListFilter.class))).thenReturn(new TasksList(new ArrayList<>(), 0));

    Response response = taskRestService.filterTasks(null, 8, null, null, null, null, null, null, false, false, null, null, "ext:forms.field:3.7", null, null, null, null, 0, 0, false, false, null);

    assertTrue(response.getEntity() instanceof PaginatedTaskList);
    verifyNoInteractions(taskGroupExtensionService);
  }

  private TaskRestService newRestServiceWithExtensions() {
    TaskRestService taskRestService = new TaskRestService(taskService,
                                                          commentService,
                                                          projectService,
                                                          statusService,
                                                          userService,
                                                          spaceService,
                                                          labelService,
                                                          favoriteService,
                                                          identityManager);
    taskRestService.setTaskFilterExtensionService(taskFilterExtensionService);
    taskRestService.setTaskGroupExtensionService(taskGroupExtensionService);
    return taskRestService;
  }

  private static ProjectDto viewableProject(long id) {
    ProjectDto project = new ProjectDto();
    project.setId(id);
    project.setManager(new HashSet<>(Set.of("root")));
    return project;
  }

  /**
   * Tells whether a task list filter is the one the filter endpoint builds for
   * the search term {@code exo} on the personal lists, with no extension
   * condition.
   */
  private static boolean isListFilter(TaskListFilter filter, String userId, String orderBy, String groupBy) {
    return filter != null && "exo".equals(filter.getQuery()) && filter.getProjectId() == -2
        && "exo".equals(filter.getKeyword()) && filter.getCurrIdentity() != null
        && userId.equals(filter.getCurrIdentity().getUserId()) && filter.isAdvanceSearch()
        && Objects.equals(orderBy, filter.getOrderBy()) && Objects.equals(groupBy, filter.getGroupBy())
        && filter.getExtensionConditions().isEmpty();
  }
}
