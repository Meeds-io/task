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
package org.exoplatform.task.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TimeZone;
import java.util.stream.LongStream;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.commons.utils.ListAccess;
import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.container.PortalContainer;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.services.listener.ListenerService;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;
import org.exoplatform.task.TestDtoUtils;
import org.exoplatform.task.TestUtils;
import org.exoplatform.task.dao.CommentHandler;
import org.exoplatform.task.dao.DAOHandler;
import org.exoplatform.task.dao.LabelTaskMappingHandler;
import org.exoplatform.task.dao.ProjectHandler;
import org.exoplatform.task.dao.StatusHandler;
import org.exoplatform.task.dao.TaskHandler;
import org.exoplatform.task.dao.TaskLogHandler;
import org.exoplatform.task.dao.TaskQuery;
import org.exoplatform.task.dao.condition.AggregateCondition;
import org.exoplatform.task.dao.condition.Condition;
import org.exoplatform.task.dao.condition.SingleCondition;
import org.exoplatform.task.domain.Task;
import org.exoplatform.task.dto.ProjectDto;
import org.exoplatform.task.dto.StatusDto;
import org.exoplatform.task.dto.TaskDto;
import org.exoplatform.task.dto.TasksList;
import org.exoplatform.task.exception.EntityNotFoundException;
import org.exoplatform.task.exception.ParameterEntityException;
import org.exoplatform.task.model.TaskSearchFilter;
import org.exoplatform.task.service.impl.TaskServiceImpl;
import org.exoplatform.task.storage.ProjectStorage;
import org.exoplatform.task.storage.StatusStorage;
import org.exoplatform.task.storage.TaskStorage;
import org.exoplatform.task.storage.impl.ProjectStorageImpl;
import org.exoplatform.task.storage.impl.TaskStorageImpl;
import org.exoplatform.task.util.ProjectUtil;

import io.meeds.task.search.TaskSearchConnector;

@RunWith(MockitoJUnitRunner.Silent.class)
public class TaskServiceTest {

  MockedStatic<ExoContainerContext> containerContext;

  TaskService                       taskService;

  TaskStorage                       taskStorage;

  StatusStorage                     statusStorage;

  ListenerService                   listenerService;

  TaskSearchConnector               taskSearchConnector;

  @Mock
  TaskHandler                       taskHandler;

  @Mock
  ProjectHandler                    projectHandler;

  @Mock
  LabelTaskMappingHandler           labelTaskMappingHandler;

  @Mock
  StatusHandler                     statusHandler;

  @Mock
  CommentHandler                    commentHandler;

  @Mock
  TaskLogHandler                    taskLogHandler;

  @Mock
  StatusService                     statusService;

  @Mock
  ProjectStorage                    projectStorage;

  @Mock
  DAOHandler                        daoHandler;

  @Mock
  UserService                       userService;

  // ArgumentCaptors are how you can retrieve objects that were passed into a
  // method call
  @Captor
  ArgumentCaptor<Task>              taskCaptor;

  PortalContainer                   container;

  @Before
  public void setUp() throws Exception {
    // Make sure the container is started to prevent the ExoTransactional annotation
    // to fail
    container = PortalContainer.getInstance();

    listenerService = new ListenerService(new ExoContainerContext(container));
    taskSearchConnector = Mockito.mock(TaskSearchConnector.class);
    projectStorage = new ProjectStorageImpl(daoHandler);
    taskStorage = new TaskStorageImpl(daoHandler,userService,projectStorage, taskSearchConnector);
    taskService = new TaskServiceImpl(taskStorage, daoHandler, listenerService);

    containerContext = mockStatic(ExoContainerContext.class);
    containerContext.when(ExoContainerContext::getCurrentContainer).thenReturn(container);
    containerContext.when(() -> ExoContainerContext.getService(any())).thenAnswer(invocation -> {
      Class<?> clazz = invocation.getArgument(0, Class.class);
      if (clazz.equals(DAOHandler.class)) {
        return daoHandler;
      } else {
        return container.getComponentInstanceOfType(clazz);
      }
    });

    // Mock DAO handler to return Mocked DAO
    when(daoHandler.getTaskHandler()).thenReturn(taskHandler);
    when(daoHandler.getStatusHandler()).thenReturn(statusHandler);
    when(daoHandler.getProjectHandler()).thenReturn(projectHandler);
    when(daoHandler.getLabelTaskMappingHandler()).thenReturn(labelTaskMappingHandler);
    when(daoHandler.getCommentHandler()).thenReturn(commentHandler);
    when(daoHandler.getTaskLogHandler()).thenReturn(taskLogHandler);

    // Mock some DAO methods
    when(taskHandler.create(any(Task.class))).thenReturn(TestUtils.getDefaultTask());
    when(taskHandler.update((any(Task.class)))).thenReturn(TestUtils.getDefaultTask());
    // Mock taskHandler.find(id) to return default task for id =
    // TestUtils.EXISTING_TASK_ID (find(id) return null otherwise)
    when(taskHandler.find(TestUtils.EXISTING_TASK_ID)).thenReturn(TestUtils.getDefaultTask());
    when(statusService.getStatus(TestUtils.EXISTING_STATUS_ID)).thenReturn(TestUtils.getDefaultStatusDto());
    when(daoHandler.getTaskHandler().getTaskWithCoworkers(1)).thenReturn(TestUtils.getDefaultTask());

    Identity root = new Identity("root");
    ConversationState.setCurrent(new ConversationState(root));
  }

  @After
  public void tearDown() {
    taskService = null;
    containerContext.close();
    containerContext = null;
    ConversationState.setCurrent(null);
  }

  @Test
  public void testUpdateTaskTitle() throws Exception {

    String newTitle = "newTitle";

    TaskDto task = taskService.getTask(TestUtils.EXISTING_TASK_ID);
    task.setTitle(newTitle);
    taskService.updateTask(task);

    // capture the object that was passed into the TaskHandler.updateTask(task)
    // method
    // times(1) verify that the method update has been invoked only one time
    verify(taskHandler, times(1)).update(taskCaptor.capture());

    assertEquals(newTitle, taskCaptor.getValue().getTitle());
  }

  @Test
  public void testUpdateTaskDescription() throws EntityNotFoundException {

    String newDescription = "This is a new description";

    TaskDto task = taskService.getTask(TestUtils.EXISTING_TASK_ID);
    task.setDescription(newDescription);
    taskService.updateTask(task);

    verify(taskHandler, times(1)).update(taskCaptor.capture());

    assertEquals(task.getDescription(), taskCaptor.getValue().getDescription());

  }

  @Test
  public void testUpdateTaskCompleted() throws EntityNotFoundException {

    Boolean newCompleted = true;

    TaskDto task = taskService.getTask(TestUtils.EXISTING_TASK_ID);
    task.setCompleted(newCompleted);
    taskService.updateTask(task);

    verify(taskHandler, times(1)).update(taskCaptor.capture());

    assertEquals(newCompleted, taskCaptor.getValue().isCompleted());

  }

  @Test
  public void testUpdateTaskAssignee() throws EntityNotFoundException {

    String newAssignee = "Tib";

    TaskDto task = taskService.getTask(TestUtils.EXISTING_TASK_ID);
    task.setAssignee(newAssignee);
    taskService.updateTask(task);

    verify(taskHandler, times(1)).update(taskCaptor.capture());

    assertEquals(newAssignee, taskCaptor.getValue().getAssignee());


  }

  @Test
  public void testUpdateTaskCoworker() throws EntityNotFoundException {

    Set<String> newCoworkers = new HashSet<String>();
    newCoworkers.add("Tib");
    newCoworkers.add("Trong");
    newCoworkers.add("Phuong");
    newCoworkers.add("TuyenTrong");
    newCoworkers.add("TuyenPhuong");
    newCoworkers.add("PhuongTuyen");
    newCoworkers.add("Tuyen");

    TaskDto task = taskService.getTask(TestUtils.EXISTING_TASK_ID);
    task.setCoworker(newCoworkers);
    taskService.updateTask(task);

    verify(taskHandler, times(1)).update(taskCaptor.capture());

    Set<String> coworker = new HashSet<String>();
    for (String v : newCoworkers) {
      coworker.add(v);
    }
    assertEquals(coworker, taskCaptor.getValue().getCoworker());

  }

  @Test
  public void testUpdateTaskWatcher() throws EntityNotFoundException {

    Set<String> newWatchers = new HashSet<String>();
    newWatchers.add("Tib");
    newWatchers.add("Trong");
    newWatchers.add("Phuong");
    newWatchers.add("Tuyen");

    TaskDto task = taskService.getTask(TestUtils.EXISTING_TASK_ID);
    task.setWatcher(newWatchers);
    when(daoHandler.getTaskHandler().getWatchersOfTask(any())).thenReturn(newWatchers);
    taskService.getWatchersOfTask(task);

    verify(taskHandler, times(1)).getWatchersOfTask(taskCaptor.capture());

    Set<String> newWatcher = new HashSet<String>();
    for (String v : newWatchers) {
      newWatcher.add(v);
    }
    assertEquals(newWatcher, taskCaptor.getValue().getWatcher());

  }

  @Test
  public void testWatcherToTask() throws Exception {

    Set<String> newWatchers = new HashSet<String>();
    newWatchers.add("Tib");
    TaskDto task = taskService.getTask(TestUtils.EXISTING_TASK_ID);
    task.setWatcher(newWatchers);
    taskService.addWatcherToTask("Tib",task);
    verify(taskHandler, times(1)).getWatchersOfTask(taskCaptor.capture());
    Set<String> newWatcher = new HashSet<String>();
    for (String v : newWatchers) {
      newWatcher.add(v);
    }
    assertEquals(newWatcher, taskCaptor.getValue().getWatcher());

  }


  @Test
  public void testUpdateTaskStatus() throws ParameterEntityException, EntityNotFoundException {

    TaskDto task = taskService.getTask(TestUtils.EXISTING_TASK_ID);
    task.setStatus(statusService.getStatus(TestUtils.EXISTING_STATUS_ID));
    taskService.updateTask(task);
    verify(taskHandler, times(1)).update(taskCaptor.capture());
    //assertEquals(TestUtils.getDefaultStatus(), taskCaptor.getValue().getStatus());

  }

  /**
   * The update applies to the task of the given id, authorized on that stored
   * task, and a move is authorized on the project of the status the storage
   * will resolve from the given status id.
   */
  @Test
  public void testUpdateTaskAuthorizesOnTheStoredTaskAndTheLoadedStatus() throws Exception {
    TaskStorage storage = Mockito.mock(TaskStorage.class);
    TaskService service = new TaskServiceImpl(storage, daoHandler, listenerService);
    ProjectService projectService = Mockito.mock(ProjectService.class);
    UserACL userACL = Mockito.mock(UserACL.class);
    when(userACL.getAdminGroups()).thenReturn("/platform/administrators");
    containerContext.when(() -> ExoContainerContext.getService(StatusService.class)).thenReturn(statusService);
    containerContext.when(() -> ExoContainerContext.getService(ProjectService.class)).thenReturn(projectService);
    Identity john = new Identity("john");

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
    StatusDto otherForbiddenStatus = new StatusDto();
    otherForbiddenStatus.setId(21L);
    otherForbiddenStatus.setProject(forbiddenProject);
    when(projectService.getProject(1L)).thenReturn(allowedProject);
    when(projectService.getProject(2L)).thenReturn(forbiddenProject);
    when(statusService.getStatus(10L)).thenReturn(allowedStatus);
    when(statusService.getStatus(20L)).thenReturn(forbiddenStatus);
    when(statusService.getStatus(21L)).thenReturn(otherForbiddenStatus);

    Date createdTime = new Date();
    TaskDto johnTask = new TaskDto();
    johnTask.setId(1);
    johnTask.setAssignee("john");
    johnTask.setCreatedBy("mary");
    johnTask.setCreatedTime(createdTime);
    TaskDto maryTask = new TaskDto();
    maryTask.setId(2);
    maryTask.setAssignee("mary");
    TaskDto johnProjectTask = new TaskDto();
    johnProjectTask.setId(3);
    johnProjectTask.setAssignee("john");
    johnProjectTask.setStatus(forbiddenStatus);
    when(storage.getTaskById(1)).thenReturn(johnTask);
    when(storage.getTaskById(2)).thenReturn(maryTask);
    when(storage.getTaskById(3)).thenReturn(johnProjectTask);
    // A task of mary's that john is mentioned in: he sees it, he can't edit it
    TaskDto mentionedTask = new TaskDto();
    mentionedTask.setId(5);
    mentionedTask.setAssignee("mary");
    when(storage.getTaskById(5)).thenReturn(mentionedTask);
    when(commentHandler.findMentionedUsersOfTask(5L)).thenReturn(new HashSet<>(Collections.singletonList("john")));
    when(storage.update(any())).thenAnswer(invocation -> invocation.getArgument(0));

    try (MockedStatic<CommonsUtils> commonsUtils = mockStatic(CommonsUtils.class)) {
      commonsUtils.when(() -> CommonsUtils.getService(UserACL.class)).thenReturn(userACL);

      // A task that does not exist
      ObjectNotFoundException missing = assertThrows(ObjectNotFoundException.class,
                                                     () -> service.updateTask(4, new TaskDto(), john));

      // Another user's personal task, with a status of a project that the
      // given task declares john a participant of: john can't see the task, so
      // it is refused as a task that does not exist is, and he learns nothing
      StatusDto givenStatus = new StatusDto();
      givenStatus.setId(10L);
      ProjectDto givenProject = new ProjectDto();
      givenProject.setId(2);
      givenProject.setParticipator(new HashSet<>(Collections.singletonList("john")));
      givenStatus.setProject(givenProject);
      TaskDto givenTask = new TaskDto();
      givenTask.setId(2);
      givenTask.setStatus(givenStatus);
      TaskDto maryTaskUpdate = givenTask;
      ObjectNotFoundException hidden = assertThrows(ObjectNotFoundException.class,
                                                    () -> service.updateTask(2, maryTaskUpdate, john));
      assertEquals("Task 4 not found", missing.getMessage());
      assertEquals("Task 2 not found", hidden.getMessage());
      assertFalse(hidden.getMessage().contains("john"));

      // A task john sees without being able to edit it
      TaskDto mentionedTaskUpdate = new TaskDto();
      mentionedTaskUpdate.setTitle("updated");
      assertThrows(IllegalAccessException.class, () -> service.updateTask(5, mentionedTaskUpdate, john));

      // A move of john's task to a status of a project he cannot view
      TaskDto forbiddenMove = new TaskDto();
      forbiddenMove.setId(1);
      givenStatus = new StatusDto();
      givenStatus.setId(20L);
      givenStatus.setProject(allowedProject);
      forbiddenMove.setStatus(givenStatus);
      assertThrows(IllegalAccessException.class, () -> service.updateTask(1, forbiddenMove, john));

      // A status that does not exist
      TaskDto unknownStatus = new TaskDto();
      givenStatus = new StatusDto();
      givenStatus.setId(30L);
      unknownStatus.setStatus(givenStatus);
      IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                        () -> service.updateTask(1, unknownStatus, john));
      assertEquals("task.status.notFound", exception.getMessage());
      verify(storage, never()).update(any());

      // John's task, with a given task naming mary's task and a status of his project
      givenTask = new TaskDto();
      givenTask.setId(2);
      givenTask.setTitle("updated");
      givenStatus = new StatusDto();
      givenStatus.setId(10L);
      givenTask.setStatus(givenStatus);
      TaskDto updated = service.updateTask(1, givenTask, john);
      assertEquals(1, updated.getId());
      assertSame(allowedStatus, updated.getStatus());

      // A status change inside the task's own project, by its assignee who
      // is not a member of that project: no move, so no project check
      givenTask = new TaskDto();
      givenTask.setId(3);
      givenStatus = new StatusDto();
      givenStatus.setId(21L);
      givenTask.setStatus(givenStatus);
      updated = service.updateTask(3, givenTask, john);
      assertEquals(3, updated.getId());
      assertSame(otherForbiddenStatus, updated.getStatus());

      // John's personal task, updated without a status: no status lookup
      Mockito.clearInvocations(statusService);
      givenTask = new TaskDto();
      givenTask.setTitle("personal");
      givenTask.setCreatedBy("john");
      givenTask.setCreatedTime(new Date(0));
      updated = service.updateTask(1, givenTask, john);
      assertEquals(1, updated.getId());
      assertEquals("mary", updated.getCreatedBy());
      assertSame(createdTime, updated.getCreatedTime());
      assertNull(updated.getStatus());
      verify(storage).update(givenTask);
      verify(statusService, never()).getStatus(anyLong());
    }
  }

  @Test
  public void testUpdateTaskDueDate() throws ParameterEntityException, EntityNotFoundException, ParseException {

    String dueDate = "1989-01-19";
    SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
    Date date = sdf.parse(dueDate);

    TaskDto task = taskService.getTask(TestUtils.EXISTING_TASK_ID);
    task.setDueDate(date);
    taskService.updateTask(task);

    verify(taskHandler, times(1)).update(taskCaptor.capture());

    assertEquals(date, taskCaptor.getValue().getDueDate());

  }

  @Test
  public void testFindTasks() throws  EntityNotFoundException {

    String newAssignee = "Tib";

    TaskDto task = taskService.getTask(TestUtils.EXISTING_TASK_ID);
    task.setAssignee(newAssignee);
    taskService.updateTask(task);

    verify(taskHandler, times(1)).update(taskCaptor.capture());

    assertEquals(newAssignee, taskCaptor.getValue().getAssignee());

    assertEquals(task.getId(), taskCaptor.getValue().getId().longValue());

  }



  @Test
  public void testDeleteTaskById() throws EntityNotFoundException {
    taskService.removeTask(TestUtils.EXISTING_TASK_ID);
    verify(taskHandler, times(1)).delete(taskCaptor.capture());

    assertEquals(TestUtils.EXISTING_TASK_ID, taskCaptor.getValue().getId().longValue());
  }

  @Test
  public void testCloneTaskById() throws EntityNotFoundException {

    TaskDto defaultTask = TestDtoUtils.getDefaultTask();

    taskService.cloneTask(TestDtoUtils.EXISTING_TASK_ID);
    ArgumentCaptor<Task> taskCaptor = ArgumentCaptor.forClass(Task.class);
    verify(taskHandler, times(1)).create(taskCaptor.capture());

    assertEquals("Copy of " + defaultTask.getTitle(), taskCaptor.getValue().getTitle());
    assertEquals(defaultTask.getDescription(), taskCaptor.getValue().getDescription());
    assertEquals(defaultTask.getPriority(), taskCaptor.getValue().getPriority());
    assertEquals(defaultTask.getContext(), taskCaptor.getValue().getContext());
    assertEquals(defaultTask.getAssignee(), taskCaptor.getValue().getAssignee());
    assertEquals(defaultTask.getCoworker(), taskCaptor.getValue().getCoworker());
    assertEquals(defaultTask.getStatus(), taskCaptor.getValue().getStatus());
    assertEquals(defaultTask.getCreatedBy(), taskCaptor.getValue().getCreatedBy());
    // Only the createdTime must be different for the cloned task
    assertFalse(defaultTask.getCreatedTime() == taskCaptor.getValue().getCreatedTime());
    assertEquals(defaultTask.getEndDate(), taskCaptor.getValue().getEndDate());
    assertEquals(defaultTask.getStartDate(), taskCaptor.getValue().getStartDate());
    assertEquals(defaultTask.getDueDate(), taskCaptor.getValue().getDueDate());
  }

  @Test
  public void testSearchTasks() throws Exception {
    TaskDto taskDto = taskStorage.createTask(TestDtoUtils.getDefaultTask());
    String currentUserId = "root";
    when(taskSearchConnector.search(any(TaskSearchFilter.class))).thenReturn(List.of(taskDto.getId()));
    when(taskHandler.findTasksByIds(List.of(taskDto.getId()))).thenReturn(List.of(TestUtils.getDefaultTask()));
    List<TaskDto> result = taskService.findTasksByMemberShips(currentUserId, new ArrayList<>(), "Default task", 10);

    assertEquals(1, result.size());
    assertEquals(result.get(0).getId(), taskDto.getId());
    assertEquals(result.get(0).getAssignee(), currentUserId);
  }

  @Test
  @SuppressWarnings("unchecked")
  public void testFilterMyTasksWithoutDueCategory() throws Exception {
    ListAccess<Task> emptyList = Mockito.mock(ListAccess.class);
    when(emptyList.load(0, 20)).thenReturn(new Task[0]);
    when(emptyList.getSize()).thenReturn(0);
    ArgumentCaptor<TaskQuery> queryCaptor = ArgumentCaptor.forClass(TaskQuery.class);
    when(taskHandler.findTasks(queryCaptor.capture())).thenReturn(emptyList);
    Identity root = new Identity("root");

    // A null due category must behave exactly like an empty one
    assertEquals(0, filterMyTasks(root, null).getListTasks().size());
    assertEquals(0, filterMyTasks(root, "").getListTasks().size());
    // A real due category takes the other branch of the guard: the user is the assignee or a coworker, not only mentioned
    assertEquals(0, filterMyTasks(root, "today").getListTasks().size());

    List<TaskQuery> queries = queryCaptor.getAllValues();
    // each call builds the query of the list and the one of its count
    assertEquals(0, queries.size() % 3);
    int perCall = queries.size() / 3;
    assertEquals(queries.get(0).getAssignee(), queries.get(perCall).getAssignee());
    assertEquals(List.of("root"), queries.get(0).getAssignee());
    assertNull("a due category must not list the tasks where the user is only mentioned",
               queries.get(2 * perCall).getAssignee());
  }

  /**
   * A request without a limit loads the whole list: its size is the count, so
   * only the list query is built (EXO-97485).
   */
  @Test
  @SuppressWarnings("unchecked")
  public void testFilterMyTasksWithoutLimitDoesNotCount() throws Exception {
    ListAccess<Task> list = Mockito.mock(ListAccess.class);
    when(list.load(0, 0)).thenReturn(new Task[] { TestUtils.getDefaultTask(), TestUtils.getDefaultTask() });
    when(taskHandler.findTasks(any(TaskQuery.class))).thenReturn(list);

    TasksList tasks = taskService.filterTasks(null, ProjectUtil.TODO_PROJECT_ID, null, null, null, null, null, null, null, null,
                                              null, new Identity("root"), "today", null, TimeZone.getDefault(), false, false,
                                              false, false, null, null, 0, 0);

    assertEquals(2, tasks.getListTasks().size());
    assertEquals(2, tasks.getTasksSize());
    verify(taskHandler, times(1)).findTasks(any(TaskQuery.class));
    verify(list, never()).getSize();
    verify(taskHandler, times(1)).findCoworkerTaskIds("root", true, 1001);
  }

  /**
   * The coworked task identifiers are listed in the query up to 1000; beyond,
   * the query keeps the condition on the coworkers.
   */
  @Test
  @SuppressWarnings("unchecked")
  public void testFilterMyTasksBoundsTheCoworkedTaskIds() throws Exception {
    ListAccess<Task> emptyList = Mockito.mock(ListAccess.class);
    when(emptyList.load(0, 0)).thenReturn(new Task[0]);
    ArgumentCaptor<TaskQuery> queryCaptor = ArgumentCaptor.forClass(TaskQuery.class);
    when(taskHandler.findTasks(queryCaptor.capture())).thenReturn(emptyList);
    when(taskHandler.findCoworkerTaskIds("root", true, 1001)).thenReturn(LongStream.range(0, 1000).boxed().toList(),
                                                                         LongStream.range(0, 1001).boxed().toList());
    Identity root = new Identity("root");

    for (int i = 0; i < 2; i++) {
      taskService.filterTasks(null, ProjectUtil.TODO_PROJECT_ID, null, null, null, null, null, null, null, null, null, root,
                              "today", null, TimeZone.getDefault(), false, false, false, false, null, null, 0, 0);
    }

    List<TaskQuery> queries = queryCaptor.getAllValues();
    assertTrue(conditionFields(queries.get(0).getCondition()).contains("id"));
    assertFalse(conditionFields(queries.get(0).getCondition()).contains("coworker"));
    assertTrue(conditionFields(queries.get(1).getCondition()).contains("coworker"));
    assertFalse(conditionFields(queries.get(1).getCondition()).contains("id"));
  }

  private List<String> conditionFields(Condition condition) {
    if (condition instanceof AggregateCondition aggregate) {
      return aggregate.getConditions().stream().flatMap(child -> conditionFields(child).stream()).toList();
    }
    return List.of(((SingleCondition<?>) condition).getField());
  }

  private TasksList filterMyTasks(Identity identity, String dueCategory) throws Exception {
    return taskService.filterTasks(null, ProjectUtil.TODO_PROJECT_ID, null, null, null, null, null, null, null, null, null,
                                   identity, dueCategory, null, TimeZone.getDefault(), false, false, false, false,
                                   null, null, 0, 20);
  }

}
