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

import java.util.Locale;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.portal.localization.LocaleContextInfoUtils;
import org.exoplatform.services.resources.ResourceBundleService;
import org.exoplatform.task.service.StatusService;
import org.exoplatform.task.service.TaskService;

import io.meeds.mcp.server.plugin.McpToolCallPrecheck;

/**
 * Refuses a move of a task to a column before the user is asked to approve
 * it, when {@code update_task_status} would refuse it once run: a column name
 * no column of the task's board has, a name several of its columns have, a
 * column of another board, a task that doesn't exist or that the user can't
 * edit (EXO-95105). The refusal is the tool's own, so the assistant reads the
 * board's columns at once and tells the user, instead of an approval card no
 * move could honour, whose decline would leave it knowing only that the user
 * declined. It reads and changes nothing; the tool resolves the move again
 * once approved.
 */
@Service(TaskStatusMovePrecheck.BEAN_NAME)
@Profile("mcp-server")
public class TaskStatusMovePrecheck implements McpToolCallPrecheck {

  /** The bean's name, unique across the add-ons' prechecks. */
  public static final String       BEAN_NAME = "taskStatusMovePrecheck";

  /** The tool whose calls this precheck checks. */
  public static final String       TOOL      = "update_task_status";

  /** The refusal of a call that names no task. */
  static final String              MSG_TASK_ID_MANDATORY = "Parameter 'task_id' is mandatory";

  /** The refusal of an argument that is not an id. */
  static final String              MSG_NOT_AN_ID = "Parameter '%s' must be an integer id";

  /**
   * The fixed text of a failure that is no refusal of the move: a service it
   * is resolved with failed, whose own text never reaches the model.
   */
  static final String              MSG_NOT_CHECKED = "The move of task '%s' could not be checked";

  private final TaskStatusResolver resolver;

  /**
   * @param taskService reads the task
   * @param statusService reads the statuses of the task's board
   * @param userAcl checks the user's right to edit the task
   * @param resourceBundleService reads the labels of the default statuses
   */
  @Autowired
  public TaskStatusMovePrecheck(TaskService taskService,
                                StatusService statusService,
                                UserACL userAcl,
                                ResourceBundleService resourceBundleService) {
    this.resolver = new TaskStatusResolver(taskService, statusService, userAcl, resourceBundleService);
  }

  /**
   * @param toolName the MCP tool name
   * @return true for {@value #TOOL} only
   */
  @Override
  public boolean supports(String toolName) {
    return TOOL.equals(toolName);
  }

  /**
   * Resolves the move as {@link TaskMcpTool#updateTaskStatus} does, for the
   * user the call runs as and in their language, and refuses it in the
   * tool's words when the tool would refuse it.
   *
   * @param toolName the MCP tool name
   * @param arguments the call arguments, camel-case keys
   * @param username the user the call runs as
   * @throws IllegalArgumentException with the tool's refusal when the move
   *           would be refused
   * @throws IllegalStateException with a fixed text when a service the move
   *           is resolved with fails otherwise, so that only the refusals
   *           written for the model reach it, as the precheck contract asks
   */
  @Override
  public void check(String toolName, Map<String, Object> arguments, String username) {
    Long taskId = id(arguments.get("taskId"), "task_id");
    if (taskId == null) {
      throw new IllegalArgumentException(MSG_TASK_ID_MANDATORY);
    }
    Long statusId = id(arguments.get("statusId"), "status_id");
    Object statusName = arguments.get("statusName");
    try {
      resolver.resolve(taskId,
                       statusId,
                       statusName == null ? null : String.valueOf(statusName),
                       username,
                       locale(username));
    } catch (TaskStatusMoveRefusedException e) {
      throw e;
    } catch (ObjectNotFoundException | IllegalAccessException e) {
      throw new IllegalArgumentException(e.getMessage(), e);
    } catch (RuntimeException e) {
      throw new IllegalStateException(MSG_NOT_CHECKED.formatted(taskId), e);
    }
  }

  /**
   * @param username the user the call runs as
   * @return the user's language, as the tool reads it
   */
  Locale locale(String username) {
    return LocaleContextInfoUtils.getUserLocale(username);
  }

  /**
   * @param value an id argument as parsed from the call input
   * @param name the argument's name, as the model writes it
   * @return the id, null when the argument is missing
   * @throws IllegalArgumentException when the argument is not an integer:
   *           the input schema types it {@code integer}, so a fractional
   *           number such as 2.5 is refused here on purpose, even where the
   *           tool's argument binding would truncate it (2.5 to 2)
   */
  private static Long id(Object value, String name) {
    if (value == null) {
      return null;
    } else if (value instanceof Number number && number.doubleValue() == Math.rint(number.doubleValue())) {
      return number.longValue();
    } else if (value instanceof String text && text.strip().matches("-?\\d{1,18}")) {
      return Long.valueOf(text.strip());
    }
    throw new IllegalArgumentException(MSG_NOT_AN_ID.formatted(name));
  }

}
