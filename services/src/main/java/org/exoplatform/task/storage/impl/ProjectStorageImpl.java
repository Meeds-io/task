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

import org.exoplatform.services.security.Identity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.LongConsumer;
import java.util.stream.Collectors;

import javax.inject.Inject;

import org.apache.commons.collections4.CollectionUtils;

import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.task.dao.DAOHandler;
import org.exoplatform.task.dao.OrderBy;
import org.exoplatform.task.dao.ProjectQuery;
import org.exoplatform.task.dao.TaskQuery;
import org.exoplatform.task.domain.Project;
import org.exoplatform.task.domain.Status;
import org.exoplatform.task.dto.ProjectDto;
import org.exoplatform.task.exception.EntityNotFoundException;
import org.exoplatform.task.storage.ProjectStorage;
import org.exoplatform.task.storage.StatusStorage;
import org.exoplatform.task.util.ListUtil;
import org.exoplatform.task.util.StorageUtil;

import lombok.SneakyThrows;

public class ProjectStorageImpl implements ProjectStorage {

    @Inject
    private final DAOHandler daoHandler;



    public ProjectStorageImpl(DAOHandler daoHandler) {
        this.daoHandler = daoHandler;
    }

    @Override
    public ProjectDto getProject(Long projectId) throws EntityNotFoundException {
        return StorageUtil.projectToDto(daoHandler.getProjectHandler().find(projectId),this);
    }

    @Override
    public List<ProjectDto> getProjects(Collection<Long> projectIds) {
        return daoHandler.getProjectHandler()
                         .findByIdsWithMembers(projectIds)
                         .stream()
                         .map(ProjectStorageImpl::toDtoWithMembers)
                         .toList();
    }

    /**
     * Maps a project read with its managers and participants, reading nothing
     * more.
     *
     * @param project the project, both sets loaded, or null when the session
     *          holds the project as it was created without them
     * @return the project with copies of both sets, empty for a null one
     */
    private static ProjectDto toDtoWithMembers(Project project) {
        ProjectDto projectDto = Objects.requireNonNull(StorageUtil.projectToDto(project));
        projectDto.setManager(new HashSet<>(CollectionUtils.emptyIfNull(project.getManager())));
        projectDto.setParticipator(new HashSet<>(CollectionUtils.emptyIfNull(project.getParticipator())));
        return projectDto;
    }

    @Override
    public Set<String> getManager(long projectId) {
        ProjectQuery query = new ProjectQuery();
        query.setId(projectId);
        List<String> manager = daoHandler.getProjectHandler().selectProjectField(query, "manager");
        return new HashSet<>(manager);
    }

    @Override
    public Set<String> getParticipator(long projectId) {
        ProjectQuery query = new ProjectQuery();
        query.setId(projectId);
        List<String> manager = daoHandler.getProjectHandler().selectProjectField(query, "participator");
        return new HashSet<>(manager);
    }

    @Override
    public ProjectDto createProject(ProjectDto project) {
        return StorageUtil.projectToDto(daoHandler.getProjectHandler().create(StorageUtil.projectToEntity(project)),this);
    }

    @Override
    public ProjectDto createProject(ProjectDto project, long parentId) throws EntityNotFoundException {
        return null;
    }

    @Override
    public ProjectDto updateProject(ProjectDto project) {
        return StorageUtil.projectToDto(daoHandler.getProjectHandler().update(StorageUtil.projectToEntity(project)),this);
    }

    @Override
    public void updateProjectNoReturn(ProjectDto project) {
        daoHandler.getProjectHandler().update(StorageUtil.projectToEntity(project));
    }

    @Override
    public void updateProjectLastModifiedDate(long projectId, long lastModifiedDate) {
        daoHandler.getProjectHandler().updateLastModifiedDate(projectId, lastModifiedDate);
    }

    @Override
    public void removeProject(long projectId, boolean deleteChild) throws EntityNotFoundException {
        removeProject(projectId, deleteChild, taskId -> {
        }, removedProjectId -> {
        });
    }

    @Override
    public void removeProject(long projectId,
                              boolean deleteChild,
                              LongConsumer onTaskRemoved,
                              LongConsumer onProjectRemoved) throws EntityNotFoundException {
        ProjectDto project = getProject(projectId);
        if (project == null) throw new EntityNotFoundException(projectId, Project.class);
        List<Status> statuses = daoHandler.getStatusHandler().getStatuses(projectId);
        if (CollectionUtils.isNotEmpty(statuses)) {
          statuses.forEach(status -> removeStatus(status, onTaskRemoved));
        }
        List<Long> removedProjectIds = new ArrayList<>();
        removedProjectIds.add(projectId);
        List<Long> descendantTaskIds = new ArrayList<>();
        if (deleteChild) {
          List<Long> descendantIds = getDescendantIds(projectId);
          if (!descendantIds.isEmpty()) {
            removedProjectIds.addAll(descendantIds);
            TaskQuery descendantTasks = new TaskQuery();
            descendantTasks.setProjectIds(descendantIds);
            descendantTaskIds.addAll(daoHandler.getTaskHandler().<Long> selectTaskField(descendantTasks, "id"));
          }
        }
        daoHandler.getProjectHandler().removeProject(projectId, deleteChild);
        descendantTaskIds.forEach(onTaskRemoved::accept);
        removedProjectIds.forEach(onProjectRemoved::accept);
    }

    @Override
    public List<ProjectDto> getSubProjects(long parentId, int offset, int limit) throws Exception {
        ProjectDto parent = getProject(parentId);
        return parent == null ? new ArrayList<>() :
                              Arrays.asList(daoHandler.getProjectHandler()
                                                      .findSubProjects(StorageUtil.getProjectEntityById(parent.getId()))
                                                      .load(offset, limit))
                                    .stream()
                                    .map((Project project) -> StorageUtil.projectToDto(project, this))
                                    .toList();
    }

    @Override
    public List<ProjectDto> findProjects(ProjectQuery query, int offset, int limit) {
        try {
            return Arrays.asList(daoHandler.getProjectHandler().findProjects(query).load(offset, limit)).stream().map((Project project) -> StorageUtil.projectToDto(project,this)).collect(Collectors.toList());
        } catch (Exception e) {
            return new ArrayList<>();
        }

    }

    @Override
    public Map<Long, Set<String>> getManagersOfProjectsNamingUser(String userName, boolean managerOnly) {
        try {
            return daoHandler.getProjectHandler().findManagersOfProjectsNamingUser(userName, managerOnly);
        } catch (RuntimeException e) {
            throw new IllegalStateException("The projects of the user can't be read", e);
        }
    }

    @Override
    public int countProjects(ProjectQuery query) {
        try {
            return daoHandler.getProjectHandler().findProjects(query).getSize();
        } catch (Exception e) {
            return 0;
        }

    }

    @Override
    public List<ProjectDto> findProjects(List<String> memberships, String keyword, OrderBy order, int offset, int limit) {
        try {
            return Arrays.asList(daoHandler.getProjectHandler().findAllByMembershipsAndKeyword(memberships, keyword, order).load(offset, limit)).stream().map((Project project) -> StorageUtil.projectToDto(project,this)).collect(Collectors.toList());
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    @Override
    public List<ProjectDto> findCollaboratedProjects(Identity user, String keyword,int offset ,int limit){
        try {
            return daoHandler.getProjectHandler().findCollaboratedProjects(user,keyword,offset, limit).stream().map((Project project) -> StorageUtil.projectToDto(project,this)).toList();
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    @Override
    public List<ProjectDto> findNotEmptyProjects(List<String> memberships, String keyword,int offset ,int limit) {
        return findNotEmptyProjects(memberships, Collections.emptyList(), keyword, offset, limit);
    }

    @Override
    public List<ProjectDto> findNotEmptyProjects(List<String> memberships,
                                                 List<Long> projectIds,
                                                 String keyword,
                                                 int offset,
                                                 int limit) {
        try {
            return daoHandler.getProjectHandler().findNotEmptyProjects(memberships, projectIds, keyword, offset, limit).stream().map((Project project) -> StorageUtil.projectToDto(project,this)).collect(Collectors.toList());
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    @Override
    public int countCollaboratedProjects(Identity user, String keyword){
        try {
            return daoHandler.getProjectHandler().countCollaboratedProjects(user,keyword);
        } catch (Exception e) {
            return 0;
        }
    }

    @Override
    public int countNotEmptyProjects(List<String> memberships, String keyword) {
        return countNotEmptyProjects(memberships, Collections.emptyList(), keyword);
    }

    @Override
    public int countNotEmptyProjects(List<String> memberships, List<Long> projectIds, String keyword) {
        try {
            return daoHandler.getProjectHandler().countNotEmptyProjects(memberships, projectIds, keyword);
        } catch (Exception e) {
            return 0;
        }
    }

    @Override
    public int countProjects(List<String> memberships, String keyword) {
        try {
            return daoHandler.getProjectHandler().findAllByMembershipsAndKeyword(memberships, keyword,null).getSize();
        } catch (Exception e) {
            return 0;
        }

    }

    @Override
    public Map<Long, Set<String>> getManagers(Collection<Long> projectIds) {
        return daoHandler.getProjectHandler().findManagers(projectIds);
    }

    @Override
    public Map<Long, Set<String>> getParticipators(Collection<Long> projectIds) {
        return daoHandler.getProjectHandler().findParticipators(projectIds);
    }

    /**
     * Removes a status of a removed project with its tasks.
     *
     * @param status the status
     * @param onTaskRemoved called with the id of each deleted task, once its
     *          deletion has returned
     */
    @SneakyThrows
    private void removeStatus(Status status, LongConsumer onTaskRemoved) {
      StatusStorage statusStorage = ExoContainerContext.getService(StatusStorage.class);
      statusStorage.removeStatus(status.getId(), true, onTaskRemoved);
    }

    /**
     * Collects the ids of every descendant of a project, children first.
     *
     * @param projectId the project id
     * @return the descendants' ids, empty when the project has no child
     */
    private List<Long> getDescendantIds(long projectId) {
      List<Long> descendantIds = new ArrayList<>();
      Project project = daoHandler.getProjectHandler().find(projectId);
      Project[] children = project == null ? new Project[0]
                                           : ListUtil.load(daoHandler.getProjectHandler().findSubProjects(project), 0, -1);
      for (Project child : children) {
        descendantIds.add(child.getId());
        descendantIds.addAll(getDescendantIds(child.getId()));
      }
      return descendantIds;
    }
}
