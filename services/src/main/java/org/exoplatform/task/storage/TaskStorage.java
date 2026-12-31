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

import org.exoplatform.services.security.Identity;
import org.exoplatform.task.dao.OrderBy;
import org.exoplatform.task.dao.TaskGrouping;
import org.exoplatform.task.dao.TaskQuery;
import org.exoplatform.task.domain.Status;
import org.exoplatform.task.dto.ChangeLogEntry;
import org.exoplatform.task.dto.LabelDto;
import org.exoplatform.task.dto.ProjectTaskCountDto;
import org.exoplatform.task.dto.TaskGroupCountDto;
import org.exoplatform.task.dto.TaskDto;
import org.exoplatform.task.exception.EntityNotFoundException;
import org.exoplatform.task.model.TaskSearchFilter;

import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Set;

public interface TaskStorage {

    /**
     * Find task by its id
     *
     * @param id the given id.
     * @return {@link TaskDto}
     */
    TaskDto getTaskById(long id);

    /**
     * Create a new task.
     *
     * @param task the given task
     * @return {@link TaskDto}
     */
    TaskDto createTask(TaskDto task);

    /**
     * Update the provided task.
     *
     * @param task the given task.
     * @return {@link TaskDto}
     */
    TaskDto update(TaskDto task);

    /**
     * Delete the provided task.
     *
     * @param task the provided task.
     */
    void delete(TaskDto task);

    List<TaskDto> findTasksByLabel(LabelDto label,
                                   List<Long> projectIds,
                                   String username,
                                   OrderBy orderBy,
                                   int offset,
                                   int limit) throws Exception;

    int countTasksByLabel(LabelDto label, List<Long> projectIds, String username, OrderBy orderBy) throws Exception;

    List<TaskDto> findByUser(String user);

    List<TaskDto> findTasks(TaskQuery query, int offset, int limit) throws Exception;

    int countTasks(TaskQuery query) throws Exception;

    <T> List<T> selectTaskField(TaskQuery query, String fieldName);

    /**
     * Counts the tasks a query selects in each project (EXO-94250).
     *
     * @param query the query, its accessibility condition included
     * @return one count per project holding at least one selected task;
     *         personal tasks are in none
     */
    List<ProjectTaskCountDto> countTasksByProject(TaskQuery query);

    /**
     * Counts the tasks a query selects in each group of a grouping
     * (EXO-94360).
     *
     * @param query the query, its accessibility condition included
     * @param grouping what the tasks are counted by
     * @return one count per group holding at least one selected task
     */
    List<TaskGroupCountDto> countTasksByGroup(TaskQuery query, TaskGrouping grouping);

    TaskDto findTaskByActivityId(String activityId);

    void updateStatus(Status stOld, Status stNew);

    /**
     * Marks as completed the tasks still open among the given ones, in one
     * statement.
     *
     * @param taskIds the task ids
     */
    void markCompleted(Collection<Long> taskIds);

    void updateTaskOrder(long currentTaskId, Status newStatus, long[] orders);

    Set<String> getCoworker(long taskid);

    TaskDto getTaskWithCoworkers(long id);

    List<TaskDto> getUncompletedTasks(String user, int limit);

    List<TaskDto> getAssignedTasks(String user, int limit);

    Long countAssignedTasks(String user);

    List<TaskDto> getWatchedTasks(String user, int limit);

    Long countUncompletedTasks(String user);

    Long countWatchedTasks(String user);

    List<TaskDto> getCollaboratedTasks(String user, int limit);

    Long countCollaboratedTasks(String user);

    List<TaskDto> getIncomingTasks(String user, int offset, int limit) throws Exception;

    int countIncomingTasks(String user) throws Exception;

    List<TaskDto> getOverdueTasks(String user, int limit);

    Long countOverdueTasks(String user);

    void addWatcherToTask(String username, TaskDto task) throws Exception;

    void deleteWatcherOfTask(String username, TaskDto task) throws Exception;

    Set<String> getWatchersOfTask(TaskDto task);

    /**
     * Find tasks assigned to a user using a term to find in title or description of
     * the task
     *
     * @param user  username
     * @param memberships memberships
     * @param query term to search in title or description
     * @param limit term to limit results.
     * @return {@link List} of {@link TaskDto}
     */
    List<TaskDto> findTasks(String user, List<String> memberships, String query, int limit);

    /**
     * Count tasks assigned to a user using a search term to find in title or
     * description of the task
     *
     * @param user  username
     * @param query term to search in title or description
     * @return tasks count
     */
    long countTasks(String user, String query, List<String> memberships);

    /**
     * Create a log associated with a task with given <code>changeLogEntry</code>.
     *
     * @param changeLogEntry changeLogEntry
     * @return Create a log associated
     * @throws EntityNotFoundException when user is not authorized to add taskLog.
     */
    ChangeLogEntry addTaskLog(ChangeLogEntry changeLogEntry) throws EntityNotFoundException;

    List<ChangeLogEntry> getTaskLogs(long taskId, int offset, int limit) throws Exception;

    /**
     * @param taskIds the tasks
     * @param since the earliest date, included
     * @return their change log entries logged at or after that date, read in
     *         one query, in no order
     */
    List<ChangeLogEntry> getTaskLogsSince(Collection<Long> taskIds, Date since);

    /**
     * @param taskIds the tasks
     * @param before the date the entries precede, excluded
     * @param actionNames the actions of the entries
     * @return the latest entry of each task logged before that date with one
     *         of those actions, read in one query, in no order; two entries
     *         logged at that same time both come
     */
    List<ChangeLogEntry> getLatestTaskLogsBefore(Collection<Long> taskIds, Date before, Collection<String> actionNames);

    /**
     * Reads one page of a task's change log, newest first, after the last
     * entry already read.
     *
     * @param taskId the task id
     * @param beforeTime the date, in milliseconds, of the last entry already
     *          read, or null to read from the newest
     * @param beforeId the id of the last entry already read, ignored when
     *          beforeTime is null
     * @param limit the maximum number of entries
     * @return the entries older than the last one read, or dated alike with a
     *         lower id, newest first and, on the same date, highest id first
     */
    List<ChangeLogEntry> getTaskLogsBefore(long taskId, Long beforeTime, Long beforeId, int limit);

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
     * Find tasks assigned to a user using a term to find in title or description of
     * the task
     *
     * @param filter to search tasks.
     * @return {@link List} of {@link TaskDto}
     */
    List<TaskDto> findTasks(TaskSearchFilter filter);

    /**
     * Counts the tasks a filter's term matches, with the same permissions,
     * projects and contributed tasks as {@link #findTasks(TaskSearchFilter)}.
     * The filter's offset and limit are set to 0.
     *
     * @param filter the filter, with a term
     * @return the number of tasks
     */
    long countTasks(TaskSearchFilter filter);

    /**
     * Find tasks switch last update date computed from Task Logs and Task
     * Comments after applying the {@link TaskQuery} filtering
     * 
     * @param query {@link TaskQuery}
     * @param offset result offset
     * @param limit result limit
     * @return {@link List} of corresponding Tasks
     */
    List<TaskDto> findLastUpdatedTasks(TaskQuery query, int offset, int limit);
}
