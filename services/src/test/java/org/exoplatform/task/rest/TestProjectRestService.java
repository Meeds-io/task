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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.ws.rs.core.Response;
import javax.ws.rs.ext.RuntimeDelegate;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.commons.utils.ListAccess;
import org.exoplatform.services.rest.impl.RuntimeDelegateImpl;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;
import org.exoplatform.services.security.MembershipEntry;
import org.exoplatform.social.core.identity.provider.OrganizationIdentityProvider;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.metadata.favorite.FavoriteService;
import org.exoplatform.social.metadata.model.MetadataItem;
import org.exoplatform.social.core.space.SpaceUtils;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;
import org.exoplatform.task.TestUtils;
import org.exoplatform.task.dao.OrderBy;
import org.exoplatform.task.dao.ProjectQuery;
import org.exoplatform.task.dao.condition.AggregateCondition;
import org.exoplatform.task.dao.condition.Condition;
import org.exoplatform.task.dao.condition.Conditions;
import org.exoplatform.task.dao.condition.SingleCondition;
import org.exoplatform.task.dto.ProjectDto;
import org.exoplatform.task.dto.StatusDto;
import org.exoplatform.task.dto.TaskDto;
import org.exoplatform.task.model.User;
import org.exoplatform.task.rest.model.PaginatedTaskList;
import org.exoplatform.task.service.CommentService;
import org.exoplatform.task.service.LabelService;
import org.exoplatform.task.service.ProjectService;
import org.exoplatform.task.service.StatusService;
import org.exoplatform.task.service.TaskService;
import org.exoplatform.task.service.UserService;
import org.exoplatform.task.storage.ProjectStorage;
import org.exoplatform.task.storage.StatusStorage;
import org.mockito.ArgumentCaptor;

@RunWith(MockitoJUnitRunner.class)
public class TestProjectRestService {
  private static final long PROJECT_ID = 11L;

  /** The group /spaces/s written with an accent, with a combining mark, with wide letters and with a sharp s. */
  private static final List<String> GROUPS_OF_SPACE_S_WRITTEN_IN_OTHER_FORMS = List.of("/spac\u00e9s/s",
                                                                                       "/spaces\u0301/s",
                                                                                       "/\uff53\uff50\uff41\uff43\uff45\uff53/s",
                                                                                       "/\u00dfpaces/s",
                                                                                       "/\u1e9epaces/s");

  @Mock
  TaskService    taskService;

  @Mock
  ProjectService projectService;

  @Mock
  ProjectStorage projectStorage;

  @Mock
  StatusService  statusService;

  @Mock
  StatusStorage  statusStorage;

  @Mock
  UserService    userService;

  @Mock
  SpaceService   spaceService;

  @Mock
  CommentService commentService;

  @Mock
  LabelService   labelService;

  @Mock
  IdentityManager identityManager;

  @Mock
  FavoriteService favoriteService;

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
    Response response = taskRestService.getTasks("overdue", null, null, null, null, 0, 20, false, false);
    Response response1 = taskRestService.getTasks("incoming", null, null, null, null, 0, 20, false, false);
    Response response2 = taskRestService.getTasks("", null, null, null, null, 0, 20, false, false);
    Response response3 = taskRestService.getTasks("whatever", "searchTerm", null, null, null, 0, 20, true, false);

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
    // JSONObject tasks3JsonObject = (JSONObject) response3.getEntity();
    // assertNotNull(tasks3JsonObject);
    // assertTrue(tasks3JsonObject.has("size"));
    // assertTrue(tasks3JsonObject.has("tasks"));
    // JSONArray tasks3 = (JSONArray) tasks3JsonObject.get("tasks");
    // assertNotNull(tasks3);
    // assertEquals(1, tasks3.length());
    // Long tasks3Size = (Long) tasks3JsonObject.get("size");
    // assertEquals(1L, tasks3Size.longValue());
  }

  @Test
  public void testGetProjects() throws Exception {
    // Given
    ProjectRestService projectRestService = new ProjectRestService(taskService,
                                                                   commentService,
                                                                   projectService,
                                                                   statusService,
                                                                   userService,
                                                                   spaceService,
                                                                   labelService,
                                                                   identityManager,
                                                                   favoriteService);
    Identity root = new Identity("root");
    ConversationState.setCurrent(new ConversationState(root));

    ProjectDto project1 = new ProjectDto();
    project1.setName("project1");
    project1.setManager(java.util.Collections.singleton("root"));
    projectService.createProject(project1);
    ProjectDto project2 = new ProjectDto();
    project2.setName("project2");
    project2.setManager(java.util.Collections.singleton("root"));
    projectService.createProject(project2);
    ProjectDto project3 = new ProjectDto();
    project3.setName("project3");
    projectService.createProject(project3);

    // When
    Response response = projectRestService.getProjects(null,"", "ALL", -1, -1,false, false);

    // Then
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    assertNotNull(response.getEntity());

    // get projects by space name
    Space space = new Space();
    space.setDisplayName("space1");
    space.setPrettyName("space1");
    space.setGroupId(SpaceUtils.SPACE_GROUP + "/" + space.getPrettyName());
    when(spaceService.getSpaceByPrettyName("space1")).thenReturn(space);
    ConversationState.setCurrent(new ConversationState(new Identity("root",
                                                                    Arrays.asList(new MembershipEntry("/spaces/space1",
                                                                                                      "manager"),
                                                                                  new MembershipEntry("/spaces/space1",
                                                                                                      "member")))));

    List<ProjectDto> projects = Arrays.asList(project1, project2);

    when(projectService.findProjects(any(ProjectQuery.class), anyInt(), anyInt())).thenReturn(projects);
    when(projectService.countProjects(any(ProjectQuery.class))).thenReturn(2);

    // When
    response = projectRestService.getProjects("", "space1", "ALL", -1, -1, false, false);

    // Then
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    assertNotNull(response.getEntity());
    JSONObject jsonObject = new JSONObject(response.getEntity().toString());
    int projectNumber = jsonObject.getInt("projectNumber");
    assertEquals(2, projectNumber);
  }

  /**
   * With cardParam, each project the user may view carries its statuses with
   * their open tasks, read for all of them at once, and its space; a project the
   * user may not view is neither listed nor read. Without it the answer carries
   * none of this and reads none of it.
   */
  @Test
  public void testGetProjectsWithAndWithoutWhatTheCardShows() throws Exception {
    ProjectRestService projectRestService = projectRestService();
    Identity john = new Identity("john", Arrays.asList(new MembershipEntry("/spaces/team", "member"),
                                                       new MembershipEntry("/spaces/secret", "member")));
    ConversationState.setCurrent(new ConversationState(john));
    ProjectDto teamProject = givenListedProject(1L, "member:/spaces/team");
    ProjectDto secretProject = givenListedProject(2L, "member:/spaces/secret");
    ProjectDto refusedProject = givenListedProject(3L, "member:/spaces/other");
    when(projectService.findProjects(any(ProjectQuery.class), anyInt(), anyInt()))
                                                                                  .thenReturn(Arrays.asList(teamProject,
                                                                                                            secretProject,
                                                                                                            refusedProject));
    Space team = givenListedSpace("/spaces/team", "7", Space.PRIVATE, true);
    team.setMembers(new String[] { "john", "mary", "john" });
    team.setDescription("Team &amp; friends");
    givenListedSpace("/spaces/secret", "8", Space.HIDDEN, false);

    Response response = projectRestService.getProjects("", null, "ALL", 0, 20, false, false);

    JSONArray projects = new JSONObject(response.getEntity().toString()).getJSONArray("projects");
    assertEquals(2, projects.length());
    assertFalse(projects.getJSONObject(0).has("statistics"));
    assertFalse(projects.getJSONObject(0).has("spaceCard"));
    verify(statusService, never()).getStatusesByProjectIds(anyList());
    verify(taskService, never()).countTaskStatusByProjects(anyList());
    verify(spaceService, never()).canViewSpace(any(Space.class), eq("john"));
    verify(favoriteService, never()).getFavoriteItemsByCreatorAndType(eq("space"), anyLong(), anyLong(), anyLong());

    org.exoplatform.social.core.identity.model.Identity userIdentity =
                                                                     new org.exoplatform.social.core.identity.model.Identity("5");
    when(identityManager.getOrCreateUserIdentity("john")).thenReturn(userIdentity);
    MetadataItem favoriteSpace = new MetadataItem();
    favoriteSpace.setObjectId("7");
    when(favoriteService.getFavoriteItemsByCreatorAndType("project", 5L, 0, -1)).thenReturn(Collections.emptyList());
    when(favoriteService.getFavoriteItemsByCreatorAndType("space", 5L, 0, -1)).thenReturn(List.of(favoriteSpace));
    when(statusService.getStatusesByProjectIds(List.of(1L, 2L))).thenReturn(Map.of(1L,
                                                                                   Arrays.asList(newStatus("To do", 0),
                                                                                                 newStatus("Done", 1),
                                                                                                 newStatus("Empty", 2),
                                                                                                 newStatus("Done", 3))));
    when(taskService.countTaskStatusByProjects(List.of(1L, 2L))).thenReturn(Arrays.asList(new Object[] { 1L, "To do", 2L },
                                                                                          new Object[] { 1L, "Done", 3L }));

    response = projectRestService.getProjects("", null, "ALL", 0, 20, false, true);

    projects = new JSONObject(response.getEntity().toString()).getJSONArray("projects");
    assertEquals(2, projects.length());
    JSONObject statistics = projects.getJSONObject(0).getJSONObject("statistics");
    assertEquals(5, statistics.getInt("totalNumberTasks"));
    JSONArray statusStats = statistics.getJSONArray("statusStats");
    List<String> stats = new ArrayList<>();
    for (int i = 0; i < statusStats.length(); i++) {
      JSONObject stat = statusStats.getJSONObject(i);
      stats.add(stat.getString("name") + ":" + stat.getInt("rank") + ":" + stat.getInt("value"));
    }
    assertEquals(List.of("To do:0:2", "Done:3:3", "Empty:2:0"), stats);
    JSONObject emptyStatistics = projects.getJSONObject(1).getJSONObject("statistics");
    assertEquals(0, emptyStatistics.getInt("totalNumberTasks"));
    assertEquals(0, emptyStatistics.getJSONArray("statusStats").length());

    JSONObject spaceCard = projects.getJSONObject(0).getJSONObject("spaceCard");
    assertEquals("7", spaceCard.getString("id"));
    assertEquals("Team & friends", spaceCard.getString("description"));
    assertEquals(2, spaceCard.getInt("membersCount"));
    assertTrue(spaceCard.getBoolean("isMember"));
    assertFalse(spaceCard.getBoolean("canEdit"));
    assertEquals("true", spaceCard.getString("isFavorite"));
    assertFalse("a hidden space the user may not view is left out", projects.getJSONObject(1).has("spaceCard"));
  }

  /**
   * A space the user may not view but that is not hidden is drawn with its
   * general fields only, without any of the user's rights on it.
   */
  @Test
  public void testGetProjectsGivesNoRightsOnAPrivateSpaceTheUserMayNotView() throws Exception {
    Space space = givenListedSpace("/spaces/closed", "7", Space.PRIVATE, false);

    JSONObject spaceCard = listedProject("member:/spaces/closed").getJSONObject("spaceCard");

    assertEquals("7", spaceCard.getString("id"));
    assertEquals(space.getDisplayName(), spaceCard.getString("displayName"));
    assertEquals(space.getGroupId(), spaceCard.getString("groupId"));
    assertEquals(Space.PRIVATE, spaceCard.getString("visibility"));
    assertEquals(1, spaceCard.getInt("membersCount"));
    assertFalse(spaceCard.has("isMember"));
    assertFalse(spaceCard.has("canEdit"));
    assertFalse(spaceCard.has("canRedactOnSpace"));
    assertFalse(spaceCard.has("isFavorite"));
  }

  @Test
  public void testGetProjectsGivesAHiddenSpaceToItsMember() throws Exception {
    givenListedSpace("/spaces/secret", "7", Space.HIDDEN, true);

    JSONObject spaceCard = listedProject("member:/spaces/secret").getJSONObject("spaceCard");

    assertEquals("7", spaceCard.getString("id"));
    assertTrue(spaceCard.getBoolean("isMember"));
  }

  /**
   * Each right is the space service's own answer: a user may view a space
   * without being a member, and manage it without writing in it, or the other
   * way round.
   */
  @Test
  public void testGetProjectsGivesEachRightOnASpaceViewedByANonMember() throws Exception {
    Space space = givenListedSpace("/spaces/open", "7", Space.PRIVATE, true);
    when(spaceService.isMember(space, "john")).thenReturn(false);
    when(spaceService.canManageSpace(space, "john")).thenReturn(true);
    when(spaceService.canRedactOnSpace(eq(space), any(Identity.class))).thenReturn(false);

    JSONObject spaceCard = listedProject("member:/spaces/open").getJSONObject("spaceCard");

    assertFalse(spaceCard.getBoolean("isMember"));
    assertTrue(spaceCard.getBoolean("canEdit"));
    assertFalse(spaceCard.getBoolean("canRedactOnSpace"));
    assertEquals("false", spaceCard.getString("isFavorite"));
  }

  /** The project's space is deleted between the read of its details and the read of its card. */
  @Test
  public void testGetProjectsGivesNoSpaceCardForASpaceDeletedMeanwhile() throws Exception {
    givenListedSpace("/spaces/gone", "7", Space.PRIVATE, true);
    when(spaceService.getSpaceById("7")).thenReturn(null);

    JSONObject project = listedProject("member:/spaces/gone");

    assertTrue(project.has("statistics"));
    assertFalse(project.has("spaceCard"));
  }

  @Test
  public void testGetProjectsGivesNoSpaceCardToAProjectWithoutSpace() throws Exception {
    JSONObject project = listedProject("john");

    assertTrue(project.has("statistics"));
    assertFalse(project.has("spaceCard"));
  }

  /**
   * The manager of a listed project is given as enabled and deleted as their
   * social identity says.
   */
  @Test
  public void testGetProjectsGivesWhetherAManagerIsEnabledOrDeleted() throws Exception {
    try (MockedStatic<CommonsUtils> commonsUtils = mockStatic(CommonsUtils.class)) {
      commonsUtils.when(() -> CommonsUtils.getService(IdentityManager.class)).thenReturn(identityManager);
      givenManagerIdentity("enabled", true, false);
      givenManagerIdentity("disabled", false, false);
      givenManagerIdentity("deleted", false, true);
      ProjectRestService projectRestService = projectRestService();
      ConversationState.setCurrent(new ConversationState(new Identity("enabled")));
      ProjectDto project = givenListedProject(1L, "enabled");
      project.setManager(new HashSet<>(Arrays.asList("enabled", "disabled", "deleted")));
      when(projectService.getManager(1L)).thenReturn(new HashSet<>(project.getManager()));
      when(projectService.findProjects(any(ProjectQuery.class), anyInt(), anyInt())).thenReturn(List.of(project));

      Response response = projectRestService.getProjects("", null, "ALL", 0, 20, false, false);

      JSONArray managers = new JSONObject(response.getEntity().toString()).getJSONArray("projects")
                                                                          .getJSONObject(0)
                                                                          .getJSONArray("managerIdentities");
      Map<String, String> flags = new HashMap<>();
      for (int i = 0; i < managers.length(); i++) {
        JSONObject manager = managers.getJSONObject(i);
        flags.put(manager.getString("username"), manager.getBoolean("enable") + ":" + manager.getBoolean("deleted"));
      }
      assertEquals(Map.of("enabled", "true:false", "disabled", "false:false", "deleted", "false:true"), flags);
    }
  }

  private void givenManagerIdentity(String username, boolean enable, boolean deleted) {
    org.exoplatform.social.core.identity.model.Identity identity =
                                                                 new org.exoplatform.social.core.identity.model.Identity(username);
    identity.setRemoteId(username);
    identity.setEnable(enable);
    identity.setDeleted(deleted);
    when(identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, username)).thenReturn(identity);
  }

  /** The only project of a list asked with what its card shows. */
  private JSONObject listedProject(String membership) throws Exception {
    ProjectRestService projectRestService = projectRestService();
    ConversationState.setCurrent(new ConversationState(new Identity("john",
                                                                    Arrays.asList(new MembershipEntry("/spaces/closed", "member"),
                                                                                  new MembershipEntry("/spaces/secret", "member"),
                                                                                  new MembershipEntry("/spaces/open", "member"),
                                                                                  new MembershipEntry("/spaces/gone",
                                                                                                      "member")))));
    ProjectDto project = givenListedProject(1L, membership);
    when(projectService.findProjects(any(ProjectQuery.class), anyInt(), anyInt())).thenReturn(List.of(project));

    Response response = projectRestService.getProjects("", null, "ALL", 0, 20, false, true);

    return new JSONObject(response.getEntity().toString()).getJSONArray("projects").getJSONObject(0);
  }

  private ProjectDto givenListedProject(long id, String membership) {
    ProjectDto project = new ProjectDto();
    project.setId(id);
    project.setName("project" + id);
    project.setManager(new HashSet<>(Arrays.asList(membership)));
    lenient().when(projectService.getManager(id)).thenReturn(new HashSet<>(Arrays.asList(membership)));
    return project;
  }

  private Space givenListedSpace(String groupId, String id, String visibility, boolean canView) {
    Space space = new Space();
    space.setId(Long.parseLong(id));
    space.setGroupId(groupId);
    space.setPrettyName(groupId.substring(groupId.lastIndexOf('/') + 1));
    space.setDisplayName(space.getPrettyName());
    space.setVisibility(visibility);
    space.setMembers(new String[] { "john" });
    space.setManagers(new String[0]);
    lenient().when(spaceService.getSpaceByGroupId(groupId)).thenReturn(space);
    lenient().when(spaceService.getSpaceById(id)).thenReturn(space);
    lenient().when(spaceService.canViewSpace(space, "john")).thenReturn(canView);
    lenient().when(spaceService.isMember(space, "john")).thenReturn(canView);
    return space;
  }

  private StatusDto newStatus(String name, int rank) {
    StatusDto status = new StatusDto();
    status.setName(name);
    status.setRank(rank);
    return status;
  }

  /**
   * The list outside a space selects, with the memberships the user holds, only
   * the projects naming the user by id that still grant a right, and its
   * total is the query's: the page and the total stay consistent for a user who
   * left a space. Mutant: the user's id left among the memberships, or the
   * space project among the selected projects.
   */
  @Test
  public void testGetProjectsSelectsTheProjectsNamingTheUserOnlyWhileTheyKeepTheRight() throws Exception {
    ProjectRestService projectRestService = new ProjectRestService(taskService,
                                                                   commentService,
                                                                   projectService,
                                                                   statusService,
                                                                   userService,
                                                                   spaceService,
                                                                   labelService,
                                                                   identityManager,
                                                                   favoriteService);
    Identity john = new Identity("john", Arrays.asList(new MembershipEntry("/platform/users", "member")));
    ConversationState.setCurrent(new ConversationState(john));
    ProjectDto spaceProject = new ProjectDto();
    spaceProject.setId(1);
    spaceProject.setManager(new HashSet<>(Arrays.asList("john", "manager:/spaces/team")));
    ProjectDto keptProject = new ProjectDto();
    keptProject.setId(2);
    keptProject.setParticipator(new HashSet<>(Arrays.asList("john")));
    when(projectService.findProjects(any(ProjectQuery.class), eq(0), eq(-1))).thenReturn(Arrays.asList(spaceProject, keptProject));
    ArgumentCaptor<ProjectQuery> query = ArgumentCaptor.forClass(ProjectQuery.class);
    when(projectService.findProjects(query.capture(), eq(0), eq(20))).thenReturn(new ArrayList<>());
    when(projectService.countProjects(any(ProjectQuery.class))).thenReturn(25);

    Response response = projectRestService.getProjects("", null, "ALL", 0, 20, false, false);

    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    assertEquals(25, new JSONObject(response.getEntity().toString()).getInt("projectNumber"));
    Condition condition = query.getAllValues().get(query.getAllValues().size() - 1).getCondition();
    assertEquals(Arrays.asList(2L), valuesOf(condition, Conditions.ID));
    assertTrue(valuesOf(condition, Conditions.MANAGER).contains("member:/platform/users"));
    assertFalse("the user's id is not a membership", valuesOf(condition, Conditions.MANAGER).contains("john"));
    assertFalse(valuesOf(condition, Conditions.PARTICIPATOR).contains("john"));
  }

  /**
   * The "Managed" filter selects, in the query, the projects naming the user as
   * manager that still grant a right: the page is full whenever more projects
   * follow, and the total is the query's. Mutant: the user's id left as manager
   * of the query.
   */
  @Test
  public void testGetManagedProjectsSelectsTheProjectsNamingTheUserOnlyWhileTheyKeepTheRight() throws Exception {
    ProjectRestService projectRestService = projectRestService();
    Identity john = new Identity("john", Arrays.asList(new MembershipEntry("/platform/users", "member")));
    ConversationState.setCurrent(new ConversationState(john));
    ProjectDto spaceProject = new ProjectDto();
    spaceProject.setId(1);
    spaceProject.setManager(new HashSet<>(Arrays.asList("john", "manager:/spaces/team")));
    ProjectDto keptProject = new ProjectDto();
    keptProject.setId(2);
    keptProject.setManager(new HashSet<>(Arrays.asList("john")));
    ProjectDto participantOnlyProject = new ProjectDto();
    participantOnlyProject.setId(3);
    participantOnlyProject.setParticipator(new HashSet<>(Arrays.asList("john")));
    // the lookup answers by its own condition: the participant-only project comes back only when the lookup is not manager-only
    when(projectService.findProjects(any(ProjectQuery.class), eq(0), eq(-1))).thenAnswer(invocation -> {
      Condition lookup = ((ProjectQuery) invocation.getArgument(0)).getCondition();
      boolean managerOnly = valuesOf(lookup, Conditions.MANAGER).contains("john") && valuesOf(lookup, Conditions.PARTICIPATOR).isEmpty();
      return managerOnly ? Arrays.asList(spaceProject, keptProject) : Arrays.asList(spaceProject, keptProject, participantOnlyProject);
    });
    ArgumentCaptor<ProjectQuery> query = ArgumentCaptor.forClass(ProjectQuery.class);
    when(projectService.findProjects(query.capture(), eq(0), eq(20))).thenReturn(new ArrayList<>());
    when(projectService.countProjects(any(ProjectQuery.class))).thenReturn(25);

    Response response = projectRestService.getProjects("", null, "MANAGED", 0, 20, false, false);

    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    assertEquals(25, new JSONObject(response.getEntity().toString()).getInt("projectNumber"));
    Condition condition = query.getAllValues().get(query.getAllValues().size() - 1).getCondition();
    assertEquals("a project naming the user only as participant is not selected", Arrays.asList(2L), valuesOf(condition, Conditions.ID));
    assertFalse("the user's id is not a manager of the query", valuesOf(condition, Conditions.MANAGER).contains("john"));
    assertTrue(valuesOf(condition, Conditions.PARTICIPATOR).isEmpty());
  }

  /**
   * The "With tasks" filter selects the user's memberships without the user's
   * id, and the projects naming the user by id that still grant a right, for
   * both the page and the total. Mutant: the user's id left among the
   * memberships, or the identifiers not passed.
   */
  @Test
  @SuppressWarnings("unchecked")
  public void testGetProjectsWithTasksSelectsTheProjectsNamingTheUserOnlyWhileTheyKeepTheRight() throws Exception {
    ProjectRestService projectRestService = projectRestService();
    Identity john = new Identity("john", Arrays.asList(new MembershipEntry("/platform/users", "member")));
    ConversationState.setCurrent(new ConversationState(john));
    ProjectDto spaceProject = new ProjectDto();
    spaceProject.setId(1);
    spaceProject.setManager(new HashSet<>(Arrays.asList("john", "manager:/spaces/team")));
    ProjectDto keptProject = new ProjectDto();
    keptProject.setId(2);
    keptProject.setParticipator(new HashSet<>(Arrays.asList("john")));
    when(projectService.findProjects(any(ProjectQuery.class), eq(0), eq(-1))).thenReturn(Arrays.asList(spaceProject, keptProject));
    ArgumentCaptor<List<String>> pageMemberships = ArgumentCaptor.forClass(List.class);
    ArgumentCaptor<List<Long>> pageIds = ArgumentCaptor.forClass(List.class);
    when(projectService.findNotEmptyProjects(pageMemberships.capture(), pageIds.capture(), eq(""), eq(0), eq(20))).thenReturn(new ArrayList<>());
    ArgumentCaptor<List<String>> totalMemberships = ArgumentCaptor.forClass(List.class);
    ArgumentCaptor<List<Long>> totalIds = ArgumentCaptor.forClass(List.class);
    when(projectService.countNotEmptyProjects(totalMemberships.capture(), totalIds.capture(), eq(""))).thenReturn(25);

    Response response = projectRestService.getProjects("", null, "WITH_TASKS", 0, 20, false, false);

    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    assertEquals(25, new JSONObject(response.getEntity().toString()).getInt("projectNumber"));
    assertEquals(Arrays.asList(2L), pageIds.getValue());
    assertEquals(Arrays.asList(2L), totalIds.getValue());
    assertTrue(pageMemberships.getValue().contains("member:/platform/users"));
    assertFalse("the user's id is not a membership", pageMemberships.getValue().contains("john"));
    assertFalse("the user's id is not a membership", totalMemberships.getValue().contains("john"));
  }

  private ProjectRestService projectRestService() {
    return new ProjectRestService(taskService,
                                  commentService,
                                  projectService,
                                  statusService,
                                  userService,
                                  spaceService,
                                  labelService,
                                  identityManager,
                                  favoriteService);
  }

  private static List<Object> valuesOf(Condition condition, String field) {
    List<Object> values = new ArrayList<>();
    if (condition instanceof AggregateCondition aggregate) {
      for (Condition child : aggregate.getConditions()) {
        values.addAll(valuesOf(child, field));
      }
    } else if (condition instanceof SingleCondition<?> single && field.equals(single.getField())) {
      if (single.getValue() instanceof Collection<?> collection) {
        values.addAll(collection);
      } else {
        values.add(single.getValue());
      }
    }
    return values;
  }

  @Test
  public void testGetProjectsOfASpaceMatchesTheSpaceMembershipsAndTheUsers() throws Exception {
    ProjectRestService projectRestService = new ProjectRestService(taskService,
                                                                   commentService,
                                                                   projectService,
                                                                   statusService,
                                                                   userService,
                                                                   spaceService,
                                                                   labelService,
                                                                   identityManager,
                                                                   favoriteService);
    Space space = new Space();
    space.setPrettyName("space1");
    space.setGroupId(SpaceUtils.SPACE_GROUP + "/space1");
    when(spaceService.getSpaceByPrettyName("space1")).thenReturn(space);
    ConversationState.setCurrent(new ConversationState(new Identity("mary",
                                                                    Arrays.asList(new MembershipEntry("/spaces/space1",
                                                                                                      "member")))));
    when(projectService.countProjects(any(ProjectQuery.class))).thenReturn(1);

    Response response = projectRestService.getProjects("pro", "space1", "ALL", 0, 10, false, false);

    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    assertEquals(1, new JSONObject(response.getEntity().toString()).getInt("projectNumber"));
    ArgumentCaptor<ProjectQuery> listQuery = ArgumentCaptor.forClass(ProjectQuery.class);
    ArgumentCaptor<ProjectQuery> countQuery = ArgumentCaptor.forClass(ProjectQuery.class);
    verify(projectService).findProjects(listQuery.capture(), eq(0), eq(10));
    verify(projectService).countProjects(countQuery.capture());
    // the total is counted by the list's own query
    assertSame(listQuery.getValue(), countQuery.getValue());
    // the space's projects, and among them those the user's memberships match
    assertEquals(Arrays.asList(new HashSet<>(Arrays.asList("manager:/spaces/space1", "member:/spaces/space1")),
                               new HashSet<>(Arrays.asList("*:/spaces/space1", "member:/spaces/space1"))),
                 inConditions(listQuery.getValue().getCondition()));
    assertEquals(new HashSet<>(Arrays.asList("%pro%")), conditionValues(listQuery.getValue().getCondition(), SingleCondition.LIKE));
  }

  /**
   * In a space's listing too, a project of the space naming the user is
   * selected by its id while the user is still a member of the space. Mutant:
   * no project id passed in the space branch.
   */
  @Test
  public void testGetProjectsOfASpaceSelectsTheProjectsNamingTheUserWhileTheyKeepTheRight() throws Exception {
    ProjectRestService projectRestService = new ProjectRestService(taskService,
                                                                   commentService,
                                                                   projectService,
                                                                   statusService,
                                                                   userService,
                                                                   spaceService,
                                                                   labelService,
                                                                   identityManager,
                                                                   favoriteService);
    Space space = new Space();
    space.setPrettyName("space1");
    space.setGroupId(SpaceUtils.SPACE_GROUP + "/space1");
    when(spaceService.getSpaceByPrettyName("space1")).thenReturn(space);
    ConversationState.setCurrent(new ConversationState(new Identity("mary",
                                                                    Arrays.asList(new MembershipEntry("/spaces/space1",
                                                                                                      "member")))));
    ProjectDto namedProject = new ProjectDto();
    namedProject.setId(7);
    namedProject.setManager(new HashSet<>(Arrays.asList("manager:/spaces/space1")));
    namedProject.setParticipator(new HashSet<>(Arrays.asList("mary")));
    when(projectService.findProjects(any(ProjectQuery.class), eq(0), eq(-1))).thenReturn(Arrays.asList(namedProject));
    ArgumentCaptor<ProjectQuery> query = ArgumentCaptor.forClass(ProjectQuery.class);
    when(projectService.findProjects(query.capture(), eq(0), eq(10))).thenReturn(new ArrayList<>());

    Response response = projectRestService.getProjects("", "space1", "ALL", 0, 10, false, false);

    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    Condition condition = query.getAllValues().get(query.getAllValues().size() - 1).getCondition();
    assertEquals(Arrays.asList(7L), valuesOf(condition, Conditions.ID));
    assertFalse(valuesOf(condition, Conditions.PARTICIPATOR).contains("mary"));
  }

  @Test
  public void testGetProjectsOfASpaceMatchesAMembershipOfAnyType() throws Exception {
    ProjectRestService projectRestService = new ProjectRestService(taskService,
                                                                   commentService,
                                                                   projectService,
                                                                   statusService,
                                                                   userService,
                                                                   spaceService,
                                                                   labelService,
                                                                   identityManager,
                                                                   favoriteService);
    Space space = new Space();
    space.setPrettyName("space1");
    space.setGroupId(SpaceUtils.SPACE_GROUP + "/space1");
    when(spaceService.getSpaceByPrettyName("space1")).thenReturn(space);
    ConversationState.setCurrent(new ConversationState(new Identity("mary",
                                                                    Arrays.asList(new MembershipEntry("/spaces/space1")))));

    projectRestService.getProjects("", "space1", "ALL", 0, 10, false, false);

    ArgumentCaptor<ProjectQuery> listQuery = ArgumentCaptor.forClass(ProjectQuery.class);
    verify(projectService).findProjects(listQuery.capture(), eq(0), eq(10));
    assertEquals(Arrays.asList(new HashSet<>(Arrays.asList("manager:/spaces/space1", "member:/spaces/space1")),
                               new HashSet<>(Arrays.asList("*:/spaces/space1",
                                                           "manager:/spaces/space1",
                                                           "member:/spaces/space1"))),
                 inConditions(listQuery.getValue().getCondition()));
  }

  @Test
  public void testGetProjectsOfASpaceTheUserIsNotPartOfDoesNotMatchTheProjectsNamingTheUser() throws Exception {
    ProjectRestService projectRestService = new ProjectRestService(taskService,
                                                                   commentService,
                                                                   projectService,
                                                                   statusService,
                                                                   userService,
                                                                   spaceService,
                                                                   labelService,
                                                                   identityManager,
                                                                   favoriteService);
    Space space = new Space();
    space.setPrettyName("space1");
    space.setGroupId(SpaceUtils.SPACE_GROUP + "/space1");
    when(spaceService.getSpaceByPrettyName("space1")).thenReturn(space);
    ConversationState.setCurrent(new ConversationState(new Identity("mary",
                                                                    Arrays.asList(new MembershipEntry("/spaces/other",
                                                                                                      "member")))));

    projectRestService.getProjects("pro", "space1", "ALL", 0, 10, false, false);

    ArgumentCaptor<ProjectQuery> listQuery = ArgumentCaptor.forClass(ProjectQuery.class);
    verify(projectService).findProjects(listQuery.capture(), eq(0), eq(10));
    // a project naming the user grants no right outside the user's spaces: the
    // user's id is not one of the values the projects of the space are matched with
    assertEquals(Arrays.asList(new HashSet<>(Arrays.asList("manager:/spaces/space1", "member:/spaces/space1")),
                               new HashSet<>(Arrays.asList("*:/spaces/other", "member:/spaces/other"))),
                 inConditions(listQuery.getValue().getCondition()));
  }

  @Test
  public void testGetProjectsOfAnUnknownSpaceGivesNothing() throws Exception {
    ProjectRestService projectRestService = new ProjectRestService(taskService,
                                                                   commentService,
                                                                   projectService,
                                                                   statusService,
                                                                   userService,
                                                                   spaceService,
                                                                   labelService,
                                                                   identityManager,
                                                                   favoriteService);
    ConversationState.setCurrent(new ConversationState(new Identity("mary", Arrays.asList())));

    Response response = projectRestService.getProjects("pro", "unknown", "ALL", 0, 10, false, false);

    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    JSONObject result = new JSONObject(response.getEntity().toString());
    assertEquals(0, result.getInt("projectNumber"));
    assertEquals(0, result.getJSONArray("projects").length());
    verify(projectService, never()).findProjects(any(ProjectQuery.class), anyInt(), anyInt());
    verify(projectService, never()).countProjects(any(ProjectQuery.class));
  }

  // the distinct value sets the IN conditions of a query test, in order: one per condition ANDed
  private static List<Set<String>> inConditions(Condition condition) {
    List<Set<String>> sets = new ArrayList<>();
    if (condition instanceof AggregateCondition aggregate) {
      aggregate.getConditions().forEach(child -> inConditions(child).stream().filter(s -> !sets.contains(s)).forEach(sets::add));
    } else if (condition instanceof SingleCondition<?> single && SingleCondition.IN.equals(single.getType())
               && single.getValue() instanceof Collection<?> collection) {
      Set<String> values = new HashSet<>();
      collection.forEach(value -> values.add(String.valueOf(value)));
      if (!sets.contains(values)) {
        sets.add(values);
      }
    }
    return sets;
  }

  // the values a query's conditions of the given type test, at any depth
  private static Set<String> conditionValues(Condition condition, String type) {
    Set<String> values = new HashSet<>();
    if (condition instanceof AggregateCondition aggregate) {
      aggregate.getConditions().forEach(child -> values.addAll(conditionValues(child, type)));
    } else if (condition instanceof SingleCondition<?> single && type.equals(single.getType())) {
      if (single.getValue() instanceof Collection<?> collection) {
        collection.forEach(value -> values.add(String.valueOf(value)));
      } else {
        values.add(String.valueOf(single.getValue()));
      }
    }
    return values;
  }

  @Test
  public void testGetDefaultStatusByProjectId() throws Exception {
    // Given
    ProjectRestService projectRestService = new ProjectRestService(taskService,
                                                                   commentService,
                                                                   projectService,
                                                                   statusService,
                                                                   userService,
                                                                   spaceService,
                                                                   labelService,
                                                                   identityManager,
                                                                   favoriteService);
    Identity john = new Identity("john");
    ConversationState.setCurrent(new ConversationState(john));
    ProjectDto project = new ProjectDto();
    project.setId(1);
    Set<String> manager = new HashSet<String>();
    manager.add("john");
    project.setManager(manager);
    StatusDto status = new StatusDto();
    status.setId(Long.valueOf(1));
    status.setName("status 1");

    // When
    Response response = projectRestService.getDefaultStatusByProjectId(3);
    assertEquals(Response.Status.NOT_FOUND.getStatusCode(), response.getStatus());

  }

  @Test
  public void testGetProjectById() throws Exception {
    // Given
    ProjectRestService projectRestService = new ProjectRestService(taskService,
                                                                   commentService,
                                                                   projectService,
                                                                   statusService,
                                                                   userService,
                                                                   spaceService,
                                                                   labelService,
                                                                   identityManager,
                                                                   favoriteService);
    Identity john = new Identity("john");
    ConversationState.setCurrent(new ConversationState(john));
    ProjectDto project = new ProjectDto();
    project.setId(1);
    Set<String> manager = new HashSet<String>();
    manager.add("john");
    project.setManager(manager);

    when(projectService.getProject(1L)).thenReturn(project);
    org.exoplatform.social.core.identity.model.Identity johnIdentity = mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(johnIdentity.getId()).thenReturn("1");
    when(identityManager.getOrCreateUserIdentity("john")).thenReturn(johnIdentity);
    when(favoriteService.isFavorite(any())).thenReturn(true);

    // When
    Response response = projectRestService.getProjectById(1,true);
    // Then
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    assertNotNull(response.getEntity());
    assertTrue(new JSONObject((String) response.getEntity()).getBoolean("favorite"));

    when(projectService.getManager(1)).thenReturn(new HashSet<>(Arrays.asList(null, "")));
    when(projectService.getParticipator(1)).thenReturn(new HashSet<>(Arrays.asList(null, "")));

    // When
    response = projectRestService.getProjectById(1,true);
    // Then
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    assertNotNull(response.getEntity());

  }

  @Test
  public void testGetProjectByIdGivesTheGroupOfTheSpacesAmongItsParticipants() throws Exception {
    ProjectRestService projectRestService = newProjectRestServiceFor("john");
    ProjectDto project = new ProjectDto();
    project.setId(1);
    project.setManager(Set.of("john"));
    when(projectService.getProject(1L)).thenReturn(project);
    when(projectService.getParticipator(1L)).thenReturn(new HashSet<>(Set.of("member:/spaces/s")));
    // a space renamed after its group was given: the pretty name is no longer the group's last segment
    Space space = new Space();
    space.setId(3);
    space.setGroupId("/spaces/s");
    space.setPrettyName("renamed");
    space.setDisplayName("Renamed");
    space.setMembers(new String[0]);
    when(spaceService.getSpaceByGroupId("/spaces/s")).thenReturn(space);

    Response response = projectRestService.getProjectById(1, true);

    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    JSONObject participant = new JSONObject((String) response.getEntity()).getJSONArray("participatorsDetail").getJSONObject(0);
    assertEquals("renamed", participant.getString("remoteId"));
    assertEquals("/spaces/s", participant.getString("groupId"));
  }

  @Test
  public void testCreateProject() throws Exception {
    // Given
    ProjectRestService projectRestService = new ProjectRestService(taskService,
                                                                   commentService,
                                                                   projectService,
                                                                   statusService,
                                                                   userService,
                                                                   spaceService,
                                                                   labelService,
                                                                   identityManager,
                                                                   favoriteService);
    Identity john = new Identity("john");
    ConversationState.setCurrent(new ConversationState(john));
    Set<String> manager = new HashSet<String>();
    manager.add("john");
    ProjectDto projectDto = new ProjectDto();
    projectDto.setId(1);
    projectDto.setName("john");
    projectDto.setDescription("bla bla bla");
    projectDto.setManager(manager);

    projectService.createProject(projectDto);

    when(projectService.createProject(any())).thenReturn(projectDto);

    Response response = projectRestService.createProject(projectDto);
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());

    projectDto.setName(null);
    projectService.createProject(projectDto);

    when(projectService.createProject(any())).thenReturn(projectDto);

    response = projectRestService.createProject(projectDto);
    assertEquals(Response.Status.NOT_FOUND.getStatusCode(), response.getStatus());

    projectDto.setName("john");
    projectDto.setSpaceName("space");
    projectService.createProject(projectDto);

    when(projectService.createProject(any())).thenReturn(projectDto);

    response = projectRestService.createProject(projectDto);
    assertEquals(Response.Status.UNAUTHORIZED.getStatusCode(), response.getStatus());


    projectService.createProject(projectDto);
    Space space = new Space();
    when(projectService.createProject(any())).thenReturn(projectDto);
    when(spaceService.getSpaceByPrettyName(any())).thenReturn(space);
    response = projectRestService.createProject(projectDto);
    assertEquals(Response.Status.UNAUTHORIZED.getStatusCode(), response.getStatus());

    projectService.createProject(projectDto);
    space = new Space();
    space.setGroupId("/space");
    when(projectService.createProject(any())).thenReturn(projectDto);
    when(spaceService.getSpaceByPrettyName(any())).thenReturn(space);
    when(spaceService.isMember(space,"john")).thenReturn(true);
    response = projectRestService.createProject(projectDto);
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());

  }

  @Test
  public void testCreateProjectWithGroupsOfASpaceIsRefusedToANonMember() throws Exception {
    ProjectRestService projectRestService = newProjectRestServiceFor("john");
    givenSpace("/spaces/s", false);
    ProjectDto given = newProjectDto(Set.of("john", "manager:/spaces/s"), Set.of("member:/spaces/s"));

    Response response = projectRestService.createProject(given);

    assertEquals(Response.Status.UNAUTHORIZED.getStatusCode(), response.getStatus());
    assertNoProjectCreated();
  }

  @Test
  public void testCreateProjectWithManagerGroupOfASpaceIsRefusedToANonMember() throws Exception {
    ProjectRestService projectRestService = newProjectRestServiceFor("john");
    givenSpace("/spaces/s", false);
    ProjectDto given = newProjectDto(Set.of("john", "manager:/spaces/s"), Set.of());

    Response response = projectRestService.createProject(given);

    assertEquals(Response.Status.UNAUTHORIZED.getStatusCode(), response.getStatus());
    assertNoProjectCreated();
  }

  @Test
  public void testCreateProjectWithParticipantGroupOfASpaceIsRefusedToANonMember() throws Exception {
    ProjectRestService projectRestService = newProjectRestServiceFor("john");
    givenSpace("/spaces/s", false);
    ProjectDto given = newProjectDto(Set.of("john"), Set.of("member:/spaces/s"));

    Response response = projectRestService.createProject(given);

    assertEquals(Response.Status.UNAUTHORIZED.getStatusCode(), response.getStatus());
    assertNoProjectCreated();
  }

  @Test
  public void testCreateProjectWithAnySpaceMembershipTypeIsRefusedToANonMember() throws Exception {
    ProjectRestService projectRestService = newProjectRestServiceFor("john");
    givenSpace("/spaces/s", false);
    ProjectDto given = newProjectDto(Set.of("john"), Set.of("*:/spaces/s"));

    Response response = projectRestService.createProject(given);

    assertEquals(Response.Status.UNAUTHORIZED.getStatusCode(), response.getStatus());
    assertNoProjectCreated();
  }

  @Test
  public void testCreateProjectWithGroupOfNoSpaceUnderSpacesIsRefusedLikeANonMemberOne() throws Exception {
    ProjectRestService projectRestService = newProjectRestServiceFor("john");
    // no space has this group, nor the group below one
    ProjectDto unknownSpace = newProjectDto(Set.of("john"), Set.of("member:/spaces/unknown"));
    ProjectDto groupBelowSpace = newProjectDto(Set.of("john", "manager:/spaces/s/team"), Set.of());

    assertEquals(Response.Status.UNAUTHORIZED.getStatusCode(), projectRestService.createProject(unknownSpace).getStatus());
    assertEquals(Response.Status.UNAUTHORIZED.getStatusCode(), projectRestService.createProject(groupBelowSpace).getStatus());
    assertNoProjectCreated();
  }

  @Test
  public void testCreateProjectWithGroupWrittenInAnotherFormIsRefusedEvenToAMemberOfTheSpace() throws Exception {
    ProjectRestService projectRestService = newProjectRestServiceFor("john");
    // the lookup resolves the group, written in another form, to the space
    givenSpaceFoundBy("/Spaces/s", "/spaces/s", true);
    ProjectDto given = newProjectDto(Set.of("john"), Set.of("member:/Spaces/s"));

    Response response = projectRestService.createProject(given);

    assertEquals(Response.Status.UNAUTHORIZED.getStatusCode(), response.getStatus());
    assertNoProjectCreated();
  }

  @Test
  public void testCreateProjectWithGroupOfNoSpaceWrittenInAnotherFormIsRefused() throws Exception {
    ProjectRestService projectRestService = newProjectRestServiceFor("john");
    // no space is found for this group
    ProjectDto given = newProjectDto(Set.of("john"), Set.of("member:/Spaces/unknown"));

    Response response = projectRestService.createProject(given);

    assertEquals(Response.Status.UNAUTHORIZED.getStatusCode(), response.getStatus());
    assertNoProjectCreated();
  }

  @Test
  public void testCreateProjectWithGroupOfASpaceWrittenInAnotherFormIsRefusedEvenToAMember() throws Exception {
    ProjectRestService projectRestService = newProjectRestServiceFor("john");
    // the lookup resolves each of these groups to the space
    givenSpaceFoundBy("/spaces/S", "/spaces/s", true);
    givenSpaceFoundBy("/spaces/s ", "/spaces/s", true);

    assertEquals(Response.Status.UNAUTHORIZED.getStatusCode(),
                 projectRestService.createProject(newProjectDto(Set.of("john"), Set.of("member:/spaces/S"))).getStatus());
    assertEquals(Response.Status.UNAUTHORIZED.getStatusCode(),
                 projectRestService.createProject(newProjectDto(Set.of("john", "manager:/spaces/s "), Set.of())).getStatus());
    assertNoProjectCreated();
  }

  @Test
  public void testCreateProjectWithGroupWrittenWithAccentsMarksOrWideLettersIsRefusedEvenToAMember() throws Exception {
    ProjectRestService projectRestService = newProjectRestServiceFor("john");
    // the lookup resolves each of these groups to the space
    for (String writtenGroup : GROUPS_OF_SPACE_S_WRITTEN_IN_OTHER_FORMS) {
      givenSpaceFoundBy(writtenGroup, "/spaces/s", true);
      Set<String> participators = Set.of("member:" + writtenGroup);

      Response response = projectRestService.createProject(newProjectDto(Set.of("john"), participators));

      assertEquals(writtenGroup, Response.Status.UNAUTHORIZED.getStatusCode(), response.getStatus());
    }
    assertNoProjectCreated();
  }

  @Test
  public void testCreateProjectNamingTwoSpacesIsRefusedWhenTheUserIsMemberOfTheFirstOnly() throws Exception {
    ProjectRestService projectRestService = newProjectRestServiceFor("john");
    givenSpace("/spaces/a", true);
    givenSpace("/spaces/b", false);
    ProjectDto given = newProjectDto(Set.of("john", "manager:/spaces/a"), Set.of("member:/spaces/a", "member:/spaces/b"));

    Response response = projectRestService.createProject(given);

    assertEquals(Response.Status.UNAUTHORIZED.getStatusCode(), response.getStatus());
    assertNoProjectCreated();
  }

  @Test
  public void testCreateProjectNamingTwoSpacesIsRefusedWhenTheUserIsMemberOfTheSecondOnly() throws Exception {
    ProjectRestService projectRestService = newProjectRestServiceFor("john");
    givenSpace("/spaces/a", false);
    givenSpace("/spaces/b", true);
    ProjectDto given = newProjectDto(Set.of("john", "manager:/spaces/b"), Set.of("member:/spaces/a", "member:/spaces/b"));

    Response response = projectRestService.createProject(given);

    assertEquals(Response.Status.UNAUTHORIZED.getStatusCode(), response.getStatus());
    assertNoProjectCreated();
  }

  @Test
  public void testCreateProjectNamingTwoSpacesIsAllowedWhenTheUserIsMemberOfBoth() throws Exception {
    ProjectRestService projectRestService = newProjectRestServiceFor("john");
    givenSpace("/spaces/a", true);
    givenSpace("/spaces/b", true);
    ProjectDto given = newProjectDto(Set.of("john", "manager:/spaces/a"), Set.of("member:/spaces/a", "member:/spaces/b"));
    ProjectDto created = newProjectDto(given.getManager(), given.getParticipator());
    created.setId(7);
    when(projectService.createProject(any(ProjectDto.class))).thenReturn(created);

    Response response = projectRestService.createProject(given);

    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    verify(projectService).createProject(any(ProjectDto.class));
  }

  @Test
  public void testCreateProjectWithANullEntryIsNotAffectedByTheSpaceGroupsCheck() throws Exception {
    ProjectRestService projectRestService = newProjectRestServiceFor("john");
    Set<String> managers = new HashSet<>(Arrays.asList("john", null));
    ProjectDto given = newProjectDto(managers, Set.of());
    ProjectDto created = newProjectDto(managers, Set.of());
    created.setId(8);
    when(projectService.createProject(any(ProjectDto.class))).thenReturn(created);

    Response response = projectRestService.createProject(given);

    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    verify(projectService).createProject(any(ProjectDto.class));
  }

  @Test
  public void testCreateProjectWithGroupsOfASpaceIsAllowedToAMember() throws Exception {
    ProjectRestService projectRestService = newProjectRestServiceFor("john");
    givenSpace("/spaces/s", true);
    ProjectDto given = newProjectDto(Set.of("john", "manager:/spaces/s"), Set.of("member:/spaces/s"));
    ProjectDto created = newProjectDto(Set.of("john", "manager:/spaces/s"), Set.of("member:/spaces/s"));
    created.setId(5);
    when(projectService.createProject(any(ProjectDto.class))).thenReturn(created);

    Response response = projectRestService.createProject(given);

    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    ArgumentCaptor<ProjectDto> stored = ArgumentCaptor.forClass(ProjectDto.class);
    verify(projectService).createProject(stored.capture());
    assertEquals(Set.of("john", "manager:/spaces/s"), stored.getValue().getManager());
    assertEquals(Set.of("member:/spaces/s"), stored.getValue().getParticipator());
    verify(statusService).createInitialStatuses(created);
  }

  @Test
  public void testCreateProjectWithGroupsOutsideTheSpacesIsUnchanged() throws Exception {
    ProjectRestService projectRestService = newProjectRestServiceFor("john");
    ProjectDto given = newProjectDto(Set.of("john", "manager:/platform/administrators"), Set.of("member:/platform/users", "mary"));
    ProjectDto created = newProjectDto(given.getManager(), given.getParticipator());
    created.setId(6);
    when(projectService.createProject(any(ProjectDto.class))).thenReturn(created);

    Response response = projectRestService.createProject(given);

    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    ArgumentCaptor<ProjectDto> stored = ArgumentCaptor.forClass(ProjectDto.class);
    verify(projectService).createProject(stored.capture());
    assertEquals(Set.of("john", "manager:/platform/administrators"), stored.getValue().getManager());
    assertEquals(Set.of("member:/platform/users", "mary"), stored.getValue().getParticipator());
    verifyNoInteractions(spaceService);
  }

  @Test
  public void testUpdateProjectAddingManagerGroupOfASpaceIsRefusedToANonMember() throws Exception {
    ProjectRestService projectRestService = newProjectRestServiceFor("john");
    givenStoredProject(Set.of("john"), Set.of("mary"));
    givenSpace("/spaces/s", false);
    ProjectDto update = newProjectDto(Set.of("john", "manager:/spaces/s"), Set.of("mary"));

    Response response = projectRestService.updateProject(PROJECT_ID, update);

    assertEquals(Response.Status.UNAUTHORIZED.getStatusCode(), response.getStatus());
    verify(projectService, never()).updateProjectNoReturn(any(ProjectDto.class));
  }

  @Test
  public void testUpdateProjectAddingParticipantGroupOfASpaceIsRefusedToANonMember() throws Exception {
    ProjectRestService projectRestService = newProjectRestServiceFor("john");
    givenStoredProject(Set.of("john"), Set.of("mary"));
    givenSpace("/spaces/s", false);
    ProjectDto update = newProjectDto(Set.of("john"), Set.of("mary", "member:/spaces/s"));

    Response response = projectRestService.updateProject(PROJECT_ID, update);

    assertEquals(Response.Status.UNAUTHORIZED.getStatusCode(), response.getStatus());
    verify(projectService, never()).updateProjectNoReturn(any(ProjectDto.class));
  }

  @Test
  public void testUpdateProjectAddingGroupOfNoSpaceUnderSpacesIsRefusedLikeANonMemberOne() throws Exception {
    ProjectRestService projectRestService = newProjectRestServiceFor("john");
    givenStoredProject(Set.of("john"), Set.of("mary"));
    // no space has this group
    ProjectDto update = newProjectDto(Set.of("john"), Set.of("mary", "member:/spaces/unknown"));

    Response response = projectRestService.updateProject(PROJECT_ID, update);

    assertEquals(Response.Status.UNAUTHORIZED.getStatusCode(), response.getStatus());
    verify(projectService, never()).updateProjectNoReturn(any(ProjectDto.class));
  }

  @Test
  public void testUpdateProjectAddingGroupWrittenInAnotherFormIsRefusedEvenToAMemberOfTheSpace() throws Exception {
    ProjectRestService projectRestService = newProjectRestServiceFor("john");
    givenStoredProject(Set.of("john"), Set.of("mary", "member:/spaces/s"));
    // the lookup resolves the group, written in another form, to the space
    givenSpaceFoundBy("/Spaces/s", "/spaces/s", true);
    ProjectDto update = newProjectDto(Set.of("john"), Set.of("mary", "member:/spaces/s", "member:/Spaces/s"));

    Response response = projectRestService.updateProject(PROJECT_ID, update);

    assertEquals(Response.Status.UNAUTHORIZED.getStatusCode(), response.getStatus());
    verify(projectService, never()).updateProjectNoReturn(any(ProjectDto.class));
  }

  @Test
  public void testUpdateProjectAddingGroupOfNoSpaceWrittenInAnotherFormIsRefused() throws Exception {
    ProjectRestService projectRestService = newProjectRestServiceFor("john");
    givenStoredProject(Set.of("john"), Set.of("mary"));
    // no space is found for this group
    ProjectDto update = newProjectDto(Set.of("john"), Set.of("mary", "member:/Spaces/unknown"));

    Response response = projectRestService.updateProject(PROJECT_ID, update);

    assertEquals(Response.Status.UNAUTHORIZED.getStatusCode(), response.getStatus());
    verify(projectService, never()).updateProjectNoReturn(any(ProjectDto.class));
  }

  @Test
  public void testUpdateProjectAddingGroupOfASpaceWrittenInAnotherFormIsRefusedEvenToAMember() throws Exception {
    ProjectRestService projectRestService = newProjectRestServiceFor("john");
    givenStoredProject(Set.of("john"), Set.of("mary"));
    // the lookup resolves each of these groups to the space
    givenSpaceFoundBy("/spaces/S", "/spaces/s", true);
    givenSpaceFoundBy("/spaces/s ", "/spaces/s", true);

    assertEquals(Response.Status.UNAUTHORIZED.getStatusCode(),
                 projectRestService.updateProject(PROJECT_ID, newProjectDto(Set.of("john"), Set.of("mary", "member:/spaces/S")))
                                   .getStatus());
    assertEquals(Response.Status.UNAUTHORIZED.getStatusCode(),
                 projectRestService.updateProject(PROJECT_ID, newProjectDto(Set.of("john", "manager:/spaces/s "), Set.of("mary")))
                                   .getStatus());
    verify(projectService, never()).updateProjectNoReturn(any(ProjectDto.class));
  }

  @Test
  public void testUpdateProjectAddingGroupWrittenWithAccentsMarksOrWideLettersIsRefusedEvenToAMember() throws Exception {
    ProjectRestService projectRestService = newProjectRestServiceFor("john");
    givenStoredProject(Set.of("john"), Set.of("mary"));
    // the lookup resolves each of these groups to the space
    for (String writtenGroup : GROUPS_OF_SPACE_S_WRITTEN_IN_OTHER_FORMS) {
      givenSpaceFoundBy(writtenGroup, "/spaces/s", true);
      Set<String> participators = Set.of("mary", "member:" + writtenGroup);

      Response response = projectRestService.updateProject(PROJECT_ID, newProjectDto(Set.of("john"), participators));

      assertEquals(writtenGroup, Response.Status.UNAUTHORIZED.getStatusCode(), response.getStatus());
    }
    verify(projectService, never()).updateProjectNoReturn(any(ProjectDto.class));
  }

  @Test
  public void testUpdateProjectMovingAnEntryOfASpaceFromParticipantsToManagersIsRefusedToANonMember() throws Exception {
    ProjectRestService projectRestService = newProjectRestServiceFor("john");
    givenStoredProject(Set.of("john"), Set.of("mary", "member:/spaces/s"));
    givenSpace("/spaces/s", false);
    ProjectDto update = newProjectDto(Set.of("john", "member:/spaces/s"), Set.of("mary"));

    Response response = projectRestService.updateProject(PROJECT_ID, update);

    assertEquals(Response.Status.UNAUTHORIZED.getStatusCode(), response.getStatus());
    verify(projectService, never()).updateProjectNoReturn(any(ProjectDto.class));
  }

  @Test
  public void testUpdateProjectAddingGroupsOfASpaceIsAllowedToAMember() throws Exception {
    ProjectRestService projectRestService = newProjectRestServiceFor("john");
    givenStoredProject(Set.of("john"), Set.of("mary"));
    givenSpace("/spaces/s", true);
    ProjectDto update = newProjectDto(Set.of("john", "manager:/spaces/s"), Set.of("mary", "member:/spaces/s"));

    Response response = projectRestService.updateProject(PROJECT_ID, update);

    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    ProjectDto saved = capturedUpdatedProject();
    assertEquals(Set.of("john", "manager:/spaces/s"), saved.getManager());
    assertEquals(Set.of("mary", "member:/spaces/s"), saved.getParticipator());
  }

  @Test
  public void testUpdateProjectKeepingAnEntryOfASpaceTheProjectAlreadyNamesIsAllowedToANonMember() throws Exception {
    ProjectRestService projectRestService = newProjectRestServiceFor("john");
    givenStoredProject(Set.of("john"), Set.of("mary", "member:/spaces/s"));
    givenSpace("/spaces/s", false);
    ProjectDto update = newProjectDto(Set.of("john"), Set.of("mary", "member:/spaces/s", "paul"));

    Response response = projectRestService.updateProject(PROJECT_ID, update);

    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    assertEquals(Set.of("mary", "member:/spaces/s", "paul"), capturedUpdatedProject().getParticipator());
  }

  @Test
  public void testUpdateProjectRemovingAnEntryOfASpaceIsAllowedToANonMember() throws Exception {
    ProjectRestService projectRestService = newProjectRestServiceFor("john");
    givenStoredProject(Set.of("john"), Set.of("mary", "member:/spaces/s"));
    givenSpace("/spaces/s", false);
    ProjectDto update = newProjectDto(Set.of("john"), Set.of("mary"));

    Response response = projectRestService.updateProject(PROJECT_ID, update);

    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    assertEquals(Set.of("mary"), capturedUpdatedProject().getParticipator());
  }

  @Test
  public void testUpdateProjectWithGroupsOutsideTheSpacesIsUnchanged() throws Exception {
    ProjectRestService projectRestService = newProjectRestServiceFor("john");
    givenStoredProject(Set.of("john"), Set.of("mary"));
    ProjectDto update = newProjectDto(Set.of("john", "manager:/platform/administrators"), Set.of("mary", "member:/platform/users"));

    Response response = projectRestService.updateProject(PROJECT_ID, update);

    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    ProjectDto saved = capturedUpdatedProject();
    assertEquals(Set.of("john", "manager:/platform/administrators"), saved.getManager());
    assertEquals(Set.of("mary", "member:/platform/users"), saved.getParticipator());
    verifyNoInteractions(spaceService);
  }

  /**
   * Stores the project the update applies to, which the user manages by name.
   * Stubs are lenient since the update stops at the first check it fails.
   */
  private void givenStoredProject(Set<String> managers, Set<String> participators) throws Exception {
    ProjectDto stored = newProjectDto(managers, participators);
    stored.setId(PROJECT_ID);
    lenient().when(projectService.getProject(PROJECT_ID)).thenReturn(stored);
    lenient().when(projectService.getManager(PROJECT_ID)).thenReturn(managers);
    lenient().when(projectService.getParticipator(PROJECT_ID)).thenReturn(participators);
  }

  private ProjectDto capturedUpdatedProject() {
    ArgumentCaptor<ProjectDto> saved = ArgumentCaptor.forClass(ProjectDto.class);
    verify(projectService).updateProjectNoReturn(saved.capture());
    return saved.getValue();
  }

  /**
   * Builds the service for a user. The project service stores whatever it is
   * given, so that a creation the service wrongly lets through answers 200
   * and is caught by the status asserted, not by a failure of the mock.
   */
  private ProjectRestService newProjectRestServiceFor(String username) {
    ConversationState.setCurrent(new ConversationState(new Identity(username)));
    lenient().when(projectService.createProject(any(ProjectDto.class))).thenAnswer(invocation -> invocation.getArgument(0));
    return new ProjectRestService(taskService,
                                  commentService,
                                  projectService,
                                  statusService,
                                  userService,
                                  spaceService,
                                  labelService,
                                  identityManager,
                                  favoriteService);
  }

  /**
   * Adds a space to the mocked space service. Spaces are equal when their ids
   * are, so each one gets its own id; the stubs are lenient since the check
   * stops at the first group it refuses.
   */
  private void givenSpace(String groupId, boolean currentUserIsMember) {
    givenSpaceFoundBy(groupId, groupId, currentUserIsMember);
  }

  /**
   * Adds a space whose group is {@code groupId}, which the space service also
   * finds when asked for {@code lookedUpGroupId}, a group written in another
   * form.
   */
  private void givenSpaceFoundBy(String lookedUpGroupId, String groupId, boolean currentUserIsMember) {
    Space space = new Space();
    space.setId(groupId.hashCode());
    space.setGroupId(groupId);
    lenient().when(spaceService.getSpaceByGroupId(lookedUpGroupId)).thenReturn(space);
    lenient().when(spaceService.isMember(space, "john")).thenReturn(currentUserIsMember);
  }

  private ProjectDto newProjectDto(Set<String> managers, Set<String> participators) {
    ProjectDto projectDto = new ProjectDto();
    projectDto.setName("project");
    projectDto.setDescription("description");
    projectDto.setManager(managers);
    projectDto.setParticipator(participators);
    return projectDto;
  }

  private void assertNoProjectCreated() throws Exception {
    verify(projectService, never()).createProject(any(ProjectDto.class));
    verify(projectService, never()).createProject(any(ProjectDto.class), anyLong());
    verify(statusService, never()).createInitialStatuses(any(ProjectDto.class));
  }

  @Test
  public void testUpdateProject() throws Exception {
    // Given
    ProjectRestService projectRestService = new ProjectRestService(taskService,
                                                                   commentService,
                                                                   projectService,
                                                                   statusService,
                                                                   userService,
                                                                   spaceService,
                                                                   labelService,
                                                                   identityManager,
                                                                   favoriteService);
    Identity john = new Identity("john");
    Identity exo = new Identity("exo");
    ConversationState.setCurrent(new ConversationState(john));
    Set<String> manager = new HashSet<String>();
    manager.add("john");
    Set<String> participator = new HashSet<String>();
    participator.add("exo");
    ProjectDto projectDto = new ProjectDto();
    projectDto.setId(1);
    projectDto.setDescription("bla bla bla");
    projectDto.setManager(manager);
    projectDto.setParticipator(participator);
    projectService.updateProject(projectDto);

    when(projectService.updateProject(any())).thenReturn(projectDto);

    Response response = projectRestService.updateProject(projectDto.getId(), projectDto);
    assertEquals(Response.Status.NOT_FOUND.getStatusCode(), response.getStatus());

    projectDto.setName("john");
    projectService.updateProject(projectDto);

    when(projectService.getProject(projectDto.getId())).thenReturn(projectDto);
    response = projectRestService.updateProject(projectDto.getId(), projectDto);
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());

    Identity root = new Identity("root");
    ConversationState.setCurrent(new ConversationState(john));

    when(projectService.getProject(projectDto.getId())).thenReturn(projectDto);
    response = projectRestService.updateProject(projectDto.getId(), projectDto);
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());

  }

  @Test
  public void testGetSatusesByProjectId() throws Exception {
    // Given
    ProjectRestService projectRestService = new ProjectRestService(taskService,
                                                                   commentService,
                                                                   projectService,
                                                                   statusService,
                                                                   userService,
                                                                   spaceService,
                                                                   labelService,
                                                                   identityManager,
                                                                   favoriteService);
    Identity root = new Identity("root");
    ConversationState.setCurrent(new ConversationState(root));

    ProjectDto project1 = new ProjectDto();
    project1.setName("project1");
    projectService.createProject(project1);
    ProjectDto project2 = new ProjectDto();
    project2.setName("project2");
    projectService.createProject(project2);
    ProjectDto project3 = new ProjectDto();
    project3.setName("project3");
    projectService.createProject(project3);

    StatusDto status1 = new StatusDto(3, "ToDo", 1, project1);
    StatusDto status2 = new StatusDto(4, "ToDo", 2, project1);

    List<StatusDto> statuses = new ArrayList<>();
    statuses.add(status1);
    statuses.add(status2);

    Set<StatusDto> foo = new HashSet<StatusDto>(statuses);
    project1.setStatus(foo);

    Set<String> participator = new HashSet<String>();
    participator.add("Tib");
    project1.setParticipator(participator);

    Set<String> managers = new HashSet<String>();
    managers.add("Tib");
    project1.setManager(managers);

    Set<String> participator1 = new HashSet<String>();
    participator1.add("root");
    project2.setParticipator(participator1);

    Set<String> managers1 = new HashSet<String>();
    managers1.add("root");
    project2.setManager(managers1);

    // When
    Response response1 = projectRestService.getStatusesByProjectId(project1.getId());

    // Then
    assertEquals(Response.Status.NOT_FOUND.getStatusCode(), response1.getStatus());

    // When
    when(projectService.getProject(project1.getId())).thenReturn(project1);
    Response response2 = projectRestService.getStatusesByProjectId(project1.getId());

    // Then
    assertEquals(Response.Status.UNAUTHORIZED.getStatusCode(), response2.getStatus());

    // When
    when(projectService.getProject(project2.getId())).thenReturn(project2);
    Response response3 = projectRestService.getStatusesByProjectId(project2.getId());

    // Then
    assertEquals(Response.Status.OK.getStatusCode(), response3.getStatus());
    assertNotNull(response3.getEntity());

  }

  @Test
  public void testFindUsersToMention() throws Exception {
    // Given
    ProjectRestService projectRestService = new ProjectRestService(taskService,
            commentService,
            projectService,
            statusService,
            userService,
            spaceService,
            labelService,
            identityManager,
            favoriteService);

    Identity root = new Identity("root");
    ConversationState.setCurrent(new ConversationState(root));

    ProjectDto project1 = new ProjectDto();
    project1.setName("project1");


    final User user = TestUtils.getUser();
    ListAccess<User> lists = new ListAccess<User>() {
      @Override
      public User[] load(int i, int i1) throws Exception, IllegalArgumentException {
        return new User[] { user };
      }

      @Override
      public int getSize() throws Exception {
        return 1;
      }
    };

    when(userService.findUserByName("root", false)).thenReturn(lists);

    Response response = projectRestService.getUsersByQueryAndProjectName("root", "project1");
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
  }

  @Test
  public void testFindUsersToMentionInTasksAffectedToProject() throws Exception {
    // Given
    ProjectRestService projectRestService = new ProjectRestService(taskService,
                                                                   commentService,
                                                                   projectService,
                                                                   statusService,
                                                                   userService,
                                                                   spaceService,
                                                                   labelService,
                                                                   identityManager,
                                                                   favoriteService);

    Identity root = new Identity("root");
    final User userA = TestUtils.getUserA();
    org.exoplatform.social.core.identity.model.Identity userAIdentity = TestUtils.getUserAIdentity();

    ConversationState.setCurrent(new ConversationState(root));

    Set<String> projectParticipator = new HashSet<>();
    projectParticipator.add(root.getUserId());
    projectParticipator.add(userA.getUsername());

    ProjectDto project1 = new ProjectDto();
    project1.setName("project1");
    project1.setId(1L);
    project1.setParticipator(projectParticipator);


    //when
    Response response = projectRestService.getProjectParticipants(1L, "userA", false);

    //then
    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    assertNotNull(response.getEntity());
  }

  @Test
  public void testDeleteProject() throws Exception {
    // Given
    ProjectRestService projectRestService = new ProjectRestService(taskService,
                                                                   commentService,
                                                                   projectService,
                                                                   statusService,
                                                                   userService,
                                                                   spaceService,
                                                                   labelService,
                                                                   identityManager,
                                                                   favoriteService);
    Identity john = new Identity("john");
    ConversationState.setCurrent(new ConversationState(john));
    Set<String> manager = new HashSet<String>();
    manager.add("john");
    ProjectDto projectDto = new ProjectDto();
    projectDto.setId(1);
    projectDto.setName("john");
    projectDto.setDescription("bla bla bla");
    projectDto.setManager(manager);

    when(projectService.getProject(projectDto.getId())).thenReturn(projectDto);

    Response response1 = projectRestService.deleteProject(projectDto.getId(), false, 0, 0);
    assertEquals(Response.Status.NO_CONTENT.getStatusCode(), response1.getStatus());
  }

  @Test
  public void testCloneProject() throws Exception {
    // Given
    ProjectRestService projectRestService = new ProjectRestService(taskService,
                                                                   commentService,
                                                                   projectService,
                                                                   statusService,
                                                                   userService,
                                                                   spaceService,
                                                                   labelService,
                                                                   identityManager,
                                                                   favoriteService);
    Identity john = new Identity("john");
    ConversationState.setCurrent(new ConversationState(john));
    Set<String> manager = new HashSet<String>();
    manager.add("john");
    ProjectDto projectDto = new ProjectDto();
    projectDto.setId(1);
    projectDto.setName("john");
    projectDto.setDescription("bla bla bla");
    projectDto.setManager(manager);

    ProjectDto projectCloned = new ProjectDto();
    projectCloned.setId(2);
    projectCloned.setName("john");
    projectCloned.setDescription("bla bla bla");
    projectCloned.setManager(manager);

    when(projectService.cloneProject(projectDto.getId(), true)).thenReturn(projectCloned);
    when(projectService.getProject(projectDto.getId())).thenReturn(projectDto);

    Response response1 = projectRestService.cloneProject(projectDto);
    assertEquals(Response.Status.OK.getStatusCode(), response1.getStatus());
  }

  @Test
  public void testChangeProjectColor() throws Exception {
    // Given
    ProjectRestService projectRestService = new ProjectRestService(taskService,
                                                                   commentService,
                                                                   projectService,
                                                                   statusService,
                                                                   userService,
                                                                   spaceService,
                                                                   labelService,
                                                                   identityManager,
                                                                   favoriteService);
    Identity john = new Identity("john");
    ConversationState.setCurrent(new ConversationState(john));
    Set<String> manager = new HashSet<String>();
    manager.add("john");
    ProjectDto projectDto = new ProjectDto();
    projectDto.setId(1);
    projectDto.setColor("");
    projectDto.setDescription("bla bla bla");
    projectDto.setManager(manager);

    ProjectDto projectDto1 = new ProjectDto();
    projectDto.setId(1);
    projectDto.setColor("red");
    projectDto.setDescription("bla bla bla");
    projectDto.setManager(manager);

    when(projectService.getProject(projectDto.getId())).thenReturn(projectDto);

    Response response1 = projectRestService.changeProjectColor(projectDto.getId(), "red");
    assertEquals(Response.Status.OK.getStatusCode(), response1.getStatus());
  }
}
