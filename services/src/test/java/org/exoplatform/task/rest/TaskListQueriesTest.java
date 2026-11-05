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
package org.exoplatform.task.rest;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.function.Consumer;
import java.util.stream.LongStream;

import javax.ws.rs.core.Response;
import javax.ws.rs.ext.RuntimeDelegate;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

import org.exoplatform.commons.persistence.impl.EntityManagerService;
import org.exoplatform.container.PortalContainer;
import org.exoplatform.container.component.RequestLifeCycle;
import org.exoplatform.services.rest.impl.RuntimeDelegateImpl;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;
import org.exoplatform.services.security.MembershipEntry;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;
import org.exoplatform.social.metadata.favorite.FavoriteService;
import org.exoplatform.task.AbstractTest;
import org.exoplatform.task.dao.DAOHandler;
import org.exoplatform.task.dao.TaskHandler;
import org.exoplatform.task.domain.Comment;
import org.exoplatform.task.domain.Label;
import org.exoplatform.task.domain.LabelTaskMapping;
import org.exoplatform.task.domain.Project;
import org.exoplatform.task.domain.Status;
import org.exoplatform.task.domain.Task;
import org.exoplatform.task.dto.LabelDto;
import org.exoplatform.task.dto.ProjectDto;
import org.exoplatform.task.dto.StatusDto;
import org.exoplatform.task.dto.TaskDto;
import org.exoplatform.task.model.GroupKey;
import org.exoplatform.task.model.TaskSearchFilter;
import org.exoplatform.task.model.User;
import org.exoplatform.task.rest.model.FiltreTaskList;
import org.exoplatform.task.rest.model.PaginatedTaskList;
import org.exoplatform.task.rest.model.SpaceEntity;
import org.exoplatform.task.rest.model.TaskEntity;
import org.exoplatform.task.service.CommentService;
import org.exoplatform.task.service.LabelService;
import org.exoplatform.task.service.ProjectService;
import org.exoplatform.task.service.StatusService;
import org.exoplatform.task.service.TaskService;
import org.exoplatform.task.service.UserService;
import org.exoplatform.task.storage.ProjectStorage;
import org.exoplatform.task.storage.TaskStorage;
import org.exoplatform.task.storage.impl.TaskStorageImpl;
import org.exoplatform.task.util.StorageUtil;
import org.exoplatform.task.util.TaskUtil;
import org.exoplatform.task.util.UserUtil;

import io.meeds.task.search.TaskSearchConnector;

/**
 * The lists of tasks read what their tasks need once for the whole list, on the
 * test database, and answer what reading the tasks one by one answers.
 */
public class TaskListQueriesTest extends AbstractTest {

  private static final String   SPACE_GROUP = "/spaces/alpha";

  /**
   * The statements of a list that answers nothing: the tasks and their number
   * for the uncompleted list; the project, its managers and participators and
   * the tasks for the list of a project.
   */
  private static final List<Long> EMPTY_LISTS_STATEMENTS = Arrays.asList(2L, 4L);

  private final Map<String, User> users     = new HashMap<>();

  private DAOHandler            daoHandler;

  private TaskRestService       taskRestService;

  private TaskStorage           searchStorage;

  private TaskStorage           taskStorage;

  private CommentService        commentService;

  private LabelService          labelService;

  private ProjectService        projectService;

  private SpaceService          spaceService;

  private UserService           userService;

  private TaskSearchConnector   taskSearchConnector;

  private MockedStatic<UserUtil> userUtil;

  private Project               spaceProject;

  private Project               subProject;

  private List<Label>           spaceLabels;

  private List<Label>           subLabels;

  private int                   taskNumber;

  @Before
  public void setup() {
    RuntimeDelegate.setInstance(new RuntimeDelegateImpl());
    PortalContainer container = PortalContainer.getInstance();
    daoHandler = container.getComponentInstanceOfType(DAOHandler.class);
    commentService = container.getComponentInstanceOfType(CommentService.class);
    labelService = container.getComponentInstanceOfType(LabelService.class);
    projectService = container.getComponentInstanceOfType(ProjectService.class);
    taskStorage = container.getComponentInstanceOfType(TaskStorage.class);
    taskSearchConnector = mock(TaskSearchConnector.class);
    searchStorage = new TaskStorageImpl(daoHandler,
                                        container.getComponentInstanceOfType(UserService.class),
                                        container.getComponentInstanceOfType(ProjectStorage.class),
                                        taskSearchConnector);
    spaceService = mock(SpaceService.class);
    Space space = new Space();
    space.setId("1");
    space.setDisplayName("Alpha");
    space.setGroupId(SPACE_GROUP);
    space.setPrettyName("alpha");
    space.setUrl("alpha");
    when(spaceService.getSpaceByGroupId(SPACE_GROUP)).thenReturn(space);
    userService = mock(UserService.class);
    when(userService.getUserTimezone(anyString())).thenReturn(TimeZone.getTimeZone("UTC"));
    taskRestService = restService(commentService, labelService);
    userUtil = mockStatic(UserUtil.class, CALLS_REAL_METHODS);
    userUtil.when(() -> UserUtil.getUser(any()))
            .thenAnswer(invocation -> invocation.getArgument(0) == null ? null
                                                                        : users.computeIfAbsent(invocation.getArgument(0),
                                                                                                this::newUser));
    createProjects();
    login("root", "manager");
  }

  @After
  public void tearDown() {
    userUtil.close();
    ConversationState.setCurrent(null);
    deleteAll();
  }

  @Test
  public void aListReadsWhatItsTasksNeedOnceForTheWholeList() {
    createTasks(4);
    List<Long> smallCounts = measureLists(4);
    createTasks(11);
    List<Long> largeCounts = measureLists(15);

    assertEquals("statements of the uncompleted, project, grouped by label and search lists must not grow with their tasks: "
        + smallCounts + " for 4 tasks, " + largeCounts + " for 15", smallCounts, largeCounts);
  }

  @Test
  public void aListAnswersWhatReadingItsTasksOneByOneAnswers() {
    List<Task> tasks = createTasks(8);
    Task personal = tasks.get(2);
    Task bare = tasks.get(3);
    Task withoutCreator = tasks.get(4);

    for (String[] viewer : new String[][] { { "root", "manager" }, { "john", "member" } }) {
      login(viewer[0], viewer[1]);
      for (List<TaskEntity> list : Arrays.asList(uncompletedList(), projectList(spaceProject), projectList(subProject))) {
        assertFalse(list.isEmpty());
        for (TaskEntity entity : list) {
          assertSameAnswer(viewer[0] + " task " + entity.getTask().getTitle(),
                           readOneByOne(entity.getId(), viewer[0]),
                           entity);
        }
      }
    }

    login("root", "manager");
    Map<Long, TaskEntity> listed = new HashMap<>();
    uncompletedList().forEach(entity -> listed.put(entity.getId(), entity));
    TaskEntity first = listed.get(tasks.get(0).getId());
    assertEquals("the reply is not counted", 2, first.getCommentCount());
    assertEquals("the label of another project is left out, the labels of both users are kept",
                 Arrays.asList("root label", "john label"),
                 first.getLabels().stream().map(LabelDto::getName).toList());
    assertEquals(2, first.getCoworker().size());
    assertEquals("Alpha", first.getSpace().getDisplayName());
    assertNull(listed.get(personal.getId()).getStatus());
    assertTrue(listed.get(personal.getId()).getLabels().isEmpty());
    assertTrue(listed.get(bare.getId()).getCoworker().isEmpty());
    assertTrue(listed.get(bare.getId()).getWatcher().isEmpty());
    assertEquals(0, listed.get(bare.getId()).getCommentCount());
    assertEquals("the members of the project two levels above",
                 Set.of("ann"),
                 listed.get(tasks.get(1).getId()).getStatus().getProject().getParent().getParent().getParticipator());

    login("john", "member");
    Map<Long, TaskEntity> listedToJohn = new HashMap<>();
    uncompletedList().forEach(entity -> listedToJohn.put(entity.getId(), entity));
    assertFalse("john edits no label of a task root created in root's space",
                listedToJohn.get(tasks.get(0).getId()).getLabels().get(0).isCanEdit());
    assertTrue(first.getLabels().get(0).isCanEdit());
    assertTrue("a task without a creator that john cannot edit keeps its empty labels",
               listedToJohn.get(withoutCreator.getId()).getLabels().isEmpty());
  }

  @Test
  public void aSearchListKeepsItsOrderAndSkipsTheTasksItNoLongerFinds() {
    List<Task> tasks = createTasks(6);
    List<Long> found = new ArrayList<>(tasks.stream().map(Task::getId).toList());
    Collections.reverse(found);
    found.add(2, 999999L);
    when(taskSearchConnector.search(any(TaskSearchFilter.class))).thenReturn(found);
    restartRequest();

    List<TaskDto> list = searchStorage.findTasks(searchFilter());

    assertEquals(found.stream().filter(id -> id != 999999L).toList(), list.stream().map(TaskDto::getId).toList());
    for (TaskDto task : list) {
      restartRequest();
      assertSameTask("task " + task.getTitle(), taskStorage.getTaskById(task.getId()), task);
    }
  }

  @Test
  public void theGroupedReadsAnswerForMoreIdentifiersThanOneQueryTakes() {
    List<Task> tasks = createTasks(2);
    Long first = tasks.get(0).getId();
    Long second = tasks.get(1).getId();
    List<Long> taskIds = aroundMissingOnes(Arrays.asList(first, second));
    List<Long> projectIds = aroundMissingOnes(Arrays.asList(spaceProject.getId(), subProject.getId()));

    assertEquals(Set.of(first, second),
                 Set.copyOf(daoHandler.getTaskHandler().findTasksByIds(taskIds).stream().map(Task::getId).toList()));
    assertEquals(Map.of(first, 2, second, 2), daoHandler.getCommentHandler().countCommentsByTaskIds(taskIds));
    Map<Long, List<Label>> labels = daoHandler.getLabelHandler().findLabelsByTaskIds(taskIds);
    assertEquals(Set.of(first, second), labels.keySet());
    assertEquals(spaceLabels.stream().map(Label::getId).toList(), labels.get(first).stream().map(Label::getId).toList());
    assertEquals(subLabels.stream().map(Label::getId).toList(), labels.get(second).stream().map(Label::getId).toList());
    assertEquals(Map.of(spaceProject.getId(), Set.of("manager:" + SPACE_GROUP), subProject.getId(), Set.of("root")),
                 daoHandler.getProjectHandler().findManagers(projectIds));
    assertEquals(Map.of(spaceProject.getId(), Set.of("member:" + SPACE_GROUP), subProject.getId(), Set.of("john", "mary")),
                 daoHandler.getProjectHandler().findParticipators(projectIds));
  }

  @Test
  public void aListStillAnswersWhenAGroupedReadFails() {
    createTasks(2);
    CommentService failingComments = mock(CommentService.class);
    when(failingComments.countCommentsByTaskIds(any())).thenThrow(new IllegalStateException("comments"));
    LabelService failingLabels = mock(LabelService.class);
    when(failingLabels.findLabelsByTasks(any(), any())).thenThrow(new IllegalStateException("labels"));

    taskRestService = restService(failingComments, labelService);
    List<TaskEntity> withoutCounts = uncompletedList();
    taskRestService = restService(commentService, failingLabels);
    List<TaskEntity> withoutLabels = uncompletedList();

    assertEquals(Arrays.asList(0L, 0L), withoutCounts.stream().map(TaskEntity::getCommentCount).toList());
    assertEquals(Arrays.asList(2, 2), withoutCounts.stream().map(entity -> entity.getLabels().size()).toList());
    assertEquals(Arrays.asList(2L, 2L), withoutLabels.stream().map(TaskEntity::getCommentCount).toList());
    assertEquals(Arrays.asList(0, 0), withoutLabels.stream().map(entity -> entity.getLabels().size()).toList());
  }

  @Test
  public void aListOfOneTaskAnswersWhatReadingItAloneAnswers() {
    Long taskId = createTasks(1).get(0).getId();
    when(taskSearchConnector.search(any(TaskSearchFilter.class))).thenReturn(List.of(taskId));

    for (String[] viewer : new String[][] { { "root", "manager" }, { "john", "member" } }) {
      login(viewer[0], viewer[1]);
      for (List<TaskEntity> list : Arrays.asList(uncompletedList(), projectList(spaceProject))) {
        assertEquals(1, list.size());
        assertSameAnswer(viewer[0], readOneByOne(taskId, viewer[0]), list.get(0));
      }
      restartRequest();
      List<TaskDto> found = searchStorage.findTasks(searchFilter());
      assertEquals(1, found.size());
      restartRequest();
      assertSameTask(viewer[0], taskStorage.getTaskById(taskId), found.get(0));
    }
    // a last batch of one identifier, after a full one
    List<Long> oneAfterAFullBatch = new ArrayList<>(LongStream.range(1_000_000_000L, 1_000_001_000L).boxed().toList());
    oneAfterAFullBatch.add(taskId);
    assertEquals(Map.of(taskId, 2), daoHandler.getCommentHandler().countCommentsByTaskIds(oneAfterAFullBatch));
  }

  /**
   * Hibernate keeps the SQL translation of a query that compares an identifier
   * with one value, and translates a query that compares it with a list again
   * at each call: a read of one identifier takes the former.
   */
  @Test
  public void aReadOfOneIdentifierIsNotTranslatedAgain() {
    List<Task> tasks = createTasks(2);
    List<Long> taskIds = tasks.stream().map(Task::getId).toList();
    List<Long> projectIds = Arrays.asList(spaceProject.getId(), subProject.getId());

    assertTranslationKept("tasks and their statuses", ids -> daoHandler.getTaskHandler().findTasksByIds(ids), taskIds);
    assertTranslationKept("comment counts", ids -> daoHandler.getCommentHandler().countCommentsByTaskIds(ids), taskIds);
    assertTranslationKept("labels", ids -> daoHandler.getLabelHandler().findLabelsByTaskIds(ids), taskIds);
    assertTranslationKept("managers", ids -> daoHandler.getProjectHandler().findManagers(ids), projectIds);
    assertTranslationKept("participators", ids -> daoHandler.getProjectHandler().findParticipators(ids), projectIds);
  }

  @Test
  public void anEmptyListReadsNothingMore() {
    createTasks(1);
    Project empty = createProject("Empty project", null, Arrays.asList("root"), Arrays.asList("root"));
    CommentService comments = mock(CommentService.class);
    LabelService labels = mock(LabelService.class);
    taskRestService = restService(comments, labels);
    login("nobody", "member");
    assertTrue(uncompletedList().isEmpty());
    login("root", "manager");
    assertTrue(projectList(empty).isEmpty());
    verifyNoInteractions(comments, labels);

    taskRestService = restService(commentService, labelService);
    login("nobody", "member");
    long uncompleted = countStatements(() -> assertTrue(uncompletedList().isEmpty()));
    login("root", "manager");
    long project = countStatements(() -> assertTrue(projectList(empty).isEmpty()));
    assertEquals(EMPTY_LISTS_STATEMENTS, Arrays.asList(uncompleted, project));
  }

  @Test
  public void nothingIsReadForNoTaskNoStatusAndNoLabel() {
    ProjectStorage projectStorage = mock(ProjectStorage.class);
    DAOHandler unused = mock(DAOHandler.class);
    TaskHandler unusedTasks = mock(TaskHandler.class);
    when(unused.getTaskHandler()).thenReturn(unusedTasks);
    TaskStorage storage = new TaskStorageImpl(unused, userService, projectStorage, taskSearchConnector);
    Task personal = new Task();
    personal.setId(1L);
    TaskDto labelless = new TaskDto();
    labelless.setId(1L);

    assertTrue(storage.findTasks(searchFilter()).isEmpty());
    assertTrue(StorageUtil.tasksToDtos(Collections.emptyList(), projectStorage).isEmpty());
    assertNull(StorageUtil.tasksToDtos(Arrays.asList(personal), projectStorage).get(0).getStatus());
    assertTrue(StorageUtil.labelsToDtos(Arrays.asList(labelless),
                                        Collections.emptyMap(),
                                        ConversationState.getCurrent().getIdentity(),
                                        projectStorage)
                          .isEmpty());
    verifyNoInteractions(unused, unusedTasks, projectStorage);
    assertEquals("no query with an empty list of identifiers", 0, countStatements(() -> {
      assertTrue(daoHandler.getTaskHandler().findTasksByIds(Collections.emptyList()).isEmpty());
      assertTrue(daoHandler.getCommentHandler().countCommentsByTaskIds(Collections.emptyList()).isEmpty());
      assertTrue(daoHandler.getLabelHandler().findLabelsByTaskIds(Collections.emptyList()).isEmpty());
      assertTrue(daoHandler.getProjectHandler().findManagers(Collections.emptyList()).isEmpty());
      assertTrue(daoHandler.getProjectHandler().findParticipators(Collections.emptyList()).isEmpty());
    }));
  }

  private TaskRestService restService(CommentService comments, LabelService labels) {
    PortalContainer container = PortalContainer.getInstance();
    return new TaskRestService(container.getComponentInstanceOfType(TaskService.class),
                               comments,
                               projectService,
                               container.getComponentInstanceOfType(StatusService.class),
                               userService,
                               spaceService,
                               labels,
                               mock(FavoriteService.class),
                               mock(IdentityManager.class));
  }

  /** The first identifier, a thousand that name nothing, then the others. */
  private List<Long> aroundMissingOnes(List<Long> ids) {
    List<Long> all = new ArrayList<>(LongStream.range(1_000_000_000L, 1_000_001_000L).boxed().toList());
    all.add(0, ids.get(0));
    all.addAll(ids.subList(1, ids.size()));
    return all;
  }

  private void assertSameAnswer(String message, TaskEntity expected, TaskEntity actual) {
    assertEquals(message, fieldsOf(expected.getStatus()), fieldsOf(actual.getStatus()));
    assertEquals(message,
                 expected.getLabels().stream().map(label -> fieldsOf(label.getProject())).toList(),
                 actual.getLabels().stream().map(label -> fieldsOf(label.getProject())).toList());
    assertSameTask(message, expected.getTask(), actual.getTask());
    expected.setStatus(null);
    actual.setStatus(null);
    assertEquals(message, expected, actual);
  }

  /**
   * Compares the statuses on their fields, then the rest of the tasks without
   * them: a status compares its identifiers by reference.
   */
  private void assertSameTask(String message, TaskDto expected, TaskDto actual) {
    assertEquals(message, fieldsOf(expected.getStatus()), fieldsOf(actual.getStatus()));
    expected.setStatus(null);
    actual.setStatus(null);
    assertEquals(message, expected, actual);
  }

  private List<Object> fieldsOf(StatusDto status) {
    return status == null ? List.of()
                          : Arrays.asList(status.getId(),
                                          status.getName(),
                                          status.getRank(),
                                          status.getTasks(),
                                          fieldsOf(status.getProject()));
  }

  /**
   * The fields of a project and of its ancestors: a project equals another by
   * its identifier alone.
   */
  private List<Object> fieldsOf(ProjectDto project) {
    List<Object> fields = new ArrayList<>();
    for (ProjectDto current = project; current != null; current = current.getParent()) {
      Collections.addAll(fields,
                         current.getId(),
                         current.getName(),
                         current.getDescription(),
                         current.getColor(),
                         current.getDueDate(),
                         current.getLastModifiedDate(),
                         current.getManager(),
                         current.getParticipator());
    }
    return fields;
  }

  private List<Long> measureLists(int tasksCount) {
    List<Long> found = daoHandler.getTaskHandler().findAll().stream().map(Task::getId).toList();
    assertEquals(tasksCount, found.size());
    when(taskSearchConnector.search(any(TaskSearchFilter.class))).thenReturn(found);

    List<Long> counts = new ArrayList<>();
    counts.add(countStatements(() -> assertFalse(uncompletedList().isEmpty())));
    counts.add(countStatements(() -> assertFalse(projectList(spaceProject).isEmpty())));
    counts.add(countStatements(() -> filterByLabel(spaceProject)));
    counts.add(countStatements(() -> assertFalse(searchStorage.findTasks(searchFilter()).isEmpty())));
    return counts;
  }

  private long countStatements(Runnable read) {
    Statistics statistics = restartedStatistics();
    read.run();
    return statistics.getPrepareStatementCount();
  }

  /**
   * Hibernate counts a hit each time it reuses the reading of a query, and one
   * more when it reuses its SQL translation.
   */
  private void assertTranslationKept(String read, Consumer<List<Long>> reader, List<Long> ids) {
    List<Long> one = ids.subList(0, 1);
    reader.accept(one);
    reader.accept(ids);
    long several = planCacheHits(() -> reader.accept(ids));
    assertTrue(read, several > 0);
    assertEquals(read, 2 * several, planCacheHits(() -> reader.accept(one)));
  }

  private long planCacheHits(Runnable read) {
    Statistics statistics = restartedStatistics();
    read.run();
    return statistics.getQueryPlanCacheHitCount();
  }

  /** The statistics of Hibernate, cleared, in a new request. */
  private Statistics restartedStatistics() {
    restartRequest();
    Statistics statistics = PortalContainer.getInstance()
                                           .getComponentInstanceOfType(EntityManagerService.class)
                                           .getEntityManager()
                                           .getEntityManagerFactory()
                                           .unwrap(SessionFactory.class)
                                           .getStatistics();
    statistics.setStatisticsEnabled(true);
    statistics.clear();
    return statistics;
  }

  private void restartRequest() {
    RequestLifeCycle.end();
    RequestLifeCycle.begin(PortalContainer.getInstance());
  }

  private List<TaskEntity> uncompletedList() {
    restartRequest();
    Response response = taskRestService.getTasks("", null, null, null, null, 0, 100, false, false, false);
    return tasksOf(response);
  }

  private List<TaskEntity> projectList(Project project) {
    restartRequest();
    Response response = taskRestService.getTasksByProjectId(project.getId(), 0, 0, false, false, true, null);
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    @SuppressWarnings("unchecked")
    List<TaskEntity> tasks = (List<TaskEntity>) response.getEntity();
    return tasks;
  }

  private void filterByLabel(Project project) {
    Response response = taskRestService.filterTasks(null, project.getId(), null, null, null, null, null, null, false, false,
                                                    null, null, "label", null, null, null, null, 0, 100, false, false,
                                                    null);
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    FiltreTaskList list = (FiltreTaskList) response.getEntity();
    assertTrue(list.getProjectName().stream().map(GroupKey::getName).toList().contains("root label"));
  }

  private List<TaskEntity> tasksOf(Response response) {
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    PaginatedTaskList list = (PaginatedTaskList) response.getEntity();
    @SuppressWarnings("unchecked")
    List<TaskEntity> tasks = (List<TaskEntity>) list.getTasks();
    return tasks;
  }

  private TaskEntity readOneByOne(long taskId, String viewer) {
    restartRequest();
    Identity identity = ConversationState.getCurrent().getIdentity();
    TaskDto task = taskStorage.getTaskById(taskId);
    TaskService taskService = PortalContainer.getInstance().getComponentInstanceOfType(TaskService.class);
    task.setEditable(TaskUtil.hasEditPermission(taskService, task, identity));
    TaskEntity entity = new TaskEntity(task, commentService.countComments(taskId));
    if (task.getStatus() != null) {
      long projectId = task.getStatus().getProject().getId();
      entity.setLabels(labelService.findLabelsByTask(task, projectId, identity, 0, -1));
      if (projectService.getManager(projectId).contains("manager:" + SPACE_GROUP)) {
        Space space = spaceService.getSpaceByGroupId(SPACE_GROUP);
        entity.setSpace(new SpaceEntity(space.getId(),
                                        space.getDisplayName(),
                                        space.getGroupId(),
                                        space.getUrl(),
                                        space.getPrettyName(),
                                        space.getAvatarUrl()));
      }
    }
    return entity;
  }

  private TaskSearchFilter searchFilter() {
    TaskSearchFilter filter = new TaskSearchFilter();
    filter.setUserId("root");
    filter.setTerm("task");
    filter.setLimit(100);
    filter.setPermissions(Arrays.asList("root"));
    return filter;
  }

  private void login(String username, String membershipType) {
    Identity identity = new Identity(username, Arrays.asList(new MembershipEntry(SPACE_GROUP, membershipType)));
    ConversationState.setCurrent(new ConversationState(identity));
  }

  private User newUser(String username) {
    User user = new User();
    user.setUsername(username);
    return user;
  }

  private void createProjects() {
    spaceProject = createProject("Space project",
                                 null,
                                 Arrays.asList("manager:" + SPACE_GROUP),
                                 Arrays.asList("member:" + SPACE_GROUP));
    Project ancestor = createProject("Ancestor", null, Arrays.asList("root"), Arrays.asList("ann"));
    Project parent = createProject("Parent", ancestor, Arrays.asList("root"), Arrays.asList("mary"));
    subProject = createProject("Sub project", parent, Arrays.asList("root"), Arrays.asList("john", "mary"));
    spaceLabels = Arrays.asList(createLabel("root label", "root", spaceProject),
                                createLabel("john label", "john", spaceProject));
    subLabels = Arrays.asList(createLabel("root label", "root", subProject), createLabel("john label", "john", subProject));
  }

  /**
   * Creates tasks of four kinds in turn, each with a status of its own: one of
   * the space project, one of a project two levels under its ancestor, one
   * without status, and one without coworker, watcher, comment nor label. The
   * fifth is without creator.
   */
  private List<Task> createTasks(int number) {
    List<Task> tasks = new ArrayList<>();
    for (int i = 0; i < number; i++) {
      int index = taskNumber++;
      int kind = index % 4;
      Task task = new Task();
      task.setTitle("task " + index);
      task.setDescription("description " + index);
      task.setAssignee("root");
      task.setCreatedBy(index == 4 ? null : index % 8 < 4 ? "root" : "john");
      task.setCreatedTime(new Date());
      if (kind != 2) {
        task.setStatus(createStatus(kind == 1 ? subProject : spaceProject));
      }
      if (kind != 3) {
        task.setCoworker(new HashSet<>(Arrays.asList("john", "mary")));
        task.setWatcher(new HashSet<>(Arrays.asList("mary", "root")));
      }
      task = daoHandler.getTaskHandler().create(task);
      tasks.add(task);
      if (kind != 3) {
        Comment comment = createComment(task, "john", null);
        createComment(task, "mary", null);
        createComment(task, "root", comment);
        for (Label label : kind == 1 ? subLabels : spaceLabels) {
          daoHandler.getLabelTaskMappingHandler().create(new LabelTaskMapping(label, task));
        }
        // a label of another project than the task's
        daoHandler.getLabelTaskMappingHandler()
                  .create(new LabelTaskMapping(kind == 1 ? spaceLabels.get(0) : subLabels.get(0), task));
      }
    }
    restartRequest();
    return tasks;
  }

  private Project createProject(String name, Project parent, List<String> managers, List<String> participators) {
    Project project = new Project();
    project.setName(name);
    project.setParent(parent);
    project.setManager(new HashSet<>(managers));
    project.setParticipator(new HashSet<>(participators));
    project.setLastModifiedDate(System.currentTimeMillis());
    return daoHandler.getProjectHandler().create(project);
  }

  private Status createStatus(Project project) {
    Status status = new Status();
    status.setName("To do");
    status.setRank(1);
    status.setProject(project);
    return daoHandler.getStatusHandler().create(status);
  }

  private Label createLabel(String name, String username, Project project) {
    return daoHandler.getLabelHandler().create(new Label(name, username, project));
  }

  private Comment createComment(Task task, String author, Comment parent) {
    Comment comment = new Comment();
    comment.setTask(task);
    comment.setAuthor(author);
    comment.setComment("comment");
    comment.setCreatedTime(new Date());
    if (parent != null) {
      comment.setParentComment(parent);
    }
    return daoHandler.getCommentHandler().create(comment);
  }

}
