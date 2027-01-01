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
package org.exoplatform.task.service;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.services.security.Identity;
import org.exoplatform.task.dao.OrderBy;
import org.exoplatform.task.dao.TaskGrouping;
import org.exoplatform.task.dao.TaskQuery;
import org.exoplatform.task.domain.Priority;
import org.exoplatform.task.domain.Status;
import org.exoplatform.task.dto.ChangeLogEntry;
import org.exoplatform.task.dto.LabelDto;
import org.exoplatform.task.dto.ProjectTaskCountDto;
import org.exoplatform.task.dto.TaskGroupCountDto;
import org.exoplatform.task.dto.TaskDto;
import org.exoplatform.task.model.TaskFieldChange;
import org.exoplatform.task.dto.TasksList;
import org.exoplatform.task.exception.EntityNotFoundException;
import org.exoplatform.task.model.TaskChangeFilter;
import org.exoplatform.task.model.TaskChanges;
import org.exoplatform.task.model.TaskListFilter;
import org.exoplatform.task.model.TaskKeywordSearchPage;
import org.exoplatform.task.model.TaskSearchFilter;
import org.exoplatform.task.model.TaskTextSearchResult;
import org.exoplatform.task.util.TaskUtil;

import io.meeds.task.plugin.TaskCreatorAccessPlugin;

import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;


public interface TaskService {

    /** The most change log entries one page of {@link #getTaskLogsBefore} reads. */
    int MAX_TASK_LOGS_PAGE = 100;

    /** The most hits a text search reads, the most relevant first. */
    int    TEXT_SEARCH_WINDOW  = 100;

    /**
     * The most tasks a user created outside their spaces that
     * {@link #getKeptCreatedTaskIds(Identity)} looks at, the most recent first.
     */
    int    MAX_KEPT_CREATED_TASKS = 1000;

    /** The code of the refusal of a text search holding no word with letters. */
    String TEXT_SEARCH_NO_WORD = "task.search.noWord";

    /**
     * The change log actions whose target is a user, an assignee or a
     * coworker; the other actions name a status, a project or nothing there
     * (EXO-91902).
     */
    List<String> USER_TARGET_ACTIONS = List.of("assign", "unassign", "assignCoworker", "unassignCoworker");


    /**
     * Create a new task.
     * @param task the given task.
     * @return the created task.
     */
    TaskDto createTask(TaskDto task);

    /**
     * Update the task, in one transaction. When its project changes,
     * {@link TaskUtil#TASK_PROJECT_CHANGED} is broadcast inside it, before its
     * commit; {@link TaskUtil#TASK_UPDATED} is broadcast after it, or before
     * the outer commit when the update joined its caller's transaction.
     *
     * @param task the given task.
     * @return TaskDto the updated task.
     */
    TaskDto updateTask(TaskDto task);

    /**
     * Update a task on behalf of a user. The permission is checked on the
     * stored task, and the update applies to that task whatever id the given
     * task carries. A given status is loaded by its id, and moving the task to
     * a status of another project requires the user to view that project.
     *
     * @param taskId the id of the task to update.
     * @param task the updated task.
     * @param identity the user updating the task.
     * @return TaskDto the updated task.
     * @throws ObjectNotFoundException when the task does not exist or the user
     *           cannot view it: the two are refused alike, so that a refusal
     *           does not tell whether a task the user cannot see exists.
     * @throws IllegalAccessException when the user can view the task but not
     *           edit it, or cannot view the project of the given status.
     * @throws IllegalArgumentException when the given status is not found.
     */
    TaskDto updateTask(long taskId, TaskDto task, Identity identity) throws ObjectNotFoundException, IllegalAccessException;

    /**
     * Moves tasks to the given status, all or none: each task is authorized as
     * {@link #updateTask(long, TaskDto, Identity)} does, in one transaction, so
     * a task refused after others were written rolls those writes back.
     * {@link TaskUtil#TASK_PROJECT_CHANGED} is broadcast in that transaction for
     * each task that changes project. The update events are broadcast once the
     * move is committed, when no transaction is active on the caller's thread;
     * called inside one, the move joins it and the events are broadcast before
     * its commit. Each task
     * sends its destination board's modification event with the board as read
     * during the move, so an edit of the board's name, description, colour, due
     * date, managers or participants committed in the meantime can be undone by
     * the event's listener, as for {@link #updateTask(TaskDto)}.
     *
     * @param taskIds ids of the tasks to move
     * @param statusId id of the status the tasks take
     * @param identity the user moving the tasks
     * @return the moved tasks
     * @throws ObjectNotFoundException when a task does not exist or the user
     *           cannot view it.
     * @throws IllegalAccessException when the user can view a task but not
     *           edit it, or cannot view the project of the given status.
     * @throws IllegalArgumentException when the given status is not found.
     */
    List<TaskDto> moveTasks(List<Long> taskIds, long statusId, Identity identity) throws ObjectNotFoundException,
                                                                                  IllegalAccessException;

    /**
     * Removes a user from tasks, all or none: on each task the user is no
     * longer its assignee nor one of its coworkers, the other coworkers stay.
     * A task the user is neither the assignee nor a coworker of is refused, and
     * the change is one transaction, so a task refused after others were written
     * rolls those writes back. The update events are broadcast once the change
     * is committed, when no transaction is active on the caller's thread; called
     * inside one, the change joins it and the events are broadcast before its
     * commit. Each task of a board sends that board's modification event with
     * the board as read during the change, so an edit of the board's name,
     * description, colour, due date, managers or participants committed in the
     * meantime can be undone by the event's listener, as for
     * {@link #updateTask(TaskDto)}.
     *
     * @param taskIds ids of the tasks to remove the user from
     * @param identity the user to remove
     * @return the updated tasks
     * @throws ObjectNotFoundException when a task does not exist or the user
     *           cannot view it.
     * @throws IllegalArgumentException when the user can view a task but is
     *           neither its assignee nor a coworker of it.
     */
    List<TaskDto> unassignTasks(List<Long> taskIds, Identity identity) throws ObjectNotFoundException;

    /**
     * Completes the tasks still open among the given ones, in one transaction
     * and without a trace: {@link TaskUtil#TASK_UPDATED} is not broadcast, so
     * there is no history entry, notification, points or analytics, and no
     * permission is checked. The reindexing of every given task is queued with
     * the change, with the indexing service's own events. It is for data
     * upgrades only; a user's completion goes through
     * {@link #updateTask(TaskDto)}.
     *
     * @param taskIds the ids of the tasks to complete, those of one page
     */
    void markCompletedSilently(List<Long> taskIds);

    void updateTaskOrder(long currentTaskId, Status newStatus, long[] orders);

    /**
     * Remove the task with given <code>taskId</code>
     *
     * @param taskId the given task id.
     * @throws EntityNotFoundException when task is not found.
     */
    void removeTask(long taskId) throws EntityNotFoundException;

    /**
     * Clone the task from a task with given <code>taskId</code>.
     * @param taskId the task Id
     * @return the cloned task.
     * @throws EntityNotFoundException when task is not found.
     */
    TaskDto cloneTask(long taskId) throws EntityNotFoundException;

    /**
     * Return the task with given <code>taskId</code>.
     *
     * @param taskId the task Id
     * @return the given task.
     * @throws EntityNotFoundException when task is not found.
     */
    TaskDto getTask(long taskId) throws EntityNotFoundException;


    List<TaskDto> getWatchedTasks(String user, int limit);

    Long countWatchedTasks(String user);

    List<TaskDto> getAssignedTasks(String user, int limit);

    Long countAssignedTasks(String user);

    List<TaskDto> getCollaboratedTasks(String user, int limit);

    Long countCollaboratedTasks(String user);

    List<TaskDto> findTasksByMemberShips(String user, List<String> memberships, String query, int limit);

    List<TaskDto> findTasks(String user, String query, int limit);


    int countTasks(TaskQuery query) throws Exception;

    public <T> List<T> selectTaskField(TaskQuery query, String fieldName);

    /**
     * Counts the tasks a query selects in each project, each task counted
     * once (EXO-94250).
     *
     * @param query the query, its accessibility condition included
     * @return one count per project holding at least one selected task, in no
     *         particular order; a personal task, in no project, is counted in
     *         none
     */
    List<ProjectTaskCountDto> countTasksByProject(TaskQuery query);

    /**
     * Counts the tasks a query selects in each group of a grouping: a status
     * name, a project's status, an assignee or a label, each task counted once
     * per group (EXO-94360).
     *
     * @param query the query, its accessibility condition included
     * @param grouping what the tasks are counted by
     * @return one count per group holding at least one selected task
     */
    List<TaskGroupCountDto> countTasksByGroup(TaskQuery query, TaskGrouping grouping);

    List<TaskDto> findTasksByLabel(LabelDto label, List<Long> projectIds, String username, OrderBy orderBy, int offset, int limit) throws Exception;

    int countTasksByLabel(LabelDto label, List<Long> projectIds, String username, OrderBy orderBy) throws Exception;

    /**
     * Create a log associated with a task with given <code>taskId</code>.
     *
     * @param taskId     the given task id.
     * @param username   the given username.
     * @param actionName the given action name.
     * @param target     the given target.
     * @return add task log.
     * @throws EntityNotFoundException when task is not found.
     */
    ChangeLogEntry addTaskLog(long taskId, String username, String actionName, String target) throws EntityNotFoundException;


    List<ChangeLogEntry> getTaskLogs(long taskId, int offset, int limit) throws Exception;

    /**
     * Reads one page of a task's change log, newest first, after the last
     * entry already read, for whoever may view the task: entries added while
     * a reader pages are never read twice nor skipped.
     *
     * @param taskId the task id
     * @param beforeTime the date, in milliseconds, of the last entry already
     *          read, or null to read from the newest
     * @param beforeId the id of the last entry already read, required with
     *          beforeTime and refused without it
     * @param limit the maximum number of entries, from 1 to
     *          {@link #MAX_TASK_LOGS_PAGE}
     * @param identity the reader
     * @return the entries older than the last one read, or dated alike with a
     *         lower id, newest first and, on the same date, highest id first;
     *         the undated entries last
     * @throws EntityNotFoundException when the task does not exist
     * @throws IllegalAccessException when the reader may not view the task
     * @throws IllegalArgumentException with the code
     *           {@code task.logs.invalidCursor} when only one of beforeTime and
     *           beforeId is given, {@code task.logs.invalidLimit} when the
     *           limit is out of bounds
     */
    List<ChangeLogEntry> getTaskLogsBefore(long taskId,
                                           Long beforeTime,
                                           Long beforeId,
                                           int limit,
                                           Identity identity) throws EntityNotFoundException, IllegalAccessException;

    /**
     * Narrows a task query with the conditions of a change filter
     * (EXO-91902): the tasks whose status, project, due date, assignee or
     * completion changed since a date, an assignee change counting only on a
     * task created before it; the tasks completed since a date; those
     * assigned to one user; those in one status; the completed tasks left out
     * on demand, unless the completed ones are asked for.
     *
     * @param query the query to narrow, already scoped to what the user can see
     * @param filter the change filter, possibly null
     */
    void addChangeFilter(TaskQuery query, TaskChangeFilter filter);

    /**
     * Builds the query of the tasks a user is assigned to or a coworker of,
     * narrowed by a change filter (EXO-91902).
     *
     * @param username the user
     * @param filter the change filter, possibly null
     * @return the query
     */
    TaskQuery getAssignedTasksQuery(String username, TaskChangeFilter filter);

    /**
     * Rebuilds the changes of a task since a date from its whole change log
     * (EXO-91902), oldest first: its status, project, due date, assignee and
     * completion changes, each with its old and new value when the log tells
     * it. On demand, also its newest change log entries, at most a hundred.
     *
     * @param task the task
     * @param since the earliest date of the changes, included; required
     * @param includeChangeLog whether its newest change log entries come too
     * @return its changes
     * @throws IllegalArgumentException when since is null
     * @throws Exception when its change log can't be read
     */
    TaskChanges getTaskChanges(TaskDto task, Date since, boolean includeChangeLog) throws Exception;

    /**
     * Rebuilds the changes since a date of several tasks, as
     * {@link #getTaskChanges(TaskDto, Date, boolean)} does for one, from a
     * fixed number of queries whatever the number of tasks: their change log
     * entries logged at or after the date, and, for each task, the latest
     * entry before it that tells the status, the project or the assignee the
     * first change since then left.
     *
     * @param tasks the tasks
     * @param since the earliest date of the changes, included; required
     * @return the changes of each task, oldest first, by task id; a task with
     *         none maps to an empty list
     * @throws IllegalArgumentException when since is null
     */
    Map<Long, List<TaskFieldChange>> getTasksChanges(List<TaskDto> tasks, Date since);

    /**
     * Tells when tasks that have not moved since a date entered their
     * column: their latest status or project change before that date, as
     * their change log records it, or their creation when it records none. A
     * copied task, which keeps its source's creation date, entered its column
     * when it was copied.
     * The change log is read in one query whatever the number of tasks.
     * Deleting a column moves its tasks without a change log entry, and an
     * upgrade left some old entries without a date: such a move isn't seen, and
     * the task keeps the date of its move before that, else of its creation.
     *
     * @param tasks tasks {@link TaskQuery#setNotMovedSince(Date)} selected
     *          with that date
     * @param before the date they have not moved since
     * @return the date of each task, by task id; a task with neither a
     *         recorded move nor a creation date is left out
     */
    Map<Long, Date> getStatusEntryDates(List<TaskDto> tasks, Date before);

    //TODO: should use via #findTasks(TaskQuery)?
    TaskDto findTaskByActivityId(String activityId);

    Set<String> getCoworker(long taskId);


    Set<String> getMentionedUsers(long taskId);

    /**
     * Registers a plugin that keeps, for some tasks, the access of a creator
     * who is not a member of the space of the task's project.
     *
     * @param plugin the plugin to register
     */
    void addCreatorAccessPlugin(TaskCreatorAccessPlugin plugin);

    /**
     * Tells whether the creator of a task keeps seeing it and commenting on it
     * from outside the space of its project, as a
     * {@link TaskCreatorAccessPlugin} says. It does not check who the creator
     * is: {@link TaskUtil#hasViewPermission(TaskService, TaskDto, Identity)} is
     * the rule to ask for a person.
     *
     * @param taskId the id of the task
     * @return true when a plugin keeps the creator's access; false when none
     *         does, or when the plugin asked fails
     */
    boolean isCreatorAccessKept(long taskId);

    /**
     * Lists the tasks a user created in projects of spaces they are not a
     * member of, and still sees because a {@link TaskCreatorAccessPlugin} keeps
     * their access. Only the {@value #MAX_KEPT_CREATED_TASKS} most recent tasks
     * the user created outside their spaces are looked at.
     *
     * @param user the user, with their memberships
     * @return the ids of the tasks, empty when there is none
     */
    List<Long> getKeptCreatedTaskIds(Identity user);

    List<TaskDto> getUncompletedTasks(String user, int limit);

    Long countUncompletedTasks(String user);

    List<TaskDto> getIncomingTasks(String user, int offset, int limit) throws Exception;

    int countIncomingTasks(String user) throws Exception;

    List<TaskDto> getOverdueTasks(String user, int limit);

    Long countOverdueTasks(String user);

    Set<String> getWatchersOfTask(TaskDto task);

    void addWatcherToTask(String username, TaskDto task) throws Exception;

    void deleteWatcherOfTask(String username, TaskDto task) throws Exception;

    /**
     * Find tasks assigned to a user using a term to find in title or description
     * of the task
     *
     * @param query term to search in title or description
     * @param offset term to offset results.
     * @param limit term to limit results.
     * @return {@link List} of {@link TaskDto}
     * @throws Exception when therer is an exception on get tasks.
     */
    List<TaskDto> findTasks(TaskQuery query, int offset, int limit) throws Exception;

    /**
     * Count tasks assigned to a user using a search term to find in title or
     * description of the task
     *
     * @param user  username
     * @param query term to search in title or description
     * @return tasks count
     */
    long countTasks(String user, String query, List<String> memberships) throws Exception;

    List<Object[]> countTaskStatusByProject(long projectId);

    /* @deprecated use {@link #filterTasks(TaskListFilter)}, since 7.3, not for removal */
    /**
     * Filters a task list from its criteria given one by one.
     *
     * @deprecated use {@link #filterTasks(TaskListFilter)}, which carries the
     *             same criteria in one object, plus the conditions other
     *             add-ons contribute
     */
    @Deprecated(since = "7.3", forRemoval = false)
    public TasksList filterTasks(String query, long projectId, String keyword, List<Long> labels, TaskUtil.DUE dueDate, Priority priority, List<String> assignees, List<String> coworkers, List<String> watchers, Long labelId, Long statusId, Identity currIdentity, String dueCategory, String space_group_id , TimeZone userTimezone, boolean isShowCompleted, boolean advanceSearch, boolean noProjPermission, boolean noLblPermission, String orderBy, String groupBy, int offset, int limit) throws Exception;

    /**
     * Filters a task list: one of the personal lists or a project's tasks,
     * with the usual criteria and the conditions other add-ons contribute,
     * all combined with AND, grouped, ordered and paginated.
     *
     * @param filter the list, its criteria and its page
     * @return the page of tasks and the number of tasks the criteria match
     * @throws Exception when the tasks cannot be read
     */
    TasksList filterTasks(TaskListFilter filter) throws Exception;
    
    public boolean isExternal(String userId);

    /**
     * Retrieves a paginated list of all task IDs.
     *
     * @param offset the starting position of the first result
     * @param limit  the maximum number of results to retrieve
     * @return a list of task IDs
     */
    public List<Long> getAllIds(int offset, int limit);

    /**
     * Find tasks assigned to a user using a term to find in title or description of
     * the task
     *
     * @param taskFilter the task search filter
     * @return a list of task IDs
     */
    public List<TaskDto> findTasks(TaskSearchFilter taskFilter);

    /**
     * Searches tasks by a keyword for unified search: as
     * {@link #findTasks(TaskSearchFilter)}, plus the tasks other add-ons find
     * for the keyword in their own data (social {@code SearchMatchPlugin}s of
     * the {@code task} content type, merged by social's
     * {@code SearchMatchService}, then the deprecated
     * {@code TaskSearchMatchPlugin}s). Each contributor is asked once, before
     * the search, for at most social's {@code MAX_CONTRIBUTED} results; only
     * ids in canonical numeric form (no sign, no leading zero) are kept. Social
     * caps the merged ids before this filter, so contributor ids that are not
     * task ids count toward that cap: contributors are trusted add-ons that
     * answer task ids. The tasks it names are
     * matched as well as the keyword, inside the same permissions and
     * projects, so a contributed task the user may not see is never returned.
     * The page and its count use the same contributed tasks. A contributor that
     * fails is skipped and the search answers without it.
     *
     * @param filter the search: user, keyword, permissions, sort, offset and
     *          limit
     * @param viewer the user who searches, handed to the contributors
     * @param spaceIds the spaces the search is restricted to, empty for all
     * @param locale the user's language, handed to the contributors
     * @return the page of tasks, their count, and what matched per task id
     */
    TaskKeywordSearchPage searchTasksByKeyword(TaskSearchFilter filter, Identity viewer, List<Long> spaceIds, Locale locale);

    /**
     * Searches the tasks a user can view by a text in their title or
     * description, ignoring case and accents, through the same index and the
     * same permissions as {@link #findTasks(TaskSearchFilter)}: the user and
     * their memberships. The text is reduced to its words, lower-cased letters
     * and digits without accents, and must hold a word with letters, since the
     * index does not search numbers. With a project, only the tasks of that
     * project, which the user must be able to view. The open tasks come first,
     * in the order of relevance; the completed ones are left out unless asked
     * for, and then come after every open one. Each hit is checked again
     * against the task's own view permission and, with a project, against the
     * task's project, so a task the index still lists for a user who lost
     * access to it is never returned. The search reads the
     * {@value #TEXT_SEARCH_WINDOW} most relevant hits at most. The index
     * searches the words with letters only, so a word of the text holding a
     * digit, such as {@code 08} or {@code L5}, is checked on each hit before
     * the limit: every such word must be a whole word of the title, or every
     * one a whole word of the description, a number ignoring its leading zeros
     * ({@code 8} for {@code 08}, never {@code 108}).
     *
     * @param text the text searched: every word in the title, or every word in
     *          the description
     * @param projectId the project, null for every task the user can view
     * @param includeCompleted whether the completed tasks are returned, after
     *          the open ones
     * @param limit the most tasks returned, bounded between 1 and
     *          {@value #TEXT_SEARCH_WINDOW}
     * @param identity the user who searches
     * @return the tasks found, the limit used, and whether more may match
     * @throws ObjectNotFoundException when the project doesn't exist
     * @throws IllegalAccessException when the user can't view the project
     * @throws IllegalArgumentException with the code
     *           {@value #TEXT_SEARCH_NO_WORD} when the text holds no word with
     *           letters
     */
    TaskTextSearchResult searchTasks(String text,
                                     Long projectId,
                                     boolean includeCompleted,
                                     int limit,
                                     Identity identity) throws ObjectNotFoundException, IllegalAccessException;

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
