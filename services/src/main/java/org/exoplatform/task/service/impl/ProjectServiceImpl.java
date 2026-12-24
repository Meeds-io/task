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
package org.exoplatform.task.service.impl;

import org.exoplatform.services.security.Identity;

import java.util.*;

import javax.inject.Inject;
import javax.inject.Singleton;

import org.exoplatform.commons.utils.ListAccess;
import org.exoplatform.services.listener.ListenerService;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.task.dao.DAOHandler;
import org.exoplatform.task.dao.OrderBy;
import org.exoplatform.task.dao.ProjectQuery;
import org.exoplatform.task.dao.TaskQuery;
import org.exoplatform.task.dto.ProjectDto;
import org.exoplatform.task.dto.StatusDto;
import org.exoplatform.task.dto.TaskDto;
import org.exoplatform.task.exception.EntityNotFoundException;
import org.exoplatform.task.service.ProjectPayload;
import org.exoplatform.task.service.ProjectService;
import org.exoplatform.task.service.StatusService;
import org.exoplatform.task.service.TaskService;
import org.exoplatform.task.service.TasksRemovedPayload;
import org.exoplatform.task.storage.ProjectStorage;
import org.exoplatform.task.util.StorageUtil;
import org.exoplatform.task.util.TaskUtil;

import io.meeds.common.ContainerTransactional;

@Singleton
public class ProjectServiceImpl implements ProjectService {

  private static final Log   LOG          = ExoLogger.getExoLogger(ProjectServiceImpl.class);

  public static final String PREFIX_CLONE = "Copy of ";

  @Inject
  private ProjectStorage     projectStorage;


  @Inject
  StatusService              statusService;

  @Inject
  TaskService                taskService;

  @Inject
  DAOHandler                 daoHandler;

  private ListenerService listenerService;

  public ProjectServiceImpl() {
  }

  // For testing purpose only
  public ProjectServiceImpl(StatusService statusService,
                            TaskService taskService,
                            DAOHandler daoHandler,
                            ProjectStorage projectStorage,
                            ListenerService listenerService) {
    this.daoHandler = daoHandler;
    this.statusService = statusService;
    this.taskService = taskService;
    this.projectStorage = projectStorage;
    this.listenerService = listenerService;
  }

  @Override
  public ProjectDto createProject(ProjectDto project) {
    ProjectDto proj = projectStorage.createProject(project);
    return proj;
  }

  @Override
  public ProjectDto createProject(ProjectDto project, long parentId) throws EntityNotFoundException {
    ProjectDto parentProject = projectStorage.getProject(parentId);
    if (parentProject != null) {
      project.setParent(parentProject);
      // If parent, list of members/participators of parents override the list of
      // members/participators in parameter
      project.setParticipator(new HashSet<String>(parentProject.getParticipator()));
      // If parent, list of manager of parents override the list of managers in
      // parameter
      project.setManager(new HashSet<String>(parentProject.getManager()));

      // persist project
      project.setLastModifiedDate(System.currentTimeMillis());
      project = createProject(project);
      // inherit status from parent
      List<StatusDto> prSt = statusService.getStatuses(parentProject.getId());
      for (StatusDto st : prSt) {
        statusService.createStatus(project, st.getName());
      }
      return project;
    } else {
      LOG.info("Can not find project for parent with ID: " + parentId);
      throw new EntityNotFoundException(parentId, ProjectDto.class);
    }
  }

  @Override
  @ContainerTransactional(atomic = true)
  public ProjectDto updateProject(ProjectDto proj) {
    ProjectDto before = getProjectBeforeMembersChange(proj);
    proj.setLastModifiedDate(System.currentTimeMillis());
    ProjectDto after = projectStorage.updateProject(proj);
    broadcastMembersUpdated(before);
    return after;
  }

  @Override
  @ContainerTransactional(atomic = true)
  public void updateProjectNoReturn(ProjectDto proj) {
    ProjectDto before = getProjectBeforeMembersChange(proj);
    proj.setLastModifiedDate(System.currentTimeMillis());
    projectStorage.updateProjectNoReturn(proj);
    broadcastMembersUpdated(before);
  }

  /**
   * Reads the stored project an update is about to change, when that update
   * changes its managers or its participants.
   *
   * @param project the project as the update will store it
   * @return the project as stored now, or null when its managers and
   *         participants stay the same or when it is not stored
   */
  private ProjectDto getProjectBeforeMembersChange(ProjectDto project) {
    long projectId = project.getId();
    if (isSameNames(projectStorage.getManager(projectId), project.getManager())
        && isSameNames(projectStorage.getParticipator(projectId), project.getParticipator())) {
      return null;
    }
    return getStoredProject(projectId);
  }

  /**
   * Compares two sets of managers or participants, an absent one being empty.
   *
   * @param stored the stored entries
   * @param updated the entries of the update
   * @return true when both name the same entries
   */
  private boolean isSameNames(Set<String> stored, Set<String> updated) {
    return (stored == null ? Set.of() : stored).equals(updated == null ? Set.of() : updated);
  }

  /**
   * Broadcasts {@link TaskUtil#PROJECT_MEMBERS_UPDATED} once the change is
   * written, inside its transaction.
   *
   * @param before the project before the change, or null when its managers and
   *          participants did not change
   */
  private void broadcastMembersUpdated(ProjectDto before) {
    if (before != null) {
      TaskUtil.broadcastEvent(listenerService,
                              TaskUtil.PROJECT_MEMBERS_UPDATED,
                              null,
                              new ProjectPayload(before, getStoredProject(before.getId())));
    }
  }

  /**
   * Reads a project in the transaction of its update.
   *
   * @param projectId the project id
   * @return the stored project, or null when there is none
   */
  private ProjectDto getStoredProject(long projectId) {
    try {
      return projectStorage.getProject(projectId);
    } catch (EntityNotFoundException _) {
      return null;
    }
  }

  /**
   * Removes a project, and its descendants when <code>deleteChild</code> is
   * true, then broadcasts {@link TaskUtil#TASKS_REMOVED} with what was deleted,
   * even when the removal failed midway: the tasks already deleted are gone for
   * good. After a failure the event names only those tasks and no project.
   *
   * @param id the project id
   * @param deleteChild true to delete the descendants too
   * @throws EntityNotFoundException when the project does not exist
   */
  @Override
  public void removeProject(long id, boolean deleteChild) throws EntityNotFoundException {
    ProjectDto project = getProject(id);
    if (project == null)
      throw new EntityNotFoundException(id, ProjectDto.class);
    List<Long> removedTaskIds = new ArrayList<>();
    List<Long> removedProjectIds = new ArrayList<>();
    try {
      projectStorage.removeProject(id, deleteChild, removedTaskIds::add, removedProjectIds::add);
    } finally {
      if (!removedTaskIds.isEmpty() || !removedProjectIds.isEmpty()) {
        TaskUtil.broadcastEvent(listenerService,
                                TaskUtil.TASKS_REMOVED,
                                id,
                                new TasksRemovedPayload(removedProjectIds, removedTaskIds));
      }
    }
  }

  @Override
  public ProjectDto cloneProject(long id, boolean cloneTask) throws Exception {

    ProjectDto project = getProject(id); // Can throw ProjectNotFoundException

    ProjectDto newProject = project.clone(cloneTask);
    Set<String> managers = getManager(id);
    if (managers != null && !managers.isEmpty()) {
      newProject.setManager(managers);
    }
    Set<String> participators = getParticipator(id);
    if (participators != null && !participators.isEmpty()) {
      newProject.setParticipator(participators);
    }
    newProject.setId(0);
    newProject.setName(PREFIX_CLONE + newProject.getName());
    newProject = createProject(newProject);
    // . Get all Status of project
    List<StatusDto> statuses = statusService.getStatuses(id);
    ListAccess<TaskDto> tasks;
    TaskQuery taskQuery;
    if (statuses != null) {
      for (StatusDto st : statuses) {
        StatusDto s = statusService.createStatus(newProject, st.getName());
        if (cloneTask) {
          taskQuery = new TaskQuery();
          taskQuery.setStatus(StorageUtil.getStatusEntityById(st.getId()));
          for (TaskDto t : taskService.findTasks(taskQuery, 0, -1)) {
            TaskDto newTask = t.clone();
            newTask.setId(0);
            newTask.setStatus(s);
            newTask.setCoworker(taskService.getCoworker(t.getId()));
            newTask.setTitle(PREFIX_CLONE + newTask.getTitle());
            taskService.createTask(newTask);
          }

        }
      }
    }

    return newProject;

  }

  @Override
  public List<ProjectDto> getProjects(Collection<Long> projectIds) {
    return projectStorage.getProjects(projectIds);
  }

  @Override
  public ProjectDto getProject(Long id) throws EntityNotFoundException {

    ProjectDto project = projectStorage.getProject(id);
    if (project == null)
      throw new EntityNotFoundException(id, ProjectDto.class);

    return project;

  }

  @Override
  public List<ProjectDto> getSubProjects(long parentId, int offset, int limit) {
    try {
      return projectStorage.getSubProjects(parentId, offset, limit);
    } catch (Exception ex) {
      return new ArrayList<ProjectDto>();
    }
  }

  @Override
  public List<ProjectDto> findProjects(ProjectQuery query, int offset, int limit) {
    return projectStorage.findProjects(query, offset, limit);
  }

  @Override
  public int countProjects(ProjectQuery query){
    return projectStorage.countProjects(query);
  }

  @Override
  public Map<Long, Set<String>> getManagersOfProjectsNamingUser(String userName, boolean managerOnly) {
    return projectStorage.getManagersOfProjectsNamingUser(userName, managerOnly);
  }

  @Override
  public List<ProjectDto> findProjects(List<String> memberships, String keyword, OrderBy order, int offset, int limit) {
    return projectStorage.findProjects(memberships, keyword, order, offset, limit);
  }

  @Override
  public List<ProjectDto> findCollaboratedProjects(Identity user, String keyword, int offset, int limit) {
    return projectStorage.findCollaboratedProjects(user,keyword, offset, limit);
  }

  @Override
  public List<ProjectDto> findNotEmptyProjects(List<String> memberships, String keyword, int offset, int limit)  {
    return projectStorage.findNotEmptyProjects(memberships,keyword, offset, limit);
  }

  @Override
  public List<ProjectDto> findNotEmptyProjects(List<String> memberships,
                                               List<Long> projectIds,
                                               String keyword,
                                               int offset,
                                               int limit) {
    return projectStorage.findNotEmptyProjects(memberships, projectIds, keyword, offset, limit);
  }

  @Override
  public int countCollaboratedProjects(Identity user, String keyword) {
    return projectStorage.countCollaboratedProjects(user,keyword);
  }

  @Override
  public int countNotEmptyProjects(List<String> memberships, String keyword)  {
    return projectStorage.countNotEmptyProjects(memberships,keyword);
  }

  @Override
  public int countNotEmptyProjects(List<String> memberships, List<Long> projectIds, String keyword) {
    return projectStorage.countNotEmptyProjects(memberships, projectIds, keyword);
  }

  @Override
  public int countProjects(List<String> memberships, String keyword) {
    return projectStorage.countProjects(memberships, keyword);
  }

  @Override
  public Set<String> getManager(long projectId) {
    return projectStorage.getManager(projectId);
  }

  @Override
  public Set<String> getParticipator(long projectId) {
    return projectStorage.getParticipator(projectId);
  }

}
