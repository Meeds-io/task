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
package io.meeds.task.mcp;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.services.resources.ResourceBundleService;
import org.exoplatform.task.dto.StatusDto;
import org.exoplatform.task.dto.TaskDto;
import org.exoplatform.task.exception.EntityNotFoundException;
import org.exoplatform.task.service.StatusService;
import org.exoplatform.task.service.TaskService;

import io.meeds.social.util.JsonUtils;
import io.meeds.task.mcp.model.ProjectStatus;
import io.meeds.task.mcp.model.TaskStatusMove;
import io.meeds.task.plugin.TaskAclPlugin;

/**
 * Resolves the column a task is moved to by {@code update_task_status}: the
 * task, the user's right to edit it, and the target status of its board,
 * given by its id or by its name as the board shows it (EXO-94959). The tool
 * and its precheck ({@link TaskStatusMovePrecheck}) resolve a move here, so a
 * move refused before its approval card is refused in the words the tool
 * itself would use (EXO-95105). It reads and changes nothing.
 */
class TaskStatusResolver {

  /** The refusal of a move given both or neither of a status id and name. */
  static final String                 MSG_STATUS_ID_OR_NAME     =
                                                            "Give the target column of the task as status_id or as status_name, one of the two";

  /** The refusal of a move of a task that is on no board. */
  static final String                 MSG_TASK_ON_NO_BOARD      = "Task '%s' is on no board, so it has no column to move to";

  /**
   * What every refusal of a column the task's board doesn't have ends with:
   * the assistant lets the user choose (EXO-95105).
   */
  static final String                 MSG_ASK_WHICH_COLUMN      = "Ask the user which one is meant; never choose one for them.";

  /** The refusal of a name no column of the task's board has. */
  static final String                 MSG_STATUS_NAME_NOT_FOUND =
                                                                "No column of the task's board is named \"%s\": its columns are \"%s\". "
                                                                    + MSG_ASK_WHICH_COLUMN;

  /**
   * The refusal of a name several columns of the task's board have: each one
   * told apart by its place on the board, then the ask (EXO-95690).
   */
  static final String                 MSG_STATUS_NAME_AMBIGUOUS =
                                                                "Several columns of the task's board are named \"%s\":%n%s%n"
                                                                    + MSG_ASK_WHICH_COLUMN
                                                                    + " Name each one to the user by its place, as written here, then pass the status_id of the one the user picks.";

  /** One column of several sharing a name: its place on the board, and its id. */
  static final String                 MSG_COLUMN_PLACE          = "- %s: status_id %d";

  /** A column told apart by its place: its label, position and neighbour. */
  static final String                 COLUMN_PLACE_AFTER        = "\"%s\" (column %d of %d, after \"%s\")";

  /** The first column told apart by its place: before its neighbour. */
  static final String                 COLUMN_PLACE_BEFORE       = "\"%s\" (column %d of %d, before \"%s\")";

  private static final String         STATUS_BUNDLE             = "locale.portlet.taskManagement";

  private static final String         STATUS_LABEL_KEY          = "tasks.status.%s";

  private final TaskService           taskService;

  private final StatusService         statusService;

  private final UserACL               userAcl;

  private final ResourceBundleService resourceBundleService;

  /**
   * @param taskService reads the task
   * @param statusService reads the statuses of the task's board
   * @param userAcl checks the user's right to edit the task
   * @param resourceBundleService reads the labels of the default statuses
   */
  TaskStatusResolver(TaskService taskService,
                     StatusService statusService,
                     UserACL userAcl,
                     ResourceBundleService resourceBundleService) {
    this.taskService = taskService;
    this.statusService = statusService;
    this.userAcl = userAcl;
    this.resourceBundleService = resourceBundleService;
  }

  /**
   * Resolves a move of a task to a column of its board.
   *
   * @param taskId the task
   * @param statusId the target status, or null when its name is given
   * @param statusName the target status's name, its stored name or its label
   *          in the user's language, case, accents and spaces aside; null
   *          when its id is given
   * @param username the user moving the task
   * @param locale the user's language, for the labels of the default
   *          statuses
   * @return the task and the status it moves to
   * @throws IllegalAccessException when the user can access the task but may
   *           not edit it
   * @throws ObjectNotFoundException when the task doesn't exist or the user
   *           can't access it, the status doesn't exist, the status is on
   *           another board, or no status of the task's board has that name
   * @throws TaskStatusMoveRefusedException when both or neither of the status's id
   *           and name are given, or when several statuses of the board have
   *           that name
   */
  TaskStatusMove resolve(Long taskId,
                         Long statusId,
                         String statusName,
                         String username,
                         Locale locale) throws IllegalAccessException, ObjectNotFoundException {
    boolean byName = StringUtils.isNotBlank(statusName);
    if (byName == (statusId != null)) {
      throw new TaskStatusMoveRefusedException(MSG_STATUS_ID_OR_NAME);
    }
    TaskDto task = getEditableTask(taskId, username);
    StatusDto status = byName ? findStatusByName(task, statusName, locale) : statusService.getStatus(statusId);
    if (status == null || status.getProject() == null || status.getProject().getId() != projectId(task)) {
      throw new ObjectNotFoundException(TaskMcpTool.MSG_STATUS_NOT_FOUND.formatted(statusId,
                                                                                    JsonUtils.toJsonString(projectStatuses(projectId(task), locale)))
          + System.lineSeparator() + MSG_ASK_WHICH_COLUMN);
    }
    return new TaskStatusMove(task, status);
  }

  /**
   * @param name a status name, possibly null
   * @param locale the user's language
   * @return its label in the user's language for a default status, else the
   *         name itself
   */
  String statusLabel(String name, Locale locale) {
    if (name == null) {
      return null;
    }
    ResourceBundle resourceBundle = resourceBundleService.getResourceBundle(STATUS_BUNDLE, locale);
    String key = STATUS_LABEL_KEY.formatted(name);
    return resourceBundle != null && resourceBundle.containsKey(key) ? resourceBundle.getString(key) : name;
  }

  /**
   * Tells a column apart from others of the same name by its place on its
   * board: its position among the board's columns, in their order, and the
   * column before it, or after it for the first one; called for a column
   * that shares its name with another, so the board has two columns at least.
   *
   * @param status a column of the board
   * @param board the board's columns, in their order on the board
   * @param locale the user's language
   * @return the column's label with its place, such as « "In Progress"
   *         (column 2 of 5, after "To Do") »
   */
  String columnPlace(StatusDto status, List<StatusDto> board, Locale locale) {
    int index = board.indexOf(status);
    String label = statusLabel(status.getName(), locale);
    if (index == 0) {
      return COLUMN_PLACE_BEFORE.formatted(label, 1, board.size(), statusLabel(board.get(1).getName(), locale));
    } else {
      return COLUMN_PLACE_AFTER.formatted(label,
                                          index + 1,
                                          board.size(),
                                          statusLabel(board.get(index - 1).getName(), locale));
    }
  }

  /**
   * @param name a status name or label, possibly null
   * @return the name as a status name is compared: without its accents, its
   *         case or its spaces; empty for none
   */
  static String toComparableStatusName(String name) {
    if (name == null) {
      return "";
    }
    return StringUtils.stripAccents(name).replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
  }

  /**
   * @param status a status, possibly null
   * @param locale the user's language, for the label of a default status
   * @return its model, with its id, name, label as the board shows it and
   *         column position; null for none
   */
  private ProjectStatus toProjectStatus(StatusDto status, Locale locale) {
    if (status == null) {
      return null;
    }
    return new ProjectStatus(status.getId(),
                             status.getName(),
                             statusLabel(status.getName(), locale),
                             status.getRank() == null ? 0 : status.getRank());
  }

  /**
   * @param task a task
   * @return the id of the task's board, 0 when it is on none
   */
  static long projectId(TaskDto task) {
    if (task.getStatus() == null || task.getStatus().getProject() == null) {
      return 0l;
    } else {
      return task.getStatus()
                 .getProject()
                 .getId();
    }
  }

  /**
   * Finds the status of a task's board that has a name: its stored name or
   * its label in the user's language, as the board shows a default status
   * (« In Progress » for {@code InProgress}), compared with case, accents
   * and spaces left aside.
   *
   * @param task the task, whose board's statuses are searched
   * @param statusName the name asked for
   * @param locale the user's language
   * @return the only status of the board with that name
   * @throws ObjectNotFoundException when the task is on no board, or no
   *           status of its board has that name; the message names the
   *           board's statuses
   * @throws TaskStatusMoveRefusedException when several statuses of the board have
   *           that name; the message names them with their ids
   */
  private StatusDto findStatusByName(TaskDto task, String statusName, Locale locale) throws ObjectNotFoundException {
    long projectId = projectId(task);
    List<StatusDto> statuses = projectId == 0 ? Collections.emptyList() : statusService.getStatuses(projectId);
    if (CollectionUtils.isEmpty(statuses)) {
      throw new ObjectNotFoundException(MSG_TASK_ON_NO_BOARD.formatted(task.getId()));
    }
    List<StatusDto> matching = statusesNamed(statuses, statusName, locale);
    if (matching.isEmpty()) {
      throw new ObjectNotFoundException(MSG_STATUS_NAME_NOT_FOUND.formatted(statusName.strip(),
                                                                            statuses.stream()
                                                                                    .map(status -> statusLabel(status.getName(),
                                                                                                               locale))
                                                                                    .collect(Collectors.joining("\", \""))));
    } else if (matching.size() > 1) {
      throw new TaskStatusMoveRefusedException(MSG_STATUS_NAME_AMBIGUOUS.formatted(statusName.strip(),
                                                                                   matching.stream()
                                                                                           .map(status -> MSG_COLUMN_PLACE.formatted(columnPlace(status,
                                                                                                                                                 statuses,
                                                                                                                                                 locale),
                                                                                                                                     status.getId()))
                                                                                           .collect(Collectors.joining(System.lineSeparator()))));
    }
    return matching.get(0);
  }

  /**
   * Finds the columns of a board that have a name, to list their tasks: as a
   * move finds them, and when none has that name in the user's language, those
   * whose label has it in any other language of the platform. A digital worker
   * lists tasks from instructions a manager may have written in another
   * language than the worker's account.
   *
   * @param projectId a board's id
   * @param statusName the name asked for
   * @param locale the user's language
   * @param otherLocales the platform's languages, read only when no column has
   *          that name in the user's
   * @return the columns with that name, several when they share it; empty when
   *         the board has none
   */
  List<StatusDto> findStatusesByName(long projectId, String statusName, Locale locale, Supplier<List<Locale>> otherLocales) {
    List<StatusDto> statuses = statusService.getStatuses(projectId);
    if (CollectionUtils.isEmpty(statuses)) {
      return Collections.emptyList();
    }
    List<StatusDto> matching = statusesNamed(statuses, statusName, locale);
    if (!matching.isEmpty()) {
      return matching;
    }
    List<Locale> locales = otherLocales.get();
    return statuses.stream()
                   .filter(status -> locales.stream().anyMatch(other -> isNamed(status, statusName, other)))
                   .toList();
  }

  /**
   * @param statuses the columns of a board
   * @param statusName the name asked for
   * @param locale the language of the labels
   * @return those with that name, in their order on the board
   */
  private List<StatusDto> statusesNamed(List<StatusDto> statuses, String statusName, Locale locale) {
    return statuses.stream().filter(status -> isNamed(status, statusName, locale)).toList();
  }

  /**
   * @param status a column
   * @param statusName the name asked for
   * @param locale the language of its label
   * @return whether that name is its stored name or its label, case, accents
   *         and spaces aside
   */
  private boolean isNamed(StatusDto status, String statusName, Locale locale) {
    String asked = toComparableStatusName(statusName);
    return asked.equals(toComparableStatusName(status.getName()))
        || asked.equals(toComparableStatusName(statusLabel(status.getName(), locale)));
  }

  /**
   * @param projectId a board's id
   * @param locale the user's language, for the labels of the default statuses
   * @return the models of the board's statuses, each with its label as the
   *         board shows it; empty when it has none
   */
  List<ProjectStatus> projectStatuses(long projectId, Locale locale) {
    List<StatusDto> statuses = statusService.getStatuses(projectId);
    return CollectionUtils.isEmpty(statuses) ? Collections.emptyList() :
                                             statuses.stream()
                                                     .map(status -> toProjectStatus(status, locale))
                                                     .toList();
  }

  /**
   * Gets a task the user can edit, by the rule of
   * {@code TaskMcpTool#getEditableTask}: a task that does not exist and a task
   * the user can't even access are refused alike, as not found, and only a
   * user who can see the task learns that it is not editable.
   *
   * @param taskId the task
   * @param username the user moving the task
   * @return the task
   * @throws ObjectNotFoundException when the task doesn't exist or the user
   *           can't access it
   * @throws IllegalAccessException when the user can access the task but not
   *           edit it
   */
  private TaskDto getEditableTask(Long taskId, String username) throws ObjectNotFoundException, IllegalAccessException {
    TaskDto task = getTask(taskId);
    if (task != null && userAcl.hasEditPermission(TaskAclPlugin.OBJECT_TYPE, String.valueOf(taskId), username)) {
      return task;
    } else if (task == null || !userAcl.hasAccessPermission(TaskAclPlugin.OBJECT_TYPE, String.valueOf(taskId), username)) {
      throw new ObjectNotFoundException(TaskMcpTool.MSG_TASK_NOT_FOUND.formatted(taskId));
    } else {
      throw new IllegalAccessException(TaskMcpTool.MSG_TASK_NOT_EDITABLE.formatted(taskId, username));
    }
  }

  /**
   * @param taskId a task's id
   * @return the task, null when it doesn't exist
   */
  private TaskDto getTask(Long taskId) {
    try {
      return taskService.getTask(taskId);
    } catch (EntityNotFoundException e) {
      return null;
    }
  }

}
