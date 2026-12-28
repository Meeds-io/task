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
package org.exoplatform.task.storage;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.exoplatform.task.dto.CommentDto;
import org.exoplatform.task.dto.CommentsSummaryDto;
import org.exoplatform.task.dto.TaskDto;
import org.exoplatform.task.exception.EntityNotFoundException;

public interface CommentStorage {

  CommentDto getComment(long commentId);

  List<CommentDto> getCommentsWithSubs(long taskId, int offset, int limit);

  List<CommentDto> getComments(long taskId, int offset, int limit);

  int countComments(long taskId);

  /**
   * Counts the comments of several tasks at once, replies not counted, as
   * {@link #countComments(long)} does. It checks no access: give it only the
   * identifiers of the tasks that a list returns to its user.
   *
   * @param taskIds the tasks
   * @return the number of comments of each of them that has any
   */
  Map<Long, Integer> countCommentsByTaskIds(Collection<Long> taskIds);

  CommentDto addComment(TaskDto task, String username, String commentText) throws EntityNotFoundException;

  CommentDto addComment(TaskDto task, long parentCommentId, String username, String comment) throws EntityNotFoundException;

  void removeComment(long commentId) throws EntityNotFoundException;

  /**
   * Fetch sub comments of designed comments
   *
   * @param listComments the given list of comments.
   * @return List of SubComments
   */
  List<CommentDto> loadSubComments(List<CommentDto> listComments);

  /**
   * Retrieves the Task comments including sub-comments
   * 
   * @param taskId Task identifier
   * @return {@link Integer}
   */
  int countCommentsWithSubs(long taskId);

  /**
   * @param taskId Task identifier
   * @return null if no comments else last created comment on task
   */
  CommentDto getLastComment(long taskId);

  /**
   * Summarizes the comments of several tasks in two queries, whatever their
   * number.
   *
   * @param taskIds the tasks
   * @return for each of them that has comments, the number of its comments,
   *         replies included, and its latest comment's date and author; the
   *         tasks without comments are absent
   */
  Map<Long, CommentsSummaryDto> getCommentsSummaries(Collection<Long> taskIds);

}
