/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2026 Meeds Association contact@meeds.io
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
package io.meeds.task.mcp;

import static io.meeds.mcp.server.tool.util.McpToolPluginUtils.getInteger;
import static io.meeds.mcp.server.tool.util.McpToolPluginUtils.transformHtmlContent;
import static io.meeds.mcp.server.util.McpToolUtils.formatDate;
import static io.meeds.mcp.server.util.McpToolUtils.toDate;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.DayOfWeek;
import java.time.temporal.TemporalAdjusters;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.TimeZone;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import jakarta.persistence.NoResultException;

import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.container.component.RequestLifeCycle;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.services.resources.LocaleConfig;
import org.exoplatform.services.resources.LocaleConfigService;
import org.exoplatform.services.resources.ResourceBundleService;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.space.SpaceUtils;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;
import org.exoplatform.social.core.utils.MentionUtils;
import org.exoplatform.social.metadata.favorite.FavoriteService;
import org.exoplatform.social.metadata.favorite.model.Favorite;
import org.exoplatform.task.dao.OrderBy;
import org.exoplatform.task.dao.ProjectQuery;
import org.exoplatform.task.dao.TaskGrouping;
import org.exoplatform.task.dao.TaskQuery;
import org.exoplatform.task.domain.Priority;
import org.exoplatform.task.dto.ChangeLogEntry;
import org.exoplatform.task.dto.CommentDto;
import org.exoplatform.task.dto.CommentsSummaryDto;
import org.exoplatform.task.dto.LabelDto;
import org.exoplatform.task.dto.ProjectDto;
import org.exoplatform.task.dto.ProjectTaskCountDto;
import org.exoplatform.task.dto.StatusDto;
import org.exoplatform.task.dto.TaskDto;
import org.exoplatform.task.dto.TaskGroupCountDto;
import org.exoplatform.task.exception.EntityNotFoundException;
import org.exoplatform.task.model.TaskChangeFilter;
import org.exoplatform.task.model.TaskChanges;
import org.exoplatform.task.model.TaskFieldChange;
import org.exoplatform.task.model.TaskTextSearchResult;
import org.exoplatform.task.service.CommentService;
import org.exoplatform.task.service.LabelService;
import org.exoplatform.task.service.ProjectService;
import org.exoplatform.task.service.StatusService;
import org.exoplatform.task.service.TaskService;
import org.exoplatform.task.util.ProjectUtil;
import org.exoplatform.task.util.TaskUtil;
import org.exoplatform.task.util.UserUtil;

import io.meeds.mcp.server.plugin.McpToolPlugin;
import io.meeds.mcp.server.model.ActingIdentity;
import io.meeds.mcp.server.util.McpToolUtils;
import io.meeds.portal.permlink.model.PermanentLinkObject;
import io.meeds.portal.permlink.service.PermanentLinkService;
import io.meeds.social.space.plugin.SpaceAclPlugin;
import io.meeds.social.util.JsonUtils;
import io.meeds.task.mcp.model.ProjectActivityModel;
import io.meeds.task.mcp.model.ProjectCollectionModel;
import io.meeds.task.mcp.model.ProjectLabel;
import io.meeds.task.mcp.model.ProjectListItemModel;
import io.meeds.task.mcp.model.ProjectModel;
import io.meeds.task.mcp.model.ProjectScope;
import io.meeds.task.mcp.model.ProjectStatisticsModel;
import io.meeds.task.mcp.model.ProjectStatus;
import io.meeds.task.mcp.model.TaskAssigneeModel;
import io.meeds.task.mcp.model.TaskChangeLog;
import io.meeds.task.mcp.model.TaskCollectionModel;
import io.meeds.task.mcp.model.TaskCommentCollectionModel;
import io.meeds.task.mcp.model.TaskCommentModel;
import io.meeds.task.mcp.model.TaskListItemModel;
import io.meeds.task.mcp.util.TaskDescriptionText;
import io.meeds.task.mcp.util.WorkingDays;
import io.meeds.task.mcp.model.ProjectTaskCountModel;
import io.meeds.task.mcp.model.StatusTaskCountModel;
import io.meeds.task.mcp.model.TaskGroupCountModel;
import io.meeds.task.mcp.model.TaskOverviewCountModel;
import io.meeds.task.mcp.model.TaskOverviewModel;
import io.meeds.task.mcp.model.TaskModel;
import io.meeds.task.mcp.model.TaskSearchCollectionModel;
import io.meeds.task.mcp.model.TaskSearchResultModel;
import io.meeds.task.mcp.model.TaskStatusMove;
import io.meeds.task.mcp.model.TaskWithChangeLogModel;
import io.meeds.task.mcp.model.TaskWithChangesModel;
import io.meeds.task.mcp.model.TaskChange;
import io.meeds.task.plugin.ProjectPermanentLinkPlugin;
import io.meeds.task.plugin.TaskAclPlugin;
import io.meeds.task.plugin.TaskPermanentLinkPlugin;

import lombok.SneakyThrows;

@Service
@Profile("mcp-server")
public class TaskMcpTool implements McpToolPlugin {

  /**
   * The most boards a {@code list_tasks} answer grouped by project lists, the
   * ones with the most selected tasks first; {@code project_count} still
   * counts them all (EXO-94250).
   */
  public static final int               MAX_PROJECT_COUNTS              = 100;

  /** The most boards the overview of the user's tasks lists (EXO-98009). */
  public static final int               MAX_OVERVIEW_PROJECTS           = 5;

  /** The {@code group_by} of a list_tasks answer counted board by board. */
  public static final String            GROUP_BY_PROJECT                = "project";

  /** The {@code group_by} of a list_tasks answer counted by assignee. */
  public static final String            GROUP_BY_ASSIGNEE               = "assignee";

  /** The {@code group_by} of a list_tasks answer counted by status name. */
  public static final String            GROUP_BY_STATUS                 = "status";

  /** The {@code group_by} of a list_tasks answer counted by label. */
  public static final String            GROUP_BY_LABEL                  = "label";

  /** The {@code group_by} of a list_tasks answer counted by due period. */
  public static final String            GROUP_BY_DUE_PERIOD             = "due_period";

  /** The due period of the tasks due before today. */
  public static final String            DUE_PERIOD_OVERDUE              = "overdue";

  /** The due period of the tasks due from today to the end of the week. */
  public static final String            DUE_PERIOD_THIS_WEEK            = "this_week";

  /** The due period of the tasks due in the next week. */
  public static final String            DUE_PERIOD_NEXT_WEEK            = "next_week";

  /** The due period of the tasks due after the next week. */
  public static final String            DUE_PERIOD_LATER                = "later";

  /** The due period of the tasks with no due date. */
  public static final String            DUE_PERIOD_NONE                 = "none";

  /** The relation of a list_assigned_tasks item assigned to the user. */
  public static final String            RELATION_ASSIGNEE               = "assignee";

  /**
   * The relation of a list_assigned_tasks item the user is a coworker of
   * without being its assignee.
   */
  public static final String            RELATION_COWORKER               = "coworker";

  /** How many projects a scan of the projects of a space reads at a time. */
  static final int                      SPACE_SCAN_CHUNK                = 50;

  /**
   * The most items a list tool returns at a time, whatever limit it is given:
   * the "max 100" the tool definitions state, kept apart from the search
   * window of {@link TaskService} so that retuning one never changes the
   * other.
   */
  private static final int              MAX_LIMIT                       = 100;

  private static final int              MAX_TO_LOAD                     = 100;

  /**
   * The most tasks list_project_activity_since returns, both lists together:
   * each one carries its change log and comments of the period.
   */
  private static final int              MAX_ACTIVITY_TASKS              = 20;

  /** The page size list_project_activity_since reads the tasks by. */
  private static final int              ACTIVITY_PAGE_SIZE              = 10;

  /** The refusal of a task the user can't edit. */
  static final String                   MSG_TASK_NOT_EDITABLE           =
                                                              "Task with identifier '%s' is not editable for user '%s'";

  private static final String           MSG_NOT_SCOPE_SPACE_MEMBER      =
                                                              "User '%s' isn't a member of the space this call is limited to";

  private static final String           MSG_SCOPE_UNREADABLE            =
                                                              "The space this call is limited to can't be read, so it can't name a user";

  /**
   * The one answer for a task that does not exist and for a task the current
   * user may not see: it names the identifier the caller gave and no user, so
   * that the answer tells neither from the other.
   */
  static final String                   MSG_TASK_NOT_FOUND              = "Task with identifier '%s' is not found";

  private static final String           MSG_SEARCH_NO_WORD              =
                                                           "A text with a word to search is mandatory: numbers are not searched, a task id goes to get_task_by_id";

  /** A task read's description as plain text, the default (EXO-94958). */
  static final String                   DESCRIPTION_FORMAT_TEXT         = "text";

  /** A task read's description as its markup, for an edit of it. */
  static final String                   DESCRIPTION_FORMAT_HTML         = "html";

  /**
   * What the summary of a grouped call with a limit of 1 adds (EXO-95037):
   * that call is made for the counts and lists no task, so nothing in its
   * answer names one.
   */
  static final String                   COUNTS_ONLY_SUMMARY             =
                                                                    "; counts only, no task is listed (a limit above 1 lists them)";

  private static final String           MSG_DESCRIPTION_DROPS_MARKUP    =
                                                                  "This text drops the description's %s: read it with "
                                                                      + "get_task_by_id and description_format html and edit that "
                                                                      + "markup, or pass keep_formatting false only when the user "
                                                                      + "asked for plain text";

  private static final String           MSG_RELATION                    =
                                                               "Parameter 'relation' is 'assignee' or 'coworker', not '%s'";

  private static final String           MSG_DESCRIPTION_FORMAT          =
                                                               "Parameter 'description_format' is 'text' or 'html', not '%s'";

  private static final String           MSG_LABEL_NOT_FOUND             =
                                                            "Label with identifier '%s' is not found. Available project labels are:%n```json%n%s%n```";

  /** The refusal of a status that is not one of the task's board. */
  static final String                   MSG_STATUS_NOT_FOUND            =
                                                             "Status with identifier '%s' is not found. Available project statuses are:%n```json%n%s%n```";

  private static final String           MSG_TASK_PROJECT_NOT_ACCESSIBLE =
                                                                        "Task project with identifier '%s' is not accessible for the user '%s'";

  private static final String           MSG_TASK_PROJECT_NOT_EDITABLE   =
                                                                      "Task project with identifier '%s' is not editable by the user '%s'";

  private static final String           MSG_TASK_PROJECT_NOT_FOUND      = "Task project with identifier '%s' is not found";

  private static final String           MSG_PROJECT_WITHOUT_STATUS      = "Task project with identifier '%s' has no status";

  private static final int              ISO_DATE_LENGTH                 = "2026-10-14".length();

  private static final Pattern          ISO_OFFSET_SUFFIX               = Pattern.compile("(Z|[+-]\\d{2}:?\\d{2})$");

  private static final String           ARG_CHANGED_SINCE               = "changed_since";

  private static final String           ARG_COMPLETED_SINCE             = "completed_since";

  private static final String           MSG_OVERDUE_COMPLETED           =
                                                              "overdue_only lists open tasks and completed_since completed ones: "
                                                                  + "pass one of them, not both";

  private static final String           MSG_OVERDUE_COMPLETED_ONLY      =
                                                                   "overdue_only lists open tasks and completed_only completed ones: "
                                                                       + "pass one of them, not both";

  private static final String           MSG_HIDDEN_COMPLETED_ONLY       =
                                                                  "hide_completed_tasks leaves the completed tasks out and "
                                                                      + "completed_only lists them alone: pass one of them, not both";

  private static final String           MSG_ASSIGNEE_UNASSIGNED_ONLY    =
                                                                     "assignee lists the tasks of one assignee and "
                                                                         + "unassigned_only those with none: pass one of them, not both";

  private static final String           MSG_INVALID_SINCE               =
                                                          "%s must be a date such as 2026-10-14, or a date and time such as "
                                                              + "2026-10-14T09:00:00+02:00, not '%s'";

  private static final String           MSG_PROJECT_MEMBER_NOT_A_USER   =
                                                                      "Parameter 'username': '%s' is not the name of a user. This tool adds users to a project, not groups or memberships. Pass the username of the user to add.";

  private static final String           MSG_SPACE_PROJECT_PARTICIPANT   =
                                                                    "Task project with identifier '%s' belongs to the space '%s', and no participant can be added by name to a project of a space. The user '%s' has no access to the project.";

  private static final String           MSG_SPACE_PROJECT_PARTICIPATING =
                                                                        "Task project with identifier '%s' belongs to the space '%s', and no participant can be added by name to a project of a space. The user '%s' already has access to the project.";

  private static final String           MSG_SPACE_PROJECT_MANAGER       =
                                                                "Parameter 'username': the user '%s' is not a member of the space '%s', which the task project with identifier '%s' belongs to, and only a member of the space can be named a manager of the project. Choose a member of the space.";

  private static final String           MSG_SPACE_PROJECT_SPACE_REMOVAL =
                                                                        "Task project with identifier '%s' belongs to the space '%s': the space cannot be removed from the project's %s.";

  private static final String           MSG_SPACE_PROJECT_THROUGH_SPACE =
                                                                        "Task project with identifier '%s' belongs to the space '%s': the user '%s' is not named among the project's %s, and is one through their membership of the space, which this tool does not change.";

  private static final String           ARG_DUE_FROM                    = "due_from";

  private static final String           ARG_DUE_TO                      = "due_to";

  private static final List<String>     GROUP_BY_VALUES                 = List.of(GROUP_BY_PROJECT,
                                                                                  GROUP_BY_ASSIGNEE,
                                                                                  GROUP_BY_STATUS,
                                                                                  GROUP_BY_LABEL,
                                                                                  GROUP_BY_DUE_PERIOD);

  /** The most groups the summary of a listing grouped by assignee, status or label names. */
  private static final int              SUMMARY_GROUPS                  = 5;

  /** The priorities the overview of the user's tasks counts, in its order (EXO-98009). */
  private static final List<Priority>   OVERVIEW_PRIORITIES             = List.of(Priority.HIGH,
                                                                                  Priority.NORMAL,
                                                                                  Priority.LOW,
                                                                                  Priority.NONE);

  /** The order of the boards in the answers: the most tasks first, then by name, then by id. */
  private static final Comparator<ProjectTaskCountDto> MOST_TASKS_FIRST = Comparator.comparingLong(ProjectTaskCountDto::getCount)
                                                                                    .reversed()
                                                                                    .thenComparing(ProjectTaskCountDto::getProjectName,
                                                                                                   Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                                                                                    .thenComparingLong(ProjectTaskCountDto::getProjectId);

  private static final String           MSG_INVALID_GROUP_BY            = "group_by must be one of %s, not '%s'";

  private static final String           MSG_GROUP_BY_AND_PROJECT        =
                                                                 "group_by_project counts board by board and group_by '%s' "
                                                                     + "counts otherwise: pass group_by alone";

  private static final String           MSG_WITHOUT_DUE_DATE_AND_RANGE  =
                                                                       "without_due_date lists the tasks with no due date and "
                                                                           + "due_from/due_to the tasks due in a range: pass one "
                                                                           + "of them, not both";

  private static final String           MSG_STATUS_ID_AND_NAME          =
                                                               "status_id and status_name both name a column: pass one of them, not both";

  private static final String           MSG_STATUS_NAME_NO_PROJECT      =
                                                                   "status_name names a column of one project: pass project_id with it";

  /** The summary of a listing of a column the project doesn't have. */
  private static final String           SUMMARY_NO_SUCH_COLUMN          =
                                                               "No column of the project \"%s\" is named \"%s\", so no task is listed: "
                                                                   + "its columns are \"%s\".";

  /** The most working days not_moved_for_working_days counts: about a year. */
  private static final int              MAX_NOT_MOVED_WORKING_DAYS      = 260;

  private static final String           MSG_NOT_MOVED_RANGE             =
                                                            "not_moved_for_working_days must be from 1 to "
                                                                + MAX_NOT_MOVED_WORKING_DAYS + ", not %d";

  private static final String           MSG_NOT_MOVED_COMPLETED         =
                                                                "not_moved_for_working_days lists open tasks: pass neither "
                                                                    + "completed_only nor completed_since with it";

  private static final String           MSG_WITHOUT_DUE_DATE_AND_OVERDUE =
                                                                         "without_due_date lists the tasks with no due date, "
                                                                             + "which are never overdue: pass one of "
                                                                             + "without_due_date and overdue_only, not both";

  private final ProjectService          projectService;

  private final StatusService           statusService;

  private final TaskService             taskService;

  private final CommentService          commentService;

  private final LabelService            labelService;

  private final SpaceService            spaceService;

  private final IdentityManager         identityManager;

  private final ResourceBundleService   resourceBundleService;

  private final UserACL                 userAcl;

  private final PermanentLinkService    permanentLinkService;

  private final FavoriteService         favoriteService;

  private final TaskSpaceScopeResolver  spaceScopeResolver;

  private final LocaleConfigService     localeConfigService;

  private final TaskStatusResolver      statusResolver;

  /**
   * @param projectService reads and lists the projects
   * @param statusService reads and creates the statuses of a project
   * @param taskService reads and creates the tasks
   * @param commentService reads and writes the comments of a task
   * @param labelService reads and writes the labels of a project
   * @param spaceService reads the spaces
   * @param resourceBundleService reads the resource bundles
   * @param identityManager reads the identities of the users
   * @param userAcl checks the permissions of the current user
   * @param permanentLinkService builds the permanent links of the objects
   * @param favoriteService reads and writes the favorites
   * @param spaceScopeResolver tells the space of a project, for a run limited
   *          to a space
   * @param localeConfigService reads the languages the platform offers
   */
  public TaskMcpTool(ProjectService projectService,
                     StatusService statusService,
                     TaskService taskService,
                     CommentService commentService,
                     LabelService labelService,
                     SpaceService spaceService,
                     ResourceBundleService resourceBundleService,
                     IdentityManager identityManager,
                     UserACL userAcl,
                     PermanentLinkService permanentLinkService,
                     FavoriteService favoriteService,
                     TaskSpaceScopeResolver spaceScopeResolver,
                     LocaleConfigService localeConfigService) {
    this.favoriteService = favoriteService;
    this.spaceScopeResolver = spaceScopeResolver;
    this.projectService = projectService;
    this.statusService = statusService;
    this.taskService = taskService;
    this.commentService = commentService;
    this.labelService = labelService;
    this.spaceService = spaceService;
    this.resourceBundleService = resourceBundleService;
    this.identityManager = identityManager;
    this.userAcl = userAcl;
    this.permanentLinkService = permanentLinkService;
    this.localeConfigService = localeConfigService;
    this.statusResolver = new TaskStatusResolver(taskService, statusService, userAcl, resourceBundleService);
  }

  /**
   * Lists the task projects of the current user or, given a space, those
   * shared with the roles of that space group among the ones the current
   * user's id or memberships reach. For a user who isn't a member of the
   * space (a {@code *} membership of its group counts as one), and for a
   * space id that names no space (missing or deleted), the list is empty.
   * <p>
   * In a run limited to a space (a space scope on the call), the list is
   * narrowed to the projects the space scope accepts for that space, those
   * {@link TaskSpaceScopeResolver#spaceOfProject(ProjectDto)} tells it
   * for, so that the list never holds a project the space scope refuses to
   * get. The selection is read in chunks of {@value #SPACE_SCAN_CHUNK}
   * projects, in the order of the plain list, and stops as soon as one more
   * project than the page asks for is kept: it reads at most the projects
   * the user reaches, a chunk at a time, and no more than the page needs
   * when the space has enough of them. The count is the number of projects of
   * the space when the scan reached the end; when it stopped earlier, it is
   * the number kept so far, which is more than the offset and the page, and
   * means that more exist; {@code has_more} is exact in both cases.
   * <p>
   * With {@code name}, only the projects whose name holds all its words,
   * each one ignoring case, among those the other arguments select; when
   * none of them does and {@code name} holds more than one word, those whose
   * name holds any one of its words. Each
   * project comes as a list item, without its description, statuses or
   * labels, which {@link #getProjectById(Long)} returns.
   * <p>
   * With {@code managed_only}, only the projects the current user manages
   * among those listed: those the user can edit, named among their managers
   * or holding one of their memberships, a project of a space naming the
   * managers of that space, as {@link ProjectDto#canEdit(Identity)} reads
   * them; otherwise the projects the user manages or takes part in. The
   * listed projects are then read in chunks as in a run limited to a space,
   * with the same count.
   *
   * @param spaceId the space whose projects are listed, null or not positive
   *          for the projects of the current user
   * @param offset the first project returned
   * @param limit the most projects returned, {@value #MAX_LIMIT} at most
   * @param name words of the name of the projects listed, blank for any
   * @param managedOnly true for the projects the current user manages only,
   *          null or false for those the user manages or takes part in
   * @return the projects, with their count and whether more remain
   */
  public ProjectCollectionModel listProjects(Long spaceId,
                                             Integer offset,
                                             Integer limit,
                                             String name,
                                             Boolean managedOnly) {
    boolean managed = Boolean.TRUE.equals(managedOnly);
    boolean spaceGiven = spaceId != null && spaceId > 0;
    Space space = spaceGiven ? spaceService.getSpaceById(spaceId) : null;
    int usedOffset = getOffset(offset);
    int usedLimit = getLimit(limit);
    String keyword = StringUtils.isBlank(name) ? null : name.trim();
    if (spaceGiven && (space == null || !isSpaceMember(space))) {
      return toProjectCollection(Collections.emptyList(), usedOffset, usedLimit, 0);
    }
    ProjectScope scope = getProjectScope(space);
    Space scannedSpace = space != null && isSpaceScoped() ? space : null;
    if (scannedSpace != null || managed) {
      return listSpaceProjects(scannedSpace, scope, keyword, managed, usedOffset, usedLimit);
    }
    ProjectQuery allWords = getAllWordsQuery(scope, keyword);
    if (allWords != null) {
      int allWordsCount = projectService.countProjects(allWords);
      if (allWordsCount > 0) {
        List<ProjectDto> page = projectService.findProjects(allWords, usedOffset, usedLimit);
        return toProjectCollection(toProjectListItems(page), sizeOf(page), usedOffset, usedLimit, allWordsCount);
      } else if (!hasSeveralWords(keyword)) {
        return toProjectCollection(Collections.emptyList(), usedOffset, usedLimit, 0);
      }
    }
    // one query for the list and its total, which counts each project once
    ProjectQuery anyWord = getAnyWordQuery(scope, keyword);
    List<ProjectDto> page = projectService.findProjects(anyWord, usedOffset, usedLimit);
    long count = projectService.countProjects(anyWord);
    return toProjectCollection(toProjectListItems(page), sizeOf(page), usedOffset, usedLimit, count);
  }

  /**
   * Builds the query of the projects the scope selects whose name holds any
   * one word of the keyword, the most recently modified first. The list and
   * its count read the same query, so that the count counts each project
   * once whatever the number of its managers and participants.
   *
   * @param scope the projects the listing selects
   * @param keyword words of the name of the projects, null for any
   * @return the query
   */
  private ProjectQuery getAnyWordQuery(ProjectScope scope, String keyword) {
    ProjectQuery query = scope.newQuery();
    query.setKeyword(keyword);
    return query;
  }

  /**
   * @param keyword words of the name of the projects, not null
   * @return true when the keyword holds more than one word, so that the
   *         projects holding any one of them may be more than those holding
   *         all of them
   */
  private static boolean hasSeveralWords(String keyword) {
    return StringUtils.split(keyword, ' ').length > 1;
  }

  /**
   * Builds the query of the projects the scope selects whose name holds
   * every word of the keyword, the most recently modified first: the same
   * projects and order as the list by any word of the keyword.
   *
   * @param scope the projects the listing selects
   * @param keyword words of the name of the projects, null for any
   * @return the query, or null when there is no keyword
   */
  private ProjectQuery getAllWordsQuery(ProjectScope scope, String keyword) {
    if (keyword == null) {
      return null;
    }
    ProjectQuery query = scope.newQuery();
    query.setNameWords(keyword);
    return query;
  }

  /**
   * @param space an existing space
   * @return true when the current user holds a role of the space group, a
   *         {@code *} (any-type) membership of it included: a space lists
   *         none of its projects for a non-member, not even those naming the
   *         user
   */
  private boolean isSpaceMember(Space space) {
    List<String> spaceMemberships = UserUtil.getSpaceMemberships(space.getGroupId());
    return UserUtil.getMembershipsInSpace(getCurrentUserAclIdentity(), space.getGroupId())
                   .stream()
                   .anyMatch(spaceMemberships::contains);
  }

  /**
   * Reads, once per listing, the projects it selects: those the current
   * user's memberships reach, or, for a space the user is a member of, those
   * shared with the space's memberships among which the ones the current
   * user's memberships reach, a {@code *} (any-type) membership of the space
   * included. A project naming the user by id is selected by its id, and
   * only while it grants the user a right
   * ({@link ProjectUtil#getProjectIdsNamingUser(ProjectService, Identity)}),
   * which reads those projects once for every query the listing builds.
   *
   * @param space an existing space the current user is a member of, or null
   *          for the current user's projects
   * @return the scope of the listing
   */
  private ProjectScope getProjectScope(Space space) {
    Identity identity = getCurrentUserAclIdentity();
    // a project naming the user by id is selected only while it grants a right
    List<Long> projectIdsNamingUser = ProjectUtil.getProjectIdsNamingUser(projectService, identity);
    if (space == null) {
      return new ProjectScope(null, UserUtil.getMembershipsWithoutUserId(identity), projectIdsNamingUser);
    }
    // the space's projects, among which the user's visible ones
    List<String> userMemberships = UserUtil.getMembershipsInSpace(identity, space.getGroupId());
    userMemberships.removeIf(identity.getUserId()::equals);
    return new ProjectScope(UserUtil.getSpaceMemberships(space.getGroupId()), userMemberships, projectIdsNamingUser);
  }

  /**
   * @param limit the limit a tool call gives, possibly null, zero or negative
   * @return the limit used: {@value McpToolPlugin#DEFAULT_LIMIT} when none
   *         or not positive, {@value #MAX_LIMIT} at most
   */
  static int getLimit(Integer limit) {
    int value = getInteger(limit, DEFAULT_LIMIT);
    return value < 1 ? DEFAULT_LIMIT : Math.min(value, MAX_LIMIT);
  }

  /**
   * @param offset the offset a tool call gives, possibly null or negative
   * @return the offset used, never negative
   */
  static int getOffset(Integer offset) {
    return Math.max(getInteger(offset, DEFAULT_OFFSET), 0);
  }

  /**
   * @param projects the projects of a page
   * @param offset the offset of the page
   * @param limit the limit of the page
   * @param count the count of the projects the listing selects
   * @return the page, saying whether more remain after it and from which
   *         offset
   */
  private ProjectCollectionModel toProjectCollection(List<ProjectListItemModel> projects,
                                                     int offset,
                                                     int limit,
                                                     long count) {
    return toProjectCollection(projects, projects.size(), offset, limit, count);
  }

  /**
   * @param projects the projects of a page the current user can view
   * @param read the number of projects the query returned for the page,
   *          before those the user can't view were left out: the next page
   *          starts after them, so that none is listed twice or skipped
   * @param offset the offset of the page
   * @param limit the limit of the page
   * @param count the count of the projects the listing selects
   * @return the page, saying whether more remain after it and from which
   *         offset
   */
  private ProjectCollectionModel toProjectCollection(List<ProjectListItemModel> projects,
                                                     int read,
                                                     int offset,
                                                     int limit,
                                                     long count) {
    Integer nextOffset = getNextOffset(read, offset, count);
    return new ProjectCollectionModel(projects, offset, limit, count, nextOffset != null, nextOffset);
  }

  /**
   * @param tasks the tasks of a page
   * @param offset the offset of the page
   * @param limit the limit of the page
   * @param count the count of the tasks the listing selects
   * @return the page, saying whether more remain after it and from which
   *         offset
   */
  private TaskCollectionModel toTaskCollection(List<?> tasks, int offset, int limit, long count) {
    return toTaskCollection(tasks, tasks.size(), offset, limit, count);
  }

  /**
   * @param tasks the tasks of a page the current user can view
   * @param read the number of tasks the query returned for the page, before
   *          those the user can't view were left out: the next page starts
   *          after them, so that none is listed twice or skipped
   * @param offset the offset of the page
   * @param limit the limit of the page
   * @param count the count of the tasks the listing selects
   * @return the page, saying whether more remain after it and from which
   *         offset
   */
  private TaskCollectionModel toTaskCollection(List<?> tasks, int read, int offset, int limit, long count) {
    Integer nextOffset = getNextOffset(read, offset, count);
    return new TaskCollectionModel(tasks, offset, limit, count, nextOffset != null, nextOffset);
  }

  /**
   * @param items the items a query returned, possibly null
   * @return their number
   */
  private static int sizeOf(List<?> items) {
    return items == null ? 0 : items.size();
  }

  /**
   * @param pageSize the items of a page
   * @param offset the offset of the page
   * @param count the count of the items the listing selects
   * @return the offset of the next page when items remain after this one,
   *         null otherwise, an empty page included so that no caller loops on
   *         the same offset
   */
  static Integer getNextOffset(int pageSize, int offset, long count) {
    int next = offset + pageSize;
    return pageSize > 0 && next < count ? next : null;
  }

  /**
   * @return the space the current call is limited to, null when it isn't
   * @throws IllegalStateException when the call's identity can't be read
   */
  protected Long getScopeSpaceId() {
    ActingIdentity identity = McpToolUtils.getCurrentActingIdentity();
    return identity == null ? null : identity.spaceScope();
  }

  /**
   * Checks the people a call limited to a space names, as an assignee, a
   * coworker or the mentions of a comment, are members or super managers of
   * that space, the people the platform's space rules count in. The
   * space scope reads the space of the task only; people are checked here,
   * since a project's participants may include people outside its space, and
   * the task's access rule alone would let a call limited to the space reach
   * them. The scope is read once, the people only for a limited call, and the
   * space only when they name someone. A call that isn't limited is not checked;
   * one whose identity can't be read is refused when it names anyone.
   *
   * @param people the logins the call names, read only when it is limited
   * @throws IllegalAccessException when the call is limited to a space one of
   *           them is neither a member nor a super manager of, or its identity
   *           can't be read and it names someone
   */
  private void checkScopeSpaceMembers(Supplier<Collection<String>> people) throws IllegalAccessException {
    Long spaceId;
    try {
      spaceId = getScopeSpaceId();
    } catch (IllegalStateException e) {
      if (people.get().isEmpty()) {
        return;
      }
      throw new IllegalAccessException(MSG_SCOPE_UNREADABLE);
    }
    if (spaceId == null) {
      return;
    }
    Collection<String> usernames = people.get();
    if (usernames.isEmpty()) {
      return;
    }
    Space space = spaceService.getSpaceById(spaceId);
    for (String username : usernames) {
      if (space == null || !(spaceService.isMember(space, username) || spaceService.isSuperManager(space, username))) {
        throw new IllegalAccessException(MSG_NOT_SCOPE_SPACE_MEMBER.formatted(username));
      }
    }
  }

  /**
   * @return true when the current call is limited to a space; also true when
   *         its identity can't be read, which a limited call must never be
   *         taken for the opposite of
   */
  protected boolean isSpaceScoped() {
    try {
      ActingIdentity identity = McpToolUtils.getCurrentActingIdentity();
      return identity != null && identity.spaceScope() != null;
    } catch (IllegalStateException e) {
      return true;
    }
  }

  /**
   * Lists the projects of the space whose name holds every word of the
   * keyword; when the space has none and the keyword holds more than one
   * word, those whose name holds any one of its words. Each selection is read
   * by {@link #scanSpaceProjects}.
   *
   * @param space an existing space, or null for the projects of any space
   * @param scope the projects the listing selects
   * @param keyword words of the name of the projects, null for any
   * @param managed true for the projects the current user can edit only
   * @param offset the first project returned, not negative
   * @param limit the most projects returned, positive
   * @return the projects of that space among those the scope selects, with
   *         the count described on
   *         {@link #listProjects(Long, Integer, Integer, String, Boolean)}
   */
  private ProjectCollectionModel listSpaceProjects(Space space,
                                                   ProjectScope scope,
                                                   String keyword,
                                                   boolean managed,
                                                   int offset,
                                                   int limit) {
    ProjectQuery allWords = getAllWordsQuery(scope, keyword);
    if (allWords != null) {
      List<ProjectDto> ofSpace = Collections.emptyList();
      if (projectService.countProjects(allWords) > 0) {
        ofSpace = scanSpaceProjects(space,
                                    managed,
                                    (from, size) -> projectService.findProjects(allWords, from, size),
                                    offset + limit + 1);
      }
      if (!ofSpace.isEmpty() || !hasSeveralWords(keyword)) {
        return toSpaceProjectCollection(ofSpace, offset, limit);
      }
    }
    ProjectQuery anyWord = getAnyWordQuery(scope, keyword);
    List<ProjectDto> ofSpace = scanSpaceProjects(space,
                                                 managed,
                                                 (from, size) -> projectService.findProjects(anyWord, from, size),
                                                 offset + limit + 1);
    return toSpaceProjectCollection(ofSpace, offset, limit);
  }

  /**
   * Scans a selection of projects in chunks of {@value #SPACE_SCAN_CHUNK},
   * in its order, and keeps those of the space the current user can view,
   * and only those the user can edit when asked.
   * The scan stops once the wanted number of projects is kept, so that one
   * more kept project than the offset and the page tells exactly that more
   * remain.
   *
   * @param space an existing space, or null for the projects of any space
   * @param managed true to keep the projects the current user can edit only
   * @param reader reads the projects of the selection from an offset, at
   *          most a given number of them
   * @param wanted the number of kept projects that stops the scan
   * @return the projects of that space, in the order of the selection, at
   *         most the wanted number
   */
  private List<ProjectDto> scanSpaceProjects(Space space,
                                             boolean managed,
                                             BiFunction<Integer, Integer, List<ProjectDto>> reader,
                                             int wanted) {
    List<ProjectDto> ofSpace = new ArrayList<>();
    Identity identity = getCurrentUserAclIdentity();
    int from = 0;
    boolean finished = false;
    while (!finished && ofSpace.size() < wanted) {
      List<ProjectDto> chunk = reader.apply(from, SPACE_SCAN_CHUNK);
      int read = chunk == null ? 0 : chunk.size();
      finished = read < SPACE_SCAN_CHUNK;
      from += read;
      for (int i = 0; i < read && ofSpace.size() < wanted; i++) {
        ProjectDto project = chunk.get(i);
        // FIXME: managed_only filters the visible projects down to the ones the
        // user can edit; reconcile it with develop's project visibility when the
        // eXip coming from feature/rtd is productized (EXO-94373).
        if (project.canView(identity)
            && (space == null || isProjectOfSpace(project, space))
            && (!managed || project.canEdit(identity))) {
          ofSpace.add(project);
        }
      }
    }
    return ofSpace;
  }

  /**
   * @param ofSpace the projects of a space a scan kept
   * @param offset the first project returned, not negative
   * @param limit the most projects returned, positive
   * @return the page of those projects, their count being the number kept
   */
  private ProjectCollectionModel toSpaceProjectCollection(List<ProjectDto> ofSpace, int offset, int limit) {
    List<ProjectListItemModel> page = ofSpace.stream()
                                             .skip(offset)
                                             .limit(limit)
                                             .map(this::toProjectListItem)
                                             .toList();
    return toProjectCollection(page, offset, limit, ofSpace.size());
  }

  /**
   * @param project a task project
   * @param space a space
   * @return true when the space scope would tell that space for the project
   */
  private boolean isProjectOfSpace(ProjectDto project, Space space) {
    Long projectSpaceId = spaceScopeResolver.spaceOfProject(project);
    return projectSpaceId != null && String.valueOf(projectSpaceId).equals(space.getId());
  }

  /**
   * Lists the open tasks assigned to the current user, or of which they are
   * a coworker; with {@code overdueOnly}, only those whose due date is
   * before today in the user's time zone (EXO-91122). Each task past its
   * due date carries its days overdue. With {@code changedSince}, only the
   * tasks whose status, due date, assignee or completion changed since that
   * date, and with {@code completedSince} only those completed since that
   * date, completed tasks included, each with its changes since that date
   * (EXO-91902). Asking both the overdue tasks and the tasks completed since
   * a date is refused. With {@code dueFrom} and {@code dueTo}, only the tasks
   * due in that range, both ends included (EXO-94250). Without any of these
   * filters, the open tasks, the most recently active first. With
   * {@code priority}, only the tasks of that priority, {@link Priority#NONE}
   * covering the tasks with no priority too, counted by the same query
   * (EXO-94284). Each task carries its relation to the user,
   * {@value #RELATION_ASSIGNEE} when it is assigned to the user, also when
   * the user is a coworker of it, {@value #RELATION_COWORKER} otherwise; the
   * count is split the same way, the tasks assigned to the user counted by
   * the same query restricted to them, the others being those the user is a
   * coworker of only (EXO-94361). With {@code relation}
   * {@value #RELATION_ASSIGNEE}, only the tasks assigned to the user; with
   * {@value #RELATION_COWORKER}, only those the user is a coworker of without
   * being their assignee, the tasks with no assignee included; the count
   * then counts those tasks, while the split counts the tasks of both
   * relations, whatever {@code relation} says (EXO-97985). When the page does
   * not hold every task counted, the answer sums them all up in an overview,
   * so that no other page is read for it (EXO-98009). Each task comes
   * as a list item, without its description or coworkers, which
   * {@link #getTaskById(Long, String)} returns; with {@code includeDescription}, with
   * its description as cut plain text.
   *
   * @param offset the first task returned
   * @param limit the most tasks returned, {@value #MAX_LIMIT} at most
   * @param overdueOnly whether only the overdue tasks are listed
   * @param changedSince a date or date-time, blank for no condition
   * @param completedSince a date or date-time, blank for no condition
   * @param includeDescription whether each task carries its description as
   *          plain text, cut at {@value TaskDescriptionText#MAX_LENGTH}
   *          characters
   * @param dueFrom the first day or instant of the due range, blank for no
   *          lower bound
   * @param dueTo the last day or instant of the due range, blank for no upper
   *          bound
   * @param priority the priority of the tasks listed, null for any
   * @param relation {@value #RELATION_ASSIGNEE} or
   *          {@value #RELATION_COWORKER}, null or blank for both
   * @return the tasks, with their count, split between those assigned to the
   *         user and those the user is a coworker of only, whether more
   *         remain, and the overview of them all when the page does not hold
   *         them all
   */
  public TaskCollectionModel listAssignedTasks(Integer offset, // NOSONAR the tool's parameters, each one its own
                                               Integer limit,
                                               Boolean overdueOnly,
                                               String changedSince,
                                               String completedSince,
                                               Boolean includeDescription,
                                               String dueFrom,
                                               String dueTo,
                                               Priority priority,
                                               String relation) {
    ZoneId zone = getCurrentUserZone();
    int usedOffset = getOffset(offset);
    int usedLimit = getLimit(limit);
    Date changedSinceDate = parseSince(changedSince, ARG_CHANGED_SINCE, zone);
    Date completedSinceDate = parseSince(completedSince, ARG_COMPLETED_SINCE, zone);
    Date since = changedSinceDate == null ? completedSinceDate : changedSinceDate;
    checkNotOverdueAndCompleted(overdueOnly, completedSinceDate);
    String usedRelation = getRelation(relation);
    Date dueFromDate = parseSince(dueFrom, ARG_DUE_FROM, zone);
    // a due range narrows what the other filters select: alone, the open tasks due in it
    boolean filtered = Boolean.TRUE.equals(overdueOnly) || since != null;
    TaskQuery taskQuery = taskService.getAssignedTasksQuery(getCurrentUserName(),
                                                            new TaskChangeFilter(changedSinceDate,
                                                                                 completedSinceDate,
                                                                                 null,
                                                                                 null,
                                                                                 !filtered));
    setDueRange(taskQuery, dueFromDate, dueTo, zone);
    taskQuery.setShownPriority(priority);
    if (Boolean.TRUE.equals(overdueOnly)) {
      setOverdueOnly(taskQuery, zone);
    }
    String username = getCurrentUserName();
    TaskQuery listedQuery = getRelationQuery(taskQuery, usedRelation, username);
    List<TaskDto> tasks;
    if (Boolean.TRUE.equals(overdueOnly)) {
      tasks = findOverdueTasks(listedQuery, usedOffset, usedLimit);
    } else {
      tasks = taskService.findLastUpdatedTasks(listedQuery, usedOffset, usedLimit);
    }
    List<TaskListItemModel> items = toTaskListItems(tasks, since, zone, Boolean.TRUE.equals(includeDescription));
    for (int i = 0; i < items.size(); i++) {
      items.get(i).setRelation(username.equals(tasks.get(i).getAssignee()) ? RELATION_ASSIGNEE : RELATION_COWORKER);
    }
    long bothCount = countTasks(taskQuery);
    long assignedCount = countAssignedTasks(taskQuery, username);
    long count = listedQuery == taskQuery ? bothCount : countTasks(listedQuery);
    TaskCollectionModel collection = toTaskCollection(items, usedOffset, usedLimit, count);
    collection.setAssignedCount(assignedCount);
    collection.setCoworkerCount(bothCount - assignedCount);
    if (count > items.size()) {
      collection.setOverview(toOverview(listedQuery, count, zone));
    }
    return collection;
  }

  /**
   * @param relation the relation a caller asked, possibly null, blank or of
   *          any case
   * @return {@value #RELATION_ASSIGNEE} or {@value #RELATION_COWORKER}, or
   *         null for both
   * @throws IllegalArgumentException when the relation is neither
   */
  private String getRelation(String relation) {
    if (StringUtils.isBlank(relation)) {
      return null;
    }
    String used = relation.trim().toLowerCase(Locale.ROOT);
    if (!RELATION_ASSIGNEE.equals(used) && !RELATION_COWORKER.equals(used)) {
      throw new IllegalArgumentException(MSG_RELATION.formatted(relation));
    }
    return used;
  }

  /**
   * @param taskQuery the query of the tasks assigned to the user or of which
   *          the user is a coworker, with its filters
   * @param relation {@value #RELATION_ASSIGNEE}, {@value #RELATION_COWORKER}
   *          or null for both
   * @param username the user
   * @return the query itself for both relations, else a clone of it
   *         restricted to the relation, the query left unchanged
   */
  private TaskQuery getRelationQuery(TaskQuery taskQuery, String relation, String username) {
    if (relation == null) {
      return taskQuery;
    }
    TaskQuery relationQuery = taskQuery.clone();
    if (RELATION_ASSIGNEE.equals(relation)) {
      relationQuery.setAssignee(List.of(username));
    } else {
      relationQuery.setCoworkerNotAssignee(username);
    }
    return relationQuery;
  }

  /**
   * @param taskQuery the query of the tasks assigned to the user or of which
   *          the user is a coworker, with its filters
   * @param username the user
   * @return the count of the tasks that query selects whose assignee is the
   *         user, those the user is also a coworker of included
   */
  private long countAssignedTasks(TaskQuery taskQuery, String username) {
    TaskQuery assignedQuery = taskQuery.clone();
    assignedQuery.setAssignee(List.of(username));
    return countTasks(assignedQuery);
  }

  /**
   * Lists the tasks of a project, or, without one, every task the current
   * user can access, personal tasks included; with {@code overdueOnly}, only
   * the open tasks whose due date is before today in the user's time zone
   * (EXO-91122). Each open task past its due date carries its days overdue.
   * With {@code title}, only the tasks whose title contains it, ignoring
   * case, among those the other filters select: the title narrows the
   * project, or the accessible tasks, and never widens them. With
   * {@code changedSince}, only the tasks whose status, due date, assignee or
   * completion changed since that date; with {@code completedSince}, only
   * the tasks completed since that date, whatever
   * {@code hideCompletedTasks} says; with {@code assignee}, only the tasks
   * assigned to that user; with {@code statusId}, only the tasks in that
   * status (EXO-91902). A task listed with {@code changedSince} or
   * {@code completedSince} carries its changes since that date. Asking both
   * the overdue tasks, which are open, and the tasks completed since a date
   * is refused. With {@code withoutDueDate}, only the tasks with no due date;
   * with {@code dueFrom} and {@code dueTo}, only the tasks due in that range,
   * both ends included, a day bound covering the whole day in the user's
   * time zone; asking both is refused, as is asking the tasks with no due
   * date among the overdue ones (EXO-94250). With {@code priority}, only the
   * tasks of that priority, {@link Priority#NONE} covering the tasks with no
   * priority too (EXO-94284). With {@code completedOnly}, only the completed
   * tasks, whatever their completion date; asking it with the overdue tasks,
   * which are open, or with the completed tasks left out, without
   * {@code completedSince}, which keeps them, is refused (EXO-94538). With
   * {@code unassignedOnly}, only the tasks with no assignee, whatever their
   * coworkers, in every column; asking it with an {@code assignee} is refused
   * (EXO-94785). With {@code boardsOnly}, only the tasks on a board, the
   * personal tasks left out, in the listing and in the open counts beside a
   * grouping, so that a count by assignee across the user's boards takes one
   * call (EXO-94747). The count is the count of the tasks the same filters select.
   * <p>
   * With {@code groupByProject}, the answer also counts, board by board, the
   * tasks the filters select, beside each board's open tasks the user can
   * access, so that one call tells which boards hold such tasks and how many
   * of those open tasks they are, whatever the number of boards (EXO-94250).
   * A personal task, on
   * no board, is listed but counted on none. The grouped answer also counts
   * the boards holding open tasks, the boards left out of the list and the
   * personal tasks, and states them in a summary naming the filters applied;
   * a grouped call with a limit of 1, made for the counts, returns at most
   * one task and says no next page remains (EXO-94360).
   * <p>
   * With {@code groupBy}, the answer counts the selected tasks by
   * {@value #GROUP_BY_PROJECT}, as {@code groupByProject} does, each board
   * then split status by status; or by {@value #GROUP_BY_ASSIGNEE},
   * {@value #GROUP_BY_STATUS} name across boards, {@value #GROUP_BY_LABEL} or
   * {@value #GROUP_BY_DUE_PERIOD}, each group beside its open tasks the user
   * can access. With {@code managedOnly}, only the tasks of the boards the
   * user manages, as {@code list_projects} reads them with no space: a
   * personal task is on none, and a {@code projectId} the user does not
   * manage selects nothing (EXO-94360).
   * <p>
   * Each task comes as a list item, without its description or coworkers,
   * which {@link #getTaskById(Long, String)} returns; with {@code includeDescription},
   * with its description as plain text, cut at
   * {@value TaskDescriptionText#MAX_LENGTH} characters; with
   * {@code includeChangeLog}, each comes in full, with its change log.
   *
   * @param projectId the project, null for every accessible task
   * @param hideCompletedTasks whether the completed tasks are left out
   * @param includeChangeLog whether each task comes in full, with its change
   *          log
   * @param overdueOnly whether only the overdue tasks are listed
   * @param offset the first task returned
   * @param limit the most tasks returned, {@value #MAX_LIMIT} at most
   * @param title a part of the title of the tasks listed, blank for any
   * @param changedSince a date or date-time, blank for no condition
   * @param completedSince a date or date-time, blank for no condition
   * @param assignee the username of the assignee, blank for any
   * @param statusId the status of the tasks listed, null for any
   * @param includeDescription whether each list item carries its description
   *          as cut plain text
   * @param withoutDueDate whether only the tasks with no due date are listed
   * @param dueFrom the first day or instant of the due range, blank for no
   *          lower bound
   * @param dueTo the last day or instant of the due range, blank for no upper
   *          bound
   * @param groupByProject whether the answer also counts the selected tasks
   *          board by board
   * @param priority the priority of the tasks listed, null for any
   * @param groupBy what the answer also counts the selected tasks by, blank
   *          for nothing unless {@code groupByProject}
   * @param managedOnly whether only the tasks of the boards the user manages
   *          are listed
   * @param completedOnly whether only the completed tasks are listed
   * @param unassignedOnly whether only the tasks with no assignee are listed
   * @param boardsOnly whether only the tasks on a board are listed, the
   *          personal tasks left out
   * @param notMovedForWorkingDays the working days, Monday to Friday, today
   *          included, the open tasks listed have stayed in their column for,
   *          null for any; each list item then tells when it entered it, the
   *          longest there first within the page unless {@code overdueOnly}
   * @param statusName the name of the column of the tasks listed, with a
   *          {@code projectId}, blank for any: its stored name or its label in
   *          a language of the platform; when the project has no such column,
   *          the answer lists no task and its summary names the columns
   * @return the tasks, with their count and whether more remain, and with
   *         {@code groupByProject} or {@code groupBy} the count of each board
   *         or group
   * @throws IllegalAccessException when the user can't view the project
   * @throws ObjectNotFoundException when the project doesn't exist
   * @throws IllegalArgumentException when a date is no date, when both
   *           {@code overdueOnly} and {@code completedSince} are given, or
   *           when {@code withoutDueDate} comes with a due range or with
   *           {@code overdueOnly}, or when {@code groupBy} is no grouping or
   *           comes with {@code groupByProject} for another grouping, or when
   *           {@code completedOnly} comes with {@code overdueOnly}, or with
   *           {@code hideCompletedTasks} and no {@code completedSince}, or
   *           when {@code unassignedOnly} comes with an {@code assignee}, or
   *           when {@code notMovedForWorkingDays} is out of its range or
   *           comes with {@code completedOnly} or {@code completedSince}, or
   *           when {@code statusName} comes with {@code statusId} or without
   *           {@code projectId}
   */
  public TaskCollectionModel listTasks(Long projectId, // NOSONAR the tool's parameters, each one its own
                                       Boolean hideCompletedTasks,
                                       Boolean includeChangeLog,
                                       Boolean overdueOnly,
                                       Integer offset,
                                       Integer limit,
                                       String title,
                                       String changedSince,
                                       String completedSince,
                                       String assignee,
                                       Long statusId,
                                       Boolean includeDescription,
                                       Boolean withoutDueDate,
                                       String dueFrom,
                                       String dueTo,
                                       Boolean groupByProject,
                                       Priority priority,
                                       String groupBy,
                                       Boolean managedOnly,
                                       Boolean completedOnly,
                                       Boolean unassignedOnly,
                                       Boolean boardsOnly,
                                       Integer notMovedForWorkingDays,
                                       String statusName) throws IllegalAccessException, ObjectNotFoundException {
    String grouping = getGrouping(groupBy, groupByProject);
    checkCompletedOnly(completedOnly, overdueOnly, hideCompletedTasks, completedSince);
    checkUnassignedOnly(unassignedOnly, assignee);
    checkNotMoved(notMovedForWorkingDays, completedOnly, completedSince);
    checkStatusName(statusName, statusId, projectId);
    ZoneId zone = getCurrentUserZone();
    LocalDate today = getToday(zone);
    Date changedSinceDate = parseSince(changedSince, ARG_CHANGED_SINCE, zone);
    Date completedSinceDate = parseSince(completedSince, ARG_COMPLETED_SINCE, zone);
    checkNotOverdueAndCompleted(overdueOnly, completedSinceDate);
    Date dueFromDate = parseSince(dueFrom, ARG_DUE_FROM, zone);
    checkWithoutDueDate(withoutDueDate, overdueOnly, dueFromDate != null || StringUtils.isNotBlank(dueTo));
    TaskQuery taskQuery = getTaskQuery(projectId, false, Boolean.TRUE.equals(overdueOnly), zone);
    List<Long> managedProjectIds = Boolean.TRUE.equals(managedOnly) ? getManagedProjectIds() : null;
    setManagedBy(taskQuery, managedProjectIds);
    setOnBoards(taskQuery, boardsOnly);
    if (Boolean.TRUE.equals(withoutDueDate)) {
      taskQuery.setWithoutDueDate();
    }
    setDueRange(taskQuery, dueFromDate, dueTo, zone);
    taskQuery.setShownPriority(priority);
    if (StringUtils.isNotBlank(title)) {
      // literally: a % or a _ in the title is not a wildcard
      taskQuery.setTitleContaining(title.trim());
    }
    taskService.addChangeFilter(taskQuery,
                                new TaskChangeFilter(changedSinceDate,
                                                     completedSinceDate,
                                                     assignee,
                                                     statusId,
                                                     Boolean.TRUE.equals(hideCompletedTasks)));
    if (Boolean.TRUE.equals(completedOnly)) {
      taskQuery.setCompleted(true);
    }
    if (Boolean.TRUE.equals(unassignedOnly)) {
      // no assignee, whatever the coworkers: the card shows nobody assigned
      taskQuery.setUnassigned(false);
    }
    if (StringUtils.isNotBlank(statusName)) {
      List<Long> statusIds = statusResolver.findStatusesByName(projectId, statusName, getCurrentUserLocale(), this::getLocales)
                                           .stream()
                                           .map(StatusDto::getId)
                                           .toList();
      if (statusIds.isEmpty()) {
        return toNoSuchColumn(projectId, statusName, getOffset(offset), getLimit(limit));
      }
      taskQuery.setStatusIds(statusIds);
    }
    Date notMovedSince = notMovedForWorkingDays == null ? null :
                                                        Date.from(WorkingDays.firstOfLatest(today, notMovedForWorkingDays)
                                                                             .atStartOfDay(zone)
                                                                             .toInstant());
    taskQuery.setNotMovedSince(notMovedSince);
    int usedOffset = getOffset(offset);
    int usedLimit = getLimit(limit);
    List<TaskDto> tasks = Boolean.TRUE.equals(overdueOnly) ? findOverdueTasks(taskQuery, usedOffset, usedLimit) :
                                                           taskService.findLastUpdatedTasks(taskQuery, usedOffset, usedLimit);
    int read = sizeOf(tasks);
    if (projectId == null || projectId <= 0) {
      // a defence only: the query selects what the user can see
      tasks = filterViewableTasks(tasks);
    }
    Date since = changedSinceDate == null ? completedSinceDate : changedSinceDate;
    List<?> taskModels;
    if (!Boolean.TRUE.equals(includeChangeLog)) {
      Map<Long, Date> statusEntryDates = notMovedSince == null ? Map.of() :
                                                               taskService.getStatusEntryDates(tasks, notMovedSince);
      if (!Boolean.TRUE.equals(overdueOnly)) {
        tasks = sortLongestInStatusFirst(tasks, statusEntryDates);
      }
      List<TaskListItemModel> items = toTaskListItems(tasks, since, zone, Boolean.TRUE.equals(includeDescription));
      items.forEach(item -> item.setInStatusSince(formatDate(statusEntryDates.get(item.getId()))));
      taskModels = items;
    } else if (since != null) {
      taskModels = toTaskWithChangesModels(tasks, since, true, zone);
    } else {
      taskModels = tasks.stream().map(t -> toTaskWithChangeLogModel(t, null, zone, today)).toList();
    }
    TaskCollectionModel collection = toTaskCollection(taskModels, read, usedOffset, usedLimit, countTasks(taskQuery));
    boolean countsOnly = grouping != null && usedLimit == 1;
    if (grouping != null) {
      if (countsOnly) {
        // a call for the counts asks no next page (EXO-94360) and lists no
        // task (EXO-95037): a single task read as a sample of a board was
        // presented as the board's tasks
        collection.setHasMore(false);
        collection.setNextOffset(null);
        collection.setTasks(Collections.emptyList());
      }
      TaskQuery openQuery = getTaskQuery(projectId, true, false, zone);
      setManagedBy(openQuery, managedProjectIds);
      setOnBoards(openQuery, boardsOnly);
      if (managedProjectIds != null && (projectId == null || projectId <= 0)) {
        // the boards the user manages, those with no task included; with a
        // project, the counts reach that board only, so there is no total to
        // set them against
        collection.setManagedProjectCount(countManagedProjects(managedProjectIds));
      }
      ListingFilters filters = new ListingFilters(Boolean.TRUE.equals(overdueOnly),
                                                  Boolean.TRUE.equals(hideCompletedTasks),
                                                  Boolean.TRUE.equals(withoutDueDate),
                                                  dueFrom,
                                                  dueTo,
                                                  priority,
                                                  assignee,
                                                  statusId,
                                                  title,
                                                  changedSince,
                                                  completedSince,
                                                  Boolean.TRUE.equals(managedOnly),
                                                  Boolean.TRUE.equals(completedOnly),
                                                  Boolean.TRUE.equals(unassignedOnly),
                                                  Boolean.TRUE.equals(boardsOnly),
                                                  notMovedForWorkingDays,
                                                  statusName);
      if (GROUP_BY_PROJECT.equals(grouping)) {
        setProjectCounts(collection,
                         taskQuery,
                         openQuery,
                         zone,
                         collection.getManagedProjectCount() != null,
                         !filters.overdueOnly() && !isNarrowed(filters),
                         countsOpenAndCompleted(filters));
        collection.setSummary(getGroupedSummary(collection, filters));
      } else {
        collection.setGroupBy(grouping);
        if (GROUP_BY_DUE_PERIOD.equals(grouping)) {
          setDuePeriodCounts(collection, taskQuery, openQuery, zone);
        } else {
          setGroupCounts(collection, taskQuery, openQuery, grouping);
        }
        collection.setSummary(getGroupsSummary(collection, filters));
      }
      if (countsOnly) {
        collection.setSummary(collection.getSummary() + COUNTS_ONLY_SUMMARY);
      }
    }
    return collection;
  }

  /**
   * Searches the tasks the current user can view by a text in their title or
   * description, ignoring case and accents: the tool's adapter of
   * {@link TaskService#searchTasks(String, Long, boolean, int, Identity)},
   * which holds the rules. It reads the tool's arguments, turns the service's
   * refusals into the tool's messages and maps the tasks found to what tells
   * them apart on their board.
   *
   * @param query the text searched: every word in the title, or every word in
   *          the description; the index does not search numbers, so the text
   *          must hold a word with letters
   * @param projectId the project, null for every task the user can view
   * @param includeCompleted whether the completed tasks are returned, after
   *          the open ones
   * @param limit the most tasks returned
   * @return the tasks found, and whether more may match than were returned
   * @throws IllegalAccessException when the user can't view the project
   * @throws ObjectNotFoundException when the project doesn't exist
   */
  public TaskSearchCollectionModel searchTasks(String query,
                                               Long projectId,
                                               Boolean includeCompleted,
                                               Integer limit) throws IllegalAccessException, ObjectNotFoundException {
    TaskTextSearchResult result;
    try {
      result = taskService.searchTasks(query,
                                       projectId,
                                       Boolean.TRUE.equals(includeCompleted),
                                       getInteger(limit, DEFAULT_LIMIT),
                                       getCurrentUserAclIdentity());
    } catch (IllegalArgumentException e) {
      if (TaskService.TEXT_SEARCH_NO_WORD.equals(e.getMessage())) {
        throw new IllegalArgumentException(MSG_SEARCH_NO_WORD);
      }
      throw e;
    } catch (ObjectNotFoundException e) {
      throw new ObjectNotFoundException(MSG_TASK_PROJECT_NOT_FOUND.formatted(projectId));
    } catch (IllegalAccessException e) {
      throw new IllegalAccessException(MSG_TASK_PROJECT_NOT_ACCESSIBLE.formatted(projectId, getCurrentUserName()));
    }
    List<TaskSearchResultModel> results = result.getTasks().stream().map(this::toTaskSearchResultModel).toList();
    return new TaskSearchCollectionModel(results, result.getLimit(), result.isHasMore());
  }

  public ProjectModel getProjectById(Long projectId) throws ObjectNotFoundException, IllegalAccessException {
    if (projectId == null) {
      throw new IllegalArgumentException("Project identifier is mandatory");
    }
    String currentUsername = getCurrentUserName();
    ProjectDto project = getProject(projectId);
    if (project == null) {
      throw new ObjectNotFoundException(MSG_TASK_PROJECT_NOT_FOUND.formatted(projectId));
    } else if (!project.canView(getCurrentUserAclIdentity())) {
      throw new IllegalAccessException(MSG_TASK_PROJECT_NOT_ACCESSIBLE.formatted(projectId,
                                                                                 currentUsername));
    }
    return toProjectModel(project);
  }

  public Long getProjectIdByTaskId(Long taskId) throws ObjectNotFoundException, IllegalAccessException {
    TaskDto task = getTaskDetailById(taskId);
    return getProjectId(task);
  }

  /**
   * Reads a task in full, each person on it by name only, its description as
   * plain text unless its markup is asked for (EXO-94958). The plain text is
   * the description as the platform renders it for the user, a link to an
   * object the user may not view reading as restricted; the markup is the
   * stored one, its links as {@code /type:id} and its mentions as
   * {@code @user}, with no linked object's title: the input an edit writes
   * back, which carries nothing the next reader may not see.
   *
   * @param taskId the task, which the current user can view
   * @param descriptionFormat {@value #DESCRIPTION_FORMAT_TEXT} or blank for
   *          the description as plain text, {@value #DESCRIPTION_FORMAT_HTML}
   *          for its stored markup, as a description edit needs it
   * @return the task
   * @throws ObjectNotFoundException when the task doesn't exist
   * @throws IllegalAccessException when the user can't view the task
   * @throws IllegalArgumentException when the format is neither
   */
  public TaskModel getTaskById(Long taskId, String descriptionFormat) throws ObjectNotFoundException, IllegalAccessException {
    boolean html = isHtmlDescriptionFormat(descriptionFormat);
    TaskDto task = getTaskDetailById(taskId);
    TaskModel model = toTaskModel(task);
    if (model == null) {
      return null;
    } else if (html) {
      // the stored markup, never the rendering for this user, whose link
      // titles an edit would store for every later reader
      model.setDescription(StringUtils.defaultIfBlank(task.getDescription(), null));
    } else {
      // the text of the description as this user may read it: its links and
      // mentions as the transformation rendered them for the user, never the
      // stored markup's
      model.setDescription(TaskDescriptionText.toPlainText(model.getDescription()));
    }
    return model;
  }

  /**
   * @param descriptionFormat the format a task read asks for its description
   * @return whether it asks for the markup; false for plain text, the default
   * @throws IllegalArgumentException when the format is neither
   */
  private static boolean isHtmlDescriptionFormat(String descriptionFormat) {
    if (StringUtils.isBlank(descriptionFormat) || DESCRIPTION_FORMAT_TEXT.equalsIgnoreCase(descriptionFormat.trim())) {
      return false;
    } else if (DESCRIPTION_FORMAT_HTML.equalsIgnoreCase(descriptionFormat.trim())) {
      return true;
    }
    throw new IllegalArgumentException(MSG_DESCRIPTION_FORMAT.formatted(descriptionFormat));
  }

  /**
   * Lists the comments of a task, each followed by its replies.
   *
   * @param taskId the task
   * @param offset the first comment returned
   * @param limit the most comments returned, replies aside,
   *          {@value #MAX_LIMIT} at most
   * @return the comments, with their count
   * @throws ObjectNotFoundException when the task doesn't exist or the user
   *           can't view it
   */
  public TaskCommentCollectionModel listTaskCommentsById(Long taskId,
                                                         Integer offset,
                                                         Integer limit) throws ObjectNotFoundException, IllegalAccessException {
    TaskDto task = getTaskDetailById(taskId);
    int usedOffset = getOffset(offset);
    int usedLimit = getLimit(limit);
    List<TaskCommentModel> taskComments = getTaskCommentModels(task, usedOffset, usedLimit);
    int count = countTaskComments(task.getId());
    return new TaskCommentCollectionModel(taskComments, usedOffset, usedLimit, count);
  }

  public ProjectModel createProjectInSpace(Long spaceId,
                                           String title,
                                           String description,
                                           String dueDate) throws ObjectNotFoundException, IllegalAccessException {
    Space space = spaceId != null && spaceId > 0 ? spaceService.getSpaceById(spaceId) : null;
    if (space == null) {
      throw new ObjectNotFoundException("Space with Id '%s' doesn't exist".formatted(spaceId));
    } else if (!userAcl.hasPermission(SpaceAclPlugin.OBJECT_TYPE,
                                      String.valueOf(spaceId),
                                      SpaceAclPlugin.REDACT_PERMISSION_TYPE,
                                      getCurrentUserAclIdentity())) {
      throw new IllegalAccessException("User is not allowed to create a Task Project in Space with Id '%s'".formatted(spaceId));
    }
    Set<String> managers = Collections.singleton("%s:%s".formatted(SpaceUtils.MANAGER, space.getGroupId()));
    Set<String> members = Collections.singleton("%s:%s".formatted(SpaceUtils.MEMBER, space.getGroupId()));
    ProjectDto project = ProjectUtil.newProjectInstanceDto(title,
                                                           description,
                                                           managers,
                                                           members);
    if (StringUtils.isNotBlank(dueDate)) {
      project.setDueDate(toDate(dueDate));
    }
    project = projectService.createProject(project);
    statusService.createInitialStatuses(project);
    return toProjectModel(project);
  }

  /**
   * Creates a task inside a project. Dates mirror the Task UI: a "Start Date"
   * and a "Due date" (the vestigial {@code endDate} field is intentionally not
   * exposed here).
   *
   * @param projectId   id of the project to create the task in
   * @param title       task title
   * @param description task description
   * @param assignee    username of the assignee, or blank for the calling user:
   *                      a personal task shows only in its assignee's list, so
   *                      one without an assignee would be listed nowhere
   * @param coworkers   usernames of the coworkers
   * @param startDate   the start date (ISO string), or blank for none
   * @param dueDate     the due date (ISO string), or blank for none
   * @param priority    task priority (defaults to {@link Priority#NONE} when null)
   * @param statusId    id of the target status, or null for the project default status
   * @return the created task model
   * @throws ObjectNotFoundException if the project, the assignee or a coworker
   *                                   does not exist
   * @throws IllegalAccessException  if the current user cannot create tasks in
   *                                   the project, or the assignee or a coworker
   *                                   isn't one the project is visible to
   */
  public TaskModel createTaskInProject(long projectId, // NOSONAR
                                       String title,
                                       String description,
                                       String assignee,
                                       Set<String> coworkers,
                                       String startDate,
                                       String dueDate,
                                       Priority priority,
                                       Long statusId) throws ObjectNotFoundException, IllegalAccessException {
    ProjectDto project = checkCanCreateInProject(projectId);
    String assigneeLogin = toLogin(assignee);
    Set<String> coworkerLogins = toLogins(coworkers);
    checkPeopleInProjectAudience(project, assigneeLogin, coworkerLogins);
    Identity aclIdentity = getCurrentUserAclIdentity();
    TaskDto task = new TaskDto();
    task.setTitle(title);
    task.setDescription(description);
    task.setAssignee(assigneeLogin);
    task.setCoworker(coworkerLogins);
    task.setStartDate(toDate(startDate));
    task.setDueDate(toDate(dueDate));
    task.setPriority(priority == null ? Priority.NONE : priority);
    task.setCreatedBy(aclIdentity.getUserId());
    task.setCreatedTime(new Date());
    if (statusId == null) {
      try {
        task.setStatus(statusService.getDefaultStatus(projectId));
      } catch (Exception e) {
        List<StatusDto> statuses = statusService.getStatuses(projectId);
        if (CollectionUtils.isEmpty(statuses)) {
          statusService.createInitialStatuses(project);
          RequestLifeCycle.restartTransaction();
        }
        task.setStatus(statusService.getDefaultStatus(projectId));
      }
    } else {
      task.setStatus(statusService.getStatuses(projectId)
                                  .stream()
                                  .filter(s -> s.getId().longValue() == statusId.longValue())
                                  .findFirst()
                                  .orElseThrow(() -> new IllegalStateException("Task Status with id '%s' doesn't exist in project with id '%s'".formatted(statusId,
                                                                                                                                                          projectId))));
    }
    task = taskService.createTask(task);
    return toTaskModel(task);
  }

  /**
   * Creates a personal (label-less, project-less) task. Dates mirror the Task
   * UI: a "Start Date" and a "Due date" (the vestigial {@code endDate} field is
   * intentionally not exposed here).
   *
   * @param title       task title
   * @param description task description
   * @param assignee    username of the assignee
   * @param coworkers   usernames of the coworkers
   * @param startDate   the start date (ISO string), or blank for none
   * @param dueDate     the due date (ISO string), or blank for none
   * @param priority    task priority (defaults to {@link Priority#NONE} when null)
   * @param statusId    id of the target status, or null for none; the task is
   *                      then stored in that status's project, which the
   *                      current user must be able to view
   * @return the created task model
   * @throws ObjectNotFoundException if the status, or, with a status, the
   *                                   assignee or a coworker does not exist
   * @throws IllegalAccessException  if the current user cannot create tasks in
   *                                   the project of the status, or that
   *                                   project isn't visible to the assignee or
   *                                   a coworker
   */
  public TaskModel createPersonalTask(String title, // NOSONAR
                                      String description,
                                      String assignee,
                                      Set<String> coworkers,
                                      String startDate,
                                      String dueDate,
                                      Priority priority,
                                      Long statusId) throws ObjectNotFoundException, IllegalAccessException {
    Identity aclIdentity = getCurrentUserAclIdentity();
    TaskDto task = new TaskDto();
    task.setTitle(title);
    task.setDescription(description);
    String assigneeLogin = toLogin(assignee);
    Set<String> coworkerLogins = toLogins(coworkers);
    task.setAssignee(StringUtils.isBlank(assigneeLogin) ? aclIdentity.getUserId() : assigneeLogin);
    task.setCoworker(coworkerLogins);
    task.setStartDate(toDate(startDate));
    task.setDueDate(toDate(dueDate));
    task.setPriority(priority == null ? Priority.NONE : priority);
    task.setCreatedBy(aclIdentity.getUserId());
    task.setCreatedTime(new Date());
    if (statusId != null) {
      StatusDto status = statusService.getStatus(statusId);
      if (status == null || status.getProject() == null) {
        throw new ObjectNotFoundException("Task Status with id '%s' doesn't exist".formatted(statusId));
      }
      ProjectDto project = checkCanCreateInProject(status.getProject().getId());
      checkPeopleInProjectAudience(project, task.getAssignee(), coworkerLogins);
      task.setStatus(status);
    }
    task = taskService.createTask(task);
    return toTaskModel(task);
  }

  /**
   * Comments on a task the current user may comment on, by the rule of the
   * task's comment endpoints
   * ({@link TaskUtil#hasCommentPermission(TaskService, TaskDto, Identity)}):
   * the right to edit the task (its assignee and coworkers, the members of
   * its project, the platform administrators, and its creator while a member
   * of its project's space) or having created it, from outside that space,
   * when the task keeps its creator's access, as a process request does for
   * its requester. That is narrower than the right to see the task. Every user
   * the text mentions is notified, so in a call limited to a space each one
   * must be a member or a super manager of that space.
   *
   * @param taskId the task
   * @param text the comment, which may mention users
   * @return the comment
   * @throws ObjectNotFoundException when the task doesn't exist or the current
   *           user can't access it
   * @throws IllegalAccessException when the current user can access the task
   *           but may not comment on it, or, in a call limited to a space, the
   *           text mentions a user who is neither a member nor a super manager
   *           of it
   */
  @SneakyThrows
  public TaskCommentModel addTaskComment(long taskId, String text) throws ObjectNotFoundException, IllegalAccessException {
    TaskDto task = getCommentableTask(taskId);
    checkScopeSpaceMembers(() -> MentionUtils.getMentionedUsernames(text));
    CommentDto taskComment = commentService.addComment(task, getCurrentUserName(), text);
    return toTaskCommentModel(taskComment, taskId, getUrl(task));
  }

  public TaskModel updateTaskTitle(long taskId, String title) throws ObjectNotFoundException, IllegalAccessException {
    TaskDto task = getEditableTask(taskId);
    task.setTitle(title);
    task = taskService.updateTask(task);
    return toTaskModel(task);
  }

  /**
   * Replaces the description of a task the current user may edit. A new
   * description that drops the content links or the bold text the stored one
   * holds, as a plain text read with description_format text and written
   * back does, is refused unless {@code keepFormatting} is false, for a user
   * who asked for plain text (EXO-94958).
   *
   * @param taskId the task
   * @param description its new description, HTML supported
   * @param keepFormatting false to write a description that drops the stored
   *          links or formatting; null or true refuses such a description
   * @return the updated task
   * @throws ObjectNotFoundException when the task doesn't exist or the current
   *           user can't access it
   * @throws IllegalAccessException when the current user can access the task
   *           but may not edit it
   * @throws IllegalArgumentException when the description drops the stored
   *           links or formatting and {@code keepFormatting} is not false
   */
  public TaskModel updateTaskDescription(long taskId,
                                         String description,
                                         Boolean keepFormatting) throws ObjectNotFoundException, IllegalAccessException {
    TaskDto task = getEditableTask(taskId);
    List<String> dropped = TaskDescriptionText.droppedMarkup(task.getDescription(), description);
    if (!dropped.isEmpty() && !Boolean.FALSE.equals(keepFormatting)) {
      throw new IllegalArgumentException(MSG_DESCRIPTION_DROPS_MARKUP.formatted(String.join(" and ", dropped)));
    }
    task.setDescription(description);
    task = taskService.updateTask(task);
    return toTaskModel(task);
  }

  public TaskModel assignTaskToMe(long taskId) throws ObjectNotFoundException, IllegalAccessException {
    return assignTask(taskId, getCurrentUserName());
  }

  /**
   * Assigns a task the current user may edit to a user who may see it once
   * assigned: on a project task, someone the project is visible to; in a call
   * limited to a space, the user must also be a member or a super manager of
   * that space.
   *
   * @param taskId the task, which the current user may edit
   * @param username the assignee's login, with or without a leading {@code @}
   * @return the updated task
   * @throws ObjectNotFoundException when the task doesn't exist or the current
   *           user can't access it, or the user doesn't exist
   * @throws IllegalAccessException when the current user can access the task
   *           but may not edit it, or the assignee isn't one the task's
   *           project is visible to, or, in a call limited to a space, the
   *           assignee is neither a member nor a super manager of it
   */
  public TaskModel assignTask(long taskId, String username) throws ObjectNotFoundException, IllegalAccessException {
    if (StringUtils.isBlank(username)) {
      throw new IllegalArgumentException("Parameter 'username' is mandatory");
    } else {
      username = username.startsWith("@") ? username.substring(1) : username;
    }
    TaskDto task = getEditableTask(taskId);
    Identity userAclIdentity = userAcl.getUserIdentity(username);
    if (userAclIdentity == null) {
      throw new ObjectNotFoundException("User with login '%s' wasn't found".formatted(username));
    } else if (!canSeeOnceOnTask(task, userAclIdentity)) {
      throw new IllegalAccessException(MSG_TASK_PROJECT_NOT_ACCESSIBLE.formatted(getProjectId(task), username));
    }
    String person = username;
    checkScopeSpaceMembers(() -> List.of(person));
    task.setAssignee(username);
    task = taskService.updateTask(task);
    return toTaskModel(task);
  }

  /**
   * Adds a coworker who may see the task once added to a task the current
   * user may edit: on a project task, someone the project is visible to; in a
   * call limited to a space, the coworker must also be a member or a super
   * manager of that space.
   *
   * @param taskId the task, which the current user may edit
   * @param username the coworker's login, with or without a leading {@code @}
   * @return the updated task
   * @throws ObjectNotFoundException when the task doesn't exist or the current
   *           user can't access it, or the user doesn't exist
   * @throws IllegalAccessException when the current user can access the task
   *           but may not edit it, or the coworker isn't one the task's
   *           project is visible to, or, in a call limited to a space, the
   *           coworker is neither a member nor a super manager of it
   */
  public TaskModel addTaskCoworker(long taskId, String username) throws ObjectNotFoundException, IllegalAccessException {
    if (StringUtils.isBlank(username)) {
      throw new IllegalArgumentException("Parameter 'username' is mandatory");
    } else {
      username = username.startsWith("@") ? username.substring(1) : username;
    }
    TaskDto task = getEditableTask(taskId);
    Identity userAclIdentity = userAcl.getUserIdentity(username);
    if (userAclIdentity == null) {
      throw new ObjectNotFoundException("User with login '%s' wasn't found".formatted(username));
    } else if (!canSeeOnceOnTask(task, userAclIdentity)) {
      throw new IllegalAccessException(MSG_TASK_PROJECT_NOT_ACCESSIBLE.formatted(getProjectId(task), username));
    }
    String person = username;
    checkScopeSpaceMembers(() -> List.of(person));
    if (CollectionUtils.isEmpty(task.getCoworker())) {
      task.setCoworker(Collections.singleton(username));
    } else {
      task.setCoworker(new HashSet<>(task.getCoworker()));
      task.getCoworker().add(username);
    }
    task = taskService.updateTask(task);
    return toTaskModel(task);
  }

  @SneakyThrows
  public List<ProjectLabel> listProjectLabels(Long projectId) throws IllegalAccessException {
    ProjectDto project = projectService.getProject(projectId);
    if (project == null || !project.canView(getCurrentUserAclIdentity())) {
      throw new IllegalAccessException(MSG_TASK_PROJECT_NOT_ACCESSIBLE.formatted(projectId,
                                                                                 getCurrentUserName()));
    }
    return getProjectLabels(projectId);
  }

  @SneakyThrows
  public List<ProjectStatus> listProjectStatuses(Long projectId) throws IllegalAccessException {
    ProjectDto project = projectService.getProject(projectId);
    if (project == null || !project.canView(getCurrentUserAclIdentity())) {
      throw new IllegalAccessException(MSG_TASK_PROJECT_NOT_ACCESSIBLE.formatted(projectId,
                                                                                 getCurrentUserName()));
    }
    return getProjectStatuses(projectId);
  }

  @SneakyThrows
  public ProjectLabel createProjectLabel(Long projectId, String labelName) throws IllegalAccessException {
    ProjectDto project = projectService.getProject(projectId);
    if (project == null || !project.canEdit(getCurrentUserAclIdentity())) {
      throw new IllegalAccessException(MSG_TASK_PROJECT_NOT_EDITABLE.formatted(projectId,
                                                                               getCurrentUserName()));
    }
    List<LabelDto> labels = labelService.findLabelsByProject(projectId, getCurrentUserAclIdentity(), 0, MAX_TO_LOAD);
    LabelDto label;
    if (CollectionUtils.isNotEmpty(labels)) {
      label = labels.stream()
                    .filter(l -> StringUtils.equals(l.getName(), labelName))
                    .findFirst()
                    .orElse(null);
      if (label != null) {
        return new ProjectLabel(label.getId(), label.getName());
      }
    }
    label = new LabelDto();
    label.setName(labelName);
    label.setProject(project);
    label.setUsername(getCurrentUserName());
    label = labelService.createLabel(label);
    return new ProjectLabel(label.getId(), label.getName());
  }

  /**
   * Adds one of the labels of the task's project to the task.
   *
   * @param taskId the task, which the current user may edit
   * @param labelId a label of the task's project; for a task in no project,
   *          a personal label of the current user
   * @throws IllegalAccessException when the current user can access the task
   *           but may not edit it
   * @throws ObjectNotFoundException when the task doesn't exist or the current
   *           user can't access it, or the label doesn't exist or belongs to
   *           another project than the task's or, for a task in no project,
   *           is not a personal label of the current user
   */
  @SneakyThrows
  public void addProjectLabelToTask(Long taskId, Long labelId) throws IllegalAccessException, ObjectNotFoundException {
    TaskDto task = getEditableTask(taskId);
    checkTaskLabel(task, labelId);
    labelService.addTaskToLabel(task, labelId);
  }

  /**
   * Removes one of the labels of the task's project from the task.
   *
   * @param taskId the task, which the current user may edit
   * @param labelId a label of the task's project; for a task in no project,
   *          a personal label of the current user
   * @throws IllegalAccessException when the current user can access the task
   *           but may not edit it
   * @throws ObjectNotFoundException when the task doesn't exist or the current
   *           user can't access it, or the label doesn't exist or belongs to
   *           another project than the task's or, for a task in no project,
   *           is not a personal label of the current user
   */
  @SneakyThrows
  public void removeProjectLabelFromTask(Long taskId, Long labelId) throws IllegalAccessException, ObjectNotFoundException {
    TaskDto task = getEditableTask(taskId);
    checkTaskLabel(task, labelId);
    labelService.removeTaskFromLabel(task, labelId);
  }

  @SneakyThrows
  public List<ProjectLabel> listTaskLabels(long taskId) throws IllegalAccessException, ObjectNotFoundException {
    TaskDto task = getAccessibleTask(taskId);
    return getTaskLabels(task, getProjectId(task), getCurrentUserAclIdentity());
  }

  @SneakyThrows
  public ProjectLabel updateProjectLabel(long labelId, String name) throws IllegalAccessException, ObjectNotFoundException {
    LabelDto label = getEditableLabel(labelId);
    label.setName(name);
    label = labelService.updateLabel(label);
    return new ProjectLabel(label.getId(), label.getName());
  }

  @SneakyThrows
  public void deleteProjectLabel(long labelId) throws IllegalAccessException, ObjectNotFoundException {
    getEditableLabel(labelId);
    labelService.removeLabel(labelId);
  }

  /**
   * Moves a task to another status of its project, given by its id or by its
   * name as the task's board shows it (EXO-94959).
   *
   * @param taskId the task, which the current user can edit
   * @param statusId the target status, or null when its name is given
   * @param statusName the target status's name, its stored name or its label
   *          in the user's language, case, accents and spaces aside; null
   *          when its id is given
   * @throws IllegalAccessException when the current user can't edit the task
   * @throws ObjectNotFoundException when the task or the status doesn't
   *           exist, or no status of the task's board has that name
   * @throws IllegalArgumentException when both or neither of the status's id
   *           and name are given, or when several statuses of the board have
   *           that name
   */
  @SneakyThrows
  public void updateTaskStatus(Long taskId, Long statusId, String statusName) throws IllegalAccessException,
                                                                              ObjectNotFoundException {
    TaskStatusMove move = statusResolver.resolve(taskId, statusId, statusName, getCurrentUserName(), getCurrentUserLocale());
    TaskDto task = move.task();
    task.setStatus(move.status());
    taskService.updateTask(task);
  }

  /**
   * Moves tasks to another project, all or none: every task, the target
   * project and the status are checked first, and the move itself is one
   * transaction ({@link TaskService#moveTasks}), so a refusal moves nothing.
   * Each task takes the given status of the target project, or its default
   * status. A task keeps its labels, as a move from the task drawer does; the
   * source project's labels are not shown in the target project.
   *
   * @param taskIds   ids of the tasks to move, at most {@link #MAX_TO_LOAD}
   * @param projectId id of the target project
   * @param statusId  id of a status of the target project, or null for its
   *          default status
   * @return the moved tasks
   * @throws ObjectNotFoundException when a task, the project or the status is
   *           not found
   * @throws IllegalAccessException when the current user cannot edit one of
   *           the tasks or cannot view the target project
   */
  @SneakyThrows
  public List<TaskModel> moveTasksToProject(List<Long> taskIds,
                                            long projectId,
                                            Long statusId) throws ObjectNotFoundException, IllegalAccessException {
    Set<Long> uniqueTaskIds = toUniqueTaskIds(taskIds);
    ProjectDto project = checkCanCreateInProject(projectId);
    for (Long taskId : uniqueTaskIds) {
      getEditableTask(taskId);
    }
    StatusDto status = getTargetStatus(project, statusId);
    List<TaskDto> movedTasks = taskService.moveTasks(new ArrayList<>(uniqueTaskIds), status.getId(), getCurrentUserAclIdentity());
    return movedTasks.stream().map(this::toTaskModel).toList();
  }

  /**
   * Removes the current user from tasks, all or none: on each task the user is
   * no longer its assignee nor one of its coworkers, the two roles
   * {@link #listAssignedTasks} counts; the other coworkers stay. A task the
   * current user is neither the assignee nor a coworker of is refused, and the
   * change is one transaction ({@link TaskService#unassignTasks}), so a refusal
   * changes nothing.
   *
   * @param taskIds ids of the tasks, at most {@link #MAX_TO_LOAD}
   * @return the updated tasks
   * @throws ObjectNotFoundException when a task doesn't exist or the current
   *           user can't access it
   */
  public List<TaskModel> unassignMeFromTasks(List<Long> taskIds) throws ObjectNotFoundException {
    Set<Long> uniqueTaskIds = toUniqueTaskIds(taskIds);
    for (Long taskId : uniqueTaskIds) {
      getAccessibleTask(taskId);
    }
    List<TaskDto> updatedTasks = taskService.unassignTasks(new ArrayList<>(uniqueTaskIds), getCurrentUserAclIdentity());
    return updatedTasks.stream().map(this::toTaskModel).toList();
  }

  /**
   * Patches a task's start and due dates. This is a partial update: only the
   * dates actually passed (non-blank) are updated, so setting one date (e.g.
   * the due date) never wipes the other one that was set before. These are the
   * two dates surfaced by the Task UI ("Start Date" + "Due date"); the vestigial
   * {@code endDate} field is intentionally not exposed here.
   *
   * @param taskId    id of the task to update
   * @param startDate the new start date (ISO string), or blank to leave it unchanged
   * @param dueDate   the new due date (ISO string), or blank to leave it unchanged
   * @return the updated task model
   * @throws ObjectNotFoundException if the task does not exist
   * @throws IllegalAccessException  if the current user cannot edit the task
   */
  public TaskModel setTaskDates(long taskId,
                                String startDate,
                                String dueDate) throws ObjectNotFoundException, IllegalAccessException {
    TaskDto task = getEditableTask(taskId);
    if (StringUtils.isNotBlank(startDate)) {
      task.setStartDate(toDate(startDate));
    }
    if (StringUtils.isNotBlank(dueDate)) {
      task.setDueDate(toDate(dueDate));
    }
    task = taskService.updateTask(task);
    return toTaskModel(task);
  }

  public TaskModel completeTask(long taskId) throws ObjectNotFoundException, IllegalAccessException {
    return setTaskCompleted(taskId, true);
  }

  public TaskModel reopenTask(long taskId) throws ObjectNotFoundException, IllegalAccessException {
    return setTaskCompleted(taskId, false);
  }

  public TaskModel setTaskPriority(long taskId, Priority priority) throws ObjectNotFoundException, IllegalAccessException {
    TaskDto task = getEditableTask(taskId);
    task.setPriority(priority == null ? Priority.NONE : priority);
    task = taskService.updateTask(task);
    return toTaskModel(task);
  }

  /**
   * Lists the open tasks of a project that have neither a start nor a due
   * date, among its {@value #MAX_TO_LOAD} most recently active open tasks.
   * Each task comes as a list item, with its description as cut plain text
   * with {@code includeDescription}. The tool takes no offset: {@code has_more}
   * says more unscheduled tasks were found than the limit let through, and
   * no {@code next_offset} is given.
   *
   * @param projectId the project
   * @param limit the most tasks returned, {@value #MAX_LIMIT} at most
   * @param includeDescription whether each task carries its description as
   *          cut plain text
   * @return the tasks, with the count of those returned and whether more
   *         were found
   * @throws IllegalAccessException when the user can't view the project
   * @throws ObjectNotFoundException when the project doesn't exist
   */
  public TaskCollectionModel listUnscheduledTasks(Long projectId,
                                                  Integer limit,
                                                  Boolean includeDescription) throws IllegalAccessException, ObjectNotFoundException {
    int max = getLimit(limit);
    ZoneId zone = getCurrentUserZone();
    List<TaskDto> unscheduled = getTasks(projectId, 0, MAX_TO_LOAD, true).stream()
                                                                        .filter(t -> t.getStartDate() == null
                                                                                     && t.getDueDate() == null)
                                                                        .limit(max + 1L)
                                                                        .toList();
    boolean hasMore = unscheduled.size() > max;
    List<TaskListItemModel> page = toTaskListItems(hasMore ? unscheduled.subList(0, max) : unscheduled,
                                                    null,
                                                    zone,
                                                    Boolean.TRUE.equals(includeDescription));
    return new TaskCollectionModel(page, 0, max, page.size(), hasMore, null);
  }

  private TaskModel setTaskCompleted(long taskId, boolean completed) throws ObjectNotFoundException, IllegalAccessException {
    TaskDto task = getEditableTask(taskId);
    task.setCompleted(completed);
    task = taskService.updateTask(task);
    return toTaskModel(task);
  }

  /**
   * Gets a task the current user can edit. A task that does not exist and a
   * task the user can't even access are refused alike, as not found: only a
   * user who can see the task learns that it is not editable.
   *
   * @param taskId the task
   * @return the task
   * @throws ObjectNotFoundException when the task doesn't exist or the current
   *           user can't access it
   * @throws IllegalAccessException when the current user can access the task
   *           but not edit it
   */
  private TaskDto getEditableTask(long taskId) throws ObjectNotFoundException, IllegalAccessException {
    TaskDto task = getTask(taskId);
    String username = getCurrentUserName();
    if (task != null && userAcl.hasEditPermission(TaskAclPlugin.OBJECT_TYPE, String.valueOf(taskId), username)) {
      return task;
    } else if (task == null || !userAcl.hasAccessPermission(TaskAclPlugin.OBJECT_TYPE, String.valueOf(taskId), username)) {
      throw new ObjectNotFoundException(MSG_TASK_NOT_FOUND.formatted(taskId));
    } else {
      throw new IllegalAccessException(MSG_TASK_NOT_EDITABLE.formatted(taskId, username));
    }
  }

  /**
   * Gets a task the current user can comment on, by the rule of the task's
   * comment endpoints, which is wider than the edit right: when the task keeps
   * its creator's access, its creator comments from outside the space of its
   * project, where they do not edit.
   * A task that does not exist and a task the user can't even access are
   * refused alike, as not found: only a user who can see the task learns that
   * they may not comment on it.
   *
   * @param taskId the task
   * @return the task
   * @throws ObjectNotFoundException when the task doesn't exist or the current
   *           user can't access it
   * @throws IllegalAccessException when the current user can access the task
   *           but may not comment on it
   */
  private TaskDto getCommentableTask(long taskId) throws ObjectNotFoundException, IllegalAccessException {
    TaskDto task = getAccessibleTask(taskId);
    String username = getCurrentUserName();
    if (!TaskUtil.hasCommentPermission(taskService, task, userAcl.getUserIdentity(username))) {
      throw new IllegalAccessException(MSG_TASK_NOT_EDITABLE.formatted(taskId, username));
    }
    return task;
  }

  public ProjectModel updateProject(Long projectId,
                                    String name,
                                    String description,
                                    String color) throws ObjectNotFoundException, IllegalAccessException {
    ProjectDto project = getEditableProject(projectId);
    if (StringUtils.isNotBlank(name)) {
      project.setName(name);
    }
    if (description != null) {
      project.setDescription(description);
    }
    if (StringUtils.isNotBlank(color)) {
      project.setColor(color);
    }
    project = projectService.updateProject(project);
    return toProjectModel(project);
  }

  public ProjectModel addProjectMember(Long projectId, String username) throws ObjectNotFoundException, IllegalAccessException {
    return updateProjectMembership(projectId, username, true, false);
  }

  public ProjectModel removeProjectMember(Long projectId, String username) throws ObjectNotFoundException,
                                                                          IllegalAccessException {
    return updateProjectMembership(projectId, username, false, false);
  }

  public ProjectModel setProjectManager(Long projectId, String username) throws ObjectNotFoundException, IllegalAccessException {
    return updateProjectMembership(projectId, username, true, true);
  }

  public ProjectModel removeProjectManager(Long projectId, String username) throws ObjectNotFoundException,
                                                                           IllegalAccessException {
    return updateProjectMembership(projectId, username, false, true);
  }

  public ProjectStatus createProjectStatus(Long projectId, String name) throws ObjectNotFoundException, IllegalAccessException {
    ProjectDto project = getEditableProject(projectId);
    StatusDto status = statusService.createStatus(project, name);
    return new ProjectStatus(status.getId(), status.getName(), status.getRank());
  }

  @SneakyThrows
  public ProjectStatus renameProjectStatus(Long statusId, String name) throws ObjectNotFoundException, IllegalAccessException {
    StatusDto status = statusService.getStatus(statusId);
    if (status == null) {
      throw new ObjectNotFoundException(MSG_STATUS_NOT_FOUND.formatted(statusId, "[]"));
    }
    // ensure the caller can edit the owning project
    getEditableProject(status.getProject().getId());
    status = statusService.updateStatus(statusId, name);
    return new ProjectStatus(status.getId(), status.getName(), status.getRank());
  }

  private ProjectModel updateProjectMembership(Long projectId,
                                               String username,
                                               boolean add,
                                               boolean manager) throws ObjectNotFoundException, IllegalAccessException {
    username = username != null && username.startsWith("@") ? username.substring(1) : username;
    if (StringUtils.isBlank(username)) {
      throw new IllegalArgumentException("Parameter 'username' is mandatory");
    } else if (add && isMembershipShaped(username)) {
      throw new IllegalArgumentException(MSG_PROJECT_MEMBER_NOT_A_USER.formatted(username));
    }
    ProjectDto project = getEditableProject(projectId);
    Space space = getProjectSpace(project);
    if (space != null) {
      checkSpaceProjectMembership(project, space, username, add, manager);
    }
    Set<String> members = new HashSet<>(manager ? safeSet(project.getManager()) : safeSet(project.getParticipator()));
    if (add) {
      members.add(username);
    } else {
      members.remove(username);
    }
    if (manager) {
      project.setManager(members);
    } else {
      project.setParticipator(members);
    }
    project = projectService.updateProject(project);
    return toProjectModel(project);
  }

  /**
   * Applies the project form's rules to a project of a space: no participant
   * is added by name, a manager is chosen among the members of the space, the
   * space's own entries are not removed, and a user who is not named but
   * holds the right through the space is not removed by name.
   */
  private void checkSpaceProjectMembership(ProjectDto project,
                                           Space space,
                                           String username,
                                           boolean add,
                                           boolean manager) throws IllegalAccessException {
    Set<String> entries = manager ? safeSet(project.getManager()) : safeSet(project.getParticipator());
    String listName = manager ? "managers" : "participants";
    if (add && !manager) {
      String message = canViewProject(project, username) ? MSG_SPACE_PROJECT_PARTICIPATING : MSG_SPACE_PROJECT_PARTICIPANT;
      throw new IllegalAccessException(message.formatted(project.getId(), space.getDisplayName(), username));
    } else if (add && !spaceService.isMember(space, username)) {
      throw new IllegalArgumentException(MSG_SPACE_PROJECT_MANAGER.formatted(username, space.getDisplayName(), project.getId()));
    } else if (!add && isSpaceMembership(username, space)) {
      throw new IllegalAccessException(MSG_SPACE_PROJECT_SPACE_REMOVAL.formatted(project.getId(),
                                                                                 space.getDisplayName(),
                                                                                 listName));
    } else if (!add && !entries.contains(username) && holdsThroughSpace(entries, space, username)) {
      throw new IllegalAccessException(MSG_SPACE_PROJECT_THROUGH_SPACE.formatted(project.getId(),
                                                                                 space.getDisplayName(),
                                                                                 username,
                                                                                 listName));
    }
  }

  /**
   * @param username the name a tool call gives for a user to add to a project
   * @return true when it is a membership ({@code <role>:<group>}) or a group
   *         ({@code /spaces/team}), which a project's managers and
   *         participants hold beside the names of users, and not the name of
   *         a user
   */
  private static boolean isMembershipShaped(String username) {
    return username.indexOf(':') > -1 || username.startsWith("/");
  }

  private boolean canViewProject(ProjectDto project, String username) {
    Identity identity = userAcl.getUserIdentity(username);
    return identity != null && project.canView(identity);
  }


  /**
   * @return true when one of the entries names the space's members and the
   *         user is a member of the space, names its managers and the user is
   *         a manager of the space, or names the whole space and the user is a
   *         member of it, the members of a space including its managers
   */
  private boolean holdsThroughSpace(Set<String> entries, Space space, String username) {
    return entries.stream()
                  .filter(entry -> isSpaceMembership(entry, space))
                  .map(entry -> entry.substring(0, entry.indexOf(':')))
                  .anyMatch(type -> (SpaceUtils.MEMBER.equals(type) && spaceService.isMember(space, username))
                                    || (SpaceUtils.MANAGER.equals(type) && spaceService.isManager(space, username))
                                    || ("*".equals(type) && spaceService.isMember(space, username)));
  }

  private boolean isSpaceMembership(String permission, Space space) {
    int index = permission.indexOf(':');
    return index > -1 && space.getGroupId().equals(permission.substring(index + 1));
  }

  private Set<String> safeSet(Set<String> set) {
    return set == null ? Collections.emptySet() : set;
  }

  private ProjectDto getEditableProject(Long projectId) throws ObjectNotFoundException, IllegalAccessException {
    ProjectDto project = getProject(projectId);
    if (project == null) {
      throw new ObjectNotFoundException(MSG_TASK_PROJECT_NOT_FOUND.formatted(projectId));
    } else if (!project.canEdit(getCurrentUserAclIdentity())) {
      throw new IllegalAccessException(MSG_TASK_PROJECT_NOT_EDITABLE.formatted(projectId, getCurrentUserName()));
    }
    return project;
  }

  public ProjectStatisticsModel getProjectStatistics(Long projectId) throws ObjectNotFoundException, IllegalAccessException {
    getViewableProject(projectId);
    Map<String, Long> byStatus = new LinkedHashMap<>();
    for (StatusDto status : statusService.getStatuses(projectId)) {
      byStatus.put(status.getName(), 0L);
    }
    long total = 0;
    List<Object[]> rows = taskService.countTaskStatusByProject(projectId);
    if (rows != null) {
      for (Object[] row : rows) {
        String name = (String) row[0];
        long count = ((Number) row[1]).longValue();
        byStatus.put(name, count);
        total += count;
      }
    }
    return new ProjectStatisticsModel(total, byStatus);
  }

  public void favoriteProject(Long projectId) throws ObjectNotFoundException, IllegalAccessException {
    getViewableProject(projectId);
    createFavorite(ProjectPermanentLinkPlugin.OBJECT_TYPE, String.valueOf(projectId));
  }

  public void unfavoriteProject(Long projectId) throws ObjectNotFoundException, IllegalAccessException {
    getViewableProject(projectId);
    removeFavorite(ProjectPermanentLinkPlugin.OBJECT_TYPE, String.valueOf(projectId));
  }

  public void favoriteTask(long taskId) throws ObjectNotFoundException, IllegalAccessException {
    getAccessibleTask(taskId);
    createFavorite(TaskAclPlugin.OBJECT_TYPE, String.valueOf(taskId));
  }

  public void unfavoriteTask(long taskId) throws ObjectNotFoundException, IllegalAccessException {
    getAccessibleTask(taskId);
    removeFavorite(TaskAclPlugin.OBJECT_TYPE, String.valueOf(taskId));
  }

  @SneakyThrows
  public void deleteTaskComment(long commentId) throws ObjectNotFoundException, IllegalAccessException {
    CommentDto comment = commentService.getComment(commentId);
    if (comment == null) {
      throw new ObjectNotFoundException("Comment with identifier '%s' is not found".formatted(commentId));
    }
    long taskId = comment.getTask().getId();
    boolean isAuthor = StringUtils.equals(comment.getAuthor(), getCurrentUserName());
    if (!isAuthor && !userAcl.hasEditPermission(TaskAclPlugin.OBJECT_TYPE, String.valueOf(taskId), getCurrentUserName())) {
      throw new IllegalAccessException("Comment '%s' is not deletable by user '%s'".formatted(commentId, getCurrentUserName()));
    }
    commentService.removeComment(commentId);
  }

  @SneakyThrows
  private void createFavorite(String objectType, String objectId) {
    Favorite favorite = new Favorite(objectType, objectId, null, getCurrentUserIdentityId());
    if (!favoriteService.isFavorite(favorite)) {
      favoriteService.createFavorite(favorite);
    }
  }

  @SneakyThrows
  private void removeFavorite(String objectType, String objectId) {
    Favorite favorite = new Favorite(objectType, objectId, null, getCurrentUserIdentityId());
    if (favoriteService.isFavorite(favorite)) {
      favoriteService.deleteFavorite(favorite);
    }
  }

  private long getCurrentUserIdentityId() {
    return Long.parseLong(identityManager.getOrCreateUserIdentity(getCurrentUserName()).getId());
  }

  private ProjectDto getViewableProject(Long projectId) throws ObjectNotFoundException, IllegalAccessException {
    ProjectDto project = getProject(projectId);
    if (project == null) {
      throw new ObjectNotFoundException(MSG_TASK_PROJECT_NOT_FOUND.formatted(projectId));
    } else if (!project.canView(getCurrentUserAclIdentity())) {
      throw new IllegalAccessException(MSG_TASK_PROJECT_NOT_ACCESSIBLE.formatted(projectId, getCurrentUserName()));
    }
    return project;
  }

  /**
   * Gets a task the current user can access. Every tool that takes a task
   * identifier reads the task here, in {@link #getEditableTask} or in
   * {@link #getCommentableTask}: a task that does not exist and a task the
   * user can't access are refused with the same exception and the same
   * message, which names the identifier given and no user, so that no tool
   * tells a hidden task from a missing one.
   *
   * @param taskId the task
   * @return the task
   * @throws ObjectNotFoundException when the task doesn't exist or the current
   *           user can't access it
   */
  private TaskDto getAccessibleTask(long taskId) throws ObjectNotFoundException {
    TaskDto task = getTask(taskId);
    if (task == null || !userAcl.hasAccessPermission(TaskAclPlugin.OBJECT_TYPE, String.valueOf(taskId), getCurrentUserName())) {
      throw new ObjectNotFoundException(MSG_TASK_NOT_FOUND.formatted(taskId));
    }
    return task;
  }

  /**
   * Lists a project's tasks updated since a number of days, then its other
   * uncompleted tasks. The period starts at midnight of the user's day, that
   * number of days ago, in the user's time zone, the server's when they have
   * none: the day's first instant when a daylight-saving switch skips its
   * midnight. A task updated at that very instant is in the period.
   * <p>
   * At most {@value #MAX_ACTIVITY_TASKS} tasks in all, each with its change
   * log and comments of the period: the updated ones first, the most recently
   * active first, then as many other uncompleted ones as there is room for.
   * The tasks are read in their last-activity order, in which the updated ones
   * come first, and only the tasks returned are read in full. The answer says
   * whether more tasks exist than it holds, and how many uncompleted tasks the
   * project has.
   *
   * @param projectId the project, or null for every project the user sees
   * @param days the number of days to look back
   * @return the tasks updated in the period, then the other uncompleted ones,
   *         whether more exist and the count of uncompleted tasks
   * @throws IllegalAccessException when the user can't view the project
   * @throws ObjectNotFoundException when the project doesn't exist
   */
  public ProjectActivityModel listProjectActivitySince(Long projectId, Integer days) throws IllegalAccessException,
                                                                                     ObjectNotFoundException {
    long count = countTaskModels(projectId, false);
    if (count == 0) {
      return new ProjectActivityModel(Collections.emptyList(), Collections.emptyList(), false, 0L);
    } else {
      ZoneId zone = getCurrentUserZone();
      LocalDate today = getToday(zone);

      // the period starts at midnight of the user's day, in the user's zone
      Instant sinceInstant = today.minusDays(days).atStartOfDay(zone).toInstant();

      // the updated tasks come first in the last-activity order: stop at the
      // first page they don't fill, or once one more than the cap is found
      List<TaskDto> updatedTasks = new ArrayList<>();
      boolean hasMore = false;
      int offset = 0;
      int updatedInPage;
      do {
        updatedInPage = 0;
        for (TaskDto task : getTasks(projectId, offset, ACTIVITY_PAGE_SIZE, false)) {
          if (!Instant.ofEpochMilli(getLastUpdateDate(task).getTime()).isBefore(sinceInstant)) {
            updatedInPage++;
            if (updatedTasks.size() < MAX_ACTIVITY_TASKS) {
              updatedTasks.add(task);
            } else {
              hasMore = true;
              break;
            }
          }
        }
        offset += ACTIVITY_PAGE_SIZE;
      } while (!hasMore && updatedInPage == ACTIVITY_PAGE_SIZE && offset < count);

      // then the other uncompleted tasks, as many as there is room for, and
      // one more to tell whether more exist
      long uncompletedCount = countTaskModels(projectId, true);
      int room = MAX_ACTIVITY_TASKS - updatedTasks.size();
      List<TaskDto> uncompletedTasks = new ArrayList<>();
      offset = 0;
      while (!hasMore && offset < uncompletedCount) {
        List<TaskDto> page = getTasks(projectId, offset, ACTIVITY_PAGE_SIZE, true);
        for (TaskDto task : page) {
          if (Instant.ofEpochMilli(getLastUpdateDate(task).getTime()).isBefore(sinceInstant)) {
            if (uncompletedTasks.size() < room) {
              uncompletedTasks.add(task);
            } else {
              hasMore = true;
              break;
            }
          }
        }
        if (page.size() < ACTIVITY_PAGE_SIZE) {
          break;
        }
        offset += ACTIVITY_PAGE_SIZE;
      }
      return new ProjectActivityModel(updatedTasks.stream()
                                                  .map(t -> toTaskWithChangeLogModel(t, sinceInstant, zone, today))
                                                  .toList(),
                                      uncompletedTasks.stream()
                                                      .map(t -> toTaskWithChangeLogModel(t, sinceInstant, zone, today))
                                                      .toList(),
                                      hasMore,
                                      uncompletedCount);
    }
  }

  /**
   * Keeps the tasks the current user can view ({@link TaskUtil#hasViewPermission(TaskService, TaskDto, Identity)}):
   * a defence, the query already selects only those.
   *
   * @param tasks the tasks of a page
   * @return those the current user can see, in the same order
   */
  private List<TaskDto> filterViewableTasks(List<TaskDto> tasks) {
    Identity identity = getCurrentUserAclIdentity();
    return tasks.stream().filter(t -> TaskUtil.hasViewPermission(taskService, t, identity)).toList();
  }

  /**
   * @param projects projects, possibly null
   * @return the list items of those the current user can view, in the same
   *         order
   */
  private List<ProjectListItemModel> toProjectListItems(List<ProjectDto> projects) {
    if (CollectionUtils.isEmpty(projects)) {
      return Collections.emptyList();
    } else {
      Identity identity = getCurrentUserAclIdentity();
      return projects.stream()
                     .filter(p -> p.canView(identity))
                     .map(this::toProjectListItem)
                     .toList();
    }
  }

  /**
   * @param project a project
   * @return its list item: its identifier, name, space and link, without
   *         reading its statuses or labels
   */
  private ProjectListItemModel toProjectListItem(ProjectDto project) {
    Space space = getProjectSpace(project);
    return new ProjectListItemModel(project.getId(),
                                    project.getName(),
                                    space == null ? null : space.getSpaceId(),
                                    getUrl(project));
  }

  /**
   * Builds the query of {@link #listTasks}: a project's tasks, or every task
   * the user can access, completed ones left out on demand, and only the
   * overdue ones on demand.
   *
   * @param projectId the project, null or 0 for every accessible task
   * @param uncompleteOnly whether the completed tasks are left out
   * @param overdueOnly whether only the overdue tasks are selected
   * @param zone the user's time zone
   * @return the query
   * @throws IllegalAccessException when the user can't view the project
   * @throws ObjectNotFoundException when the project doesn't exist
   */
  private TaskQuery getTaskQuery(Long projectId,
                                 boolean uncompleteOnly,
                                 boolean overdueOnly,
                                 ZoneId zone) throws IllegalAccessException, ObjectNotFoundException {
    Identity aclIdentity = getCurrentUserAclIdentity();
    TaskQuery taskQuery = new TaskQuery();
    if (projectId != null && projectId > 0) {
      ProjectDto project;
      try {
        project = projectService.getProject(projectId);
      } catch (EntityNotFoundException e) {
        throw new ObjectNotFoundException(MSG_TASK_PROJECT_NOT_FOUND.formatted(projectId));
      }
      if (project == null || !project.canView(aclIdentity)) {
        throw new IllegalAccessException(MSG_TASK_PROJECT_NOT_ACCESSIBLE.formatted(projectId, getCurrentUserName()));
      }
      taskQuery.setProjectIds(Collections.singletonList(projectId));
    } else {
      taskQuery.setAccessible(aclIdentity,
                              ProjectUtil.getProjectIdsNamingUser(projectService, aclIdentity),
                              taskService.getKeptCreatedTaskIds(aclIdentity));
    }
    if (overdueOnly) {
      setOverdueOnly(taskQuery, zone);
    } else if (uncompleteOnly) {
      taskQuery.setCompleted(false);
    }
    return taskQuery;
  }

  /**
   * @param projectId the project, null or 0 for every accessible task
   * @param offset the first task returned
   * @param limit the most tasks returned
   * @param uncompleteOnly whether the completed tasks are left out
   * @return the tasks
   * @throws IllegalAccessException when the user can't view the project
   * @throws ObjectNotFoundException when the project doesn't exist
   */
  private List<TaskDto> getTasks(Long projectId,
                                 Integer offset,
                                 Integer limit,
                                 boolean uncompleteOnly) throws IllegalAccessException, ObjectNotFoundException {
    return taskService.findLastUpdatedTasks(getTaskQuery(projectId, uncompleteOnly, false, null),
                                            getInteger(offset, DEFAULT_OFFSET),
                                            getInteger(limit, DEFAULT_LIMIT));
  }

  /**
   * @param task a task found by a search
   * @return what tells it apart on its board: its title, link, completion,
   *         project, status and labels
   */
  private TaskSearchResultModel toTaskSearchResultModel(TaskDto task) {
    StatusDto status = task.getStatus();
    ProjectDto project = status == null ? null : status.getProject();
    Long projectId = project == null ? null : project.getId();
    return new TaskSearchResultModel(task.getId(),
                                     task.getTitle(),
                                     getUrl(task),
                                     task.isCompleted(),
                                     projectId,
                                     project == null ? null : project.getName(),
                                     getTaskStatus(status),
                                     project == null ? null : getTaskLabels(task, projectId, getCurrentUserAclIdentity()));
  }

  /**
   * Restricts a query to the overdue tasks: open, with a due date before the
   * start of today in the user's time zone. A task due today is not overdue.
   * The due date is the one the Tasks UI shows, never the end date.
   *
   * @param taskQuery the query to restrict
   * @param zone the user's time zone
   */
  private void setOverdueOnly(TaskQuery taskQuery, ZoneId zone) {
    taskQuery.setOverdueAt(Date.from(getToday(zone).atStartOfDay(zone).toInstant()));
  }

  /**
   * Lists an overdue query's tasks, the most overdue first: by due date
   * ascending, then by identifier so that two pages never overlap.
   *
   * @param taskQuery an overdue query
   * @param offset the first task returned
   * @param limit the most tasks returned
   * @return the tasks of the page
   */
  @SneakyThrows
  private List<TaskDto> findOverdueTasks(TaskQuery taskQuery, int offset, int limit) {
    taskQuery.setOrderBy(List.of(new OrderBy.ASC("dueDate"), new OrderBy.ASC("id")));
    return taskService.findTasks(taskQuery, offset, limit);
  }

  /**
   * @param taskQuery a query
   * @return the count of the tasks it selects
   */
  @SneakyThrows
  private long countTasks(TaskQuery taskQuery) {
    return taskService.countTasks(taskQuery);
  }

  /**
   * @param tasks tasks, possibly null
   * @param since the date a listing with {@code changed_since} or
   *          {@code completed_since} lists the changes from, null otherwise
   * @param zone the user's time zone
   * @param includeDescription whether each item carries its description as
   *          cut plain text
   * @return their list items, each overdue one with its days overdue, each
   *         with its changes since that date when one is given, each
   *         commented one with its comments count and latest comment: the
   *         comments read in two queries and the changes in four, whatever
   *         the number of tasks
   */
  private List<TaskListItemModel> toTaskListItems(List<TaskDto> tasks,
                                                  Date since,
                                                  ZoneId zone,
                                                  boolean includeDescription) {
    if (CollectionUtils.isEmpty(tasks)) {
      return Collections.emptyList();
    }
    LocalDate today = getToday(zone);
    Identity aclIdentity = getCurrentUserAclIdentity();
    Map<Long, CommentsSummaryDto> commentsSummaries = commentService.getCommentsSummaries(tasks.stream()
                                                                                               .map(TaskDto::getId)
                                                                                               .toList());
    Map<Long, List<TaskFieldChange>> changes = since == null ? null : taskService.getTasksChanges(tasks, since);
    return tasks.stream().map(task -> {
      TaskListItemModel item = toTaskListItem(task,
                                              changes == null ? null : changes.getOrDefault(task.getId(), List.of()),
                                              zone,
                                              today,
                                              aclIdentity);
      CommentsSummaryDto commentsSummary = commentsSummaries.get(task.getId());
      if (commentsSummary != null) {
        item.setCommentsCount((int) commentsSummary.getCount());
        item.setLastComment(formatDate(commentsSummary.getLastCommentDate()),
                            getTaskAssignee(commentsSummary.getLastCommentAuthor()));
      }
      if (includeDescription) {
        // the stored HTML read as text, without the rendering that resolves links and mentions
        item.setPlainTextDescription(TaskDescriptionText.toPlainText(task.getDescription()));
      }
      return item;
    }).toList();
  }

  /**
   * Maps a task to its list item: what tells it apart on its board, as a
   * search result, with its assignee, start date, due date, creation date and
   * priority, without its comments, which {@link #toTaskListItems} reads for
   * the whole page. It reads neither the description, nor the coworkers, nor
   * the last update date that the full model holds.
   *
   * @param task a task
   * @param fieldChanges its changes since the date the listing asks for, null
   *          when it asks for none
   * @param zone the user's time zone
   * @param today today in that zone
   * @param aclIdentity the current user, who reads the labels
   * @return its list item
   */
  @SneakyThrows
  private TaskListItemModel toTaskListItem(TaskDto task,
                                           List<TaskFieldChange> fieldChanges,
                                           ZoneId zone,
                                           LocalDate today,
                                           Identity aclIdentity) {
    StatusDto status = task.getStatus();
    ProjectDto project = status == null ? null : status.getProject();
    Long projectId = project == null ? null : project.getId();
    List<TaskChange> changes = fieldChanges == null ? null : fieldChanges.stream().map(this::toTaskChange).toList();
    return new TaskListItemModel(task.getId(),
                                 task.getTitle(),
                                 getUrl(task),
                                 task.isCompleted(),
                                 projectId,
                                 project == null ? null : project.getName(),
                                 getTaskStatus(status),
                                 project == null ? null : getTaskLabels(task, projectId, aclIdentity),
                                 getTaskAssignee(task.getAssignee()),
                                 formatDate(task.getStartDate()),
                                 formatDate(task.getDueDate()),
                                 formatDate(task.getCreatedTime()),
                                 getDaysOverdue(task, zone, today),
                                 task.getPriority(),
                                 0,
                                 changes);
  }

  /**
   * @param username the username of a user named on a task (an assignee, a
   *          coworker, the author of a comment or a change), possibly blank
   * @return the user's username and display name, null for none; the
   *         username alone when the user has no profile; a disabled user too,
   *         by name, as a fact of the task (EXO-94958)
   */
  private TaskAssigneeModel getTaskAssignee(String username) {
    if (StringUtils.isBlank(username)) {
      return null;
    }
    org.exoplatform.social.core.identity.model.Identity identity = identityManager.getOrCreateUserIdentity(username);
    String displayName = identity == null || identity.getProfile() == null ? null : identity.getProfile().getFullName();
    return new TaskAssigneeModel(username, displayName);
  }

  /**
   * Tells how many days an open task is past its due date, in the user's
   * time zone: 1 for a task due yesterday, none for a task due today.
   *
   * @param task a task
   * @param zone the user's time zone
   * @param today today in that zone
   * @return the days overdue, null when the task isn't overdue
   */
  static Integer getDaysOverdue(TaskDto task, ZoneId zone, LocalDate today) {
    if (task == null || task.isCompleted() || task.getDueDate() == null) {
      return null;
    }
    LocalDate dueDay = task.getDueDate().toInstant().atZone(zone).toLocalDate();
    long days = ChronoUnit.DAYS.between(dueDay, today);
    return days > 0 ? Math.toIntExact(days) : null;
  }

  /**
   * @return the current user's time zone, the server's when they have none
   */
  protected ZoneId getCurrentUserZone() {
    TimeZone timeZone = McpToolUtils.getUserTimeZone();
    return timeZone == null ? ZoneId.systemDefault() : timeZone.toZoneId();
  }

  /**
   * @param zone a time zone
   * @return today in that zone
   */
  protected LocalDate getToday(ZoneId zone) {
    return LocalDate.now(zone);
  }

  private List<TaskCommentModel> getTaskCommentModels(TaskDto task, Integer offset, Integer limit) {
    List<CommentDto> comments = commentService.getCommentsWithSubs(task.getId(),
                                                                   getInteger(offset, DEFAULT_OFFSET),
                                                                   getInteger(limit, DEFAULT_LIMIT));

    if (CollectionUtils.isNotEmpty(comments)) {
      String url = getUrl(task);
      return comments.stream()
                     .map(c -> toTaskCommentModels(c, task.getId(), url))
                     .flatMap(List::stream)
                     .toList();
    } else {
      return Collections.emptyList();
    }
  }

  /**
   * @param projectId the project, null or 0 for every accessible task
   * @param uncompleteOnly whether the completed tasks are left out
   * @return the count of the tasks {@link #getTaskQuery} selects
   * @throws IllegalAccessException when the user can't view the project
   */
  @SneakyThrows
  private long countTaskModels(Long projectId, boolean uncompleteOnly) throws IllegalAccessException {
    return countTasks(getTaskQuery(projectId, uncompleteOnly, false, null));
  }

  private int countTaskComments(long taskId) {
    return commentService.countCommentsWithSubs(taskId);
  }

  /**
   * Tells whether a person belongs to the audience of a task they are about
   * to be put on as assignee or coworker: on a project task, only someone the
   * project is visible to; a personal task has no audience beyond the people
   * on it, so anyone. The person is judged on their own memberships, never on
   * the signed-in user's, and a platform admin or the task's creator outside
   * the project is not in that audience.
   *
   * @param task the task
   * @param identity the person to put on the task
   * @return true when that person belongs to the task's audience
   */
  private boolean canSeeOnceOnTask(TaskDto task, Identity identity) {
    ProjectDto project = task.getStatus() == null ? null : task.getStatus().getProject();
    return project == null || project.canView(identity);
  }

  /**
   * Refuses to create a task of a project with an assignee or a coworker the
   * project isn't visible to.
   *
   * @param project the project the task is created in
   * @param assignee the assignee's login, possibly blank
   * @param coworkers the coworkers' logins, possibly null
   * @throws ObjectNotFoundException when one of these logins is unknown
   * @throws IllegalAccessException when the project isn't visible to one of
   *           these people
   */
  private void checkPeopleInProjectAudience(ProjectDto project,
                                            String assignee,
                                            Set<String> coworkers) throws ObjectNotFoundException, IllegalAccessException {
    checkInProjectAudience(project, assignee);
    if (coworkers != null) {
      for (String coworker : coworkers) {
        checkInProjectAudience(project, coworker);
      }
    }
  }

  /**
   * Reads a login as the assignment tools do: without the leading {@code @}
   * of a mention.
   *
   * @param username a login, possibly prefixed with {@code @}, possibly blank
   * @return the login without its {@code @}, or the value itself when blank
   */
  private static String toLogin(String username) {
    return StringUtils.isNotBlank(username) && username.startsWith("@") ? username.substring(1) : username;
  }

  /**
   * Reads each login of a set as {@link #toLogin(String)} does.
   *
   * @param usernames logins, possibly null
   * @return the logins without their {@code @}, or null when given null
   */
  private static Set<String> toLogins(Set<String> usernames) {
    if (usernames == null) {
      return null; // NOSONAR no coworker given: the task keeps no coworker set
    }
    return usernames.stream().map(TaskMcpTool::toLogin).collect(Collectors.toCollection(HashSet::new));
  }

  /**
   * Refuses to put on a task of a project, as its assignee or one of its
   * coworkers, a person the project isn't visible to, judged on that person's
   * own memberships, never on the signed-in user's. A blank login puts no one
   * on the task, so it passes.
   *
   * @param project the project the task is in
   * @param username the login of the person to put on the task, possibly blank
   * @throws ObjectNotFoundException when no user has that login
   * @throws IllegalAccessException when the project isn't visible to that user
   */
  private void checkInProjectAudience(ProjectDto project, String username) throws ObjectNotFoundException,
                                                                            IllegalAccessException {
    if (StringUtils.isBlank(username)) {
      return;
    }
    Identity identity = userAcl.getUserIdentity(username);
    if (identity == null) {
      throw new ObjectNotFoundException("User with login '%s' wasn't found".formatted(username));
    } else if (!project.canView(identity)) {
      throw new IllegalAccessException(MSG_TASK_PROJECT_NOT_ACCESSIBLE.formatted(project.getId(), username));
    }
  }

  private TaskDto getTask(Long taskId) {
    try {
      return taskService.getTask(taskId);
    } catch (EntityNotFoundException e) {
      return null;
    }
  }

  private ProjectDto getProject(Long projectId) {
    try {
      return projectService.getProject(projectId);
    } catch (EntityNotFoundException e) {
      return null;
    }
  }

  private ProjectModel toProjectModel(ProjectDto project) {
    if (project == null) {
      return null;
    }
    org.exoplatform.services.security.Identity aclIdentity = getCurrentUserAclIdentity();
    Locale locale = getCurrentUserLocale();
    Space space = getProjectSpace(project);
    return new ProjectModel(project.getId(),
                            project.getName(),
                            transformHtmlContent(project.getDescription(), aclIdentity, locale),
                            getUrl(project),
                            getProjectStatuses(project.getId()),
                            getProjectLabels(project.getId()),
                            space == null ? null : space.getSpaceId(),
                            formatDate(project.getDueDate()));
  }

  private Set<Long> toUniqueTaskIds(List<Long> taskIds) {
    if (CollectionUtils.isEmpty(taskIds) || taskIds.stream().anyMatch(Objects::isNull)) {
      throw new IllegalArgumentException("Parameter 'task_ids' is mandatory and holds task identifiers only");
    }
    Set<Long> uniqueTaskIds = new LinkedHashSet<>(taskIds);
    if (uniqueTaskIds.size() > MAX_TO_LOAD) {
      throw new IllegalArgumentException("Parameter 'task_ids' holds more than %s tasks".formatted(MAX_TO_LOAD));
    }
    return uniqueTaskIds;
  }

  private StatusDto getTargetStatus(ProjectDto project, Long statusId) throws ObjectNotFoundException {
    long projectId = project.getId();
    if (statusId == null) {
      StatusDto status = findDefaultStatus(projectId);
      if (status == null) {
        statusService.createInitialStatuses(project);
        RequestLifeCycle.restartTransaction();
        status = findDefaultStatus(projectId);
      }
      if (status == null) {
        throw new ObjectNotFoundException(MSG_PROJECT_WITHOUT_STATUS.formatted(projectId));
      }
      return status;
    }
    StatusDto status = statusService.getStatus(statusId);
    if (status == null || status.getProject() == null || status.getProject().getId() != projectId) {
      throw new ObjectNotFoundException(MSG_STATUS_NOT_FOUND.formatted(statusId,
                                                                       JsonUtils.toJsonString(getProjectStatuses(projectId))));
    }
    return status;
  }

  /**
   * @return the project's default status, or null for a project without any
   *         status, which the lowest-rank query reports by throwing
   */
  private StatusDto findDefaultStatus(long projectId) {
    try {
      return statusService.getDefaultStatus(projectId);
    } catch (NoResultException e) {
      return null;
    }
  }

  /**
   * @param projectId a board's id
   * @return the models of the board's statuses, each with its stored name and
   *         its label in the user's language as the board shows it; empty
   *         when it has none
   */
  private List<ProjectStatus> getProjectStatuses(Long projectId) {
    return statusResolver.projectStatuses(projectId, getCurrentUserLocale());
  }

  /**
   * @param task a task
   * @param since only the change log entries and comments at or after this
   *          instant, null for all
   * @param zone the user's time zone
   * @param today today in that zone
   * @return the task model, with its change log and comments
   */
  @SneakyThrows
  private TaskWithChangeLogModel toTaskWithChangeLogModel(TaskDto task, Instant since, ZoneId zone, LocalDate today) {
    return new TaskWithChangeLogModel(toTaskModel(task, zone, today),
                                      getChangeLogs(task, taskService.getTaskLogs(task.getId(), 0, MAX_TO_LOAD), since)); // NOSONAR
  }

  /**
   * @param task a task
   * @param logs its change log entries, as the task service returns them
   * @param since only the entries and comments at or after this instant,
   *          null for all
   * @return its change log and comments, replies included, oldest first when
   *         it has comments
   */
  private List<TaskChangeLog> getChangeLogs(TaskDto task, List<ChangeLogEntry> logs, Instant since) {
    List<TaskChangeLog> taskLogs = logs.stream()
                                       .filter(l -> since == null
                                                    || !Instant.ofEpochMilli(l.getCreatedTime())
                                                               .isBefore(since))
                                       .map(this::getTaskChangeLog)
                                       .toList();
    int commentsCount = commentService.countComments(task.getId());
    if (commentsCount > 0) {
      // the count bounds the top-level comments, each read with its replies
      List<TaskChangeLog> commentTaskLogs = commentService.getCommentsWithSubs(task.getId(), 0, commentsCount)
                                                          .stream()
                                                          .flatMap(c -> Stream.concat(Stream.of(c),
                                                                                      CollectionUtils.emptyIfNull(c.getSubComments())
                                                                                                     .stream()))
                                                          .filter(c -> since == null
                                                                       || !Instant.ofEpochMilli(c.getCreatedTime().getTime())
                                                                                  .isBefore(since))
                                                          .map(c -> new TaskChangeLog("commented",
                                                                                      "commented",
                                                                                      getTaskAssignee(c.getAuthor()),
                                                                                      null,
                                                                                      formatDate(c.getCreatedTime())))
                                                          .toList();
      taskLogs = new ArrayList<>(taskLogs);
      taskLogs.addAll(commentTaskLogs);
      // an undated entry (recorded before 7.2 on an upgraded PostgreSQL, MariaDB, Oracle or SQL Server database) is the oldest
      taskLogs.sort(Comparator.comparing(TaskChangeLog::getActionDate, Comparator.nullsFirst(Comparator.naturalOrder())));
    }
    return taskLogs;
  }

  /**
   * @param tasks tasks listed with changed_since or completed_since
   * @param since the date the changes are listed from
   * @param includeChangeLog whether each task also comes with its change log
   * @param zone the user's time zone
   * @return their models, each with its changes since that date
   */
  private List<TaskWithChangesModel> toTaskWithChangesModels(List<TaskDto> tasks,
                                                             Date since,
                                                             boolean includeChangeLog,
                                                             ZoneId zone) {
    if (CollectionUtils.isEmpty(tasks)) {
      return Collections.emptyList();
    }
    LocalDate today = getToday(zone);
    return tasks.stream().map(task -> toTaskWithChangesModel(task, since, includeChangeLog, zone, today)).toList();
  }

  /**
   * @param task a task
   * @param since the date the changes are listed from
   * @param includeChangeLog whether the task also comes with its change log
   * @param zone the user's time zone
   * @param today today in that zone
   * @return its model, with its changes since that date, as the task service
   *         rebuilds them, and, on demand, its newest change log entries
   */
  @SneakyThrows
  private TaskWithChangesModel toTaskWithChangesModel(TaskDto task,
                                                      Date since,
                                                      boolean includeChangeLog,
                                                      ZoneId zone,
                                                      LocalDate today) {
    TaskChanges taskChanges = taskService.getTaskChanges(task, since, includeChangeLog);
    List<TaskChangeLog> changeLog = taskChanges.getChangeLog() == null ? null : getChangeLogs(task, taskChanges.getChangeLog(), null);
    List<TaskChange> changes = CollectionUtils.emptyIfNull(taskChanges.getChanges()).stream().map(this::toTaskChange).toList();
    return new TaskWithChangesModel(toTaskModel(task, zone, today), changeLog, changes);
  }

  /**
   * @param change a change the task service rebuilt
   * @return its model: a status in the user's language for a default status,
   *         a date in the user's time zone, the author as a user
   */
  TaskChange toTaskChange(TaskFieldChange change) {
    boolean status = TaskFieldChange.FIELD_STATUS.equals(change.getField());
    String newValue = TaskFieldChange.FIELD_DUE_DATE.equals(change.getField()) ? formatDate(change.getNewDate()) : change.getNewValue();
    return new TaskChange(change.getField(),
                          status ? getStatusLabel(change.getOldValue()) : change.getOldValue(),
                          status ? getStatusLabel(newValue) : newValue,
                          formatDate(change.getCreatedTime()),
                          getTaskAssignee(change.getAuthor()));
  }

  /**
   * Refuses to list the overdue tasks, which are open, among the tasks
   * completed since a date: the two filters together select nothing.
   *
   * @param overdueOnly whether only the overdue tasks are asked for
   * @param completedSince the completed_since date, null when not given
   * @throws IllegalArgumentException when both are given
   */
  private void checkNotOverdueAndCompleted(Boolean overdueOnly, Date completedSince) {
    if (Boolean.TRUE.equals(overdueOnly) && completedSince != null) {
      throw new IllegalArgumentException(MSG_OVERDUE_COMPLETED);
    }
  }

  /**
   * Refuses to list the completed tasks alone among the overdue tasks, which
   * are open, or among the open tasks hide_completed_tasks keeps when no
   * completed_since is given (with one, hide_completed_tasks is ignored,
   * {@code TaskServiceImpl#addChangeFilter}): either pair selects nothing
   * (EXO-94538).
   *
   * @param completedOnly whether only the completed tasks are asked for
   * @param overdueOnly whether only the overdue tasks are asked for
   * @param hideCompletedTasks whether the completed tasks are left out
   * @param completedSince the completed_since argument, blank for none
   * @throws IllegalArgumentException when completed_only comes with
   *           overdue_only, or with hide_completed_tasks and no
   *           completed_since
   */
  private void checkCompletedOnly(Boolean completedOnly, Boolean overdueOnly, Boolean hideCompletedTasks, String completedSince) {
    if (!Boolean.TRUE.equals(completedOnly)) {
      return;
    }
    if (Boolean.TRUE.equals(overdueOnly)) {
      throw new IllegalArgumentException(MSG_OVERDUE_COMPLETED_ONLY);
    }
    if (Boolean.TRUE.equals(hideCompletedTasks) && StringUtils.isBlank(completedSince)) {
      throw new IllegalArgumentException(MSG_HIDDEN_COMPLETED_ONLY);
    }
  }

  /**
   * Refuses to list the tasks with no assignee among those of one assignee:
   * the pair selects nothing (EXO-94785).
   *
   * @param unassignedOnly whether only the tasks with no assignee are asked
   *          for
   * @param assignee the assignee argument, blank for none
   * @throws IllegalArgumentException when unassigned_only comes with an
   *           assignee
   */
  private void checkUnassignedOnly(Boolean unassignedOnly, String assignee) {
    if (Boolean.TRUE.equals(unassignedOnly) && StringUtils.isNotBlank(assignee)) {
      throw new IllegalArgumentException(MSG_ASSIGNEE_UNASSIGNED_ONLY);
    }
  }

  /**
   * Refuses a number of working days out of its range, and the completed
   * tasks among those that stay in their column, which are open.
   *
   * @param notMovedForWorkingDays the not_moved_for_working_days argument,
   *          null for none
   * @param completedOnly whether only the completed tasks are asked for
   * @param completedSince the completed_since argument, blank for none
   * @throws IllegalArgumentException when the number is out of its range, or
   *           comes with completed_only or completed_since
   */
  private void checkNotMoved(Integer notMovedForWorkingDays, Boolean completedOnly, String completedSince) {
    if (notMovedForWorkingDays == null) {
      return;
    }
    if (notMovedForWorkingDays < 1 || notMovedForWorkingDays > MAX_NOT_MOVED_WORKING_DAYS) {
      throw new IllegalArgumentException(MSG_NOT_MOVED_RANGE.formatted(notMovedForWorkingDays));
    }
    if (Boolean.TRUE.equals(completedOnly) || StringUtils.isNotBlank(completedSince)) {
      throw new IllegalArgumentException(MSG_NOT_MOVED_COMPLETED);
    }
  }

  /**
   * Refuses a column name beside a column id, or without the project whose
   * column it names.
   *
   * @param statusName the status_name argument, blank for none
   * @param statusId the status_id argument, null for none
   * @param projectId the project, null or 0 for none
   * @throws IllegalArgumentException when the name comes with an id, or with
   *           no project
   */
  private void checkStatusName(String statusName, Long statusId, Long projectId) {
    if (StringUtils.isBlank(statusName)) {
      return;
    }
    if (statusId != null) {
      throw new IllegalArgumentException(MSG_STATUS_ID_AND_NAME);
    }
    if (projectId == null || projectId <= 0) {
      throw new IllegalArgumentException(MSG_STATUS_NAME_NO_PROJECT);
    }
  }

  /**
   * @param projectId a project the user can view
   * @param statusName the name none of its columns has
   * @param offset the offset asked for
   * @param limit the limit asked for
   * @return a listing with no task, whose summary says that the project has no
   *         such column and names those it has
   */
  @SneakyThrows
  private TaskCollectionModel toNoSuchColumn(Long projectId, String statusName, int offset, int limit) {
    TaskCollectionModel collection = toTaskCollection(Collections.emptyList(), offset, limit, 0);
    collection.setSummary(SUMMARY_NO_SUCH_COLUMN.formatted(projectService.getProject(projectId).getName(),
                                                           statusName.strip(),
                                                           statusResolver.projectStatuses(projectId, getCurrentUserLocale())
                                                                         .stream()
                                                                         .map(ProjectStatus::getLabel)
                                                                         .collect(Collectors.joining("\", \""))));
    return collection;
  }

  /**
   * @return the languages the platform offers
   */
  private List<Locale> getLocales() {
    return localeConfigService.getLocalConfigs().stream().map(LocaleConfig::getLocale).toList();
  }

  /**
   * @param tasks the tasks of a page
   * @param statusEntryDates when each entered its column, by task id, empty
   *          when the listing doesn't ask for it
   * @return the tasks, the longest in their column first, one with no known
   *         date before them; in their own order when no date is given
   */
  private List<TaskDto> sortLongestInStatusFirst(List<TaskDto> tasks, Map<Long, Date> statusEntryDates) {
    if (statusEntryDates.isEmpty()) {
      return tasks;
    }
    return tasks.stream()
                .sorted(Comparator.comparing((TaskDto task) -> statusEntryDates.get(task.getId()),
                                             Comparator.nullsFirst(Comparator.naturalOrder())))
                .toList();
  }

  /**
   * Counts board by board the tasks a listing selects, each board beside its
   * open and overdue tasks and split status by status, the boards with the
   * most selected tasks first, then by name and identifier, so that two calls
   * list them in the same order, at most {@value #MAX_PROJECT_COUNTS}. The
   * open tasks are counted with the listing's own accessibility on every
   * board, which counts the boards that hold open tasks too, and the overdue
   * ones among them with the rule of {@code overdue_only}; the boards left
   * out of the list and the personal tasks, on no board, are counted
   * (EXO-94360). The overdue tasks are left out when the listing narrows
   * the tasks a board holds (EXO-94935): they would be counted whatever its
   * filters, so they are no part of what it counts (« 28 unassigned, 49
   * overdue »). A listing that keeps the open and the completed tasks both
   * splits them, the total and each listed board, into the selected open
   * tasks and the selected completed ones, which one more count of the
   * listing's own query, its open tasks only, gives, and a count of them all
   * when the listing holds personal tasks (EXO-94935): an adjective alone did
   * not reach the user's answer.
   *
   * @param collection the listing's answer, to which the counts are added
   * @param taskQuery the listing's query
   * @param openQuery the query of the open tasks the user can access, on the
   *          listing's project or managed boards
   * @param zone the user's time zone, whose day sets the overdue tasks
   * @param managedTotals whether the answer counts the boards the user
   *          manages, which then also gives the boards with no open task and
   *          the overdue tasks of every board with the boards holding them
   * @param withOverdue whether each board's overdue tasks are counted, and
   *          those of every managed board: false for a listing that narrows
   *          the tasks a board holds
   * @param withSplit whether the selected tasks are split into open and
   *          completed ones: true for a listing that keeps both
   */
  private void setProjectCounts(TaskCollectionModel collection, // NOSONAR the listing's parts, each one its own
                                TaskQuery taskQuery,
                                TaskQuery openQuery,
                                ZoneId zone,
                                boolean managedTotals,
                                boolean withOverdue,
                                boolean withSplit) {
    List<ProjectTaskCountDto> counts = taskService.countTasksByProject(taskQuery);
    List<ProjectTaskCountDto> kept = counts.stream()
                                           .sorted(MOST_TASKS_FIRST)
                                           .limit(MAX_PROJECT_COUNTS)
                                           .toList();
    // the open tasks of every board the user can access: their boards are
    // counted, and the listed boards read their open count from them
    Map<Long, Long> open = taskService.countTasksByProject(openQuery)
                                      .stream()
                                      .collect(Collectors.toMap(ProjectTaskCountDto::getProjectId,
                                                                ProjectTaskCountDto::getCount));
    // the overdue tasks among them, so that one call gives a board's open and
    // overdue tasks
    Map<Long, Long> overdue = Collections.emptyMap();
    if (withOverdue) {
      TaskQuery overdueQuery = openQuery.clone();
      setOverdueOnly(overdueQuery, zone);
      overdue = taskService.countTasksByProject(overdueQuery)
                           .stream()
                           .collect(Collectors.toMap(ProjectTaskCountDto::getProjectId, ProjectTaskCountDto::getCount));
    }
    Map<Long, Long> overdueByBoard = overdue;
    // in each board's column order, as the engine returns them
    Map<Long, List<StatusTaskCountModel>> byStatus = new HashMap<>();
    taskService.countTasksByGroup(taskQuery, TaskGrouping.PROJECT_STATUS)
               .forEach(group -> byStatus.computeIfAbsent(group.getProjectId(), id -> new ArrayList<>())
                                         .add(new StatusTaskCountModel(Long.parseLong(group.getKey()),
                                                                       getStatusLabel(group.getName()),
                                                                       group.getCount())));
    List<ProjectTaskCountModel> projects = kept.stream()
                                               .map(count -> new ProjectTaskCountModel(count.getProjectId(),
                                                                                       count.getProjectName(),
                                                                                       count.getCount(),
                                                                                       open.getOrDefault(count.getProjectId(), 0L),
                                                                                       byStatus.getOrDefault(count.getProjectId(),
                                                                                                             Collections.emptyList()),
                                                                                       withOverdue ? overdueByBoard.getOrDefault(count.getProjectId(), 0L)
                                                                                                   : null))
                                               .toList();
    long onBoards = counts.stream().mapToLong(ProjectTaskCountDto::getCount).sum();
    collection.setProjects(projects);
    collection.setProjectCount(counts.size());
    collection.setOpenProjectCount(open.size());
    collection.setProjectsNotListed(counts.size() - kept.size());
    collection.setPersonalCount(Math.max(0L, collection.getCount() - onBoards));
    if (managedTotals) {
      // the open boards are among the managed ones, through the same managers
      collection.setIdleProjectCount(Math.max(0, collection.getManagedProjectCount() - open.size()));
      if (withOverdue) {
        collection.setOverdueCount(overdue.values().stream().mapToLong(Long::longValue).sum());
        collection.setOverdueProjectCount(overdue.size());
      }
    }
    if (withSplit) {
      setOpenAndCompletedCounts(collection, taskQuery);
    }
  }

  /**
   * Splits the tasks a grouped listing selects, open and completed both, into
   * the open ones and the completed ones, in total and on each listed board,
   * from the listing's own query restricted to its open tasks: one count by
   * board, and, when the listing holds personal tasks, on no board, one count
   * of them all (EXO-94935).
   *
   * @param collection the listing's answer, its board rows and personal tasks
   *          counted, to which the split is added
   * @param taskQuery the listing's query, which keeps open and completed tasks
   */
  private void setOpenAndCompletedCounts(TaskCollectionModel collection, TaskQuery taskQuery) {
    TaskQuery openSelectedQuery = taskQuery.clone();
    openSelectedQuery.setCompleted(false);
    Map<Long, Long> openSelected = taskService.countTasksByProject(openSelectedQuery)
                                              .stream()
                                              .collect(Collectors.toMap(ProjectTaskCountDto::getProjectId,
                                                                        ProjectTaskCountDto::getCount));
    for (ProjectTaskCountModel project : collection.getProjects()) {
      long open = Math.min(project.getCount(), openSelected.getOrDefault(project.getProjectId(), 0L));
      project.setSelectedOpenCount(open);
      project.setSelectedCompletedCount(project.getCount() - open);
    }
    long personal = collection.getPersonalCount() == null ? 0L : collection.getPersonalCount();
    long open = personal > 0 ? countTasks(openSelectedQuery)
                             : openSelected.values().stream().mapToLong(Long::longValue).sum();
    open = Math.min(collection.getCount(), open);
    collection.setSelectedOpenCount(open);
    collection.setSelectedCompletedCount(collection.getCount() - open);
  }

  /**
   * Counts by assignee, status name or label the tasks a listing selects,
   * each group beside its open tasks the user can access, the groups with the
   * most selected tasks first, then by name and key, at most
   * {@value #MAX_PROJECT_COUNTS}. The tasks with no assignee, or with no
   * label, make a group of key null; a personal task, with no status, is in
   * no status group and is counted as personal (EXO-94360).
   *
   * @param collection the listing's answer, to which the counts are added
   * @param taskQuery the listing's query
   * @param openQuery the query of the open tasks the user can access
   * @param grouping {@value #GROUP_BY_ASSIGNEE}, {@value #GROUP_BY_STATUS} or
   *          {@value #GROUP_BY_LABEL}
   */
  private void setGroupCounts(TaskCollectionModel collection, TaskQuery taskQuery, TaskQuery openQuery, String grouping) {
    TaskGrouping taskGrouping = switch (grouping) {
    case GROUP_BY_ASSIGNEE -> TaskGrouping.ASSIGNEE;
    case GROUP_BY_STATUS -> TaskGrouping.STATUS;
    default -> TaskGrouping.LABEL;
    };
    List<TaskGroupCountDto> counts = new ArrayList<>(taskService.countTasksByGroup(taskQuery, taskGrouping));
    List<TaskGroupCountDto> openCounts = new ArrayList<>(taskService.countTasksByGroup(openQuery, taskGrouping));
    if (taskGrouping == TaskGrouping.LABEL) {
      addNoLabelGroup(counts, taskQuery);
      addNoLabelGroup(openCounts, openQuery);
    } else if (taskGrouping == TaskGrouping.STATUS) {
      counts = mergeStatusLabels(counts);
      openCounts = mergeStatusLabels(openCounts);
    }
    Map<String, Long> open = new HashMap<>();
    openCounts.forEach(group -> open.put(group.getKey(), group.getCount()));
    List<TaskGroupCountModel> groups = counts.stream()
                                             .sorted(Comparator.comparingLong(TaskGroupCountDto::getCount)
                                                               .reversed()
                                                               .thenComparing(TaskGroupCountDto::getName,
                                                                              Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                                                               .thenComparing(TaskGroupCountDto::getKey,
                                                                              Comparator.nullsLast(Comparator.naturalOrder())))
                                             .limit(MAX_PROJECT_COUNTS)
                                             .map(group -> new TaskGroupCountModel(group.getKey(),
                                                                                   getGroupName(group, grouping),
                                                                                   group.getProjectId(),
                                                                                   group.getProjectName(),
                                                                                   group.getCount(),
                                                                                   open.getOrDefault(group.getKey(), 0L)))
                                             .toList();
    collection.setGroups(groups);
    collection.setGroupCount(counts.size());
    collection.setGroupsNotListed(counts.size() - groups.size());
    if (taskGrouping == TaskGrouping.STATUS) {
      long inStatuses = counts.stream().mapToLong(TaskGroupCountDto::getCount).sum();
      collection.setPersonalCount(Math.max(0L, collection.getCount() - inStatuses));
    }
  }

  /**
   * Gives each status group the status's name as the user reads it, a default
   * status in the user's language, and merges the statuses read the same, as
   * « InProgress » and a board's own « In Progress »: a task has one status,
   * so their counts add up (EXO-94360).
   *
   * @param groups the status groups, keyed by the stored name
   * @return the groups keyed and named by the name the user reads, in their
   *         first order
   */
  private List<TaskGroupCountDto> mergeStatusLabels(List<TaskGroupCountDto> groups) {
    Map<String, TaskGroupCountDto> merged = new LinkedHashMap<>();
    for (TaskGroupCountDto group : groups) {
      String label = getStatusLabel(group.getName());
      merged.merge(label,
                   new TaskGroupCountDto(label, label, null, null, group.getCount()),
                   (first, other) -> new TaskGroupCountDto(label, label, null, null, first.getCount() + other.getCount()));
    }
    return new ArrayList<>(merged.values());
  }

  /**
   * Adds the group of the tasks with no label of their board, the labels
   * their card shows, key null, when the query selects any: a label group
   * counts a task once per label, so this one is counted on its own rather
   * than by difference.
   *
   * @param groups the label groups, to which the group is added
   * @param query the query whose tasks with no label are counted
   */
  private void addNoLabelGroup(List<TaskGroupCountDto> groups, TaskQuery query) {
    TaskQuery noLabel = query.clone();
    noLabel.setWithoutBoardLabel();
    long count = countTasks(noLabel);
    if (count > 0) {
      groups.add(new TaskGroupCountDto(null, null, null, null, count));
    }
  }

  /**
   * @param group a group counted
   * @param grouping the grouping it belongs to
   * @return the name the answer gives the group: « unassigned » and « no
   *         label » for the groups of key null, the group's own name otherwise
   */
  private static String getGroupName(TaskGroupCountDto group, String grouping) {
    if (group.getKey() != null) {
      return group.getName();
    }
    return GROUP_BY_ASSIGNEE.equals(grouping) ? "unassigned" : "no label";
  }

  /**
   * Counts by due period the tasks a listing selects, each period beside its
   * open tasks the user can access, the five periods always listed in their
   * order: {@value #DUE_PERIOD_OVERDUE}, due before the start of the user's
   * day, whose open tasks are the overdue ones; {@value #DUE_PERIOD_THIS_WEEK},
   * from today to the end of the week, which ends on Sunday;
   * {@value #DUE_PERIOD_NEXT_WEEK}; {@value #DUE_PERIOD_LATER}; and
   * {@value #DUE_PERIOD_NONE}, with no due date (EXO-94360).
   *
   * @param collection the listing's answer, to which the counts are added
   * @param taskQuery the listing's query
   * @param openQuery the query of the open tasks the user can access
   * @param zone the user's time zone
   */
  private void setDuePeriodCounts(TaskCollectionModel collection, TaskQuery taskQuery, TaskQuery openQuery, ZoneId zone) {
    LocalDate today = getToday(zone);
    Map<String, TaskQuery> periods = getDuePeriodQueries(taskQuery, today, zone);
    Map<String, TaskQuery> openPeriods = getDuePeriodQueries(openQuery, today, zone);
    List<TaskGroupCountModel> groups = new ArrayList<>();
    periods.forEach((period, query) -> groups.add(new TaskGroupCountModel(period,
                                                                          getDuePeriodName(period),
                                                                          null,
                                                                          null,
                                                                          countTasks(query),
                                                                          countTasks(openPeriods.get(period)))));
    collection.setGroups(groups);
    collection.setGroupCount(groups.size());
    collection.setGroupsNotListed(0);
  }

  /**
   * @param today the user's day
   * @return the Monday after it, which starts the next week: a week runs
   *         from Monday to Sunday, so on a Monday it is seven days later
   */
  static LocalDate getStartOfNextWeek(LocalDate today) {
    return today.with(TemporalAdjusters.next(DayOfWeek.MONDAY));
  }

  /**
   * Narrows a query to each due period, in the order the answers list them.
   *
   * @param taskQuery the query, left unchanged
   * @param today the user's day
   * @param zone the user's time zone
   * @return by period, a clone of the query restricted to the tasks due in it
   */
  private Map<String, TaskQuery> getDuePeriodQueries(TaskQuery taskQuery, LocalDate today, ZoneId zone) {
    LocalDate nextWeek = getStartOfNextWeek(today);
    Date startOfToday = Date.from(today.atStartOfDay(zone).toInstant());
    Date startOfNextWeek = Date.from(nextWeek.atStartOfDay(zone).toInstant());
    Date startOfWeekAfter = Date.from(nextWeek.plusWeeks(1).atStartOfDay(zone).toInstant());
    Map<String, TaskQuery> periods = new LinkedHashMap<>();
    periods.put(DUE_PERIOD_OVERDUE, getDueQuery(taskQuery, null, startOfToday));
    periods.put(DUE_PERIOD_THIS_WEEK, getDueQuery(taskQuery, startOfToday, startOfNextWeek));
    periods.put(DUE_PERIOD_NEXT_WEEK, getDueQuery(taskQuery, startOfNextWeek, startOfWeekAfter));
    periods.put(DUE_PERIOD_LATER, getDueQuery(taskQuery, startOfWeekAfter, null));
    TaskQuery none = taskQuery.clone();
    none.setWithoutDueDate();
    periods.put(DUE_PERIOD_NONE, none);
    return periods;
  }

  /**
   * @param taskQuery the query, left unchanged
   * @param from the start of the period, null for none
   * @param before the end of the period, excluded, null for none
   * @return a clone of the query restricted to the tasks due at or after the
   *         start and strictly before the end
   */
  private TaskQuery getDueQuery(TaskQuery taskQuery, Date from, Date before) {
    TaskQuery period = taskQuery.clone();
    period.setDueDateFrom(from);
    period.setDueDateBefore(before);
    return period;
  }

  /**
   * @param period a due period
   * @return the name the answers give it
   */
  private static String getDuePeriodName(String period) {
    return switch (period) {
    case DUE_PERIOD_OVERDUE -> "due before today";
    case DUE_PERIOD_THIS_WEEK -> "due this week";
    case DUE_PERIOD_NEXT_WEEK -> "due next week";
    case DUE_PERIOD_LATER -> "due later";
    default -> "with no due date";
    };
  }

  /**
   * Sums up every task a listing selects, by due period, by priority and by
   * board, with count queries only: no task is read (EXO-98009). A completed
   * task is never overdue, so with changed_since or completed_since the
   * completed tasks due before today are in no due period.
   *
   * @param listedQuery the query the listing reads its tasks with, its
   *          filters and its relation included
   * @param count the count of the tasks it selects
   * @param zone the user's time zone
   * @return the overview
   */
  private TaskOverviewModel toOverview(TaskQuery listedQuery, long count, ZoneId zone) {
    TaskQuery overdue = listedQuery.clone();
    setOverdueOnly(overdue, zone);
    Map<String, TaskQuery> periods = getDuePeriodQueries(listedQuery, getToday(zone), zone);
    periods.put(DUE_PERIOD_OVERDUE, overdue);
    List<TaskOverviewCountModel> duePeriods = new ArrayList<>();
    periods.forEach((period, query) -> {
      String name = DUE_PERIOD_OVERDUE.equals(period) ? DUE_PERIOD_OVERDUE : getDuePeriodName(period);
      duePeriods.add(new TaskOverviewCountModel(period, name, null, null, countTasks(query)));
    });
    List<TaskOverviewCountModel> priorities = new ArrayList<>();
    for (Priority priority : OVERVIEW_PRIORITIES) {
      TaskQuery ofPriority = listedQuery.clone();
      ofPriority.setShownPriority(priority);
      priorities.add(new TaskOverviewCountModel(priority.name(), null, null, null, countTasks(ofPriority)));
    }
    List<ProjectTaskCountDto> boards = taskService.countTasksByProject(listedQuery);
    List<TaskOverviewCountModel> projects = boards.stream()
                                                  .sorted(MOST_TASKS_FIRST)
                                                  .limit(MAX_OVERVIEW_PROJECTS)
                                                  .map(board -> new TaskOverviewCountModel(null,
                                                                                           null,
                                                                                           board.getProjectId(),
                                                                                           board.getProjectName(),
                                                                                           board.getCount()))
                                                  .toList();
    long onBoards = boards.stream().mapToLong(ProjectTaskCountDto::getCount).sum();
    return new TaskOverviewModel(duePeriods,
                                 priorities,
                                 projects,
                                 boards.size() - projects.size(),
                                 Math.max(0L, count - onBoards));
  }

  /**
   * Reads the boards the current user manages, as {@code list_projects}
   * reads them with {@code managed_only} and no space: those of its listed
   * projects the user can edit (EXO-94360).
   *
   * @return the identifiers of the boards managed, empty when the user
   *         manages none
   */
  private List<Long> getManagedProjectIds() {
    Identity identity = getCurrentUserAclIdentity();
    ProjectQuery query = getProjectScope(null).newQuery();
    int count = projectService.countProjects(query);
    // FIXME: managed_only filters the visible projects down to the ones the
    // user can edit; reconcile it with develop's project visibility when the
    // eXip coming from feature/rtd is productized (EXO-94373).
    return count == 0 ? Collections.emptyList() :
                      projectService.findProjects(query, 0, count)
                                    .stream()
                                    .filter(p -> p.canView(identity) && p.canEdit(identity))
                                    .map(ProjectDto::getId)
                                    .toList();
  }

  /**
   * Narrows a listing to the boards the current user manages, as
   * {@code list_projects} reads them with {@code managed_only} and no space
   * (EXO-94360): a condition of the query's own conjunction, beside a
   * project given.
   *
   * @param query the query narrowed
   * @param managedProjectIds the boards the user manages, null for no
   *          narrowing; when empty, the query selects nothing
   */
  private void setManagedBy(TaskQuery query, List<Long> managedProjectIds) {
    if (managedProjectIds != null) {
      // an empty list of projects selects no task
      query.setProjectIds(managedProjectIds);
    }
  }

  /**
   * Narrows a query to the tasks on a board, the personal tasks left out
   * (EXO-94747).
   *
   * @param query the query narrowed
   * @param boardsOnly whether to narrow it, null for no
   */
  private void setOnBoards(TaskQuery query, Boolean boardsOnly) {
    if (Boolean.TRUE.equals(boardsOnly)) {
      query.setOnBoards();
    }
  }

  /**
   * Counts the boards the current user manages, those holding no task
   * included: the selection {@code list_projects} lists with
   * {@code managed_only} and no space, each board once (EXO-94360).
   *
   * @param managedProjectIds the boards the user manages, not null
   * @return the number of those boards
   */
  private int countManagedProjects(List<Long> managedProjectIds) {
    return managedProjectIds.size();
  }

  /**
   * Reads the grouping a list_tasks call asks for.
   *
   * @param groupBy the call's {@code group_by}, blank for none
   * @param groupByProject the call's {@code group_by_project}
   * @return the grouping, null for none
   * @throws IllegalArgumentException when {@code groupBy} is no grouping, or
   *           when {@code groupByProject} comes with another grouping
   */
  static String getGrouping(String groupBy, Boolean groupByProject) {
    if (StringUtils.isBlank(groupBy)) {
      return Boolean.TRUE.equals(groupByProject) ? GROUP_BY_PROJECT : null;
    }
    String grouping = groupBy.trim().toLowerCase(Locale.ROOT);
    if (!GROUP_BY_VALUES.contains(grouping)) {
      throw new IllegalArgumentException(MSG_INVALID_GROUP_BY.formatted(String.join(", ", GROUP_BY_VALUES), groupBy));
    }
    if (Boolean.TRUE.equals(groupByProject) && !GROUP_BY_PROJECT.equals(grouping)) {
      throw new IllegalArgumentException(MSG_GROUP_BY_AND_PROJECT.formatted(grouping));
    }
    return grouping;
  }

  /**
   * States a grouped listing in one sentence: the count, the filters applied,
   * the boards holding the tasks among the boards holding open tasks when only
   * open tasks are selected, the personal tasks and the boards left out of the
   * list, such as « 260 overdue open tasks in 29 of 86 boards » (EXO-94360).
   * With {@code managed_only}, among the boards the user manages, those with
   * no open task named apart when only open tasks are selected, such as
   * « 1630 open tasks in 86 of the 105 boards the user manages; 19 have no
   * open task; 264 overdue in 30 boards », the overdue tasks only beside a
   * count no other filter narrows, and not on a call selecting them only.
   * A listing that keeps open and completed tasks gives their split as
   * numbers, such as « 78 tasks with no assignee: 51 open, 27 completed, in
   * 13 boards » (EXO-94935).
   *
   * @param collection the grouped answer, its counts set
   * @param filters the filters the listing applied
   * @return the sentence
   */
  static String getGroupedSummary(TaskCollectionModel collection, ListingFilters filters) {
    long count = collection.getCount();
    long personal = collection.getPersonalCount() == null ? 0L : collection.getPersonalCount();
    boolean openOnly = isOpenOnly(filters);
    // the split of the open and the completed tasks, as numbers, when the
    // listing counted it (EXO-94935)
    Long openSelected = collection.getSelectedOpenCount();
    Long completedSelected = collection.getSelectedCompletedCount();
    boolean split = openSelected != null && completedSelected != null;
    StringBuilder summary;
    if (split) {
      summary = new StringBuilder().append(count)
                                   .append(count == 1 ? " task" : " tasks")
                                   .append(describeFilters(filters))
                                   .append(": ")
                                   .append(openSelected)
                                   .append(" open, ")
                                   .append(completedSelected)
                                   .append(" completed");
    } else {
      summary = describeCount(count, filters);
    }
    int boards = collection.getProjectCount();
    StringBuilder where = new StringBuilder(" in ").append(boards);
    Integer managed = collection.getManagedProjectCount();
    if (filters.managedOnly() && managed != null) {
      // the boards the user manages, those with no task included: the boards
      // the counts reach are only those holding tasks
      where.append(" of the ").append(managed).append(managed == 1 ? " board" : " boards").append(" the user manages");
      // the boards with no open task are named only when the count is of open
      // tasks: beside completed ones, they would read as a count of those
      int idle = managed - collection.getOpenProjectCount();
      if (openOnly && idle > 0) {
        where.append("; ").append(idle).append(idle == 1 ? " has no open task" : " have no open task");
      }
      // the overdue tasks of every board the user manages, whatever the
      // filters: stated only beside a count those filters do not narrow, and
      // not beside an overdue call's count, which already says it
      if (collection.getOverdueCount() != null && !filters.overdueOnly() && !isNarrowed(filters)) {
        where.append(describeOverdue(collection.getOverdueCount(), collection.getOverdueProjectCount()));
      }
    } else {
      int last = boards;
      if (openOnly) {
        last = collection.getOpenProjectCount();
        where.append(" of ").append(last);
      }
      where.append(last == 1 ? " board" : " boards");
      if (filters.managedOnly()) {
        where.append(" the user manages");
      }
    }
    if (personal > 0 && personal == count) {
      summary.append(", all personal, on no board");
    } else if (personal > 0) {
      summary.append(split ? "; " : ": ").append(count - personal).append(where).append(", ").append(personal).append(" personal");
    } else {
      summary.append(split ? "," : "").append(where);
    }
    if (collection.getProjectsNotListed() != null && collection.getProjectsNotListed() > 0) {
      summary.append("; the ").append(collection.getProjects().size()).append(" boards with the most are listed");
    }
    return summary.toString();
  }

  /**
   * @param filters the filters a listing applied
   * @return true when one of them narrows the tasks beyond their board and
   *         their open state: a priority, an assignee, a status, a title, a
   *         due date or its absence, a change or completion date,
   *         completed_only, unassigned_only, not_moved_for_working_days or
   *         status_name
   */
  private static boolean isNarrowed(ListingFilters filters) {
    return filters.withoutDueDate()
        || filters.priority() != null
        || filters.statusId() != null
        || StringUtils.isNotBlank(filters.dueFrom())
        || StringUtils.isNotBlank(filters.dueTo())
        || StringUtils.isNotBlank(filters.assignee())
        || StringUtils.isNotBlank(filters.title())
        || StringUtils.isNotBlank(filters.changedSince())
        || StringUtils.isNotBlank(filters.completedSince())
        || filters.completedOnly()
        || filters.unassignedOnly()
        || filters.notMovedForWorkingDays() != null
        || StringUtils.isNotBlank(filters.statusName());
  }

  /**
   * @param overdue the overdue tasks of the boards the user manages
   * @param boards the boards holding them
   * @return the summary's clause stating them, such as « ; 264 overdue in 30
   *         boards », or « ; none overdue »
   */
  private static String describeOverdue(long overdue, Integer boards) {
    if (overdue == 0) {
      return "; none overdue";
    }
    int holding = boards == null ? 0 : boards;
    return "; " + overdue + " overdue in " + holding + (holding == 1 ? " board" : " boards");
  }

  /**
   * States a listing grouped by assignee, status, label or due period in one
   * sentence: the count, the filters applied, then each due period, or the
   * {@value #SUMMARY_GROUPS} groups with the most tasks, with the number of
   * those left out and the personal tasks of a grouping by status, the
   * number of boards the user manages with {@code managed_only}, or « on
   * boards » with {@code boards_only} (EXO-94747), such as « 60 open tasks:
   * 12 due before today, 20 due this week, 0 due next week, 5 due later, 23
   * with no due date » (EXO-94360).
   *
   * @param collection the grouped answer, its groups set
   * @param filters the filters the listing applied
   * @return the sentence
   */
  static String getGroupsSummary(TaskCollectionModel collection, ListingFilters filters) {
    StringBuilder summary = describeCount(collection.getCount(), filters);
    if (filters.managedOnly()) {
      Integer managed = collection.getManagedProjectCount();
      summary.append(" on the ");
      if (managed != null) {
        summary.append(managed).append(managed == 1 ? " board" : " boards");
      } else {
        summary.append("boards");
      }
      summary.append(" the user manages");
    } else if (filters.boardsOnly()) {
      summary.append(" on boards");
    }
    List<TaskGroupCountModel> groups = collection.getGroups();
    if (GROUP_BY_DUE_PERIOD.equals(collection.getGroupBy())) {
      summary.append(": ")
             .append(groups.stream().map(group -> group.getCount() + " " + group.getName()).collect(Collectors.joining(", ")));
      return summary.toString();
    }
    if (!groups.isEmpty()) {
      summary.append(", by ")
             .append(collection.getGroupBy())
             .append(": ")
             .append(groups.stream()
                           .limit(SUMMARY_GROUPS)
                           .map(group -> group.getProjectName() == null ? group.getName() + " " + group.getCount() :
                                                                        group.getName() + " (" + group.getProjectName()
                                                                            + ") " + group.getCount())
                           .collect(Collectors.joining(", ")));
      int more = collection.getGroupCount() - Math.min(SUMMARY_GROUPS, groups.size());
      if (more > 0) {
        summary.append(", and ").append(more).append(" more");
      }
    }
    if (GROUP_BY_LABEL.equals(collection.getGroupBy())) {
      summary.append("; a task is counted under each of its labels");
    }
    long personal = collection.getPersonalCount() == null ? 0L : collection.getPersonalCount();
    if (personal > 0) {
      summary.append("; ").append(personal).append(" personal, in no status");
    }
    return summary.toString();
  }

  /**
   * @param filters the filters a listing applied
   * @return whether the listing selects open tasks only: hide_completed_tasks
   *         keeps the completed tasks when completed_since is given
   *         (TaskServiceImpl#addChangeFilter), and not_moved_for_working_days
   *         never does
   */
  private static boolean isOpenOnly(ListingFilters filters) {
    return filters.overdueOnly() || filters.notMovedForWorkingDays() != null
        || filters.hideCompleted() && StringUtils.isBlank(filters.completedSince());
  }

  /**
   * @param filters the filters a listing applied
   * @return whether the listing keeps the open and the completed tasks both:
   *         neither open only, nor completed only, nor completed since a date
   *         (EXO-94935)
   */
  private static boolean countsOpenAndCompleted(ListingFilters filters) {
    return !isOpenOnly(filters) && !filters.completedOnly() && StringUtils.isBlank(filters.completedSince());
  }

  /**
   * @param count the count of the tasks a listing selects
   * @param filters the filters the listing applied
   * @return the start of a grouped listing's summary: the count, whether the
   *         tasks are overdue, open, completed, or open and completed both
   *         (EXO-94935), and the other filters
   */
  private static StringBuilder describeCount(long count, ListingFilters filters) {
    StringBuilder summary = new StringBuilder().append(count).append(' ');
    if (filters.overdueOnly()) {
      summary.append("overdue open ");
    } else if (isOpenOnly(filters)) {
      summary.append("open ");
    } else if (filters.completedOnly() && StringUtils.isBlank(filters.completedSince())) {
      // with completed_since, its own words already say the tasks are completed
      summary.append("completed ");
    } else if (countsOpenAndCompleted(filters)) {
      // the open and the completed ones, which a count must say (EXO-94935)
      summary.append(count == 1 ? "open or completed " : "open and completed ");
    }
    return summary.append(count == 1 ? "task" : "tasks").append(describeFilters(filters));
  }

  /**
   * @param filters the filters a listing applied
   * @return the filters other than overdue and open, each as the words that
   *         follow « tasks », in the order of the tool's arguments
   */
  private static String describeFilters(ListingFilters filters) {
    StringBuilder words = new StringBuilder();
    if (filters.priority() == Priority.NONE) {
      words.append(" with no priority");
    } else if (filters.priority() != null) {
      words.append(" of priority ").append(filters.priority().name().toLowerCase(Locale.ROOT));
    }
    if (StringUtils.isNotBlank(filters.title())) {
      words.append(" whose title contains \"").append(filters.title().trim()).append('"');
    }
    if (StringUtils.isNotBlank(filters.assignee())) {
      words.append(" assigned to ").append(filters.assignee().trim());
    }
    if (filters.unassignedOnly()) {
      words.append(" with no assignee");
    }
    if (filters.statusId() != null) {
      words.append(" in status ").append(filters.statusId());
    }
    if (StringUtils.isNotBlank(filters.statusName())) {
      words.append(" in column \"").append(filters.statusName().strip()).append('"');
    }
    if (filters.withoutDueDate()) {
      words.append(" with no due date");
    }
    if (StringUtils.isNotBlank(filters.dueFrom())) {
      words.append(" due from ").append(filters.dueFrom().trim());
    }
    if (StringUtils.isNotBlank(filters.dueTo())) {
      words.append(StringUtils.isNotBlank(filters.dueFrom()) ? " to " : " due until ").append(filters.dueTo().trim());
    }
    if (StringUtils.isNotBlank(filters.changedSince())) {
      words.append(" changed since ").append(filters.changedSince().trim());
    }
    if (StringUtils.isNotBlank(filters.completedSince())) {
      words.append(" completed since ").append(filters.completedSince().trim());
    }
    if (filters.notMovedForWorkingDays() != null) {
      words.append(" not moved for ")
           .append(filters.notMovedForWorkingDays())
           .append(filters.notMovedForWorkingDays() == 1 ? " working day" : " working days");
    }
    return words.toString();
  }

  /**
   * The filters a listing applied, as its tool call gave them, for the
   * summary of a grouped answer (EXO-94360).
   *
   * @param overdueOnly whether only the overdue tasks are listed
   * @param hideCompleted whether the completed tasks are left out
   * @param withoutDueDate whether only the tasks with no due date are listed
   * @param dueFrom the first day or instant of the due range, blank for none
   * @param dueTo the last day or instant of the due range, blank for none
   * @param priority the priority, null for any
   * @param assignee the username of the assignee, blank for any
   * @param statusId the status, null for any
   * @param title a part of the title, blank for any
   * @param changedSince the change date, blank for none
   * @param completedSince the completion date, blank for none
   * @param managedOnly whether only the tasks of the boards the user manages
   *          are listed
   * @param completedOnly whether only the completed tasks are listed
   *          (EXO-94538)
   * @param unassignedOnly whether only the tasks with no assignee are listed
   *          (EXO-94785)
   * @param boardsOnly whether only the tasks on a board are listed
   *          (EXO-94747)
   * @param notMovedForWorkingDays the working days the tasks listed have
   *          stayed in their column for, null for any
   * @param statusName the name of their column, blank for any
   */
  record ListingFilters(boolean overdueOnly, // NOSONAR the tool's filters, each one its own
                        boolean hideCompleted,
                        boolean withoutDueDate,
                        String dueFrom,
                        String dueTo,
                        Priority priority,
                        String assignee,
                        Long statusId,
                        String title,
                        String changedSince,
                        String completedSince,
                        boolean managedOnly,
                        boolean completedOnly,
                        boolean unassignedOnly,
                        boolean boardsOnly,
                        Integer notMovedForWorkingDays,
                        String statusName) {
  }

  /**
   * Restricts a query to the tasks due in a range, both ends included: a day
   * bound covers the whole day in the user's time zone, so a day upper bound
   * is the start of the next day, excluded, and a date-time upper bound is
   * that instant, included (EXO-94250).
   *
   * @param taskQuery the query to restrict
   * @param dueFrom the start of the range, null for no lower bound
   * @param dueTo the due_to argument, blank for no upper bound
   * @param zone the user's time zone
   * @throws IllegalArgumentException when due_to is no date
   */
  private void setDueRange(TaskQuery taskQuery, Date dueFrom, String dueTo, ZoneId zone) {
    taskQuery.setDueDateFrom(dueFrom);
    if (StringUtils.isBlank(dueTo)) {
      return;
    }
    String text = dueTo.trim();
    if (text.length() == ISO_DATE_LENGTH) {
      try {
        LocalDate lastDay = LocalDate.parse(text);
        taskQuery.setDueDateBefore(Date.from(lastDay.plusDays(1).atStartOfDay(zone).toInstant()));
      } catch (DateTimeParseException e) {
        throw new IllegalArgumentException(MSG_INVALID_SINCE.formatted(ARG_DUE_TO, dueTo), e);
      }
    } else {
      taskQuery.setDueDateTo(parseSince(text, ARG_DUE_TO, zone));
    }
  }

  /**
   * Refuses the tasks with no due date among the overdue ones, which all
   * have one, or among the tasks due in a range.
   *
   * @param withoutDueDate whether the tasks with no due date are asked for
   * @param overdueOnly whether only the overdue tasks are asked for
   * @param dueRange whether a due range is given
   * @throws IllegalArgumentException when the filters select nothing together
   */
  private void checkWithoutDueDate(Boolean withoutDueDate, Boolean overdueOnly, boolean dueRange) {
    if (!Boolean.TRUE.equals(withoutDueDate)) {
      return;
    }
    if (dueRange) {
      throw new IllegalArgumentException(MSG_WITHOUT_DUE_DATE_AND_RANGE);
    } else if (Boolean.TRUE.equals(overdueOnly)) {
      throw new IllegalArgumentException(MSG_WITHOUT_DUE_DATE_AND_OVERDUE);
    }
  }

  /**
   * Parses the date a {@code changed_since}, {@code completed_since},
   * {@code due_from} or date-time {@code due_to} argument holds: a date, read
   * as the start of that day in the user's time
   * zone; a date and time with an offset or {@code Z}; or a date and time
   * without one, read in the user's time zone.
   *
   * @param value the argument, possibly blank
   * @param argName the argument name, for the error message
   * @param zone the user's time zone
   * @return the date, null for a blank argument
   * @throws IllegalArgumentException when the argument is no such date
   */
  Date parseSince(String value, String argName, ZoneId zone) {
    if (StringUtils.isBlank(value)) {
      return null;
    }
    String text = value.trim();
    try {
      Instant instant;
      if (text.length() == ISO_DATE_LENGTH) {
        instant = LocalDate.parse(text).atStartOfDay(zone).toInstant();
      } else if (ISO_OFFSET_SUFFIX.matcher(text).find()) {
        instant = OffsetDateTime.parse(text).toInstant();
      } else {
        instant = LocalDateTime.parse(text).atZone(zone).toInstant();
      }
      return Date.from(instant);
    } catch (DateTimeParseException e) {
      throw new IllegalArgumentException(MSG_INVALID_SINCE.formatted(argName, value), e);
    }
  }

  /**
   * @param task a task, possibly null
   * @return its model, with its days overdue in the user's time zone
   */
  private TaskModel toTaskModel(TaskDto task) {
    ZoneId zone = getCurrentUserZone();
    return toTaskModel(task, zone, getToday(zone));
  }

  /**
   * @param task a task, possibly null
   * @param zone the user's time zone
   * @param today today in that zone
   * @return its model, with its days overdue when it is overdue
   */
  private TaskModel toTaskModel(TaskDto task, ZoneId zone, LocalDate today) {
    if (task == null) {
      return null;
    }
    org.exoplatform.services.security.Identity aclIdentity = getCurrentUserAclIdentity();
    Locale locale = getCurrentUserLocale();
    StatusDto status = task.getStatus();
    ProjectDto project = status != null && status.getProject() != null ? status.getProject() : null;
    int commentsCount = commentService.countCommentsWithSubs(task.getId());
    String assignee = task.getAssignee();
    Space space = project == null ? null : getProjectSpace(project);
    Long projectId = project == null ? null : project.getId();
    return new TaskModel(task.getId(),
                         task.getTitle(),
                         transformHtmlContent(task.getDescription(), aclIdentity, locale),
                         getUrl(task),
                         getTaskAssignee(assignee),
                         CollectionUtils.isEmpty(task.getCoworker()) ? null :
                                                                     task.getCoworker()
                                                                         .stream()
                                                                         .map(this::getTaskAssignee)
                                                                         .toList(),
                         formatDate(task.getStartDate()),
                         formatDate(task.getEndDate()),
                         formatDate(task.getDueDate()),
                         formatDate(task.getCreatedTime()),
                         formatDate(getLastUpdateDate(task)),
                         task.isCompleted(),
                         task.getPriority(),
                         getTaskWorkLoad(task),
                         commentsCount,
                         projectId,
                         project == null ? null : project.getName(),
                         getTaskStatus(status),
                         project == null ? null : getTaskLabels(task, projectId, aclIdentity),
                         space == null ? null : space.getSpaceId(),
                         getDaysOverdue(task, zone, today));
  }

  private Integer getTaskWorkLoad(TaskDto task) {
    Date startDate = task.getStartDate();
    Date dueDate = task.getDueDate() == null ? task.getEndDate() : task.getDueDate();
    if (startDate == null || dueDate == null) {
      return null;
    } else {
      return 1 + ((int) Duration.between(Instant.ofEpochMilli(startDate.getTime()),
                                         Instant.ofEpochMilli(dueDate.getTime()))
                                .toDays());
    }
  }

  /**
   * @param status a status, possibly null
   * @return its model, its name translated for a default status
   */
  private ProjectStatus getTaskStatus(StatusDto status) {
    if (status == null) {
      return null;
    } else {
      Long id = status.getId();
      int rank = status.getRank() == null ? 0 : status.getRank();
      return new ProjectStatus(id, getStatusLabel(status.getName()), rank);
    }
  }

  /**
   * @param name a status name, possibly null
   * @return its label in the user's language for a default status, else the
   *         name itself
   */
  private String getStatusLabel(String name) {
    return name == null ? null : statusResolver.statusLabel(name, getCurrentUserLocale());
  }

  /**
   * @param changeLog a change log entry
   * @return its model; its target is a user for an assignment entry only,
   *         the other entries naming a status or a project there, never a
   *         user
   */
  private TaskChangeLog getTaskChangeLog(ChangeLogEntry changeLog) {
    return new TaskChangeLog(changeLog.getActionName(),
                             getActionLabel(changeLog.getActionName()),
                             getTaskAssignee(changeLog.getAuthor()),
                             TaskService.USER_TARGET_ACTIONS.contains(changeLog.getActionName()) ? getTaskAssignee(changeLog.getTarget()) : null,
                             formatDate(changeLog.getCreatedTime()));
  }

  private String getActionLabel(String actionName) {
    ResourceBundle resourceBundle = resourceBundleService.getResourceBundle("locale.portlet.taskManagement",
                                                                            getCurrentUserLocale());
    if (resourceBundle.containsKey("log.%s".formatted(actionName))) {
      return resourceBundle.getString("log.%s".formatted(actionName));
    } else {
      return actionName;
    }
  }

  private List<ProjectLabel> getTaskLabels(TaskDto task,
                                           Long projectId,
                                           org.exoplatform.services.security.Identity aclIdentity) {
    List<LabelDto> labels = labelService.findLabelsByTask(task,
                                                          projectId,
                                                          aclIdentity,
                                                          0,
                                                          MAX_TO_LOAD);
    if (CollectionUtils.isEmpty(labels)) {
      return Collections.emptyList();
    } else {
      return labels.stream()
                   .map(l -> new ProjectLabel(l.getId(), l.getName()))
                   .toList();
    }
  }

  private LabelDto getEditableLabel(long labelId) throws ObjectNotFoundException, IllegalAccessException {
    LabelDto label = labelService.getLabel(labelId);
    if (label == null) {
      throw new ObjectNotFoundException(MSG_LABEL_NOT_FOUND.formatted(labelId, ""));
    }
    ProjectDto project = label.getProject();
    if (project != null) {
      if (!project.canEdit(getCurrentUserAclIdentity())) {
        throw new IllegalAccessException(MSG_TASK_PROJECT_NOT_EDITABLE.formatted(project.getId(), getCurrentUserName()));
      }
    } else if (!StringUtils.equals(label.getUsername(), getCurrentUserName())) {
      throw new IllegalAccessException("Label '%s' is not editable by user '%s'.".formatted(labelId, getCurrentUserName()));
    }
    return label;
  }

  private List<ProjectLabel> getProjectLabels(long projectId) {
    List<LabelDto> labels = labelService.findLabelsByProject(projectId,
                                                             getCurrentUserAclIdentity(),
                                                             0,
                                                             MAX_TO_LOAD);
    if (CollectionUtils.isEmpty(labels)) {
      return Collections.emptyList();
    } else {
      return labels.stream()
                   .map(l -> new ProjectLabel(l.getId(), l.getName()))
                   .toList();
    }
  }

  /**
   * Maps a comment, then each of its replies, as an assistant reads them.
   *
   * @param comment the comment
   * @param taskId its task
   * @param url its task's link
   * @return the comment followed by its replies
   */
  private List<TaskCommentModel> toTaskCommentModels(CommentDto comment, long taskId, String url) {
    org.exoplatform.services.security.Identity aclIdentity = getCurrentUserAclIdentity();
    Locale locale = getCurrentUserLocale();
    TaskCommentModel taskCommentModel = new TaskCommentModel(comment.getId(),
                                                             taskId,
                                                             comment.getParentComment() == null ? null :
                                                                                                comment.getParentComment()
                                                                                                       .getId(),
                                                             commentText(comment, aclIdentity, locale),
                                                             url,
                                                             formatDate(comment.getCreatedTime()),
                                                             getTaskAssignee(comment.getAuthor()));
    if (CollectionUtils.isEmpty(comment.getSubComments())) {
      return Collections.singletonList(taskCommentModel);
    } else {
      List<TaskCommentModel> taskCommentModels = new ArrayList<>();
      taskCommentModels.add(taskCommentModel);
      comment.getSubComments()
             .stream()
             .map(c -> toTaskCommentModel(c, taskId, url))
             .forEach(taskCommentModels::add);
      return taskCommentModels;
    }
  }

  /**
   * A comment's text as the plain text an assistant reads (EXO-95049): cut
   * from the platform's rendering of the comment for the reader, as a task's
   * description is, so a link reads as its text and one to an object the
   * reader may not view reads as the rendering says, never as the stored
   * markup; one line per block, no tag or entity left.
   *
   * @param comment the comment
   * @param aclIdentity the reader
   * @param locale the reader's language
   * @return its plain text, null when it holds no text
   */
  private static String commentText(CommentDto comment,
                                     org.exoplatform.services.security.Identity aclIdentity,
                                     Locale locale) {
    return TaskDescriptionText.toPlainText(transformHtmlContent(comment.getComment(), aclIdentity, locale));
  }

  /**
   * Maps one comment or reply as an assistant reads it: its author by name,
   * its text as plain text.
   *
   * @param comment the comment
   * @param taskId its task
   * @param url its task's link
   * @return the model
   */
  private TaskCommentModel toTaskCommentModel(CommentDto comment, long taskId, String url) {
    org.exoplatform.services.security.Identity aclIdentity = getCurrentUserAclIdentity();
    Locale locale = getCurrentUserLocale();
    return new TaskCommentModel(comment.getId(),
                                taskId,
                                comment.getParentComment() == null ? null :
                                                                   comment.getParentComment()
                                                                          .getId(),
                                commentText(comment, aclIdentity, locale),
                                url,
                                formatDate(comment.getCreatedTime()),
                                getTaskAssignee(comment.getAuthor()));
  }

  @SneakyThrows
  private String getUrl(TaskDto task) {
    return CommonsUtils.getCurrentDomain() +
        permanentLinkService.getLink(new PermanentLinkObject(TaskPermanentLinkPlugin.OBJECT_TYPE,
                                                             String.valueOf(task.getId())));
  }

  @SneakyThrows
  private String getUrl(ProjectDto project) {
    return CommonsUtils.getCurrentDomain() +
        permanentLinkService.getLink(new PermanentLinkObject(ProjectPermanentLinkPlugin.OBJECT_TYPE,
                                                             String.valueOf(project.getId())));
  }

  /**
   * The date of a task's latest activity: its newest dated change log entry or
   * its last comment, else its creation. The entries are read newest first,
   * the undated ones last, and an undated entry (0, recorded before 7.2 on an
   * upgraded PostgreSQL, MariaDB, Oracle or SQL Server database) dates nothing.
   *
   * @param task the task
   * @return the date of its latest activity
   */
  @SneakyThrows
  private Date getLastUpdateDate(TaskDto task) {
    Date lastUpdateDate = task.getCreatedTime();
    List<ChangeLogEntry> taskLogs = taskService.getTaskLogs(task.getId(), 0, 1);
    if (CollectionUtils.isNotEmpty(taskLogs) && taskLogs.get(0).getCreatedTime() > 0) {
      lastUpdateDate = new Date(taskLogs.get(0).getCreatedTime());
    }
    CommentDto lastComment = commentService.getLastComment(task.getId());
    if (lastComment != null && lastComment.getCreatedTime().compareTo(lastUpdateDate) > 0) {
      lastUpdateDate = lastComment.getCreatedTime();
    }
    return lastUpdateDate;
  }

  private ProjectDto checkCanCreateInProject(long projectId) throws ObjectNotFoundException, IllegalAccessException {
    if (projectId == 0) {
      throw new IllegalArgumentException("Parameter 'project_id' is mandatory");
    }
    try {
      ProjectDto project = projectService.getProject(projectId);
      if (project == null) {
        throw new ObjectNotFoundException(MSG_TASK_PROJECT_NOT_FOUND.formatted(projectId));
      } else if (!project.canView(getCurrentUserAclIdentity())) {
        throw new IllegalAccessException(MSG_TASK_PROJECT_NOT_ACCESSIBLE.formatted(projectId,
                                                                                   getCurrentUserName()));
      } else {
        return project;
      }
    } catch (EntityNotFoundException e) {
      throw new ObjectNotFoundException(MSG_TASK_PROJECT_NOT_FOUND.formatted(projectId));
    }
  }

  private TaskDto getTaskDetailById(Long taskId) throws ObjectNotFoundException, IllegalAccessException {
    if (taskId == null) {
      throw new IllegalArgumentException("Task identifier is mandatory");
    }
    return getAccessibleTask(taskId);
  }

  /**
   * @param project a project
   * @return the space whose group one of the project's manager entries names,
   *         or null for a project outside any space
   */
  private Space getProjectSpace(ProjectDto project) {
    for (String permission : safeSet(project.getManager())) {
      int index = permission.indexOf(':');
      if (index > -1) {
        Space space = spaceService.getSpaceByGroupId(permission.substring(index + 1));
        if (space != null) {
          return space;
        }
      }
    }
    return null;
  }

  /**
   * @param task a task
   * @return the id of the task's board, 0 when it is on none
   */
  private long getProjectId(TaskDto task) {
    return TaskStatusResolver.projectId(task);
  }

  /**
   * Checks a label can be put on or taken off a task: it exists and, when the
   * task is in a project, it is one of that project's labels. A task in no
   * project takes only the personal labels of the current user, those that
   * belong to no project. The label is the only argument of a label change
   * beside the task, so in a call limited to the space of the task's project
   * it can't reach a label of another project, of another space.
   *
   * @param task the task
   * @param labelId the label
   * @throws ObjectNotFoundException when the label doesn't exist, belongs to
   *           another project than the task's, or, for a task in no project,
   *           is in a project or is another user's, with the project's labels
   */
  private void checkTaskLabel(TaskDto task, Long labelId) throws ObjectNotFoundException {
    long projectId = getProjectId(task);
    LabelDto label = labelService.getLabel(labelId);
    if (label == null || !isLabelOfTask(label, projectId)) {
      throwMissingLabel(labelId, projectId);
    }
  }

  private boolean isLabelOfTask(LabelDto label, long projectId) {
    if (projectId > 0) {
      return label.getProject() != null && label.getProject().getId() == projectId;
    } else {
      return label.getProject() == null
             && label.getUsername() != null
             && label.getUsername().equals(getCurrentUserName());
    }
  }

  private void throwMissingLabel(Long labelId, long projectId) throws ObjectNotFoundException {
    try {
      throw new ObjectNotFoundException(MSG_LABEL_NOT_FOUND.formatted(labelId,
                                                                      JsonUtils.toJsonString(getProjectLabels(projectId))));
    } catch (Exception e) {
      throw new ObjectNotFoundException(MSG_LABEL_NOT_FOUND.formatted(labelId, ""));
    }
  }

}
