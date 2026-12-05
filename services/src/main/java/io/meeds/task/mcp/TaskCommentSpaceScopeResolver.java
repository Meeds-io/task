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

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import org.exoplatform.task.dto.CommentDto;
import org.exoplatform.task.service.CommentService;

import io.meeds.common.ContainerTransactional;
import io.meeds.mcp.server.plugin.SpaceScopeResolver;

import lombok.extern.slf4j.Slf4j;

/**
 * Tells which space a task comment belongs to, for the space scope of the
 * task tools that reach a comment by its id: the space of its task, as
 * {@link TaskSpaceScopeResolver} reads it. A comment of a personal task, of a
 * task with no space, a missing comment, an id that isn't one and any failure
 * belong to no space. Read as the system, for the space scope decision only,
 * in one persistence context ({@link ContainerTransactional}, not atomic: a
 * read).
 */
@Service("taskCommentSpaceScopeResolver")
@Profile("mcp-server")
@Slf4j
public class TaskCommentSpaceScopeResolver implements SpaceScopeResolver {

  /** The name the task comment tools' {@code space_scope.resolver} gives. */
  public static final String     NAME = "task_comment";

  /** Reads the comment. */
  @Autowired
  private CommentService         commentService;

  /** Tells the space of the comment's task. */
  @Autowired
  private TaskSpaceScopeResolver taskSpaceScopeResolver;

  /**
   * @return {@value #NAME}
   */
  @Override
  public String getName() {
    return NAME;
  }

  /**
   * @param objectId the comment id
   * @return the id of the space of the comment's task, or null for a comment
   *         of a task of no space, a missing comment, an id that isn't one,
   *         or a lookup that fails
   */
  @Override
  @ContainerTransactional
  public Long spaceOf(String objectId) {
    return readSpaceOf(objectId);
  }

  /**
   * The lookup of {@link #spaceOf(String)}, outside its persistence context:
   * the un-advised seam the unit tests call.
   *
   * @param objectId the comment id
   * @return as {@link #spaceOf(String)}
   */
  Long readSpaceOf(String objectId) {
    if (!StringUtils.isNumeric(objectId)) {
      return null;
    }
    try {
      CommentDto comment = commentService.getComment(Long.parseLong(objectId));
      return comment == null || comment.getTask() == null ? null :
                                                         taskSpaceScopeResolver.spaceOf(String.valueOf(comment.getTask()
                                                                                                              .getId()));
    } catch (RuntimeException e) {
      log.warn("The space of task comment '{}' couldn't be read: a call limited to a space is refused on it", objectId, e);
      return null;
    }
  }

}
