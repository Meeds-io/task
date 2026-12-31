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

import org.exoplatform.commons.api.persistence.GenericDAO;
import org.exoplatform.commons.utils.ListAccess;
import org.exoplatform.services.security.Identity;
import org.exoplatform.task.domain.Status;
import org.exoplatform.task.domain.Task;
import org.exoplatform.task.dto.ProjectTaskCountDto;
import org.exoplatform.task.dto.TaskGroupCountDto;

import java.util.Collection;
import java.util.List;
import java.util.Set;

public interface TaskHandler extends GenericDAO<Task, Long> {

  ListAccess<Task> findTasksByLabel(long labelId, List<Long> projectIds, String username, OrderBy orderBy);
 
  List<Task> findByUser(String user);

  ListAccess<Task> findTasks(TaskQuery query);

  public List<Task> findAllByMembership(String user, List<String> memberships);

  public <T> List<T> selectTaskField(TaskQuery query, String fieldName);

  /**
   * Counts the tasks a query selects in each project, a task counted once
   * however many of the query's joins it matches. A personal task, in no
   * project, is counted in none (EXO-94250).
   *
   * @param query the query, its accessibility condition included
   * @return one count per project holding at least one selected task, in no
   *         particular order
   */
  List<ProjectTaskCountDto> countTasksByProject(TaskQuery query);

  /**
   * Counts the tasks a query selects in each group of a grouping, a task
   * counted once per group however many of the query's joins it matches
   * (EXO-94360).
   *
   * @param query the query, its accessibility condition included
   * @param grouping what the tasks are counted by
   * @return one count per group holding at least one selected task; for
   *         {@link TaskGrouping#PROJECT_STATUS}, in the order of each
   *         project's statuses, otherwise in no particular order
   */
  List<TaskGroupCountDto> countTasksByGroup(TaskQuery query, TaskGrouping grouping);

  Task findTaskByActivityId(String activityId);

  void updateStatus(Status stOld, Status stNew);

  /**
   * Marks as completed, in one statement, the tasks still open among the given
   * ones, and refreshes those the current session already holds: a later update
   * of such a task in the same session would otherwise reopen it.
   *
   * @param taskIds the task ids
   */
  void markCompleted(Collection<Long> taskIds);

  void updateTaskOrder(long currentTaskId, Status newStatus, long[] orders);

  Set<String> getCoworker(long taskid);

  Task getTaskWithCoworkers(long id);

  List<Task> getUncompletedTasks(String user, int limit);

  List<Task> getWatchedTasks(String user, int limit);

  Long countWatchedTasks(String user);

  List<Task> getCollaboratedTasks(String user, int limit);

  Long countCollaboratedTasks(String user);

    List<Task> getAssignedTasks(String user, int limit);

  Long countAssignedTasks(String user);

  List<Task> getByStatus(long statusid);

  Long countUncompletedTasks(String user);

  ListAccess<Task> getIncomingTasks(String user);

  List<Task> getOverdueTasks(String user, int limit);

  Long countOverdueTasks(String user);

  void addWatcherToTask(String username, Task task) throws Exception;

  void deleteWatcherOfTask(String username,Task task) throws Exception;

  Set<String> getWatchersOfTask(Task task);

  /**
   * Find tasks assigned to a user using a term to find in title or description
   * of the task
   * 
   * @param user username
   * @param memberships memberships
   * @param limit term to limit results.
   * @return {@link List} of {@link Task}
   */
  List<Task> findTasks(String user, List<String> memberships, int limit);

  /**
   * Count tasks assigned to a user using a search term to find in title or
   * description of the task
   * 
   * @param user username
   * @return tasks count
   */
  long countTasks(String user);

  List<Object[]> countTaskStatusByProject(long projectId);

  /**
   * Retrieves a paginated list of all task IDs.
   *
   * @param offset the starting position of the first result
   * @param limit  the maximum number of results to retrieve
   * @return a list of task IDs
   */
  List<Long> getAllIds(int offset, int limit);

  /**
   * Retrieves the identifiers of the tasks a user is a coworker of.
   *
   * @param username the user
   * @param openOnly true to leave out the completed tasks
   * @param limit the maximum number of identifiers to retrieve, positive
   * @return the task identifiers
   */
  List<Long> findCoworkerTaskIds(String username, boolean openOnly, int limit);

  /**
   * Retrieves the identifiers of the tasks a user created in projects of
   * spaces they are not a member of, the most recent first.
   *
   * @param user the user, with their memberships
   * @param limit the maximum number of identifiers to retrieve, positive
   * @return the task identifiers
   */
  List<Long> findCreatedTaskIdsOutsideSpaces(Identity user, int limit);

  /**
   * Find tasks switch last update date computed from Task Logs and Task
   * Comments after applying the {@link TaskQuery} filtering
   * 
   * @param query {@link TaskQuery}
   * @return {@link List} of corresponding Tasks
   */
  ListAccess<Task> findLastUpdatedTasks(TaskQuery query);

  /**
   * Reads several tasks at once. It checks no access: give it only the
   * identifiers of the tasks that a list returns to its user.
   *
   * @param taskIds the tasks
   * @return those that exist, in no particular order
   */
  List<Task> findTasksByIds(Collection<Long> taskIds);

}
