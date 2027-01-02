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
package io.meeds.task.mcp;

import java.util.Map;
import java.util.Set;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import org.exoplatform.portal.config.UserACL;
import org.exoplatform.services.security.Identity;
import org.exoplatform.task.dto.CommentDto;
import org.exoplatform.task.dto.LabelDto;
import org.exoplatform.task.dto.ProjectDto;
import org.exoplatform.task.service.CommentService;
import org.exoplatform.task.service.LabelService;

import io.meeds.mcp.server.plugin.McpToolCallPrecheck;
import io.meeds.mcp.server.util.McpToolRights;
import io.meeds.task.plugin.TaskAclPlugin;

/**
 * Refuses the deletion of a task's comment or of a project's label before its
 * user is asked to approve it, when they have no right to delete it
 * (EXO-98516). It changes nothing and replaces no check: {@link TaskMcpTool}
 * reads the right again when the call runs.
 */
@Service(TaskRightsPrecheck.BEAN_NAME)
@Profile("mcp-server")
public class TaskRightsPrecheck implements McpToolCallPrecheck {

  /** The bean's name, unique across the add-ons' prechecks. */
  public static final String       BEAN_NAME      = "taskRightsPrecheck";

  private static final String      DELETE_COMMENT = "delete_task_comment";

  private static final String      DELETE_LABEL   = "delete_project_label";

  private static final Set<String> TOOLS          = Set.of(DELETE_COMMENT, DELETE_LABEL);

  private final CommentService      commentService;

  private final LabelService        labelService;

  private final UserACL             userAcl;

  /**
   * @param commentService reads the comments
   * @param labelService reads the labels
   * @param userAcl reads the user's rights
   */
  @Autowired
  public TaskRightsPrecheck(CommentService commentService, LabelService labelService, UserACL userAcl) {
    this.commentService = commentService;
    this.labelService = labelService;
    this.userAcl = userAcl;
  }

  /**
   * @param toolName the MCP tool name
   * @return true for the deletion of a comment and of a label
   */
  @Override
  public boolean supports(String toolName) {
    return toolName != null && TOOLS.contains(toolName);
  }

  /**
   * @param toolName the MCP tool name
   * @return true for the tools this precheck supports
   */
  @Override
  public boolean checksRights(String toolName) {
    return supports(toolName);
  }

  /**
   * @param toolName the MCP tool name
   * @param arguments the call arguments, camel-case keys
   * @param username the user the call runs as
   * @throws IllegalArgumentException with a text written for the assistant when
   *           the user may not delete it, or can't see it
   */
  @Override
  public void check(String toolName, Map<String, Object> arguments, String username) {
    if (DELETE_COMMENT.equals(toolName)) {
      checkComment(McpToolRights.id(arguments, "commentId"), username);
    } else if (DELETE_LABEL.equals(toolName)) {
      checkLabel(McpToolRights.id(arguments, "labelId"), username);
    }
  }

  /**
   * @param commentId the comment, null when the call names none: the tool then
   *          tells what it needs
   * @param username the user the call runs as
   */
  private void checkComment(Long commentId, String username) {
    if (commentId == null) {
      return;
    }
    CommentDto comment = commentService.getComment(commentId);
    if (comment == null || comment.getTask() == null) {
      throw McpToolRights.notFound();
    }
    String taskId = String.valueOf(comment.getTask().getId());
    if (StringUtils.equals(comment.getAuthor(), username)
        || userAcl.hasEditPermission(TaskAclPlugin.OBJECT_TYPE, taskId, username)) {
      return;
    }
    if (!userAcl.hasAccessPermission(TaskAclPlugin.OBJECT_TYPE, taskId, username)) {
      throw McpToolRights.notFound();
    }
    throw McpToolRights.notAllowed("delete this comment", "Its author, or someone who can edit the task,");
  }

  /**
   * @param labelId the label, null when the call names none: the tool then
   *          tells what it needs
   * @param username the user the call runs as
   */
  private void checkLabel(Long labelId, String username) {
    if (labelId == null) {
      return;
    }
    LabelDto label = labelService.getLabel(labelId);
    if (label == null) {
      throw McpToolRights.notFound();
    }
    ProjectDto project = label.getProject();
    if (project == null) {
      if (!StringUtils.equals(label.getUsername(), username)) {
        // a label of someone's own tasks: nobody else sees it
        throw McpToolRights.notFound();
      }
      return;
    }
    Identity identity = userAcl.getUserIdentity(username);
    if (identity == null || !project.canEdit(identity) && !project.canView(identity)) {
      throw McpToolRights.notFound();
    } else if (!project.canEdit(identity)) {
      throw McpToolRights.notAllowed("delete the label '%s'".formatted(label.getName()), "Someone who can edit the project");
    }
  }

}
