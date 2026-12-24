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

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.text.StringEscapeUtils;
import org.exoplatform.commons.utils.HTMLEntityEncoder;
import org.exoplatform.commons.utils.ListAccess;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.rest.resource.ResourceContainer;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.core.identity.provider.OrganizationIdentityProvider;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.profile.ProfileFilter;
import org.exoplatform.social.core.space.SpaceUtils;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;
import org.exoplatform.social.core.identity.SpaceMemberFilterListAccess.Type;
import org.exoplatform.social.metadata.favorite.FavoriteService;
import org.exoplatform.task.dao.OrderBy;
import org.exoplatform.task.dao.ProjectQuery;
import org.exoplatform.task.dto.ProjectDto;
import org.exoplatform.task.dto.StatusDto;
import org.exoplatform.task.exception.EntityNotFoundException;
import org.exoplatform.task.service.UserService;
import org.exoplatform.task.model.User;
import org.exoplatform.task.service.*;
import org.exoplatform.task.util.*;
import org.gatein.common.text.EntityEncoder;

import io.meeds.task.plugin.ProjectPermanentLinkPlugin;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import javax.annotation.security.RolesAllowed;
import javax.ws.rs.*;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;

@Path("/projects")
@Tag(name = "/projects", description = "Managing tasks")
@RolesAllowed("users")
public class ProjectRestService implements ResourceContainer {

  private static final Log LOG = ExoLogger.getLogger(ProjectRestService.class);

  private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}");

  private TaskService      taskService;

  private ProjectService   projectService;

  private StatusService    statusService;

  private UserService      userService;

  private SpaceService     spaceService;

  private LabelService     labelService;

  private CommentService   commentService;

  private IdentityManager  identityManager;

  private FavoriteService  favoriteService;

  public ProjectRestService(TaskService taskService,
                            CommentService commentService,
                            ProjectService projectService,
                            StatusService statusService,
                            UserService userService,
                            SpaceService spaceService,
                            LabelService labelService,
                            IdentityManager identityManager,
                            FavoriteService favoriteService) {
    this.taskService = taskService;
    this.commentService = commentService;
    this.projectService = projectService;
    this.statusService = statusService;
    this.userService = userService;
    this.spaceService = spaceService;
    this.labelService = labelService;
    this.identityManager = identityManager;
    this.favoriteService = favoriteService;
  }

  private enum TaskType {
    ALL, INCOMING, OVERDUE
  }

  @GET
  @Path("projects")
  @RolesAllowed("users")
  @Produces(MediaType.APPLICATION_JSON)
  @Operation(summary = "Gets projects", method = "GET", description = "This returns projects of the authenticated user")
  @ApiResponses(value = {
          @ApiResponse(responseCode = "200", description = "Request fulfilled"),
          @ApiResponse(responseCode = "500", description = "Internal server error") })
  public Response getProjects(@Parameter(description = "Search term") @Schema(defaultValue = "null") @QueryParam("q") String query,
                              @Parameter(description = "Space Name") @Schema(defaultValue = "null") @QueryParam("spaceName") String spaceName,
                              @Parameter(description = "Filter") @Schema(defaultValue = "") @QueryParam("projectsFilter") String projectsFilter,
                              @Parameter(description = "Offset") @Schema(defaultValue = "0") @QueryParam("offset") int offset,
                              @Parameter(description = "Limit") @Schema(defaultValue = "-1") @QueryParam("limit") int limit,
                              @Parameter(description = "Participator Need") @Schema(defaultValue = "false") @QueryParam("participatorParam") boolean participatorParam,
                              @Parameter(description = "Adds to each project what its card shows: statistics and space") @Schema(defaultValue = "false") @QueryParam("cardParam") boolean cardParam) {
    if (limit == 0) {
      limit = -1;
    }
    try {
      List<String> memberships = new LinkedList<String>();
      ConversationState state = ConversationState.getCurrent();
      Identity identity = state.getIdentity();
      List<ProjectDto> projects = new ArrayList<>();
      int projectNumber = 0;
      if (projectsFilter != null && projectsFilter.equals("MANAGED")) {
        // the query selects what the user can see: the pages and the total are consistent
        ProjectQuery projectQuery = new ProjectQuery();
        projectQuery.setMembershipOrProjects(Collections.emptyList(),
                                             ProjectUtil.getProjectIdsNamingUser(projectService, identity, true));
        projectQuery.setKeyword(query);
        OrderBy orderBy = new OrderBy.DESC("lastModifiedDate");
        projectQuery.setOrderBy(Arrays.asList(orderBy));
        projects = projectService.findProjects(projectQuery, offset, limit);
        projectNumber = projectService.countProjects(projectQuery);
      } else if (projectsFilter != null && projectsFilter.equals("COLLABORATED")) {
        projects = projectService.findCollaboratedProjects(identity.getUserId(), query, offset, limit);
        projectNumber = projectService.countCollaboratedProjects(identity.getUserId(), query);
      } else if (projectsFilter != null && projectsFilter.equals("WITH_TASKS")) {
        // the queries select what the user can see: the pages and the total are consistent
        memberships.addAll(UserUtil.getMembershipsWithoutUserId(identity));
        List<Long> namedProjectIds = ProjectUtil.getProjectIdsNamingUser(projectService, identity);
        projects = projectService.findNotEmptyProjects(memberships, namedProjectIds, query, offset, limit);
        projectNumber = projectService.countNotEmptyProjects(memberships, namedProjectIds, query);
      } else {
        ProjectQuery projectQuery = null;
        if (StringUtils.isNoneEmpty(spaceName)) {
          Space space = spaceService.getSpaceByPrettyName(spaceName);
          if (space != null) {
            projectQuery = new ProjectQuery();
            // the space's projects, among which the user's visible ones
            projectQuery.setMembership(UserUtil.getSpaceMemberships(space.getGroupId()));
            List<String> userMemberships = UserUtil.getMembershipsInSpace(identity, space.getGroupId());
            userMemberships.removeIf(identity.getUserId()::equals);
            projectQuery.setMembershipOrProjects(userMemberships,
                                                 ProjectUtil.getProjectIdsNamingUser(projectService, identity));
          }
        } else {
          // the query selects what the user can see: the pages and the total are consistent
          projectQuery = new ProjectQuery();
          projectQuery.setMembershipOrProjects(UserUtil.getMembershipsWithoutUserId(identity),
                                               ProjectUtil.getProjectIdsNamingUser(projectService, identity));
        }
        if (projectQuery != null) {
          // one query for the list and its total, which counts each project once
          projectQuery.setKeyword(query);
          projectQuery.setOrderBy(Arrays.asList(new OrderBy.DESC("lastModifiedDate")));
          projects = projectService.findProjects(projectQuery, offset, limit);
          projectNumber = projectService.countProjects(projectQuery);
        }
      }
      JSONObject global = new JSONObject();
      JSONArray projectsJsonArray = new JSONArray();
      projectsJsonArray = buildJSON(projectsJsonArray, projects, participatorParam, cardParam);
      global.put("projects", projectsJsonArray);
      global.put("projectNumber", projectNumber);
      return Response.ok(global.toString()).build();
    } catch (Exception e) {
      LOG.warn("Error getting projects", e);
      return Response.serverError().entity(e.getMessage()).build();
    }
  }

  @GET
  @Path("projects/{id}")
  @RolesAllowed("users")
  @Produces(MediaType.APPLICATION_JSON)
  @Operation(summary = "Gets  project by id", method = "GET", description = "This returns the default status by project id")
  @ApiResponses(value = {
          @ApiResponse(responseCode = "200", description = "Request fulfilled"),
          @ApiResponse(responseCode = "403", description = "Unauthorized operation"),
          @ApiResponse(responseCode = "500", description = "Internal server error") })
  public Response getProjectById(@Parameter(description = "Project id", required = true) @PathParam("id") long id,
                                 @Parameter(description = "Participator Need") @Schema(defaultValue = "false") @QueryParam("participatorParam") boolean participatorParam) {
    try {
      Identity currentUser = ConversationState.getCurrent().getIdentity();
      ProjectDto project = projectService.getProject(id);
      if (project == null) {
        return Response.status(Response.Status.NOT_FOUND).build();
      }
      if (!project.canView(currentUser)) {
        return Response.status(Response.Status.UNAUTHORIZED).build();
      }
      boolean favorite = FavoriteUtil.isFavorite(favoriteService, identityManager, ProjectPermanentLinkPlugin.OBJECT_TYPE, id);
      return Response.ok(buildJsonProject(project, participatorParam, favorite).toString()).build();
    } catch (Exception e) {
      LOG.error("Can't get Project with id {}", id, e);
      return Response.serverError().entity(e.getMessage()).build();
    }
  }

  @GET
  @Path("projects/status/{id}")
  @RolesAllowed("users")
  @Produces(MediaType.APPLICATION_JSON)
  @Operation(summary = "Gets the default status by project id", method = "GET", description = "This returns the default status by project id")
  @ApiResponses(value = {
          @ApiResponse(responseCode = "200", description = "Request fulfilled"),
          @ApiResponse(responseCode = "403", description = "Unauthorized operation"),
          @ApiResponse(responseCode = "500", description = "Internal server error") })
  public Response getDefaultStatusByProjectId(@Parameter(description = "Project id", required = true) @PathParam("id") long id) {
    try {
      Identity currentUser = ConversationState.getCurrent().getIdentity();
      ProjectDto project = projectService.getProject(id);
      if (project == null) {
        return Response.status(Response.Status.NOT_FOUND).build();
      }
      if (!project.canView(currentUser)) {
        return Response.status(Response.Status.UNAUTHORIZED).build();
      }
      StatusDto status = statusService.getDefaultStatus(id);
      return Response.ok(status).build();
    } catch (Exception e) {
      LOG.error("Can't get Default StatusBy Project id {}", id, e);
      return Response.serverError().entity(e.getMessage()).build();
    }
  }

  @GET
  @Path("projects/statuses/{id}")
  @RolesAllowed("users")
  @Produces(MediaType.APPLICATION_JSON)
  @Operation(summary = "Gets the statuses by project id", method = "GET", description = "This returns the statuses by project id")
  @ApiResponses(value = {
          @ApiResponse(responseCode = "200", description = "Request fulfilled"),
          @ApiResponse(responseCode = "403", description = "Unauthorized operation"),
          @ApiResponse(responseCode = "404", description = "Resource not found") })
  public Response getStatusesByProjectId(@Parameter(description = "Project id", required = true) @PathParam("id") long id) {
    try {
      Identity currentUser = ConversationState.getCurrent().getIdentity();
      ProjectDto project = projectService.getProject(id);
      if (project == null) {
        return Response.status(Response.Status.NOT_FOUND).build();
      }
      if (!project.canView(currentUser)) {
        return Response.status(Response.Status.UNAUTHORIZED).build();
      }
      List<StatusDto> projectStatuses = statusService.getStatuses(id);
      return Response.ok(projectStatuses).build();
    } catch (Exception e) {
      LOG.error("Can't get Statuses for ProjectId {}", id, e);
      return Response.serverError().entity(e.getMessage()).build();
    }
  }

  @GET
  @Path("project/statistics/{id}")
  @RolesAllowed("users")
  @Produces(MediaType.APPLICATION_JSON)
  @Operation(summary = "Gets users by query and project name", method = "GET", description = "This returns users by query and project name")
  @ApiResponses(value = { @ApiResponse(responseCode = "200", description = "Request fulfilled") })
  public Response getProjectsStatistics(@Parameter(description = "id", required = true) @PathParam("id") long id) {
    try {
      HashMap<String, Integer> hm = new HashMap<String, Integer>();
      for (StatusDto statusDto : statusService.getStatuses(id)) {
        hm.put(statusDto.getName(), 0);
      }
      int tasksNum = 0;
      JSONObject projectJson = new JSONObject();
      List<Object[]> statusObjects = taskService.countTaskStatusByProject(id);
      JSONArray statusStats = new JSONArray();
      if (statusObjects != null && statusObjects.size() > 0) {

        for (Object[] result : statusObjects) {
          hm.put((String) result[0], ((Number) result[1]).intValue());
          tasksNum += ((Number) result[1]).intValue();
        }
        for (Map.Entry me : hm.entrySet()) {
          JSONObject statJson = new JSONObject();
          statJson.put("name", me.getKey());
          statJson.put("value", me.getValue());
          statusStats.put(statJson);
        }
      }
      projectJson.put("statusStats", statusStats);
      projectJson.put("totalNumberTasks", tasksNum);
      return Response.ok(projectJson.toString()).build();
    } catch (Exception e) {
      LOG.error("Can't get Statistics for project {}", id, e);
      return Response.serverError().entity(e.getMessage()).build();
    }
  }

  @GET
  @Path("users/{query}/{projectName}")
  @RolesAllowed("users")
  @Produces(MediaType.APPLICATION_JSON)
  @Operation(summary = "Gets users by query and project name", method = "GET", description = "This returns users by query and project name")
  @ApiResponses(value = { @ApiResponse(responseCode = "200", description = "Request fulfilled") })
  public Response getUsersByQueryAndProjectName(@Parameter(description = "Query", required = true) @PathParam("query") String query,
                                                @Parameter(description = "projectName", required = true) @PathParam("projectName") String projectName) {
    try {
      ListAccess<User> usersList = userService.findUserByName(query, false);
      JSONArray usersJsonArray = new JSONArray();
      for (User user : usersList.load(0, UserUtil.SEARCH_LIMIT)) {
        JSONObject userJson = new JSONObject();
        Space space = spaceService.getSpaceByPrettyName(projectName);
        if (space == null || spaceService.isMember(space, user.getUsername())) {
          userJson.put("username", user.getUsername());
          userJson.put("fullname", user.getDisplayName());
          userJson.put("avatar", user.getAvatar());
          usersJsonArray.put(userJson);
        }
      }
      return Response.ok(usersJsonArray.toString()).build();
    } catch (Exception e) {
      LOG.error("Can't get Users ", e);
      return Response.serverError().entity(e.getMessage()).build();
    }
  }

  private JSONArray buildJSON(JSONArray projectsJsonArray,
                              List<ProjectDto> projects,
                              boolean participatorParam,
                              boolean cardParam) throws JSONException {

    Identity currentUser = ConversationState.getCurrent().getIdentity();
    Set<String> favoriteProjectIds = FavoriteUtil.getFavoriteObjectIds(favoriteService, identityManager, ProjectPermanentLinkPlugin.OBJECT_TYPE);
    Map<Long, JSONObject> viewableProjects = new LinkedHashMap<>();
    for (ProjectDto project : projects) {
      if (project.canView(currentUser)) {
        boolean favorite = favoriteProjectIds.contains(String.valueOf(project.getId()));
        JSONObject projectJson = buildJsonProject(project, participatorParam, favorite);
        projectsJsonArray.put(projectJson);
        viewableProjects.put(project.getId(), projectJson);
      }
    }
    if (cardParam && !viewableProjects.isEmpty()) {
      addStatistics(viewableProjects);
      addSpaceCards(viewableProjects.values(), currentUser);
    }
    return projectsJsonArray;
  }

  /**
   * Adds to each project its open tasks, in total and per status, reading the
   * statuses and the counts of all of them at once.
   */
  private void addStatistics(Map<Long, JSONObject> projects) throws JSONException {
    List<Long> projectIds = new ArrayList<>(projects.keySet());
    Map<Long, List<StatusDto>> statuses = statusService.getStatusesByProjectIds(projectIds);
    Map<Long, Map<String, Long>> counts = new HashMap<>();
    for (Object[] row : taskService.countTaskStatusByProjects(projectIds)) {
      counts.computeIfAbsent(((Number) row[0]).longValue(), id -> new HashMap<>())
            .put((String) row[1], ((Number) row[2]).longValue());
    }
    for (Map.Entry<Long, JSONObject> project : projects.entrySet()) {
      Map<String, Long> projectCounts = counts.getOrDefault(project.getKey(), Collections.emptyMap());
      // tasks are counted by status name: of two statuses of one name, the highest rank stands for both
      Map<String, Integer> ranks = new LinkedHashMap<>();
      statuses.getOrDefault(project.getKey(), Collections.emptyList())
              .forEach(status -> ranks.put(status.getName(), status.getRank()));
      JSONArray statusStats = new JSONArray();
      for (Map.Entry<String, Integer> status : ranks.entrySet()) {
        JSONObject statusJson = new JSONObject();
        statusJson.put("name", status.getKey());
        statusJson.put("rank", status.getValue());
        statusJson.put("value", projectCounts.getOrDefault(status.getKey(), 0L));
        statusStats.put(statusJson);
      }
      JSONObject statistics = new JSONObject();
      statistics.put("totalNumberTasks", projectCounts.values().stream().mapToLong(Long::longValue).sum());
      statistics.put("statusStats", statusStats);
      project.getValue().put("statistics", statistics);
    }
  }

  /**
   * Adds to each space project the fields its card and the space's hover card
   * read, as the space REST service gives them. A hidden space the user may not
   * view is left out, as that service refuses it.
   */
  private void addSpaceCards(Collection<JSONObject> projects, Identity currentUser) throws JSONException {
    Set<String> favoriteSpaceIds = null;
    String username = currentUser.getUserId();
    for (JSONObject project : projects) {
      JSONObject spaceDetails = project.optJSONObject("spaceDetails");
      Space space = spaceDetails == null ? null : spaceService.getSpaceById(spaceDetails.getString("id"));
      if (space == null) {
        continue;
      }
      // the visibility rule of social's SpaceRest#buildSpaceResponse, to keep matching
      boolean canView = spaceService.canViewSpace(space, username);
      if (!canView && Space.HIDDEN.equals(space.getVisibility())) {
        continue;
      }
      JSONObject spaceCard = new JSONObject();
      spaceCard.put("id", space.getId());
      spaceCard.put("prettyName", space.getPrettyName());
      spaceCard.put("displayName", space.getDisplayName());
      spaceCard.put("groupId", space.getGroupId());
      spaceCard.put("avatarUrl", space.getAvatarUrl());
      spaceCard.put("description", StringEscapeUtils.unescapeHtml4(space.getDescription()));
      spaceCard.put("visibility", space.getVisibility());
      spaceCard.put("membersCount",
                    space.getMembers() == null ? 0 : Arrays.stream(space.getMembers()).distinct().count());
      if (canView) {
        if (favoriteSpaceIds == null) {
          favoriteSpaceIds = FavoriteUtil.getFavoriteObjectIds(favoriteService,
                                                               identityManager,
                                                               Space.DEFAULT_SPACE_METADATA_OBJECT_TYPE);
        }
        spaceCard.put("isMember", spaceService.isMember(space, username));
        spaceCard.put("canEdit", spaceService.canManageSpace(space, username));
        spaceCard.put("canRedactOnSpace", spaceService.canRedactOnSpace(space, currentUser));
        spaceCard.put("isFavorite", String.valueOf(favoriteSpaceIds.contains(space.getId())));
      }
      project.put("spaceCard", spaceCard);
    }
  }

  private JSONObject buildJsonProject(ProjectDto project, boolean participatorParam, boolean favorite) throws JSONException {

    long projectId = project.getId();
    Space space = null;
    Set<String> projectManagers = projectService.getManager(projectId);
    Set<String> managers = new LinkedHashSet();
    Set<String> projectParticipators = projectService.getParticipator(projectId);
    Set<String> participators = new LinkedHashSet();
    JSONArray participatorsDetail = new JSONArray();
    JSONArray managersDetail = new JSONArray();
    JSONObject projectJson = new JSONObject();

    if (projectManagers.size() > 0) {
      for (String permission : projectService.getManager(projectId)) {
        if (permission != null) {
          int index = permission.indexOf(':');
          if (index > -1) {
            String groupId = permission.substring(index + 1);
            space = spaceService.getSpaceByGroupId(groupId);
            if (space != null) {
              managers.addAll(Arrays.asList(space.getManagers()));
              JSONObject manager = new JSONObject();
              manager.put("id", "space:" + space.getPrettyName());
              manager.put("remoteId", space.getPrettyName());
              manager.put("providerId", "space");
              JSONObject profile = new JSONObject();
              profile.put("fullName", space.getDisplayName());
              profile.put("originalName", space.getGroupId());
              profile.put("avatarUrl", "/portal/rest/v1/social/spaces/" + space.getPrettyName() + "/avatar");
              manager.put("profile", profile);
              managersDetail.put(manager);
            }

          } else {
            User user_ = UserUtil.getUser(permission);
            if (user_ != null) {
              managers.add(permission);
              JSONObject manager = new JSONObject();
              manager.put("id", "organization:" + permission);
              manager.put("remoteId", permission);
              manager.put("providerId", "organization");
              JSONObject profile = new JSONObject();
              profile.put("fullName", user_.getDisplayName());
              profile.put("avatarUrl", user_.getAvatar());
              manager.put("profile", profile);
              managersDetail.put(manager);
            }
          }
        }
      }
    }

    if (projectParticipators.size() > 0 && participatorParam) {
      for (String permission : projectParticipators) {
        if (permission != null) {
          int index = permission.indexOf(':');
          if (index > -1) {
            String groupId = permission.substring(index + 1);
            Space spaceP = spaceService.getSpaceByGroupId(groupId);
            if (spaceP != null) {
              participators.addAll(Arrays.asList(spaceP.getMembers()));
              JSONObject participator = new JSONObject();
              participator.put("id", "space:" + spaceP.getPrettyName());
              participator.put("remoteId", spaceP.getPrettyName());
              participator.put("providerId", "space");
              // the project names the space by its group, which a rename of the space leaves as it was
              participator.put("groupId", spaceP.getGroupId());
              JSONObject profile = new JSONObject();
              profile.put("fullName", spaceP.getDisplayName());
              profile.put("originalName", spaceP.getPrettyName());
              profile.put("avatarUrl", "/portal/rest/v1/social/spaces/" + spaceP.getPrettyName() + "/avatar");
              participator.put("profile", profile);
              participatorsDetail.put(participator);
            } else {
              projectParticipators.remove(permission);
            }
          } else {
            User user_ = UserUtil.getUser(permission);
            if (user_ != null) {
              participators.add(permission);
              JSONObject participator = new JSONObject();
              participator.put("id", "organization:" + permission);
              participator.put("remoteId", permission);
              participator.put("providerId", "organization");
              JSONObject profile = new JSONObject();
              profile.put("fullName", user_.getDisplayName());
              profile.put("avatarUrl", user_.getAvatar());
              participator.put("profile", profile);
              participatorsDetail.put(participator);
            }
          }
        }
      }

    }
    if (participators.size() > 0) {
      JSONArray participatorsJsonArray = new JSONArray();
      for (String usr : participators) {
        JSONObject participator = new JSONObject();
        User user_ = UserUtil.getUser(usr);
        if (user_ != null) {
          participator.put("username", user_.getUsername());
          participator.put("email", user_.getEmail());
          participator.put("displayName", user_.getDisplayName());
          participator.put("avatar", user_.getAvatar());
          participator.put("url", user_.getUrl());
          participator.put("enable", user_.isEnable());
          participator.put("deleted", user_.isDeleted());
          participatorsJsonArray.put(participator);
        }
      }
      projectJson.put("participatorIdentities", participatorsJsonArray);
    }

    if (managers.size() > 0) {
      JSONArray managersJsonArray = new JSONArray();
      for (String usr : managers) {
        JSONObject manager = new JSONObject();
        User user_ = UserUtil.getUser(usr);
        if (user_ != null) {
          manager.put("username", user_.getUsername());
          manager.put("email", user_.getEmail());
          manager.put("displayName", user_.getDisplayName());
          manager.put("avatar", user_.getAvatar());
          manager.put("url", user_.getUrl());
          manager.put("enable", user_.isEnable());
          manager.put("deleted", user_.isDeleted());
          managersJsonArray.put(manager);
        }
      }
      projectJson.put("managerIdentities", managersJsonArray);
    }

    if (space != null) {
      JSONObject spaceJson = new JSONObject();
      spaceJson.put("prettyName", space.getPrettyName());
      spaceJson.put("url", space.getUrl());
      spaceJson.put("displayName", space.getDisplayName());
      spaceJson.put("id", space.getId());
      spaceJson.put("avatarUrl", space.getAvatarUrl());
      spaceJson.put("description", space.getDescription());
      projectJson.put("space", space);
      projectJson.put("spaceDetails", spaceJson);
    }

    projectJson.put("id", projectId);
    projectJson.put("name", project.getName());
    projectJson.put("color", project.getColor());
    projectJson.put("participator", projectParticipators);
    //remove the redundancy from the participatorsDetails
    projectJson.put("participatorsDetail", participatorsDetail.toList().stream().distinct().toArray());
    projectJson.put("hiddenOn", project.getHiddenOn());
    projectJson.put("manager", projectService.getManager(projectId));
    projectJson.put("managersDetail", managersDetail);
    // projectJson.put("children", projectService.getSubProjects(projectId, 0, -1));
    projectJson.put("dueDate", project.getDueDate());
    projectJson.put("description", project.getDescription());
    // projectJson.put("status", statusService.getStatus(projectId));
    projectJson.put("canManage", project.canEdit(ConversationState.getCurrent().getIdentity()));
    projectJson.put("favorite", favorite);
    return projectJson;
  }

  @POST
  @Path("createproject")
  @RolesAllowed("users")
  @Operation(summary = "Adds a project", method = "POST", description = "This Adds project")
  @ApiResponses(value = {
          @ApiResponse(responseCode = "200", description = "Request fulfilled"),
          @ApiResponse(responseCode = "400", description = "Invalid query input"),
          @ApiResponse(responseCode = "403", description = "Unauthorized operation"),
          @ApiResponse(responseCode = "404", description = "Resource not found") })
  public Response createProject(@RequestBody(description = "Project object to create", required = true) ProjectDto projectDto) {
    try {
      String currentUser = ConversationState.getCurrent().getIdentity().getUserId();
      if (currentUser == null) {
        return Response.status(Response.Status.FORBIDDEN).build();
      }

      if (projectDto.getName() == null || projectDto.getName().isEmpty()) {
        return Response.status(Response.Status.NOT_FOUND).build();
      }
      String description = StringUtil.encodeInjectedHtmlTag(projectDto.getDescription());
      ProjectDto project;
      Space space = null;
      if (StringUtils.isNotBlank(projectDto.getSpaceName())) {
        space = spaceService.getSpaceByPrettyName(projectDto.getSpaceName());
        if (space == null) {
          LOG.warn("User {} attempts to create a project under a non existing space {}", currentUser, projectDto.getSpaceName());
          return Response.status(Response.Status.UNAUTHORIZED).build();
        }
      }
      if (space != null) {
        if (!spaceService.isMember(space, currentUser)) {
          LOG.warn("User {} attempts to create a project under a non authorized space {}",
                   currentUser,
                   projectDto.getSpaceName());
          return Response.status(Response.Status.UNAUTHORIZED).build();
        }
        List<String> memberships = UserUtil.getSpaceMemberships(space.getGroupId());
        Set<String> managers = new HashSet<String>(Arrays.asList(memberships.get(0)));
        Set<String> participators = new HashSet<String>(Arrays.asList(memberships.get(1)));
        project = ProjectUtil.newProjectInstanceDto(projectDto.getName(), description, managers, participators);
      } else if ((projectDto.getManager() != null && projectDto.getManager().size() != 0)
          || (projectDto.getParticipator() != null && projectDto.getParticipator().size() != 0)) {
        Set<String> managers = new HashSet<String>();
        if (projectDto.getManager().size() == 0) {
          managers.add(currentUser);
        } else {
          projectDto.getManager().forEach(name -> {
            managers.add(name);
          });
        }
        Set<String> paticipator = new HashSet<String>();
        if (projectDto.getParticipator() != null) {
          projectDto.getParticipator().forEach(name -> {
            paticipator.add(name);
          });
        }
        if (!isMemberOfSpacesNamedBy(currentUser, managers, paticipator)) {
          LOG.warn("User {} attempts to create a project shared with the group of a space they are not a member of", currentUser);
          return Response.status(Response.Status.UNAUTHORIZED).build();
        }
        project = ProjectUtil.newProjectInstanceDto(projectDto.getName(), description, managers, paticipator);
      } else {
        project = ProjectUtil.newProjectInstanceDto(projectDto.getName(), description, currentUser);
      }
      if (projectDto.getParent() != null) {
        Long parentId = projectDto.getParent().getId();
        ProjectDto parent = projectService.getProject(parentId);
        if (!parent.canEdit(ConversationState.getCurrent().getIdentity())) {
          return Response.status(Response.Status.UNAUTHORIZED).build();
        }
        project = projectService.createProject(project, parentId);
      } else {
        project = projectService.createProject(project);
        statusService.createInitialStatuses(project);
      }

      EntityEncoder encoder = HTMLEntityEncoder.getInstance();
      JSONObject result = new JSONObject();
      result.put("id", project.getId());
      result.put("name", encoder.encode(project.getName()));
      result.put("color", "transparent");

      return Response.ok(result.toString()).build();
    } catch (Exception e) {
      LOG.error("Can't create Project", e);
      return Response.serverError().entity(e.getMessage()).build();
    }
  }

  @PUT
  @Path("updateproject/{projectId}")
  @Produces(MediaType.APPLICATION_JSON)
  @RolesAllowed("users")
  @Operation(summary = "Update Project", method = "POST", description = "This Update Project info")
  @ApiResponses(value = {
          @ApiResponse(responseCode = "200", description = "Request fulfilled"),
          @ApiResponse(responseCode = "400", description = "Invalid query input"),
          @ApiResponse(responseCode = "403", description = "Unauthorized operation"),
          @ApiResponse(responseCode = "404", description = "Resource not found") })
  public Response updateProject(@Parameter(description = "projectId", required = true) @PathParam("projectId") long projectId,
                                @RequestBody(description = "Project object to update", required = true) ProjectDto projectDto) {
    try {
      if (projectDto.getName() == null) {
        return Response.status(Response.Status.NOT_FOUND).build();
      }
      Identity identity = ConversationState.getCurrent().getIdentity();
      if (projectDto.getParent() != null && !projectDto.getParent().toString().isEmpty()) {
        Long parentId = Long.parseLong(projectDto.getParent().toString());
        try {
          if (!projectService.getProject(parentId).canEdit(identity)) {
            return Response.status(Response.Status.UNAUTHORIZED).build();
          }
        } catch (EntityNotFoundException ex) {
        }
      }
      if (!projectService.getProject(projectId).canEdit(identity)) {
        return Response.status(Response.Status.UNAUTHORIZED).build();
      }
      if (!isMemberOfSpacesAddedBy(identity.getUserId(), projectId, projectDto)) {
        LOG.warn("User {} attempts to share a project with the group of a space they are not a member of", identity.getUserId());
        return Response.status(Response.Status.UNAUTHORIZED).build();
      }

      Map<String, String[]> fields = new HashMap<String, String[]>();
      Map<String, Set<String>> fieldsSet = new HashMap<>();
      fields.put("name", new String[] { projectDto.getName() });
      String description = StringUtil.encodeInjectedHtmlTag(projectDto.getDescription());
      fields.put("description", new String[] { description });
      if (projectDto.getParent() != null) {
        fields.put("parent", new String[] { projectDto.getParent().toString() });
      }
      if (projectDto.getManager() != null) {
        Set<String> managers = new HashSet<String>();
        projectDto.getManager().forEach(name -> {
          managers.add(name);
        });
        String[] array = managers.toArray(new String[0]);
        fieldsSet.put("manager", managers);
        fields.put("manager", array);
      }

      if (projectDto.getParticipator() != null) {
        Set<String> participators = new HashSet<String>();
        projectDto.getParticipator().forEach(name -> {
          participators.add(name);
        });
        String[] array = participators.toArray(new String[0]);
        fieldsSet.put("participator", participators);
        fields.put("participator", array);
      }

      ProjectDto project = ProjectUtil.saveProjectField(projectService, projectId, fields);
      projectService.updateProjectNoReturn(project);
      return Response.ok(Response.Status.OK).build();
    } catch (Exception e) {
      LOG.error("Can't update Project {}", projectId, e);
      return Response.serverError().entity(e.getMessage()).build();
    }
  }

  @DELETE
  @Path("{projectId}")
  @Consumes(MediaType.APPLICATION_JSON)
  @RolesAllowed("users")
  @Operation(summary = "Delete Project", method = "DELETE", description = "This deletes the Project")
  @ApiResponses(value = { @ApiResponse(responseCode = "204", description = "Project deleted"),
      @ApiResponse(responseCode = "400", description = "Invalid query input"),
      @ApiResponse(responseCode = "401", description = "User not authorized to delete the Project"),
      @ApiResponse(responseCode = "500", description = "Internal server error") })
  public Response deleteProject(@Parameter(description = "projectId", required = true) @PathParam("projectId") Long projectId,
                                @Parameter(description = "deleteChild") @Schema(defaultValue = "false") @QueryParam("deleteChild") Boolean deleteChild,
                                @Parameter(description = "Offset") @Schema(defaultValue = "0") @QueryParam("offset") int offset,
                                @Parameter(description = "Limit") @Schema(defaultValue = "-1") @QueryParam("limit") int limit) {
    try {
      Identity identity = ConversationState.getCurrent().getIdentity();
      ProjectDto project = projectService.getProject(projectId);
      if (!project.canEdit(identity)) {
        return Response.status(Response.Status.UNAUTHORIZED).build();
      } else if (deleteChild) {
        List<ProjectDto> childs = projectService.getSubProjects(projectId, offset, limit);
        for (ProjectDto child : childs) {
          if (!child.canEdit(identity)) {
            return Response.status(Response.Status.UNAUTHORIZED).build();
          }
        }
      }

      projectService.removeProject(projectId, deleteChild);
      return Response.noContent().build();
    } catch (Exception e) {
      LOG.error("Can't deleteProject {}", projectId, e);
      return Response.serverError().entity(e.getMessage()).build();
    }
  }

  @POST
  @Path("cloneproject")
  @RolesAllowed("users")
  @Operation(summary = "Clone a project", method = "POST", description = "This Clone project")
  @ApiResponses(value = { @ApiResponse(responseCode = "200", description = "Request fulfilled"),
          @ApiResponse(responseCode = "400", description = "Invalid query input"),
          @ApiResponse(responseCode = "403", description = "Unauthorized operation"),
          @ApiResponse(responseCode = "404", description = "Resource not found") })
  public Response cloneProject(@Parameter(description = "Project object to clone", required = true) ProjectDto projectDto) {
    try {
      ProjectDto currentProject = projectService.getProject(projectDto.getId());
      if (!currentProject.canEdit(ConversationState.getCurrent().getIdentity())) {
        return Response.status(Response.Status.UNAUTHORIZED).build();
      }
      ProjectDto project = projectService.cloneProject(projectDto.getId(), Boolean.parseBoolean("true")); // Can throw
                                                                                                          // ProjectNotFoundException

      EntityEncoder encoder = HTMLEntityEncoder.getInstance();
      JSONObject result = new JSONObject();
      result.put("id", project.getId());
      result.put("name", encoder.encode(project.getName()));
      result.put("color", project.getColor());

      return Response.ok(Response.Status.OK).build();
    } catch (Exception e) {
      LOG.error("Can't clone Project {}", projectDto.getId(), e);
      return Response.serverError().entity(e.getMessage()).build();
    }
  }

  @PUT
  @Path("changeProjectColor/{projectId}")
  @Produces(MediaType.APPLICATION_JSON)
  @RolesAllowed("users")
  @Operation(summary = "Change Project Color", method = "POST", description = "This change Project Color")
  @ApiResponses(value = { @ApiResponse(responseCode = "200", description = "Request fulfilled"),
          @ApiResponse(responseCode = "400", description = "Invalid query input"),
          @ApiResponse(responseCode = "403", description = "Unauthorized operation"),
          @ApiResponse(responseCode = "404", description = "Resource not found") })
  public Response changeProjectColor(@Parameter(description = "projectId", required = true) @PathParam("projectId") Long projectId,
                                     @Parameter(description = "color") @Schema(defaultValue = "null") @QueryParam("color") String color) {
    try {
      Map<String, String[]> fields = new HashMap<String, String[]>();
      fields.put("color", new String[] { color });

      ProjectDto project = projectService.getProject(projectId);
      if (!project.canEdit(ConversationState.getCurrent().getIdentity())) {
        return Response.status(Response.Status.UNAUTHORIZED).build();
      }

      project = ProjectUtil.saveProjectField(projectService, projectId, fields);
      projectService.updateProjectNoReturn(project);
      return Response.ok(Response.Status.OK).build();
    } catch (Exception e) {
      LOG.error("Can't change Project Color {}", projectId, e);
      return Response.serverError().entity(e.getMessage()).build();
    }
  }

  @GET
  @Path("projectParticipants/{idProject}/{term}")
  @RolesAllowed("users")
  @Produces(MediaType.APPLICATION_JSON)
  @Operation(summary = "Gets participants", method = "GET", description = "This returns participants in project")
  @ApiResponses(value = { @ApiResponse(responseCode = "200", description = "Request fulfilled") })
  public Response getProjectParticipants(@Parameter(description = "Project id", required = true) @PathParam("idProject") long idProject,
                                         @Parameter(description = "User name search information") @PathParam("term") String term,
                                         @Parameter(description = "Include or not current user") @QueryParam("includeCurrentUser") boolean includeCurrentUser) {

    Identity currentUser = ConversationState.getCurrent().getIdentity();
    Set<String> participants = projectService.getParticipator(idProject);
    Set<String> managers = projectService.getManager(idProject);
    managers.forEach(manager -> {
      participants.add(manager);
    });
    try {
      JSONArray usersJsonArray = new JSONArray();
      Set<org.exoplatform.social.core.identity.model.Identity> userIdentities = new HashSet<>();
      Type type = Type.valueOf(Type.MEMBER.name().toUpperCase());
      ProfileFilter profileFilter = new ProfileFilter();
      profileFilter.setName(term);
      for (String participant : participants) {
        int index = participant.indexOf(':');
        if (index > -1) {
          String groupId = participant.substring(index + 1);
          Space space = spaceService.getSpaceByGroupId(groupId);
          ListAccess<org.exoplatform.social.core.identity.model.Identity> spaceIdentitiesListAccess =
                                                                                                    identityManager.getSpaceIdentityByProfileFilter(space,
                                                                                                                                                    profileFilter,
                                                                                                                                                    type,
                                                                                                                                                    true);
          org.exoplatform.social.core.identity.model.Identity[] spaceIdentities = spaceIdentitiesListAccess.load(0, 21);
          if (spaceIdentities.length > 0) {
            for (org.exoplatform.social.core.identity.model.Identity spaceMember : spaceIdentities) {
              if (!StringUtils.equals(spaceMember.getRemoteId(), currentUser.getUserId()) || includeCurrentUser) {
                userIdentities.add(spaceMember);
              }
            }
          }
        } else {
          if ((!StringUtils.equals(currentUser.getUserId(), participant) || includeCurrentUser) && participant.contains(term)) {
            org.exoplatform.social.core.identity.model.Identity userIdentity =
                                                                             identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME,
                                                                                                                 participant);
            userIdentities.add(userIdentity);
          }
        }
      }
      userIdentities.forEach(userIdentity -> {
        addParticipantToUserList(usersJsonArray, userIdentity);
      });

      return Response.ok(usersJsonArray.toString()).build();
    } catch (Exception e) {
      LOG.error("Can't get Project Participants {}", idProject, e);
      return Response.serverError().entity(e.getMessage()).build();
    }
  }

  /**
   * Applies, to the managers and participants a client gives a project, the
   * rule a project created under a space is held to: the user is a member of
   * the space. A manager or participant entry ({@code <role>:<group>}) naming
   * a group under {@code /spaces/} gives the project to that space, so the
   * group must be the one of an existing space the user is a member of, as
   * the space itself holds it: a group written in another form, which a lookup
   * may still resolve to a space, is refused. A group under {@code /spaces/}
   * that is no space's group is refused as well, so that a refusal does not
   * tell a space the user can't see from one that doesn't exist. Entries
   * naming a user or a group outside the spaces are not concerned.
   *
   * @param username the user creating or updating the project
   * @param managers the manager entries given for the project
   * @param participators the participant entries given for the project
   * @return true when every space group the entries name is the group of a
   *         space the user is a member of
   */
  private boolean isMemberOfSpacesNamedBy(String username, Set<String> managers, Set<String> participators) {
    Set<String> entries = new HashSet<>(managers);
    entries.addAll(participators);
    for (String entry : entries) {
      int index = entry == null ? -1 : entry.indexOf(':');
      String groupId = index < 0 ? null : entry.substring(index + 1);
      if (groupId != null && isUnderSpacesInAnyForm(groupId)) {
        Space space = spaceService.getSpaceByGroupId(groupId);
        if (space == null || !groupId.equals(space.getGroupId()) || !spaceService.isMember(space, username)) {
          return false;
        }
      }
    }
    return true;
  }

  /**
   * Tells whether a group is under {@code /spaces/} once written in its plain
   * form (letters without case, accents, marks or the sharp s), since the
   * project's lists are compared with the groups without regard to the form
   * they are written in.
   *
   * @param groupId the group of an entry
   * @return true when the group, so written, starts with {@code /spaces/}
   */
  private static boolean isUnderSpacesInAnyForm(String groupId) {
    String plain = COMBINING_MARKS.matcher(Normalizer.normalize(groupId, Normalizer.Form.NFKD)).replaceAll("");
    return plain.replace("\u00df", "s")
                .replace("\u1e9e", "s")
                .toLowerCase(Locale.ROOT)
                .startsWith(SpaceUtils.SPACE_GROUP_PREFIX);
  }

  /**
   * Applies {@link #isMemberOfSpacesNamedBy(String, Set, Set)} to the entries
   * an update adds to the managers and to the participants of a project. An
   * entry the project already holds in the same list is kept as it is, so
   * that a user who edits the project without being a member of a space it
   * already names can still save it.
   *
   * @param username the user updating the project
   * @param projectId the project updated
   * @param update the project as the client sends it
   * @return true when every space group the update adds is the group of a
   *         space the user is a member of
   */
  private boolean isMemberOfSpacesAddedBy(String username, long projectId, ProjectDto update) {
    return isMemberOfSpacesNamedBy(username,
                                   entriesAdded(update.getManager(), projectService.getManager(projectId)),
                                   entriesAdded(update.getParticipator(), projectService.getParticipator(projectId)));
  }

  private static Set<String> entriesAdded(Set<String> received, Set<String> stored) {
    Set<String> added = received == null ? new HashSet<>() : new HashSet<>(received);
    if (stored != null) {
      added.removeAll(stored);
    }
    return added;
  }

  private void addParticipantToUserList(JSONArray usersJsonArray,
                                        org.exoplatform.social.core.identity.model.Identity userIdentity) {
    if (userIdentity.isEnable() && !userIdentity.isDeleted()) {
      JSONObject userJson = new JSONObject();
      try {
        userJson.put("id", "@" + userIdentity.getRemoteId());
        String fullName = userIdentity.getProfile().getFullName();
        if(taskService.isExternal(userIdentity.getRemoteId())){
          fullName += " " + "(" + TaskUtil.getResourceBundleLabel(new Locale(TaskUtil.getUserLanguage(userIdentity.getProfile().getId())), "external.label.tag") + ")";
        }
        userJson.put("name", fullName);
        userJson.put("avatar", userIdentity.getProfile().getAvatarUrl());
        userJson.put("type", "contact");
        usersJsonArray.put(userJson);
      } catch (JSONException e) {
        throw new IllegalStateException("Error while adding participant to JSONArray", e);
      }
    }
  }

}
