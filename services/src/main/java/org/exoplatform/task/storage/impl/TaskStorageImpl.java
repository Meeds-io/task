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
package org.exoplatform.task.storage.impl;

import io.meeds.task.search.TaskSearchConnector;

import lombok.SneakyThrows;

import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.exoplatform.commons.utils.ListAccess;
import org.exoplatform.container.component.RequestLifeCycle;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.security.Identity;
import org.exoplatform.task.dao.DAOHandler;
import org.exoplatform.task.dao.OrderBy;
import org.exoplatform.task.dao.TaskGrouping;
import org.exoplatform.task.dao.TaskQuery;
import org.exoplatform.task.domain.ChangeLog;
import org.exoplatform.task.domain.Comment;
import org.exoplatform.task.domain.LabelTaskMapping;
import org.exoplatform.task.domain.Status;
import org.exoplatform.task.domain.Task;
import org.exoplatform.task.dto.ChangeLogEntry;
import org.exoplatform.task.dto.LabelDto;
import org.exoplatform.task.dto.ProjectTaskCountDto;
import org.exoplatform.task.dto.TaskGroupCountDto;
import org.exoplatform.task.dto.TaskDto;
import org.exoplatform.task.exception.EntityNotFoundException;
import org.exoplatform.task.model.TaskSearchFilter;
import org.exoplatform.task.service.StatusService;
import org.exoplatform.task.service.UserService;
import org.exoplatform.task.storage.ProjectStorage;
import org.exoplatform.task.storage.StatusStorage;
import org.exoplatform.task.storage.TaskStorage;
import org.exoplatform.task.util.StorageUtil;

import javax.inject.Inject;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class TaskStorageImpl implements TaskStorage {

    private static final Log LOG = ExoLogger.getExoLogger(TaskStorageImpl.class);

    private static final Pattern pattern = Pattern.compile("@([^\\s]+)|@([^\\s]+)$");


    @Inject
    private final DAOHandler        daoHandler;

    @Inject
    private final UserService       userService;

    @Inject
    private final ProjectStorage    projectStorage;

    @Inject
    private final TaskSearchConnector taskSearchConnector;

    public TaskStorageImpl(DAOHandler daoHandler,
                           UserService userService,
                           ProjectStorage projectStorage,
                           TaskSearchConnector taskSearchConnector) {
      this.daoHandler = daoHandler;
      this.userService = userService;
      this.projectStorage = projectStorage;
      this.taskSearchConnector = taskSearchConnector;
    }

    @Override
    public TaskDto getTaskById(long id) {
        return StorageUtil.taskToDto(daoHandler.getTaskHandler().find(id),projectStorage);
    }

    @Override
    public TaskDto createTask(TaskDto task) {
        return StorageUtil.taskToDto(daoHandler.getTaskHandler().create(StorageUtil.taskToEntity(task)),projectStorage);
    }

    @Override
    public TaskDto update(TaskDto task) {
        return StorageUtil.taskToDto(daoHandler.getTaskHandler().update(StorageUtil.taskToEntity(task)),projectStorage);
    }

    @Override
    @SneakyThrows
    public void delete(TaskDto task) {
      long taskId = task.getId();
      ListAccess<LabelTaskMapping> labels = daoHandler.getLabelTaskMappingHandler().findLabelMappings(taskId);
      int labelsSize = labels == null ? 0 : labels.getSize();
      if (labelsSize > 0) {
        daoHandler.getLabelTaskMappingHandler().deleteAll(Arrays.asList(labels.load(0, labelsSize)));
      }
      ListAccess<Comment> comments = daoHandler.getCommentHandler().findComments(taskId);
      int commentsSize = comments == null ? 0 : comments.getSize();
      if (commentsSize > 0) {
        daoHandler.getCommentHandler().deleteAll(Arrays.asList(comments.load(0, commentsSize)));
      }
      ListAccess<ChangeLog> logs = daoHandler.getTaskLogHandler().findTaskLogs(taskId);
      int logsSize = logs == null ? 0 : logs.getSize();
      if (logsSize > 0) {
        daoHandler.getTaskLogHandler().deleteAll(Arrays.asList(logs.load(0, logsSize)));
      }
      RequestLifeCycle.restartTransaction();
      Task taskEntity = daoHandler.getTaskHandler().find(taskId);
      daoHandler.getTaskHandler().delete(taskEntity);
    }

    @Override
    public List<TaskDto> findTasksByLabel(LabelDto label, List<Long> projectIds, String username, OrderBy orderBy, int offset, int limit) throws Exception {
        List<Task> taskEntities = Arrays.asList(daoHandler.getTaskHandler().findTasksByLabel(label.getId(), projectIds, username, orderBy).load(offset, limit));
        return StorageUtil.tasksToDtos(taskEntities, projectStorage);
    }

    @Override
    public int countTasksByLabel(LabelDto label, List<Long> projectIds, String username, OrderBy orderBy) throws Exception {
        return daoHandler.getTaskHandler().findTasksByLabel(label.getId(), projectIds, username, orderBy).getSize();
    }

    @Override
    public List<TaskDto> findByUser(String user) {
        List<String> memberships = new ArrayList<String>();
        memberships.add(user);
        List<Task> taskEntities = daoHandler.getTaskHandler().findAllByMembership(user, memberships);
        return StorageUtil.tasksToDtos(taskEntities, projectStorage);
    }

    @Override
    public List<TaskDto> findTasks(TaskQuery query, int offset, int limit) throws Exception {
      List<Task> taskEntities = Arrays.asList(daoHandler.getTaskHandler().findTasks(query).load(offset, limit));
      return StorageUtil.tasksToDtos(taskEntities, projectStorage);
    }

    @Override
    @SneakyThrows
    public List<TaskDto> findLastUpdatedTasks(TaskQuery query, int offset, int limit) {
      List<Task> taskEntities = Arrays.asList(daoHandler.getTaskHandler().findLastUpdatedTasks(query).load(offset, limit));
      return StorageUtil.tasksToDtos(taskEntities, projectStorage);
    }

    public int countTasks(TaskQuery query) throws Exception {
        return daoHandler.getTaskHandler().findTasks(query).getSize();
    }

    @Override
    public <T> List<T> selectTaskField(TaskQuery query, String fieldName) {
        return daoHandler.getTaskHandler().selectTaskField(query, fieldName);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ProjectTaskCountDto> countTasksByProject(TaskQuery query) {
        return daoHandler.getTaskHandler().countTasksByProject(query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<TaskGroupCountDto> countTasksByGroup(TaskQuery query, TaskGrouping grouping) {
        return daoHandler.getTaskHandler().countTasksByGroup(query, grouping);
    }

    @Override
    public TaskDto findTaskByActivityId(String activityId) {
        return StorageUtil.taskToDto(daoHandler.getTaskHandler().findTaskByActivityId(activityId),projectStorage);
    }

    @Override
    public void updateStatus(Status stOld, Status stNew) {
        daoHandler.getTaskHandler().updateStatus(stOld, stNew);
    }

    @Override
    public void markCompleted(Collection<Long> taskIds) {
        daoHandler.getTaskHandler().markCompleted(taskIds);
    }

    @Override
    public void updateTaskOrder(long currentTaskId, Status newStatus, long[] orders) {
        daoHandler.getTaskHandler().updateTaskOrder(currentTaskId, newStatus, orders);
    }

    @Override
    public Set<String> getCoworker(long taskid) {
        return daoHandler.getTaskHandler().getCoworker(taskid);
    }

    @Override
    public TaskDto getTaskWithCoworkers(long id) {
        return StorageUtil.taskToDto(daoHandler.getTaskHandler().getTaskWithCoworkers(id),projectStorage);
    }

    @Override
    public List<TaskDto> getUncompletedTasks(String user, int limit) {
        List<Task> taskEntities = daoHandler.getTaskHandler().getUncompletedTasks(user, limit);
        return StorageUtil.tasksToDtos(taskEntities, projectStorage);
    }

    @Override
    public Long countUncompletedTasks(String user) {
        return daoHandler.getTaskHandler().countUncompletedTasks(user);
    }

    @Override
    public List<TaskDto> getAssignedTasks(String user, int limit) {
        List<Task> taskEntities = daoHandler.getTaskHandler().getAssignedTasks(user, limit);
        return StorageUtil.tasksToDtos(taskEntities, projectStorage);
    }

    @Override
    public Long countAssignedTasks(String user) {
        return daoHandler.getTaskHandler().countAssignedTasks(user);
    }


    @Override
    public List<TaskDto> getWatchedTasks(String user, int limit) {
        List<Task> taskEntities = daoHandler.getTaskHandler().getWatchedTasks(user, limit);
        return StorageUtil.tasksToDtos(taskEntities, projectStorage);
    }

    @Override
    public Long countWatchedTasks(String user) {
        return daoHandler.getTaskHandler().countWatchedTasks(user);
    }


    @Override
    public List<TaskDto> getCollaboratedTasks(String user, int limit) {
        List<Task> taskEntities = daoHandler.getTaskHandler().getCollaboratedTasks(user, limit);
        return StorageUtil.tasksToDtos(taskEntities, projectStorage);
    }


    @Override
    public Long countCollaboratedTasks(String user) {
        return daoHandler.getTaskHandler().countCollaboratedTasks(user);
    }


    @Override
    public List<TaskDto> getIncomingTasks(String user, int offset, int limit) throws Exception {
        List<Task> taskEntities = Arrays.asList(daoHandler.getTaskHandler().getIncomingTasks(user).load(offset, limit));
        return StorageUtil.tasksToDtos(taskEntities, projectStorage);
    }

    @Override
    public int countIncomingTasks(String user) throws Exception {
        return daoHandler.getTaskHandler().getIncomingTasks(user).getSize();
    }

    @Override
    public List<TaskDto> getOverdueTasks(String user, int limit) {
        List<Task> taskEntities = daoHandler.getTaskHandler().getOverdueTasks(user, limit);
        return StorageUtil.tasksToDtos(taskEntities, projectStorage);
    }

    @Override
    public Long countOverdueTasks(String user) {
        return daoHandler.getTaskHandler().countOverdueTasks(user);
    }

    @Override
    public void addWatcherToTask(String username, TaskDto task) {
        Set<String> watchers = getWatchersOfTask(task);
        if (watchers != null && !watchers.contains(username)) {
            watchers.add(username);
            task.setWatcher(watchers);
            daoHandler.getTaskHandler().update(StorageUtil.taskToEntity(task));
        }
    }

    @Override
    public void deleteWatcherOfTask(String username, TaskDto task) throws Exception {
        Set<String> watchers = getWatchersOfTask(task);
        if (watchers != null && watchers.contains(username)) {
            watchers.remove(username);
            task.setWatcher(watchers);
            daoHandler.getTaskHandler().update(StorageUtil.taskToEntity(task));
        } else {
            throw new Exception("Cannot remove watcher " + username + "of task because watcher does not exist.");
        }
    }

    @Override
    public Set<String> getWatchersOfTask(TaskDto task) {
        return daoHandler.getTaskHandler().getWatchersOfTask(StorageUtil.taskToEntity(task));
    }

    /**
     * Find tasks assigned to a user using a term to find in title or description
     * of the task
     *
     * @param user  username
     * @param query term to search in title or description
     * @param limit term to limit results.
     * @return {@link List} of {@link Task}
     */
    @Override
    public List<TaskDto> findTasks(String user, List<String> memberships, String query, int limit) {
      if (StringUtils.isNotBlank(query)) {
        TaskSearchFilter filter = new TaskSearchFilter();
        filter.setTerm(query);
        filter.setLimit(limit);
        filter.setPermissions(CollectionUtils.isNotEmpty(memberships) ? memberships : Arrays.asList(user));
        List<Long> taskIds = taskSearchConnector.search(filter);
        return getTasksByIds(taskIds);
      } else {
        List<Task> taskEntities = daoHandler.getTaskHandler().findTasks(user, memberships, limit);
        return StorageUtil.tasksToDtos(taskEntities, projectStorage);
      }
    }

    /**
     * Count tasks assigned to a user using a search term to find in title or
     * description of the task
     *
     * @param user  username
     * @param query term to search in title or description
     * @return tasks count
     */
    @Override
    public long countTasks(String user, String query, List<String> memberships) {
      if (StringUtils.isNotBlank(query)) {
        TaskSearchFilter filter = new TaskSearchFilter();
        filter.setTerm(query);
        filter.setLimit(0);
        if (CollectionUtils.isEmpty(memberships)) {
            memberships = Arrays.asList(user);
        }
        filter.setPermissions(memberships);
        return taskSearchConnector.count(filter);
      } else {
        return daoHandler.getTaskHandler().countTasks(user);
      }
    }

    @Override
    public ChangeLogEntry addTaskLog(ChangeLogEntry changeLogEntry) throws EntityNotFoundException {
        return StorageUtil.changeLogToDto(daoHandler.getTaskLogHandler().create(StorageUtil.changeLogToEntity(changeLogEntry,userService)),userService);
    }

    @Override
    public List<ChangeLogEntry> getTaskLogs(long taskId, int offset, int limit) throws Exception {
        return Arrays.asList(daoHandler.getTaskLogHandler().findTaskLogs(taskId).load(offset, limit))
                .stream()
                .map((ChangeLog changeLog) -> StorageUtil.changeLogToDto(changeLog,userService))
                .collect(Collectors.toList());

    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ChangeLogEntry> getTaskLogsBefore(long taskId, Long beforeTime, Long beforeId, int limit) {
        return daoHandler.getTaskLogHandler()
                         .findTaskLogsBefore(taskId, beforeTime == null ? null : new Date(beforeTime), beforeId, limit)
                         .stream()
                         .map(changeLog -> StorageUtil.changeLogToDto(changeLog, userService))
                         .toList();
    }

    @Override
    public List<ChangeLogEntry> getTaskLogsSince(Collection<Long> taskIds, Date since) {
        return daoHandler.getTaskLogHandler()
                         .findTaskLogsSince(taskIds, since)
                         .stream()
                         .map(changeLog -> StorageUtil.changeLogToDto(changeLog, userService))
                         .toList();
    }

    @Override
    public List<ChangeLogEntry> getLatestTaskLogsBefore(Collection<Long> taskIds, Date before, Collection<String> actionNames) {
        return daoHandler.getTaskLogHandler()
                         .findLatestTaskLogsBefore(taskIds, before, actionNames)
                         .stream()
                         .map(changeLog -> StorageUtil.changeLogToDto(changeLog, userService))
                         .toList();
    }

    @Override
    public List<Object[]> countTaskStatusByProject(long projectId) {
        return daoHandler.getTaskHandler().countTaskStatusByProject(projectId);
    }

    @Override
    public List<Long> getAllIds(int offset, int limit) {
      return daoHandler.getTaskHandler().getAllIds(offset, limit);
    }

    @Override
    public List<Long> findCoworkerTaskIds(String username, boolean openOnly, int limit) {
      return daoHandler.getTaskHandler().findCoworkerTaskIds(username, openOnly, limit);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Long> findCreatedTaskIdsOutsideSpaces(Identity user, int limit) {
      return daoHandler.getTaskHandler().findCreatedTaskIdsOutsideSpaces(user, limit);
    }

    @Override
    public List<TaskDto> findTasks(TaskSearchFilter filter) {
      if (StringUtils.isNotBlank(filter.getTerm())) {
        if (CollectionUtils.isEmpty(filter.getPermissions())) {
          filter.setPermissions(Arrays.asList(filter.getUserId()));
        }
        List<Long> taskIds = taskSearchConnector.search(filter);
        return getTasksByIds(taskIds);
      } else {
        List<Task> taskEntities = daoHandler.getTaskHandler()
                                            .findTasks(filter.getUserId(), filter.getPermissions(), filter.getLimit());
        return StorageUtil.tasksToDtos(taskEntities, projectStorage);
      }
    }

    /**
     * The tasks of the identifiers, in their order; those that no longer exist
     * are left out.
     */
    private List<TaskDto> getTasksByIds(List<Long> taskIds) {
      if (taskIds.isEmpty()) {
        return new ArrayList<>();
      }
      Map<Long, Task> tasks = daoHandler.getTaskHandler()
                                        .findTasksByIds(taskIds)
                                        .stream()
                                        .collect(Collectors.toMap(Task::getId, Function.identity()));
      return StorageUtil.tasksToDtos(taskIds.stream().map(tasks::get).filter(Objects::nonNull).toList(), projectStorage);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public long countTasks(TaskSearchFilter filter) {
      if (CollectionUtils.isEmpty(filter.getPermissions())) {
        filter.setPermissions(Arrays.asList(filter.getUserId()));
      }
      return taskSearchConnector.count(filter);
    }

}
