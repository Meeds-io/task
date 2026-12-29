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
package org.exoplatform.task.dao;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Date;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.exoplatform.commons.utils.ListAccess;
import org.exoplatform.container.PortalContainer;
import org.exoplatform.container.component.RequestLifeCycle;
import org.exoplatform.services.listener.ListenerService;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;
import org.exoplatform.services.security.MembershipEntry;
import org.exoplatform.task.AbstractTest;
import org.exoplatform.task.dao.condition.Conditions;
import org.exoplatform.task.domain.*;
import org.exoplatform.task.dto.TaskDto;
import org.exoplatform.task.dto.TasksList;
import org.exoplatform.task.exception.EntityNotFoundException;
import org.exoplatform.task.service.TaskService;
import org.exoplatform.task.service.UserService;
import org.exoplatform.task.service.impl.TaskServiceImpl;
import org.exoplatform.task.storage.ProjectStorage;
import org.exoplatform.task.storage.TaskStorage;
import org.exoplatform.task.storage.impl.TaskStorageImpl;
import io.meeds.task.search.TaskSearchConnector;
import org.exoplatform.task.util.ListUtil;
import org.exoplatform.task.util.ProjectUtil;
import org.exoplatform.task.util.TaskUtil;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.*;


import java.util.*;

public class TestTaskDAO extends AbstractTest {

  private TaskHandler         tDAO;

  private CommentHandler      cDAO;

  private DAOHandler          daoHandler;

  private final String        username = "root";

  private LabelHandler        labelHandler;

  private ListenerService     listenerService;

  private ProjectStorage      projectStorage;

  private UserService         userService;

  private TaskStorage         taskStorage;

  private TaskService         taskService;

  private TaskSearchConnector taskSearchConnector;

  private static final String VIEWER   = "viewer";

  private static final String STRANGER = "stranger";

  private static final String OTHER    = "someoneElse";

  private static final String ADMIN    = "administrator";

  /** The titles of the open tasks of {@link #createFilterScene()} the viewer can open */
  private static final String[] VIEWER_TASKS = { "As assignee", "As coworker", "As creator", "As mentioned",
      "As manager through a membership", "As participator through a membership", "As manager by name",
      "As participator by name", "Through a space", "Through every right" };

  /** The titles of the open tasks of {@link #createFilterScene()} the viewer can not open */
  private static final String[] OTHER_TASKS  = { "Named in a space left", "In a space left", "In a project of others",
      "Personal of someone else" };

  /** The titles of the open tasks of the viewer's space, with those of {@link #addSpaceTasks} */
  private static final String[] SPACE_TASKS  = { "Through a space", "Through every right", "In a second project of the space",
      "In a third project of the space" };

  @Before
  public void setup() {
    PortalContainer container = PortalContainer.getInstance();

    daoHandler = container.getComponentInstanceOfType(DAOHandler.class);
    tDAO = daoHandler.getTaskHandler();
    cDAO = daoHandler.getCommentHandler();
    labelHandler = daoHandler.getLabelHandler();
    taskSearchConnector = container.getComponentInstanceOfType(TaskSearchConnector.class);
    projectStorage = container.getComponentInstanceOfType(ProjectStorage.class);
    userService = container.getComponentInstanceOfType(UserService.class);
    taskStorage = new TaskStorageImpl(daoHandler, userService, projectStorage, taskSearchConnector);
    taskService = new TaskServiceImpl(taskStorage, daoHandler, listenerService);
  }

  @After
  public void tearDown() {
    deleteAll();
  }

  @Test
  public void testTaskCreation() {
    Task task = new Task();
    task.setTitle("Testing task creation");
    tDAO.create(task);

    List<Task> list = tDAO.findAll();
    Assert.assertEquals(1, list.size());

    //
    task = new Task();
    task.setTitle("There is an important meeting tomorrow !high");
    tDAO.create(task);
    list = tDAO.findAll();
    Assert.assertEquals(2, list.size());

    //
    task = tDAO.find(task.getId());
    Assert.assertNotNull(task);
    Assert.assertEquals("There is an important meeting tomorrow !high", task.getTitle());
    Assert.assertEquals(Priority.NORMAL, task.getPriority());
  }

  @Test
  public void testFindTaskByQuery() throws Exception {
    Task task = newTaskInstance("Test find task by query", "description of find task by query", "root");
    tDAO.create(task);

    TaskQuery query = new TaskQuery();
    query.setTitle("task");
    ListAccess<Task> tasks = tDAO.findTasks(query);
    Assert.assertTrue(tasks.getSize() > 0);

    query = new TaskQuery();
    query.setTitle("testFindTaskByQuery0123456789");
    tasks = tDAO.findTasks(query);
    Assert.assertEquals(0, tasks.getSize());
    Assert.assertEquals(0, ListUtil.load(tasks, 0, -1).length);

    query = new TaskQuery();
    query.setDescription("description of find task by query");
    tasks = tDAO.findTasks(query);
    Assert.assertTrue(tasks.getSize() > 0);
    Assert.assertTrue(ListUtil.load(tasks, 0, -1).length > 0);

    query = new TaskQuery();
    query.setDescription("testFindTaskByQuery0123456789");
    tasks = tDAO.findTasks(query);
    Assert.assertEquals(0, tasks.getSize());
    Assert.assertEquals(0, ListUtil.load(tasks, 0, -1).length);

    query = new TaskQuery();
    query.setAssignee(Arrays.asList("root"));
    tasks = tDAO.findTasks(query);
    Assert.assertTrue(tasks.getSize() > 0);
    Assert.assertTrue(ListUtil.load(tasks, 0, -1).length > 0);

    query = new TaskQuery();
    query.setAssignee(Arrays.asList("testFindTaskByQuery0123456789"));
    tasks = tDAO.findTasks(query);
    Assert.assertEquals(0, tasks.getSize());
    Assert.assertEquals(0, ListUtil.load(tasks, 0, -1).length);

    query = new TaskQuery();
    query.setKeyword("find task by query");
    tasks = tDAO.findTasks(query);
    Assert.assertTrue(tasks.getSize() > 0);
    Assert.assertTrue(ListUtil.load(tasks, 0, -1).length > 0);


    query = new TaskQuery();
    query.setKeyword("testFindTaskByQuery0123456789");
    tasks = tDAO.findTasks(query);
    Assert.assertEquals(0, tasks.getSize());
    Assert.assertEquals(0, ListUtil.load(tasks, 0, -1).length);
    
    query = new TaskQuery();
    query.setKeyword(" Find  QUERY");
    tasks = tDAO.findTasks(query);
    Assert.assertEquals(1, tasks.getSize());
    Assert.assertEquals(1, ListUtil.load(tasks, 0, -1).length);
  }  

  /**
   * The title match the MCP task list builds: {@code TaskQuery#setTitle}
   * compares the lower-cased task title with the value as given, so a
   * lower-cased value matches whatever the title's case, a value with upper
   * case matches nothing, and, beside a project condition, it only selects
   * the tasks of that project.
   */
  @Test
  public void testFindTaskByTitleWithinAProject() throws Exception {
    Project alpha = new Project();
    alpha.setName("Alpha");
    alpha = daoHandler.getProjectHandler().create(alpha);
    Project beta = new Project();
    beta.setName("Beta");
    beta = daoHandler.getProjectHandler().create(beta);
    Status alphaStatus = newStatusInstance("To do", 1);
    alphaStatus.setProject(alpha);
    daoHandler.getStatusHandler().create(alphaStatus);
    Status betaStatus = newStatusInstance("To do", 1);
    betaStatus.setProject(beta);
    daoHandler.getStatusHandler().create(betaStatus);
    Task inAlpha = newTaskInstance("Live check 2", "", null);
    inAlpha.setStatus(alphaStatus);
    tDAO.create(inAlpha);
    Task otherInAlpha = newTaskInstance("Release notes", "", null);
    otherInAlpha.setStatus(alphaStatus);
    tDAO.create(otherInAlpha);
    Task inBeta = newTaskInstance("Live check 2", "", null);
    inBeta.setStatus(betaStatus);
    tDAO.create(inBeta);

    TaskQuery query = new TaskQuery();
    query.setProjectIds(Arrays.asList(alpha.getId()));
    query.setTitle("live check");
    Task[] found = ListUtil.load(tDAO.findTasks(query), 0, -1);
    assertEquals(1, found.length);
    assertEquals(inAlpha.getId(), found[0].getId());

    query = new TaskQuery();
    query.setProjectIds(Arrays.asList(alpha.getId()));
    query.setTitle("Live check");
    assertEquals(0, tDAO.findTasks(query).getSize());
  }

  /**
   * The title match of the MCP task list, {@code TaskQuery#setTitleContaining},
   * takes the text literally and ignores case: a {@code %}, a {@code _} or the
   * escape character in it matches only itself, never any character.
   * Mutant: the text handed to LIKE unescaped, where "100%" also matches
   * "100 tasks" and "a_b" also matches "axb".
   */
  @Test
  public void testFindTaskByTitleContainingMatchesWildcardsLiterally() throws Exception {
    Task percent = newTaskInstance("Reach 100% coverage", "", null);
    tDAO.create(percent);
    Task noPercent = newTaskInstance("Reach 100 tasks", "", null);
    tDAO.create(noPercent);
    Task underscore = newTaskInstance("Rename a_b", "", null);
    tDAO.create(underscore);
    Task noUnderscore = newTaskInstance("Rename axb", "", null);
    tDAO.create(noUnderscore);
    Task bang = newTaskInstance("Ship it!", "", null);
    tDAO.create(bang);
    Task noBang = newTaskInstance("Ship items", "", null);
    tDAO.create(noBang);

    assertFoundByTitleContaining("100%", percent);
    assertFoundByTitleContaining("A_B", underscore);
    assertFoundByTitleContaining("it!", bang);
    assertFoundByTitleContaining("REACH 100", percent, noPercent);
  }

  private void assertFoundByTitleContaining(String title, Task... expected) throws Exception {
    TaskQuery query = new TaskQuery();
    query.setTitleContaining(title);
    Set<Long> found = Arrays.stream(ListUtil.load(tDAO.findTasks(query), 0, -1))
                            .map(Task::getId)
                            .collect(Collectors.toSet());
    assertEquals(title,
                 Arrays.stream(expected).map(Task::getId).collect(Collectors.toSet()),
                 found);
  }

  @Test
  public void testFindTaskOrderByDueDate() throws Exception {
    Calendar calendar = Calendar.getInstance();

    Task task = newTaskInstance("task 1", "description of task 1", "root");
    task.setDueDate(calendar.getTime());
    tDAO.create(task);

    task = newTaskInstance("task 2", "description of task 2", "root");
    calendar.add(Calendar.DATE, 1);
    task.setDueDate(calendar.getTime());
    tDAO.create(task);

    task = newTaskInstance("task 3", "description of task 3", "root");
    calendar.add(Calendar.DATE, -2);
    task.setDueDate(calendar.getTime());
    tDAO.create(task);


    task = newTaskInstance("task 4", "description of task 4", "root");
    calendar.add(Calendar.DATE, 3);
    task.setDueDate(calendar.getTime());
    tDAO.create(task);


    task = newTaskInstance("task 5", "description of task 5", "root");
    tDAO.create(task);


    TaskQuery taskQuery = new TaskQuery();
    taskQuery.setAssignee(Arrays.asList("root"));
    OrderBy order = new OrderBy.ASC(Conditions.TASK_DUEDATE);
    taskQuery.setOrderBy(Arrays.asList(order));

    ListAccess<Task> list = tDAO.findTasks(taskQuery);

    Assert.assertEquals(5, list.getSize());

    Task[] tasks = list.load(0, -1);
    Assert.assertEquals("task 3", tasks[0].getTitle());
    Assert.assertEquals("task 1", tasks[1].getTitle());
    Assert.assertEquals("task 2", tasks[2].getTitle());
    Assert.assertEquals("task 4", tasks[3].getTitle());
    Assert.assertEquals("task 5", tasks[4].getTitle());
  }

  @Test
  public void testFindLastUpdatedTasksOrdersByLastActivity() throws Exception {
    Calendar calendar = Calendar.getInstance();

    calendar.add(Calendar.MINUTE, -40);
    Task commentedTask = newTaskInstance("commented task", "task commented lately", "root");
    commentedTask.setCreatedTime(calendar.getTime());
    tDAO.create(commentedTask);

    calendar = Calendar.getInstance();
    // older than the untouched task on purpose: only its change log can lift it above
    calendar.add(Calendar.MINUTE, -35);
    Task loggedTask = newTaskInstance("logged task", "task changed lately", "root");
    loggedTask.setCreatedTime(calendar.getTime());
    tDAO.create(loggedTask);

    calendar = Calendar.getInstance();
    calendar.add(Calendar.MINUTE, -30);
    Task untouchedTask = newTaskInstance("untouched task", "task with no comment nor change log", "root");
    untouchedTask.setCreatedTime(calendar.getTime());
    tDAO.create(untouchedTask);

    calendar = Calendar.getInstance();
    calendar.add(Calendar.MINUTE, -5);
    Comment comment = new Comment();
    comment.setAuthor(username);
    comment.setComment("a comment made 5 minutes ago");
    comment.setCreatedTime(calendar.getTime());
    comment.setTask(commentedTask);
    cDAO.create(comment);

    calendar = Calendar.getInstance();
    calendar.add(Calendar.MINUTE, -10);
    ChangeLog changeLog = new ChangeLog();
    changeLog.setTask(loggedTask);
    changeLog.setAuthor(username);
    changeLog.setActionName("edit");
    changeLog.setTarget("title");
    changeLog.setCreatedTime(calendar.getTime());
    daoHandler.getTaskLogHandler().create(changeLog);

    TaskQuery taskQuery = new TaskQuery();
    taskQuery.setAssignee(Arrays.asList("root"));

    ListAccess<Task> list = tDAO.findLastUpdatedTasks(taskQuery);

    Assert.assertEquals(3, list.getSize());

    Task[] tasks = list.load(0, -1);
    Assert.assertEquals("commented task", tasks[0].getTitle());
    Assert.assertEquals("logged task", tasks[1].getTitle());
    Assert.assertEquals("untouched task", tasks[2].getTitle());
  }

  /**
   * The overdue query (EXO-91122) runs through the engine: open tasks the
   * user is assigned to or a coworker of, due strictly before the start of
   * today in their time zone. A task due at that instant, a completed task,
   * a task with no due date and another user's task are left out. Mutant:
   * lte instead of lt.
   *
   * @throws Exception never
   */
  @Test
  public void testFindOverdueTasksBeforeTheStartOfTheUsersDay() throws Exception {
    ZoneId zone = ZoneId.of("Europe/Paris");
    ZonedDateTime startOfToday = LocalDate.now(zone).atStartOfDay(zone);
    Task dueYesterday = newTaskInstance("due yesterday", "", username);
    dueYesterday.setDueDate(Date.from(startOfToday.minusDays(1).toInstant()));
    tDAO.create(dueYesterday);
    Task dueToday = newTaskInstance("due today", "", username);
    dueToday.setDueDate(Date.from(startOfToday.toInstant()));
    tDAO.create(dueToday);
    Task doneLate = newTaskInstance("done late", "", username);
    doneLate.setDueDate(Date.from(startOfToday.minusDays(3).toInstant()));
    doneLate.setCompleted(true);
    tDAO.create(doneLate);
    Task noDueDate = newTaskInstance("no due date", "", username);
    tDAO.create(noDueDate);
    Task coworkerLate = newTaskInstance("coworker late", "", "john");
    coworkerLate.setCoworker(new HashSet<>(Arrays.asList(username)));
    coworkerLate.setDueDate(Date.from(startOfToday.minusSeconds(1).toInstant()));
    tDAO.create(coworkerLate);
    Task someoneElsesLate = newTaskInstance("someone else's late", "", "john");
    someoneElsesLate.setDueDate(Date.from(startOfToday.minusDays(2).toInstant()));
    tDAO.create(someoneElsesLate);

    TaskQuery taskQuery = new TaskQuery();
    taskQuery.setAssigneeOrCoworker(Arrays.asList(username));
    taskQuery.setOverdueAt(Date.from(startOfToday.toInstant()));
    ListAccess<Task> list = tDAO.findLastUpdatedTasks(taskQuery);

    Assert.assertEquals(2, list.getSize());
    Set<String> titles = Arrays.stream(list.load(0, -1)).map(Task::getTitle).collect(Collectors.toSet());
    Assert.assertEquals(new HashSet<>(Arrays.asList("due yesterday", "coworker late")), titles);
    Assert.assertEquals(2, tDAO.findTasks(taskQuery).getSize());
  }

  /**
   * The overdue listing is ordered by due date ascending, ties on the
   * identifier, and a page keeps the most overdue tasks: of sixteen overdue
   * tasks (two due the same day), created from the least overdue to the most
   * overdue so that their identifiers run against their due dates, the first
   * page of ten is the ten oldest due dates, and the next page the six
   * others, the tie in identifier order. Mutants: descending due dates; no
   * order, or the identifier or creation order instead of the due date.
   *
   * @throws Exception never
   */
  @Test
  public void testFindOverdueTasksMostOverdueFirstAcrossPages() throws Exception {
    ZoneId zone = ZoneId.of("Europe/Paris");
    ZonedDateTime startOfToday = LocalDate.now(zone).atStartOfDay(zone);
    // created first, so its identifier is the lowest: it comes before its twin
    Task tie = newTaskInstance("late 1 bis", "", username);
    tie.setDueDate(Date.from(startOfToday.minusDays(1).toInstant()));
    tDAO.create(tie);
    for (int days = 1; days <= 15; days++) {
      // the least overdue task is created first: the identifier order is the opposite of the due date order
      Task task = newTaskInstance("late " + days, "", username);
      task.setDueDate(Date.from(startOfToday.minusDays(days).toInstant()));
      tDAO.create(task);
    }

    TaskQuery taskQuery = new TaskQuery();
    taskQuery.setAssigneeOrCoworker(Arrays.asList(username));
    taskQuery.setOverdueAt(Date.from(startOfToday.toInstant()));
    taskQuery.setOrderBy(Arrays.asList(new OrderBy.ASC("dueDate"), new OrderBy.ASC("id")));
    ListAccess<Task> list = tDAO.findTasks(taskQuery);

    Assert.assertEquals(16, list.getSize());
    List<String> firstPage = Arrays.stream(list.load(0, 10)).map(Task::getTitle).toList();
    Assert.assertEquals(Arrays.asList("late 15", "late 14", "late 13", "late 12", "late 11", "late 10", "late 9", "late 8",
                                      "late 7", "late 6"),
                        firstPage);
    List<String> secondPage = Arrays.stream(list.load(10, 10)).map(Task::getTitle).toList();
    Assert.assertEquals(Arrays.asList("late 5", "late 4", "late 3", "late 2", "late 1 bis", "late 1"), secondPage);
  }

  /**
   * changed_since selects the tasks with a status, due date, assignee or
   * completion entry in their change log at or after the date, and only
   * when one entry meets both: a task whose status changed before the date
   * and whose title changed after it is left out. An entry exactly at the
   * date counts. An assignee change counts on a task created before the
   * date, not on a task created since, whose creation logs its assignment.
   * The count runs the same subquery, and the listing the tool reads, by
   * last activity, loads the same tasks within a project. Mutants: the date
   * compared on another entry than the action (two joins), the date
   * excluded or the comparison inverted, the action list ignored, the
   * creation date ignored or inverted for an assignee change.
   *
   * @throws Exception never
   */
  @Test
  public void testFindTasksChangedSince() throws Exception {
    Date since = Date.from(Instant.now().minus(7, ChronoUnit.DAYS));
    Task moved = createTaskWithLog("moved", "edit_status", new Date());
    Task rescheduled = createTaskWithLog("rescheduled", "edit_duedate", since);
    Task completed = createTaskWithLog("completed", "mark_done", new Date());
    Task reassigned = newTaskInstance("reassigned", "", username);
    reassigned.setCreatedTime(Date.from(since.toInstant().minus(10, ChronoUnit.DAYS)));
    tDAO.create(reassigned);
    addLog(reassigned, "unassign", new Date());
    createTaskWithLog("created with an assignee", "assign", new Date());
    Task movedLongAgo = createTaskWithLog("moved long ago", "edit_status", Date.from(since.toInstant().minusSeconds(1)));
    addLog(movedLongAgo, "edit_title", new Date());
    createTaskWithLog("renamed", "edit_title", new Date());
    tDAO.create(newTaskInstance("untouched", "", username));

    TaskQuery taskQuery = new TaskQuery();
    taskQuery.setAssignee(Arrays.asList(username));
    taskQuery.setChangedSince(since);
    ListAccess<Task> list = tDAO.findTasks(taskQuery);

    Set<String> titles = Arrays.stream(list.load(0, -1)).map(Task::getTitle).collect(Collectors.toSet());
    Assert.assertEquals(new HashSet<>(Arrays.asList(moved.getTitle(),
                                                    rescheduled.getTitle(),
                                                    completed.getTitle(),
                                                    reassigned.getTitle())),
                        titles);
    Assert.assertEquals(4, list.getSize());
    Assert.assertEquals(4, tDAO.findLastUpdatedTasks(taskQuery).getSize());
    Set<String> lastUpdated = Arrays.stream(tDAO.findLastUpdatedTasks(taskQuery).load(0, -1))
                                    .map(Task::getTitle)
                                    .collect(Collectors.toSet());
    Assert.assertEquals(titles, lastUpdated);
  }

  /**
   * The acceptance call: changed_since on a project's tasks, through the
   * listing by last activity the tool reads, loads the project's tasks that
   * moved and not those of another project, nor the project's task that did
   * not move. Mutant: the change condition dropped.
   *
   * @throws Exception never
   */
  @Test
  public void testFindLastUpdatedTasksOfAProjectChangedSince() throws Exception {
    Date since = Date.from(Instant.now().minus(7, ChronoUnit.DAYS));
    Project project = new Project();
    project.setName("Moving");
    project = daoHandler.getProjectHandler().create(project);
    Project other = new Project();
    other.setName("Other");
    other = daoHandler.getProjectHandler().create(other);
    Status todo = newStatusInstance("To do", 1);
    todo.setProject(project);
    daoHandler.getStatusHandler().create(todo);
    Status otherTodo = newStatusInstance("To do", 1);
    otherTodo.setProject(other);
    daoHandler.getStatusHandler().create(otherTodo);
    for (String title : Arrays.asList("moved", "completed", "still")) {
      Task task = newTaskInstance(title, "", null);
      task.setStatus(todo);
      tDAO.create(task);
      if ("moved".equals(title)) {
        addLog(task, "edit_status", new Date());
      } else if ("completed".equals(title)) {
        addLog(task, "mark_done", new Date());
      }
    }
    Task elsewhere = newTaskInstance("moved elsewhere", "", null);
    elsewhere.setStatus(otherTodo);
    tDAO.create(elsewhere);
    addLog(elsewhere, "edit_status", new Date());

    TaskQuery taskQuery = new TaskQuery();
    taskQuery.setProjectIds(Arrays.asList(project.getId()));
    taskQuery.setChangedSince(since);
    Task[] found = tDAO.findLastUpdatedTasks(taskQuery).load(0, -1);

    Assert.assertEquals(new HashSet<>(Arrays.asList("moved", "completed")),
                        Arrays.stream(found).map(Task::getTitle).collect(Collectors.toSet()));
    Assert.assertEquals(2, found.length);
  }

  /**
   * completed_since selects the completed tasks whose completion entry is at
   * or after the date: not a task completed before it, nor a task reopened
   * after it, whose entry has the same action. Mutants: the completed
   * condition dropped; the date ignored.
   *
   * @throws Exception never
   */
  @Test
  public void testFindTasksCompletedSince() throws Exception {
    Date since = Date.from(Instant.now().minus(7, ChronoUnit.DAYS));
    Task completedThisWeek = newTaskInstance("completed this week", "", username);
    completedThisWeek.setCompleted(true);
    tDAO.create(completedThisWeek);
    addLog(completedThisWeek, "mark_done", new Date());
    Task completedLongAgo = newTaskInstance("completed long ago", "", username);
    completedLongAgo.setCompleted(true);
    tDAO.create(completedLongAgo);
    addLog(completedLongAgo, "mark_done", Date.from(since.toInstant().minus(3, ChronoUnit.DAYS)));
    addLog(completedLongAgo, "edit_status", new Date());
    createTaskWithLog("reopened this week", "mark_done", new Date());

    TaskQuery taskQuery = new TaskQuery();
    taskQuery.setAssignee(Arrays.asList(username));
    taskQuery.setCompletedSince(since);
    ListAccess<Task> list = tDAO.findTasks(taskQuery);

    Assert.assertEquals(1, list.getSize());
    Assert.assertEquals("completed this week", list.load(0, -1)[0].getTitle());
  }

  /**
   * The status filter selects the tasks of that column only, among the
   * tasks of the project. Mutant: the status condition dropped.
   *
   * @throws Exception never
   */
  @Test
  public void testFindTasksByStatusId() throws Exception {
    Project project = new Project();
    project.setName("Board");
    project = daoHandler.getProjectHandler().create(project);
    Status todo = newStatusInstance("To do", 1);
    todo.setProject(project);
    daoHandler.getStatusHandler().create(todo);
    Status done = newStatusInstance("Done", 2);
    done.setProject(project);
    daoHandler.getStatusHandler().create(done);
    Task inTodo = newTaskInstance("in to do", "", null);
    inTodo.setStatus(todo);
    tDAO.create(inTodo);
    Task inDone = newTaskInstance("in done", "", null);
    inDone.setStatus(done);
    tDAO.create(inDone);

    TaskQuery taskQuery = new TaskQuery();
    taskQuery.setProjectIds(Arrays.asList(project.getId()));
    taskQuery.setStatusId(done.getId());
    Task[] found = ListUtil.load(tDAO.findTasks(taskQuery), 0, -1);

    Assert.assertEquals(1, found.length);
    Assert.assertEquals("in done", found[0].getTitle());
  }

  /**
   * @param title the task title
   * @param actionName the action of its change log entry
   * @param createdTime the date of the entry
   * @return the open task assigned to the test user, with that entry
   */
  private Task createTaskWithLog(String title, String actionName, Date createdTime) {
    Task task = newTaskInstance(title, "", username);
    tDAO.create(task);
    addLog(task, actionName, createdTime);
    return task;
  }

  /**
   * @param task a task
   * @param actionName the action of the change log entry added to it
   * @param createdTime the date of the entry
   */
  private void addLog(Task task, String actionName, Date createdTime) {
    ChangeLog log = new ChangeLog();
    log.setTask(task);
    log.setAuthor(username);
    log.setActionName(actionName);
    log.setCreatedTime(createdTime);
    daoHandler.getTaskLogHandler().create(log);
  }

  @Test
  public void testFindLastUpdatedTasksBreaksTiesOnId() throws Exception {
    Calendar calendar = Calendar.getInstance();
    calendar.add(Calendar.MINUTE, -15);
    Date sharedCreationDate = calendar.getTime();

    // no comment, no change log: the three tasks share the very same last activity date
    Task firstTask = newTaskInstance("first task", "created first", "root");
    firstTask.setCreatedTime(sharedCreationDate);
    tDAO.create(firstTask);

    Task secondTask = newTaskInstance("second task", "created second", "root");
    secondTask.setCreatedTime(sharedCreationDate);
    tDAO.create(secondTask);

    Task thirdTask = newTaskInstance("third task", "created third", "root");
    thirdTask.setCreatedTime(sharedCreationDate);
    tDAO.create(thirdTask);

    TaskQuery taskQuery = new TaskQuery();
    taskQuery.setAssignee(Arrays.asList("root"));

    ListAccess<Task> list = tDAO.findLastUpdatedTasks(taskQuery);
    Assert.assertEquals(3, list.getSize());

    // ties are broken on the identifier, newest first
    Task[] tasks = list.load(0, -1);
    Assert.assertEquals("third task", tasks[0].getTitle());
    Assert.assertEquals("second task", tasks[1].getTitle());
    Assert.assertEquals("first task", tasks[2].getTitle());

    // and that order is stable across pages: no row repeated, none skipped
    List<String> paged = new ArrayList<>();
    for (int offset = 0; offset < 3; offset++) {
      Task[] page = list.load(offset, 1);
      Assert.assertEquals(1, page.length);
      paged.add(page[0].getTitle());
    }
    Assert.assertEquals(Arrays.asList("third task", "second task", "first task"), paged);
  }

  @Test
  public void testFindTaskByQueryAdvance() throws Exception {
    Project project = new Project();
    project.setName("Project1");
    project.setParticipator(new HashSet<String>(Arrays.asList("root")));
    project = daoHandler.getProjectHandler().create(project);

    Task task = newTaskInstance("testTask", "task with label", username);
    tDAO.create(task);

    TaskQuery query = new TaskQuery();
    query.setEmptyField("labels");
    ListAccess<Task> tasks = tDAO.findTasks(query);
    Assert.assertEquals(1, tasks.getSize());
    
    //Find by label
    Label label = new Label("testLabel", username, project);
    labelHandler.create(label);
    LabelTaskMapping mapping = new LabelTaskMapping(label, task);
    daoHandler.getLabelTaskMappingHandler().create(mapping);
    
    //
    query = new TaskQuery();
    query.setLabelIds(Arrays.asList(label.getId()));
    tasks = tDAO.findTasks(query);
    Assert.assertEquals(1, tasks.getSize());
    
    //Find by status

    Status status = newStatusInstance("TO DO", 1);
    status.setProject(project);
    status = daoHandler.getStatusHandler().create(status);
    task.setStatus(status);
    tDAO.update(task);
    //
    query = new TaskQuery();
    query.setStatus(status);
    tasks = tDAO.findTasks(query);
    Assert.assertEquals(1, tasks.getSize());
    
    //Find by assigneeOrProjectId
    query = new TaskQuery();
    query.setAssigneeOrCoworkerOrInProject(username, Arrays.asList(-100L));
    tasks = tDAO.findTasks(query);
    Assert.assertEquals(1, tasks.getSize());
    //
    query = new TaskQuery();
    query.setAssigneeOrCoworkerOrInProject("test", Arrays.asList(project.getId()));
    tasks = tDAO.findTasks(query);
    Assert.assertEquals(1, tasks.getSize());
    
    //Find by duedate
    Date date = new Date();
    task.setDueDate(date);
    tDAO.update(task);
    //
    query = new TaskQuery();
    query.setDueDateFrom(date);
    tasks = tDAO.findTasks(query);
    Assert.assertEquals(1, tasks.getSize());

    //Find by priority
    task.setPriority(Priority.HIGH);
    tDAO.update(task);
    //
    query = new TaskQuery();
    query.setPriority(Priority.HIGH);
    tasks = tDAO.findTasks(query);
    Assert.assertEquals(1, tasks.getSize());
    
    //Find by assignee
    query = new TaskQuery();
    query.setAssignee(Arrays.asList(username));
    tasks = tDAO.findTasks(query);
    Assert.assertEquals(1, tasks.getSize());

    //Find completed
    task.setCompleted(true);
    tDAO.update(task);
    //
    query = new TaskQuery();
    query.setCompleted(true);
    tasks = tDAO.findTasks(query);
    Assert.assertEquals(1, tasks.getSize());    
  }

  @Test
  public void testFindTaskByMembership() {
    Project project = new Project();
    project.setName("Project1");
    project.setParticipator(new HashSet<String>(Arrays.asList("root")));
    project = daoHandler.getProjectHandler().create(project);

    Status status = newStatusInstance("TO DO", 1);
    status.setProject(project);
    daoHandler.getStatusHandler().create(status);
    
    Task task1 = newTaskInstance("Task 1", "", username);
    task1.setStatus(status);
    tDAO.create(task1);
    
    TaskQuery query = new TaskQuery();
    query.setMemberships(Arrays.asList("root"));
    ListAccess<Task> listTasks = tDAO.findTasks(query);
    Assert.assertEquals(1, ListUtil.getSize(listTasks));
    
    //
    query = new TaskQuery();
    Identity user = new Identity(username);
    query.setAccessible(user, Arrays.asList(project.getId()));
    query.setKeyword("Task");
    listTasks = tDAO.findTasks(query);
    Assert.assertEquals(1, ListUtil.getSize(listTasks));
    
    //The only thing related to "root" of task2 is he is creator
    //This is for the case user create task in label then search by unified search
    Task task2 = newTaskInstance("task2", "", null);
    tDAO.create(task2);
    Label label = new Label("label1", username ,project);
    labelHandler.create(label);
    LabelTaskMapping mapping = new LabelTaskMapping(label, task2);
    daoHandler.getLabelTaskMappingHandler().create(mapping);
    //
    
    query = new TaskQuery();
    query.setAccessible(user, Arrays.asList(project.getId()));
    query.setKeyword("Task");
    listTasks = tDAO.findTasks(query);
    Assert.assertEquals(2, ListUtil.getSize(listTasks));
  }
  
  @Test
  public void testAccessibleTasksOfANamedUserArePagedAndCountedOverTheProjectsTheyKeep() throws Exception {
    Project spaceProject = new Project();
    spaceProject.setName("Space project");
    spaceProject.setManager(new HashSet<String>(Arrays.asList("manager:/spaces/team", "john")));
    spaceProject = daoHandler.getProjectHandler().create(spaceProject);
    Project keptProject = new Project();
    keptProject.setName("Kept project");
    keptProject.setParticipator(new HashSet<String>(Arrays.asList("john")));
    keptProject = daoHandler.getProjectHandler().create(keptProject);
    for (Project project : Arrays.asList(spaceProject, keptProject)) {
      Status status = newStatusInstance("TO DO", 1);
      status.setProject(project);
      daoHandler.getStatusHandler().create(status);
      for (int i = 1; i <= 3; i++) {
        Task task = newTaskInstance(project.getName() + " " + i, "", "mary");
        task.setStatus(status);
        tDAO.create(task);
      }
    }

    // john left the space: only the project that still grants him a right is selected, by its identifier
    TaskQuery query = new TaskQuery();
    query.setAccessible(new Identity("john"), Arrays.asList(keptProject.getId()));
    ListAccess<Task> tasks = tDAO.findTasks(query);
    Assert.assertEquals(3, tasks.getSize());
    Assert.assertEquals(2, ListUtil.load(tasks, 0, 2).length);
    Assert.assertEquals(1, ListUtil.load(tasks, 2, 2).length);

    // no project grants him a right: his id alone selects nothing
    query = new TaskQuery();
    query.setAccessible(new Identity("john"), Arrays.asList());
    Assert.assertEquals(0, tDAO.findTasks(query).getSize());
  }

  @Test
  public void testFilterListsNoWatchedTaskToAUserWhoCanOpenNone() throws Exception {
    Map<String, Task> scene = createFilterScene();
    Identity stranger = identity(STRANGER, "member:/platform/users");
    Label label = new Label("theirs", STRANGER, scene.get("In a project of others").getStatus().getProject());
    labelHandler.create(label);
    daoHandler.getLabelTaskMappingHandler().create(new LabelTaskMapping(label, scene.get("In a project of others")));
    long watched = -3;
    List<String> noOne = null;

    assertListed(filter(stranger, watched, null, null, noOne, noOne, null, null, false, 100));
    assertListed(filter(stranger, watched, null, null, noOne, List.of(STRANGER), null, null, false, 100));
    assertListed(filter(stranger, watched, null, "in", noOne, noOne, null, null, false, 100));
    assertListed(filter(stranger, watched, null, null, noOne, noOne, null, null, true, 100));
    assertListed(filter(stranger, watched, null, null, noOne, List.of(OTHER), null, null, false, 100));
    assertListed(filter(stranger, watched, null, null, List.of(OTHER), noOne, null, null, false, 100));
    assertListed(filter(stranger, watched, null, null, noOne, noOne, null,
                        scene.get("In a project of others").getStatus().getId(), false, 100));
    assertListed(filter(stranger, watched, List.of(label.getId()), null, noOne, noOne, null, null, false, 100));
    assertListed(filter(stranger, watched, null, null, noOne, noOne, label.getId(), null, false, 100));
    assertListed(filter(stranger, watched, null, null, noOne, noOne, 0L, null, false, 100));
  }

  @Test
  public void testFilterListsTheWatchedTasksTheUserCanOpen() throws Exception {
    createFilterScene();
    Identity viewer = viewer();

    TasksList watched = filter(viewer, -3, null, null, null, List.of(VIEWER), null, null, false, 100);

    assertListed(watched, VIEWER_TASKS);
    for (TaskDto task : watched.getListTasks()) {
      assertTrue(task.getTitle(), TaskUtil.hasViewPermission(taskService, task, viewer));
    }
    // the size counts every task listed across the pages
    TasksList firstPage = filter(viewer, -3, null, null, null, List.of(VIEWER), null, null, false, 4);
    assertEquals(4, firstPage.getListTasks().size());
    assertEquals(VIEWER_TASKS.length, firstPage.getTasksSize());
  }

  @Test
  public void testFilterAppliesItsOtherConditionsToTheTasksTheUserCanOpen() throws Exception {
    Map<String, Task> scene = createFilterScene();
    Identity viewer = viewer();
    List<String> noOne = null;

    assertListed(filter(viewer, -3, null, null, List.of(VIEWER), noOne, null, null, false, 100),
                 "As assignee",
                 "Through every right");
    assertListed(filter(viewer, -3, null, null, List.of(OTHER), noOne, null, null, false, 100),
                 Arrays.stream(VIEWER_TASKS)
                       .filter(title -> !title.equals("As assignee") && !title.equals("Through every right"))
                       .toArray(String[]::new));
    assertListed(filter(viewer, -3, null, null, noOne, List.of("coworkerWatcher"), null, null, false, 100), "As coworker");
    assertListed(filter(viewer, -3, null, "through", noOne, noOne, null, null, false, 100),
                 "As manager through a membership",
                 "As participator through a membership",
                 "Through a space",
                 "Through every right");
    assertListed(filter(viewer, -3, null, null, noOne, noOne, null,
                        scene.get("Through a space").getStatus().getId(), false, 100),
                 "Through a space");
    String[] withCompleted = Arrays.copyOf(VIEWER_TASKS, VIEWER_TASKS.length + 1);
    withCompleted[VIEWER_TASKS.length] = "Completed as assignee";
    assertListed(filter(viewer, -3, null, null, noOne, noOne, null, null, true, 100), withCompleted);
  }

  @Test
  public void testFilterListsTheTasksOfALabelTheUserCanOpen() throws Exception {
    Map<String, Task> scene = createFilterScene();
    Label mine = new Label("mine", VIEWER, scene.get("Through a space").getStatus().getProject());
    labelHandler.create(mine);
    Label alsoMine = new Label("also mine", VIEWER, scene.get("Through a space").getStatus().getProject());
    labelHandler.create(alsoMine);
    for (String title : Stream.concat(Arrays.stream(VIEWER_TASKS), Arrays.stream(OTHER_TASKS)).toList()) {
      daoHandler.getLabelTaskMappingHandler().create(new LabelTaskMapping(mine, scene.get(title)));
    }
    daoHandler.getLabelTaskMappingHandler().create(new LabelTaskMapping(alsoMine, scene.get("As assignee")));
    Identity viewer = viewer();

    // a label is read with a negative number that is neither incoming nor to do
    for (long projectId : new long[] { -3, -4 }) {
      assertListed(filter(viewer, projectId, null, null, null, null, mine.getId(), null, false, 100), VIEWER_TASKS);
      // every label of the user: a task that has two of them is listed once
      assertListed(filter(viewer, projectId, null, null, null, null, 0L, null, false, 100), VIEWER_TASKS);
    }
  }

  @Test
  public void testFilterListsTheTasksOfASpaceTheUserCanView() throws Exception {
    Map<String, Task> scene = createFilterScene();
    addSpaceTasks(scene);

    assertPages(viewer(), 0, "/spaces/team", null, SPACE_TASKS);
    assertPages(identity(STRANGER, "member:/platform/users"), 0, "/spaces/team", null);
    // the viewer is named on a project of a space they left
    assertPages(viewer(), 0, "/spaces/left", null);
    // in the space through any membership, with no project of their own
    assertPages(identity(STRANGER, "*:/spaces/team"), 0, "/spaces/team", null, SPACE_TASKS);
  }

  @Test
  public void testFilterKeepsEveryViewToTheSpaceAsked() throws Exception {
    Map<String, Task> scene = createFilterScene();

    // to do: of the assigned, coworked and mentioning tasks, those of the space
    assertPages(viewer(), -2, "/spaces/team", null, "Through every right");
    // an incoming task is in no project, so in no space
    assertPages(viewer(), -1, "/spaces/team", null);
    // one project is listed within its space, and within no other
    long teamProject = scene.get("Through a space").getStatus().getProject().getId();
    long otherProject = scene.get("As manager by name").getStatus().getProject().getId();
    assertPages(viewer(), teamProject, "/spaces/team", null, "Through a space");
    assertPages(viewer(), otherProject, "/spaces/team", null);
  }

  @Test
  public void testFilterListsTasksWithNoDueDateTheNewestFirst() throws Exception {
    Map<String, Task> scene = createFilterScene();
    addSpaceTasks(scene);
    Status team = scene.get("Through a space").getStatus();
    save(scene, sceneTask("Second through a space", team, OTHER, OTHER));
    save(scene, sceneTask("To do", team, VIEWER, OTHER));
    save(scene, sceneTask("Second to do", team, VIEWER, OTHER));
    Label mine = new Label("mine", VIEWER, team.getProject());
    labelHandler.create(mine);
    scene.values().forEach(task -> daoHandler.getLabelTaskMappingHandler().create(new LabelTaskMapping(mine, task)));
    Identity viewer = viewer();

    // every project, one project, the projects of a space, the tasks to do in it, a label and every label
    assertNewestFirst(viewer, 0, null, null);
    assertNewestFirst(viewer, team.getProject().getId(), null, null);
    assertNewestFirst(viewer, 0, "/spaces/team", null);
    assertNewestFirst(viewer, -2, "/spaces/team", null);
    assertNewestFirst(viewer, -4, null, mine.getId());
    assertNewestFirst(viewer, -4, null, 0L);
  }

  @Test
  public void testFilterListsTheTasksOfEveryProjectTheUserCanView() throws Exception {
    createFilterScene();

    assertPages(viewer(),
                0,
                null,
                null,
                "As manager through a membership",
                "As participator through a membership",
                "As manager by name",
                "As participator by name",
                "Through a space",
                "Through every right");
    assertPages(identity(STRANGER, "member:/platform/users"), 0, null, null);
  }

  @Test
  public void testFilterListsTheWatchedTasksOfASpaceTheUserCanView() throws Exception {
    Map<String, Task> scene = createFilterScene();
    addSpaceTasks(scene);

    assertPages(viewer(), -3, "/spaces/team", null, SPACE_TASKS);
    assertPages(identity(STRANGER, "member:/platform/users"), -3, "/spaces/team", null);
    assertPages(viewer(), -3, "/spaces/left", null);
  }

  @Test
  public void testFilterListsTheTasksOfALabelInASpaceTheUserCanView() throws Exception {
    Map<String, Task> scene = createFilterScene();
    addSpaceTasks(scene);
    Label mine = new Label("mine", VIEWER, scene.get("Through a space").getStatus().getProject());
    labelHandler.create(mine);
    scene.values().forEach(task -> daoHandler.getLabelTaskMappingHandler().create(new LabelTaskMapping(mine, task)));

    for (long labelId : new long[] { mine.getId(), 0 }) {
      assertPages(viewer(), -4, "/spaces/team", labelId, SPACE_TASKS);
      assertPages(identity(STRANGER, "member:/platform/users"), -4, "/spaces/team", labelId);
      assertPages(viewer(), -4, "/spaces/left", labelId);
    }
  }

  @Test
  public void testFilterListsEveryWatchedTaskToAPlatformAdministrator() throws Exception {
    Map<String, Task> scene = createFilterScene();
    Identity admin = identity(ADMIN, "manager:/platform/administrators");
    String[] everyWatched = Arrays.copyOf(VIEWER_TASKS, VIEWER_TASKS.length + OTHER_TASKS.length);
    System.arraycopy(OTHER_TASKS, 0, everyWatched, VIEWER_TASKS.length, OTHER_TASKS.length);
    Label label = new Label("admin label", ADMIN, scene.get("In a project of others").getStatus().getProject());
    labelHandler.create(label);
    daoHandler.getLabelTaskMappingHandler().create(new LabelTaskMapping(label, scene.get("In a project of others")));

    assertListed(filter(admin, -3, null, null, null, List.of(ADMIN), null, null, false, 100), everyWatched);
    assertListed(filter(admin, -3, null, null, null, null, label.getId(), null, false, 100), "In a project of others");
  }

  @Test
  public void testFilterListsNothingForANumberThatNamesNoView() throws Exception {
    createFilterScene();

    for (long projectId : new long[] { -4, -5, Long.MIN_VALUE }) {
      assertListed(filter(viewer(), projectId, null, null, null, List.of(VIEWER), null, null, false, 100));
      assertListed(filter(viewer(), projectId, null, null, null, null, -1L, null, true, 100));
      assertListed(filter(identity(ADMIN, "manager:/platform/administrators"),
                          projectId,
                          null,
                          null,
                          null,
                          null,
                          null,
                          null,
                          true,
                          100));
    }
  }

  @Test
  public void testFilterListsEachWatchedTaskOnceAcrossThePages() throws Exception {
    Map<String, Task> scene = createFilterScene();
    Identity viewer = viewer();
    List<Long> newestFirst = Arrays.stream(VIEWER_TASKS)
                                   .map(title -> scene.get(title).getId())
                                   .sorted(Comparator.reverseOrder())
                                   .toList();

    List<Long> listed = new ArrayList<>();
    for (int offset = 0; offset < VIEWER_TASKS.length; offset += 3) {
      watchedPage(viewer, null, offset, 3).forEach(task -> listed.add(task.getId()));
    }

    assertEquals(newestFirst, listed);
  }

  @Test
  public void testFilterSortsTheWatchedTasksByTheAskedOrderThenByTask() throws Exception {
    Map<String, Task> scene = createFilterScene();
    // a second task with the title of an older one
    Task namesake = sceneTask("As assignee", null, VIEWER, OTHER);
    tDAO.create(namesake);
    List<Long> byTitle = new ArrayList<>();
    byTitle.add(namesake.getId());
    Arrays.stream(VIEWER_TASKS).sorted().forEach(title -> byTitle.add(scene.get(title).getId()));

    List<Long> listed = watchedPage(viewer(), TaskUtil.TITLE, 0, 100).stream().map(TaskDto::getId).toList();

    assertEquals(byTitle, listed);
  }

  @Test
  public void testWatchedTaskListHoldsTheTasksTheUserCanOpen() throws Exception {
    createFilterScene();
    // the viewer can open it, and nobody watches it
    Task unwatched = sceneTask("Watched by nobody", null, OTHER, VIEWER);
    unwatched.setWatcher(new HashSet<>());
    tDAO.create(unwatched);

    assertWatched(viewer(), VIEWER_TASKS);
    assertWatched(identity(STRANGER, "member:/platform/users"));
    assertWatched(identity(ADMIN, "manager:/platform/administrators"),
                  Stream.concat(Arrays.stream(VIEWER_TASKS), Arrays.stream(OTHER_TASKS)).toArray(String[]::new));
  }

  @Test
  public void testWatchedTaskListIsLimitedToTheNewestTasks() throws Exception {
    Map<String, Task> scene = createFilterScene();
    List<Long> newestFirst = Arrays.stream(VIEWER_TASKS)
                                   .map(title -> scene.get(title).getId())
                                   .sorted(Comparator.reverseOrder())
                                   .toList();

    List<TaskDto> listed = taskService.getWatchedTasks(viewer(), 4);

    assertEquals(newestFirst.subList(0, 4), listed.stream().map(TaskDto::getId).toList());
    assertEquals(Long.valueOf(VIEWER_TASKS.length), taskService.countWatchedTasks(viewer()));
  }

  @Test
  public void testAssignedTaskCountCountsTheAssignedTasks() throws Exception {
    createFilterScene();

    // two open tasks assigned to the viewer, who watches many more
    assertEquals(Long.valueOf(2), taskService.countAssignedTasks(VIEWER));
  }

  /**
   * One open task for each right that lets the viewer open a task, one task
   * that gets every right at once, and open tasks the viewer has no right on;
   * a completed task of each kind too. Every task is watched by the viewer, the
   * stranger, the administrator and someone else.
   *
   * @return the tasks, keyed by title
   */
  private Map<String, Task> createFilterScene() {
    Status managers = createStatus(Set.of("manager:/platform/managers"), Set.of());
    Status members = createStatus(Set.of(), Set.of("member:/platform/members"));
    Status namedManager = createStatus(Set.of(VIEWER), Set.of());
    Status namedParticipator = createStatus(Set.of(), Set.of(VIEWER));
    Status space = createStatus(Set.of("manager:/spaces/team"), Set.of("member:/spaces/team"));
    Status spaceAndName = createStatus(Set.of("manager:/spaces/team", VIEWER), Set.of("member:/spaces/team", VIEWER));
    Status namedInSpaceLeft = createStatus(Set.of("manager:/spaces/left", VIEWER), Set.of("member:/spaces/left", VIEWER));
    Status spaceLeft = createStatus(Set.of("manager:/spaces/left"), Set.of("member:/spaces/left"));
    Status others = createStatus(Set.of("manager:/platform/others"), Set.of(OTHER));

    Map<String, Task> scene = new HashMap<>();
    save(scene, sceneTask("As assignee", null, VIEWER, OTHER));
    Task coworked = sceneTask("As coworker", null, OTHER, OTHER);
    coworked.setCoworker(new HashSet<>(Set.of(VIEWER)));
    coworked.getWatcher().add("coworkerWatcher");
    save(scene, coworked);
    save(scene, sceneTask("As creator", null, OTHER, VIEWER));
    save(scene, sceneTask("As mentioned", null, OTHER, OTHER));
    save(scene, sceneTask("As manager through a membership", managers, OTHER, OTHER));
    save(scene, sceneTask("As participator through a membership", members, OTHER, OTHER));
    save(scene, sceneTask("As manager by name", namedManager, OTHER, OTHER));
    save(scene, sceneTask("As participator by name", namedParticipator, OTHER, OTHER));
    save(scene, sceneTask("Through a space", space, OTHER, OTHER));
    Task everyRight = sceneTask("Through every right", spaceAndName, VIEWER, VIEWER);
    everyRight.setCoworker(new HashSet<>(Set.of(VIEWER)));
    save(scene, everyRight);
    save(scene, sceneTask("Named in a space left", namedInSpaceLeft, OTHER, OTHER));
    save(scene, sceneTask("In a space left", spaceLeft, OTHER, OTHER));
    save(scene, sceneTask("In a project of others", others, OTHER, OTHER));
    save(scene, sceneTask("Personal of someone else", null, OTHER, OTHER));
    mention(scene.get("As mentioned"), VIEWER);
    mention(everyRight, VIEWER);
    mention(everyRight, VIEWER);
    Task completed = sceneTask("Completed as assignee", null, VIEWER, OTHER);
    completed.setCompleted(true);
    save(scene, completed);
    Task completedOfOthers = sceneTask("Completed of others", others, OTHER, OTHER);
    completedOfOthers.setCompleted(true);
    save(scene, completedOfOthers);
    return scene;
  }

  /** Two more tasks of the space of {@link #createFilterScene()}, each in a project of its own */
  private void addSpaceTasks(Map<String, Task> scene) {
    for (String title : new String[] { "In a second project of the space", "In a third project of the space" }) {
      Status status = createStatus(Set.of("manager:/spaces/team"), Set.of("member:/spaces/team"));
      save(scene, sceneTask(title, status, OTHER, OTHER));
    }
  }

  private Status createStatus(Set<String> managers, Set<String> participators) {
    Project project = new Project();
    project.setName("Project " + managers + participators);
    project.setManager(new HashSet<>(managers));
    project.setParticipator(new HashSet<>(participators));
    daoHandler.getProjectHandler().create(project);
    Status status = newStatusInstance("TO DO", 1);
    status.setProject(project);
    daoHandler.getStatusHandler().create(status);
    return status;
  }

  private Task sceneTask(String title, Status status, String assignee, String creator) {
    Task task = newTaskInstance(title, "", assignee);
    task.setStatus(status);
    task.setCreatedBy(creator);
    task.setWatcher(new HashSet<>(Set.of(VIEWER, STRANGER, ADMIN, OTHER)));
    return task;
  }

  private void save(Map<String, Task> scene, Task task) {
    tDAO.create(task);
    scene.put(task.getTitle(), task);
  }

  private void mention(Task task, String user) {
    Comment comment = new Comment();
    comment.setTask(task);
    comment.setAuthor(OTHER);
    comment.setComment("@" + user);
    comment.setCreatedTime(new Date());
    comment.setMentionedUsers(new HashSet<>(Set.of(user)));
    cDAO.create(comment);
  }

  private Identity viewer() {
    return identity(VIEWER, "manager:/platform/managers", "member:/platform/members", "member:/spaces/team");
  }

  private Identity identity(String userId, String... memberships) {
    List<MembershipEntry> entries = Arrays.stream(memberships).map(MembershipEntry::parse).toList();
    return new Identity(userId, entries);
  }

  private TasksList filter(Identity identity,
                           long projectId,
                           List<Long> filterLabelIds,
                           String words,
                           List<String> assignees,
                           List<String> watchers,
                           Long labelId,
                           Long statusId,
                           boolean showCompleted,
                           int limit) throws Exception {
    return taskService.filterTasks(null,
                                   projectId,
                                   words,
                                   filterLabelIds,
                                   null,
                                   null,
                                   assignees,
                                   null,
                                   watchers,
                                   labelId,
                                   statusId,
                                   identity,
                                   null,
                                   null,
                                   TimeZone.getDefault(),
                                   showCompleted,
                                   true,
                                   false,
                                   false,
                                   null,
                                   null,
                                   0,
                                   limit);
  }

  /**
   * Reads a view of the filter page by page, two tasks at a time and by title,
   * and checks the listed tasks and the size each page gives
   */
  private void assertPages(Identity identity,
                           long projectId,
                           String spaceGroupId,
                           Long labelId,
                           String... titles) throws Exception {
    List<String> listed = new ArrayList<>();
    int offset = 0;
    do {
      TasksList page = readView(identity, projectId, spaceGroupId, labelId, TaskUtil.TITLE, offset, 2);
      assertEquals(titles.length, page.getTasksSize());
      page.getListTasks().forEach(task -> listed.add(task.getTitle()));
      offset += 2;
    } while (offset < titles.length);
    assertEquals(Arrays.stream(titles).sorted().toList(), listed.stream().sorted().toList());
  }

  /** Checks that a view lists its tasks, none of which has a due date, the newest first */
  private void assertNewestFirst(Identity identity, long projectId, String spaceGroupId, Long labelId) throws Exception {
    List<Long> listed = readView(identity, projectId, spaceGroupId, labelId, null, 0, 100).getListTasks()
                                                                                         .stream()
                                                                                         .map(TaskDto::getId)
                                                                                         .toList();
    assertTrue(listed.size() > 1);
    assertEquals(listed.stream().sorted(Comparator.reverseOrder()).toList(), listed);
  }

  /**
   * Reads a view of the filter as in a request: the project tree is read for the
   * user of the current conversation
   */
  private TasksList readView(Identity identity,
                             long projectId,
                             String spaceGroupId,
                             Long labelId,
                             String orderBy,
                             int offset,
                             int limit) throws Exception {
    ConversationState previous = ConversationState.getCurrent();
    ConversationState.setCurrent(new ConversationState(identity));
    try {
      return taskService.filterTasks(null,
                                     projectId,
                                     null,
                                     null,
                                     null,
                                     null,
                                     null,
                                     null,
                                     projectId == -3 ? List.of(identity.getUserId()) : null,
                                     labelId,
                                     null,
                                     identity,
                                     null,
                                     spaceGroupId,
                                     TimeZone.getDefault(),
                                     false,
                                     true,
                                     false,
                                     false,
                                     orderBy,
                                     null,
                                     offset,
                                     limit);
    } finally {
      ConversationState.setCurrent(previous);
    }
  }

  private List<TaskDto> watchedPage(Identity identity, String orderBy, int offset, int limit) throws Exception {
    return taskService.filterTasks(null,
                                   -3,
                                   null,
                                   null,
                                   null,
                                   null,
                                   null,
                                   null,
                                   List.of(identity.getUserId()),
                                   null,
                                   null,
                                   identity,
                                   null,
                                   null,
                                   TimeZone.getDefault(),
                                   false,
                                   true,
                                   false,
                                   false,
                                   orderBy,
                                   null,
                                   offset,
                                   limit)
                      .getListTasks();
  }

  private void assertWatched(Identity identity, String... titles) throws Exception {
    assertEquals(Arrays.stream(titles).sorted().toList(),
                 taskService.getWatchedTasks(identity, 100).stream().map(TaskDto::getTitle).sorted().toList());
    assertEquals(Long.valueOf(titles.length), taskService.countWatchedTasks(identity));
  }

  private void assertListed(TasksList tasks, String... titles) {
    assertEquals(Arrays.stream(titles).sorted().toList(),
                 tasks.getListTasks().stream().map(TaskDto::getTitle).sorted().toList());
    assertEquals(titles.length, tasks.getTasksSize());
  }

  @Test
  public void testFindTasksByLabel() throws Exception {
    Project project = new Project();
    project.setName("Project1");
    daoHandler.getProjectHandler().create(project);

    Status status = newStatusInstance("TO DO", 1);
    status.setProject(project);
    daoHandler.getStatusHandler().create(status);
    
    Task task = newTaskInstance("task1", "", username);
    task.setStatus(status);
    tDAO.create(task);
    Label label = new Label("label1", username ,project);
    labelHandler.create(label);
    //
    LabelTaskMapping mapping = new LabelTaskMapping(label, task);
    daoHandler.getLabelTaskMappingHandler().create(mapping);

    ListAccess<Task> tasks = tDAO.findTasksByLabel(label.getId(), Arrays.asList(project.getId()), username, null);
    Assert.assertEquals(1, tasks.getSize());
    Assert.assertEquals(task.getId(), tasks.load(0, -1)[0].getId());   
    
    daoHandler.getLabelTaskMappingHandler().delete(mapping);
    tasks = tDAO.findTasksByLabel(label.getId(), Arrays.asList(project.getId()), username, null);
    Assert.assertEquals(0, tasks.getSize());
  }
  
  @Test
  public void testRemoveTaskLabel() throws Exception {
    Project project = new Project();
    project.setName("project1");
    daoHandler.getProjectHandler().create(project);

    Status status = new Status();
    status.setName("status1");
    status.setRank(1);
    status.setProject(project);
    daoHandler.getStatusHandler().create(status);
    Task task = newTaskInstance("task1", "", username);
    task.setStatus(status);
    tDAO.create(task);
    Label label = new Label("label1", username ,project);
    label.setProject(project);
    labelHandler.create(label);
    //
    LabelTaskMapping mapping = new LabelTaskMapping(label, task);
    daoHandler.getLabelTaskMappingHandler().create(mapping);
    
    ListAccess<Label> labels = labelHandler.findLabelsByTask(task.getId(), project.getId());
    Assert.assertEquals(1, labels.getSize());
    //
    endRequestLifecycle();
    initializeContainerAndStartRequestLifecycle();
    taskStorage.delete(taskStorage.getTaskById(task.getId()));
    labels = labelHandler.findLabelsByTask(task.getId(), project.getId());
    Assert.assertEquals(0, labels.getSize());
  }

  @Test
  public void testGetIncomingTask() {
    Project project = new Project();
    project.setName("Project1");

    project = daoHandler.getProjectHandler().create(project);

    Status status = newStatusInstance("TO DO", 1);
    status.setProject(project);
    daoHandler.getStatusHandler().create(status);

    Task task1 = newTaskInstance("Task 1", "", username);
    tDAO.create(task1);

    Task task2 = newTaskInstance("Task 2", "", username);
    task2.setStatus(status);
    tDAO.create(task2);

    TaskQuery query = new TaskQuery();
    //query.setIsIncoming(Boolean.TRUE);
    //query.setUsername(username);
    query.setIsIncomingOf(username);
    ListAccess<Task> listTasks = tDAO.findTasks(query); //tDAO.getIncomingTasks(username, null);
    List<Task> tasks = Arrays.asList(ListUtil.load(listTasks, 0, -1)); //tDAO.getIncomingTask(username, null);
    assertContain(tasks, task1.getId());
    assertNotContain(tasks, task2.getId());

  }

  @Test
  public void testGetTodoTask() {
    Project project = new Project();
    project.setName("Project1");
    daoHandler.getProjectHandler().create(project);

    Status status = newStatusInstance("TO DO", 1);
    status.setProject(project);
    daoHandler.getStatusHandler().create(status);

    Task task1 = newTaskInstance("Task 1", "", null);
    tDAO.create(task1);

    Task task2 = newTaskInstance("Task 2", "", null);
    task2.setStatus(status);
    tDAO.create(task2);

    Task task3 = newTaskInstance("Task 3", "", username);
    task3.setDueDate(new Date());
    tDAO.create(task3);

    Task task4 = newTaskInstance("Task 4", "", username);
    task4.setDueDate(new Date());
    task4.setStatus(status);
    tDAO.create(task4);

    Task task5 = newTaskInstance("Task 5", "", username);
    task5.setStatus(status);
    task5.setCompleted(true);
    tDAO.create(task5);

    TaskQuery query = new TaskQuery();
    //query.setIsTodo(Boolean.TRUE);
    //query.setUsername(username);
    query.setIsTodoOf(username);
    query.setCompleted(false);
    ListAccess<Task> listTasks = tDAO.findTasks(query); //tDAO.getToDoTasks(username, null, null, null, null);
    List<Task> tasks = Arrays.asList(ListUtil.load(listTasks, 0, -1)); //tDAO.getToDoTask(username, null, null, null, null);

    assertContain(tasks, task3.getId());
    assertContain(tasks, task4.getId());
    assertNotContain(tasks, task1.getId());
    assertNotContain(tasks, task2.getId());
    assertNotContain(tasks, task5.getId());
  }
  
  /**
   * The open tasks of a due date window, assigned to the user or coworked,
   * each listed once whatever its number of coworkers (EXO-97485).
   */
  @Test
  public void testFilterMyTasksOfDueCategory() throws Exception {
    createMyTask("assigned", username, Priority.HIGH, false, 0);
    createMyTask("coworked", "other", Priority.NORMAL, false, 0, username, "other1", "other2");
    createMyTask("both", username, Priority.LOW, false, 0, username, "other1");
    createMyTask("neither", "other", Priority.HIGH, false, 0, "other1", "other2");
    createMyTask("completed", "other", Priority.NONE, true, 0, username);
    createMyTask("later", username, Priority.NONE, false, 10, username);

    TasksList tasks = filterMyTasksOfToday(username, false, 0);
    assertEquals(List.of("assigned", "coworked", "both"), titles(tasks));
    assertEquals(3, tasks.getTasksSize());

    TasksList page = filterMyTasksOfToday(username, false, 2);
    assertEquals(List.of("assigned", "coworked"), titles(page));
    assertEquals(3, page.getTasksSize());

    TasksList withCompleted = filterMyTasksOfToday(username, true, 0);
    assertEquals(List.of("assigned", "coworked", "both", "completed"), titles(withCompleted));
    assertEquals(4, withCompleted.getTasksSize());

    // Coworker of no task: assigned tasks only
    TasksList noCoworkedTask = filterMyTasksOfToday("other", false, 0);
    assertEquals(List.of("neither", "coworked"), titles(noCoworkedTask));
    assertEquals(0, filterMyTasksOfToday("nobody", false, 0).getTasksSize());
  }

  @Test
  public void testFindCoworkerTaskIds() {
    Task open = createMyTask("open", "other", Priority.NONE, false, 0, username, "other1");
    Task completed = createMyTask("completed", "other", Priority.NONE, true, 0, username);
    createMyTask("assigned", username, Priority.NONE, false, 0, "other1");

    assertEquals(List.of(open.getId()), tDAO.findCoworkerTaskIds(username, true, 10));
    assertEquals(Set.of(open.getId(), completed.getId()), new HashSet<>(tDAO.findCoworkerTaskIds(username, false, 10)));
    assertEquals(1, tDAO.findCoworkerTaskIds(username, false, 1).size());
  }

  private Task createMyTask(String title,
                            String assignee,
                            Priority priority,
                            boolean completed,
                            int dueInDays,
                            String... coworkers) {
    Task task = newTaskInstance(title, "", assignee);
    task.setPriority(priority);
    task.setCompleted(completed);
    task.setDueDate(Date.from(Instant.now().plus(dueInDays, ChronoUnit.DAYS)));
    task.setCoworker(new HashSet<>(Arrays.asList(coworkers)));
    return tDAO.create(task);
  }

  private TasksList filterMyTasksOfToday(String user, boolean showCompleted, int limit) throws Exception {
    return taskService.filterTasks(null, ProjectUtil.TODO_PROJECT_ID, null, null, null, null, null, null, null, null, null,
                                   new Identity(user), "today", null, TimeZone.getDefault(), showCompleted, true, false, false,
                                   "priority", null, 0, limit);
  }

  private List<String> titles(TasksList tasks) {
    return tasks.getListTasks().stream().map(TaskDto::getTitle).toList();
  }

  @Test
  public void testTaskLog() throws EntityNotFoundException {
    Task task = newTaskInstance("Task 1", "", null);
    tDAO.create(task);

    TaskLogHandler logHandler = daoHandler.getTaskLogHandler();

    ListAccess<ChangeLog> logs = logHandler.findTaskLogs(task.getId());

    Assert.assertEquals(0, ListUtil.getSize(logs));
    
    ChangeLog log = new ChangeLog();
    log.setTask(task);
    log.setAuthor("root");
    log.setActionName("has created task");

    logHandler.create(log);
    
    //
    logs = logHandler.findTaskLogs(task.getId());
    Assert.assertEquals(1,  ListUtil.getSize(logs));
  }

  /**
   * The history of a task gives its dated entries first, the latest one
   * leading, then those without a date, which an upgrade to 7.2 left so, and
   * never drops one between two pages. Mutants: the order by date alone; no
   * order by id.
   *
   * @throws Exception never
   */
  @Test
  public void testTaskLogsWithoutADateComeLast() throws Exception { // NOSONAR
    Task task = newTaskInstance("Task 1", "", null);
    tDAO.create(task);
    TaskLogHandler logHandler = daoHandler.getTaskLogHandler();
    ChangeLog undatedFirst = createLog(logHandler, task, "created", null);
    ChangeLog older = createLog(logHandler, task, "edit_title", "2026-09-01T00:00:00Z");
    ChangeLog undatedLast = createLog(logHandler, task, "edit_title", null);
    ChangeLog newer = createLog(logHandler, task, "edit_title", "2026-09-20T00:00:00Z");

    List<Long> expected = List.of(newer.getId(), older.getId(), undatedLast.getId(), undatedFirst.getId());
    ListAccess<ChangeLog> logs = logHandler.findTaskLogs(task.getId());
    Assert.assertEquals(expected, Arrays.stream(logs.load(0, 4)).map(ChangeLog::getId).toList());
    Assert.assertEquals(expected.subList(0, 3), Arrays.stream(logs.load(0, 3)).map(ChangeLog::getId).toList());
    Assert.assertEquals(expected.subList(3, 4), Arrays.stream(logs.load(3, 1)).map(ChangeLog::getId).toList());
    Assert.assertTrue(undatedFirst.compareTo(older) < 0);
    Assert.assertEquals(0, undatedFirst.compareTo(undatedLast));
  }

  /**
   * The change log entries of several tasks since a date come from one
   * query, the earlier ones left out, and the latest entry before the date
   * of the given actions comes per task, an entry of another action or after
   * the date left out, and both entries of a tie. Mutants: the since bound
   * dropped or exclusive; the latest-before bound inclusive; the subquery not
   * correlated with the task; the action list not applied in the subquery.
   */
  @Test
  public void testTaskLogsSinceAndLatestBefore() {
    Task first = tDAO.create(newTaskInstance("Task 1", "", null));
    Task second = tDAO.create(newTaskInstance("Task 2", "", null));
    Task other = tDAO.create(newTaskInstance("Task 3", "", null));
    Date since = Date.from(Instant.parse("2026-10-01T00:00:00Z"));
    TaskLogHandler logHandler = daoHandler.getTaskLogHandler();
    ChangeLog firstCreated = createLog(logHandler, first, "created", "2026-09-01T00:00:00Z");
    ChangeLog firstMoved = createLog(logHandler, first, "edit_status", "2026-09-20T00:00:00Z");
    createLog(logHandler, first, "edit_title", "2026-09-25T00:00:00Z");
    ChangeLog firstAtSince = createLog(logHandler, first, "edit_status", "2026-10-01T00:00:00Z");
    ChangeLog secondTieA = createLog(logHandler, second, "created", "2026-09-10T00:00:00Z");
    ChangeLog secondTieB = createLog(logHandler, second, "edit_status", "2026-09-10T00:00:00Z");
    ChangeLog secondAfter = createLog(logHandler, second, "assign", "2026-10-05T00:00:00Z");
    createLog(logHandler, other, "edit_status", "2026-10-03T00:00:00Z");

    List<Long> since1 = logHandler.findTaskLogsSince(List.of(first.getId(), second.getId()), since)
                                  .stream()
                                  .map(ChangeLog::getId)
                                  .sorted()
                                  .toList();
    List<Long> before = logHandler.findLatestTaskLogsBefore(List.of(first.getId(), second.getId()),
                                                            since,
                                                            List.of("created", "edit_status"))
                                  .stream()
                                  .map(ChangeLog::getId)
                                  .sorted()
                                  .toList();

    assertEquals(List.of(firstAtSince.getId(), secondAfter.getId()).stream().sorted().toList(), since1);
    assertEquals(List.of(firstMoved.getId(), secondTieA.getId(), secondTieB.getId()).stream().sorted().toList(), before);
    assertFalse(before.contains(firstCreated.getId()));
    assertTrue(logHandler.findTaskLogsSince(List.of(), since).isEmpty());
  }

  /**
   * @param logHandler the change log DAO
   * @param task the task the entry is logged on
   * @param actionName the entry's action
   * @param date the entry's ISO 8601 instant
   * @return the entry created
   */
  private ChangeLog createLog(TaskLogHandler logHandler, Task task, String actionName, String date) {
    ChangeLog log = new ChangeLog();
    log.setTask(task);
    log.setAuthor("root");
    log.setActionName(actionName);
    log.setCreatedTime(date == null ? null : Date.from(Instant.parse(date)));
    return logHandler.create(log);
  }

  @Test
  public void testTaskField() throws Exception {
    Task task = newTaskInstance("Task 1", "", null);

    Set<String> coworkers = new HashSet<String>();
    coworkers.add("worker1");
    task.setCoworker(coworkers);
    //
    tDAO.create(task);

    Assert.assertEquals(1, tDAO.getCoworker(task.getId()).size());    
  }

  @Test
  public void testGetTaskWithCoworkers() throws Exception {
    Task task = newTaskInstance("Task 1", "", null);

    Set<String> coworkers = new HashSet<String>();
    coworkers.add("worker1");
    task.setCoworker(coworkers);
    tDAO.create(task);
    Assert.assertEquals(1, tDAO.getTaskWithCoworkers(task.getId()).getCoworker().size());

    coworkers.add("worker2");
    coworkers.add("worker3");
    task.setCoworker(coworkers);
    Assert.assertEquals(3, tDAO.getTaskWithCoworkers(task.getId()).getCoworker().size());

    coworkers.remove("worker3");
    task.setCoworker(coworkers);
    Assert.assertEquals(2, tDAO.getTaskWithCoworkers(task.getId()).getCoworker().size());
  }

  @Test
  public void testTaskPermission() throws Exception {
    Task task = newTaskInstance("Task 1", "", "worker");
    Identity worker = new Identity("worker");
    Identity worker1 = new Identity("worker1");
    Identity worker2 = new Identity("worker2");
    Identity worker3 = new Identity("worker3");

    Set<String> coworkers = new HashSet<String>();
    coworkers.add("worker1");
    task.setCoworker(coworkers);
    task.setCreatedBy("worker3");
    tDAO.create(task);
    //worker1 is a coworker, so he has permission
    ConversationState.setCurrent(new ConversationState(worker1));
    Assert.assertEquals(true, TaskUtil.hasEditPermission(taskService,task));

    //worker is the assignee, so he has permission
    ConversationState.setCurrent(new ConversationState(worker));
    Assert.assertEquals(true, TaskUtil.hasEditPermission(taskService,task));

    //worker2 is not the assignee, neither coworker nor the creator, so he has not permission
    ConversationState.setCurrent(new ConversationState(worker2));
    Assert.assertEquals(false, TaskUtil.hasEditPermission(taskService,task));

    //worker3 is the creator, so he has permission
    ConversationState.setCurrent(new ConversationState(worker3));
    Assert.assertEquals(true, TaskUtil.hasEditPermission(taskService,task));

    coworkers.add("worker2");
    task.setCoworker(coworkers);
    tDAO.update(task);

    //worker2 is now a coworker, so he has permission
    ConversationState.setCurrent(new ConversationState(worker2));
    Assert.assertEquals(true, TaskUtil.hasEditPermission(taskService, task));
  }

  @Test
  public void testSelectFieldInTask() throws Exception {
    Project project = new Project();
    project.setName("Project1");

    project = daoHandler.getProjectHandler().create(project);

    Status status = newStatusInstance("TO DO", 1);
    status.setProject(project);
    Status status1 = newStatusInstance("IN Progress", 2);
    status1.setProject(project);

    daoHandler.getStatusHandler().create(status);
    daoHandler.getStatusHandler().create(status1);

    Task task1 = newTaskInstance("Task 1", "", null);
    tDAO.create(task1);

    Task task2 = newTaskInstance("Task 2", "", null);
    task2.setStatus(status);
    tDAO.create(task2);

    Task task3 = newTaskInstance("Task 3", "", username);
    task3.setDueDate(new Date());
    tDAO.create(task3);

    Task task4 = newTaskInstance("Task 4", "", username);
    task4.setDueDate(new Date());
    task4.setStatus(status1);
    tDAO.create(task4);

    Task task5 = newTaskInstance("Task 4", "", username);
    task5.setStatus(status1);
    task5.setCompleted(true);
    tDAO.create(task5);

    TaskQuery taskQuery = new TaskQuery();
    taskQuery.setProjectIds(Arrays.asList(project.getId()));
    
    ListAccess<Task> tasks = tDAO.findTasks(taskQuery);

//    List<Status> statuses = tDAO.selectTaskField(taskQuery, "status");
//    Assert.assertEquals(2, statuses.size());
//
//    taskQuery = new TaskQuery();
//    taskQuery.setAssignee(username);
//
//    List<Project> projects = tDAO.selectTaskField(taskQuery, "status.project");
//    Assert.assertEquals(1, projects.size());
  }

  @Test
  public void testGetUncompletedTasks() {
    Task task1 = newTaskInstance("Task 1", "", username);
    task1.setCompleted(false);
    tDAO.create(task1);

    Task task2 = newTaskInstance("Task 2", "", username);
    task2.setCompleted(false);
    tDAO.create(task2);

    Task task3 = newTaskInstance("Task 3", "", null);
    Set<String> coworker = new HashSet<>();
    coworker.add(username);
    task3.setCoworker(coworker);
    task3.setCompleted(false);
    tDAO.create(task3);

    Task task4 = newTaskInstance("Task 4", "", username);
    task4.setCompleted(true);
    tDAO.create(task4);

    Task task5 = newTaskInstance("Task 5", "", username);
    task5.setCompleted(true);
    tDAO.create(task5);

    assertNotNull(tDAO.getUncompletedTasks(username, -1));
    // test countUncompletedTasks
    assertEquals("should be 3 uncompleted tasks", Long.valueOf(3L), tDAO.countUncompletedTasks(username));
  }

  @Test
  public void testGetOverdueTasks() {

    Calendar calendar = Calendar.getInstance();

    Task task1 = newTaskInstance("task 1", "description of task 1", username);
    calendar = Calendar.getInstance();
    calendar.add(Calendar.DAY_OF_MONTH, -5);
    task1.setDueDate(calendar.getTime());
    tDAO.create(task1);

    Task task2 = newTaskInstance("task 2", "description of task 2", username);
    calendar = Calendar.getInstance();
    calendar.add(Calendar.DAY_OF_MONTH, +2);
    task2.setDueDate(calendar.getTime());
    tDAO.create(task2);

    Task task5 = newTaskInstance("task 5", "description of task 5", null);
    Set<String> coworker = new HashSet<>();
    coworker.add(username);
    task5.setCoworker(coworker);
    calendar = Calendar.getInstance();
    calendar.add(Calendar.DAY_OF_MONTH, -2);
    task5.setDueDate(calendar.getTime());
    tDAO.create(task5);

    assertNotNull(tDAO.getOverdueTasks(username, -1));
    // test countOverdueTasks
    assertEquals("should be 2 overdue tasks", Long.valueOf(2L), tDAO.countOverdueTasks(username));
  }

  @Test
  public void testAddWatchersToTasks() throws Exception {
    // Test Add watchers to task
    String user="john";
    Task task = newTaskInstance("task ", "description of task ", username);
    tDAO.create(task);
    Set<String> watchers = new HashSet<>();
    tDAO.addWatcherToTask(user,task);
    watchers=tDAO.getWatchersOfTask(task);
    assertEquals(1, watchers.size());
    assertTrue(watchers.contains(user));
  }

  @Test
  public void testDeleteWatchersToTasks() throws Exception {
    // Test Delete watcher From task
    String user="john";
    Task task = newTaskInstance("task ", "description of task", username);
    tDAO.create(task);
    //Add watcher to task
    tDAO.addWatcherToTask(user,task);
    Set<String> watchers=tDAO.getWatchersOfTask(task);
    assertEquals(1, watchers.size());
    // Delete watcher from task
    tDAO.deleteWatcherOfTask(user,task);
    watchers=tDAO.getWatchersOfTask(task);
    assertEquals(0, watchers.size());
  }

  @Test
  public void testGetWatchersOfTask() throws Exception{
    // Test GetWatchers of task
    Task task = newTaskInstance("Task ", "", null);
    Set<String> watchers = new HashSet<String>();
    task = tDAO.create(task);
    tDAO.addWatcherToTask("john",task);
    //Add watcher to task
    tDAO.addWatcherToTask("marry",task);

    //Then Test getWatchersOfTask after adding a watcher
    Assert.assertEquals(2, tDAO.getWatchersOfTask(task).size());
    assertTrue(tDAO.getWatchersOfTask(task).contains("marry"));

    //Delete watcher from task
    tDAO.deleteWatcherOfTask("marry",task);
    tDAO.update(task);
    //Then Test getWatchersOfTask after deleting a watcher
    Assert.assertEquals(1, tDAO.getWatchersOfTask(task).size());
    assertFalse(tDAO.getWatchersOfTask(task).contains("marry"));
  }

  @Test
  public void testFindTasks() throws Exception {
    String user="john";
    List<String> memberships = Arrays.asList("manager:/spaces/space1", "member:/spaces/space1");
    Task task = newTaskInstance("What is Lorem Ipsum?", "Lorem Ipsum is simply dummy text of the printing", user);
    tDAO.create(task);
    ConversationState.setCurrent(new ConversationState(new Identity(user)));

    List<Task> tasks = tDAO.findTasks(user,memberships, 10);
    assertEquals(1, tasks.size());

    tasks = tDAO.findTasks(user,memberships, 10);
    assertEquals(1, tasks.size());

    tasks = tDAO.findTasks(user,memberships,10);
    assertEquals(1, tasks.size());

    tasks = tDAO.findTasks("root",memberships,10);
    assertEquals(1, tasks.size());

    tasks = tDAO.findTasks("mary",memberships,10);
    assertEquals(0, tasks.size());
  }

  @Test
  public void testCountTasks() throws Exception {
    String user="john";
    Task task = newTaskInstance("What is Lorem Ipsum?", "Lorem Ipsum is simply dummy text of the printing", user);
    tDAO.create(task);

    assertEquals(1, tDAO.countTasks(user));
    assertEquals(1, tDAO.countTasks(user));
    assertEquals(1, tDAO.countTasks(user));
    assertEquals(1, tDAO.countTasks("root"));
    assertEquals(0, tDAO.countTasks("mary"));
  }

  /**
   * The open tasks of several projects are counted per project and status in
   * one query, as {project id, status name, count}. A completed task is not
   * counted, and a project with no task, a project with no status and a project
   * that was not asked for give no row.
   */
  @Test
  public void testCountTaskStatusByProjects() {
    Project alpha = createProjectNamed("Alpha");
    Status alphaToDo = createStatusOf(alpha, "To do", 0);
    Status alphaDone = createStatusOf(alpha, "Done", 1);
    Project beta = createProjectNamed("Beta");
    Status betaToDo = createStatusOf(beta, "To do", 0);
    Project notAsked = createProjectNamed("Not asked");
    Status notAskedToDo = createStatusOf(notAsked, "To do", 0);
    Project withoutTask = createProjectNamed("Without task");
    createStatusOf(withoutTask, "To do", 0);
    Project withoutStatus = createProjectNamed("Without status");
    createTaskIn(alphaToDo, false);
    createTaskIn(alphaToDo, false);
    createTaskIn(alphaDone, false);
    createTaskIn(alphaDone, true);
    createTaskIn(betaToDo, false);
    createTaskIn(notAskedToDo, false);
    createTaskIn(null, false);

    List<Object[]> rows = tDAO.countTaskStatusByProjects(Arrays.asList(alpha.getId(),
                                                                       beta.getId(),
                                                                       withoutTask.getId(),
                                                                       withoutStatus.getId()));

    assertEquals(new HashSet<>(Arrays.asList(alpha.getId() + ":To do:2",
                                             alpha.getId() + ":Done:1",
                                             beta.getId() + ":To do:1")),
                 rows.stream().map(row -> row[0] + ":" + row[1] + ":" + row[2]).collect(Collectors.toSet()));
    assertEquals(3, rows.size());
    assertTrue(tDAO.countTaskStatusByProjects(Collections.emptyList()).isEmpty());
  }

  private Project createProjectNamed(String name) {
    Project project = new Project();
    project.setName(name);
    return daoHandler.getProjectHandler().create(project);
  }

  private Status createStatusOf(Project project, String name, int rank) {
    Status status = newStatusInstance(name, rank);
    status.setProject(project);
    return daoHandler.getStatusHandler().create(status);
  }

  private void createTaskIn(Status status, boolean completed) {
    Task task = newTaskInstance("Task", "", null);
    task.setStatus(status);
    task.setCompleted(completed);
    tDAO.create(task);
  }

  private Task newTaskInstance(String taskTitle, String description, String assignee) {
    Task task = new Task();
    task.setTitle(taskTitle);
    task.setDescription(description);
    task.setAssignee(assignee);
    task.setCreatedBy(username);
    task.setCreatedTime(new Date());
    return task;
  }

  private Status newStatusInstance(String name, int rank) {
    Status status = new Status();
    status.setName(name);
    status.setRank(rank);
    return status;
  }

  private void assertContain(List<Task> tasks, Long taskId) {
    for(Task t : tasks) {
      if(t.getId() == taskId) {
        return;
      }
    }
    Assert.fail("Task with ID " + taskId  + " should exist on the list");
  }

  private void assertNotContain(List<Task> tasks, Long taskId) {
    for(Task t : tasks) {
      if(t.getId() == taskId) {
        Assert.fail("Task with ID " + taskId  + " should not exist on the list");
      }
    }
  }
}
