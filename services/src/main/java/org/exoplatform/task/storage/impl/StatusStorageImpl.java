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

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import javax.inject.Inject;

import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.task.dao.DAOHandler;
import org.exoplatform.task.dao.StatusHandler;
import org.exoplatform.task.domain.Project;
import org.exoplatform.task.domain.Status;
import org.exoplatform.task.domain.Task;
import org.exoplatform.task.dto.ProjectDto;
import org.exoplatform.task.dto.StatusDto;
import org.exoplatform.task.exception.EntityNotFoundException;
import org.exoplatform.task.exception.NotAllowedOperationOnEntityException;
import org.exoplatform.task.storage.ProjectStorage;
import org.exoplatform.task.storage.StatusStorage;
import org.exoplatform.task.storage.TaskStorage;
import org.exoplatform.task.util.StorageUtil;

import jakarta.persistence.NonUniqueResultException;

public class StatusStorageImpl implements StatusStorage {

  private static final Log     LOG     = ExoLogger.getExoLogger(StatusStorageImpl.class);

  @Inject
  private final DAOHandler     daoHandler;

  @Inject
  private final ProjectStorage projectStorage;

  private final TaskStorage    taskStorage;

  public StatusStorageImpl(DAOHandler daoHandler,
                           TaskStorage taskStorage,
                           ProjectStorage projectStorage) {
    this.daoHandler = daoHandler;
    this.projectStorage = projectStorage;
    this.taskStorage = taskStorage;
  }

  @Override
  public StatusDto getStatus(long statusId) {
    return StorageUtil.statusToDTO(daoHandler.getStatusHandler().find(statusId),projectStorage);
  }

  @Override
  public StatusDto getDefaultStatus(long projectId) {
    Status status = null;
    try {
      status = daoHandler.getStatusHandler().findLowestRankStatusByProject(projectId);
    }catch (NonUniqueResultException e) {
      List<Status> projectStatuses = daoHandler.getStatusHandler().getStatuses(projectId);
      projectStatuses = projectStatuses.stream().sorted(Comparator.comparing(Status::getId).reversed()).sorted(Comparator.comparingInt(Status::getRank)).collect(Collectors.toList());
      for(int i = 0; i<projectStatuses.size() ; i++){
        projectStatuses.get(i).setRank(i);
      }
      daoHandler.getStatusHandler().updateAll(projectStatuses);
      status = projectStatuses.get(0);
    }
    return StorageUtil.statusToDTO(status,projectStorage);
  }

  @Override
  public List<StatusDto> getStatuses(long projectId) {
    List<Status> projectStatuses = daoHandler.getStatusHandler().getStatuses(projectId);
    Set<Integer> set = new HashSet<>();
    if(!projectStatuses.stream().allMatch(t -> set.add(t.getRank()))){
      projectStatuses = projectStatuses.stream().sorted(Comparator.comparing(Status::getId).reversed()).sorted(Comparator.comparingInt(Status::getRank)).collect(Collectors.toList());
      for(int i = 0; i<projectStatuses.size() ; i++){
        projectStatuses.get(i).setRank(i);
      }
      daoHandler.getStatusHandler().updateAll(projectStatuses);
    }
    return projectStatuses.stream().map((Status status) -> StorageUtil.statusToDTO(status,projectStorage)).collect(Collectors.toList());
  }

  @Override
  public Map<Long, List<StatusDto>> getStatusesByProjectIds(List<Long> projectIds) {
    Map<Long, List<StatusDto>> statusesByProject = new HashMap<>();
    for (Object[] row : daoHandler.getStatusHandler().findStatusesByProjects(projectIds)) {
      StatusDto status = new StatusDto();
      status.setId((Long) row[1]);
      status.setName((String) row[2]);
      status.setRank((Integer) row[3]);
      statusesByProject.computeIfAbsent((Long) row[0], id -> new ArrayList<>()).add(status);
    }
    statusesByProject.values().forEach(this::rankAsGetStatuses);
    return statusesByProject;
  }

  /** The ranks {@link #getStatuses(long)} gives when two statuses share one. */
  private void rankAsGetStatuses(List<StatusDto> statuses) {
    if (statuses.stream().map(StatusDto::getRank).distinct().count() == statuses.size()) {
      return;
    }
    statuses.sort(Comparator.comparing(StatusDto::getRank, Comparator.nullsFirst(Comparator.<Integer> naturalOrder()))
                            .thenComparing(StatusDto::getId, Comparator.reverseOrder()));
    for (int i = 0; i < statuses.size(); i++) {
      statuses.get(i).setRank(i);
    }
  }

  @Override
  public StatusDto createStatus(ProjectDto project, String status) {
    //
    List<StatusDto> statuses = getStatuses(project.getId());
    if (statuses != null) {
      for (StatusDto st : statuses) {
        if (st.getName().equalsIgnoreCase(status)) {
          LOG.warn("Status {} has already exists", status);
          return st;
        }
      }
    }

    StatusDto max = StorageUtil.statusToDTO(daoHandler.getStatusHandler().findHighestRankStatusByProject(project.getId()),projectStorage);
    int maxRank = max != null && max.getRank() != null ? max.getRank() : -1;

    StatusHandler handler = daoHandler.getStatusHandler();
    Status st = new Status(status, ++maxRank, project == null ? null : StorageUtil.getProjectEntityById(project.getId()));
    handler.create(st);
    return StorageUtil.statusToDTO(st,projectStorage);
  }

  @Override
  public StatusDto createStatus(ProjectDto project, String status, int rank) throws NotAllowedOperationOnEntityException{
    //
    List<StatusDto> statuses = getStatuses(project.getId());
    if (statuses != null) {
      for (StatusDto st : statuses) {
        if (st.getName().equalsIgnoreCase(status)) {
          LOG.warn("Status {} has already exists", status);
          throw new NotAllowedOperationOnEntityException(0, Status.class, "duplicate status name");
        }
      }
    }
    StatusHandler handler = daoHandler.getStatusHandler();
    Status st = new Status(status, rank, project == null ? null : StorageUtil.getProjectEntityById(project.getId()));
    handler.create(st);
    return StorageUtil.statusToDTO(st,projectStorage);
  }

  @Override
  public void removeStatus(long statusId, boolean removeAll) throws Exception {
    Status st = daoHandler.getStatusHandler().find(statusId);
    if (st == null) {
      throw new EntityNotFoundException(statusId, Status.class);
    }

    List<Task> tasks = daoHandler.getTaskHandler().getByStatus(statusId);
    if (removeAll) {
      tasks.forEach(task -> taskStorage.delete(taskStorage.getTaskById(task.getId())));
    } else {
      Project project = st.getProject();
      Status altStatus = findAltStatus(st, project);
      if (altStatus == null) {
        throw new NotAllowedOperationOnEntityException(statusId, Status.class, "Delete last status");
      }
      for (Task task : tasks) {
        task.setStatus(altStatus);
      }
      daoHandler.getTaskHandler().updateAll(tasks);
    }
    daoHandler.getStatusHandler().delete(st);
  }

  @Override
  public StatusDto updateStatus(long statusId, String statusName) throws EntityNotFoundException,
                                                                  NotAllowedOperationOnEntityException {
    StatusHandler handler = daoHandler.getStatusHandler();
    StatusDto status = StorageUtil.statusToDTO(handler.find(statusId),projectStorage);
    if (status == null) {
      throw new EntityNotFoundException(statusId, Status.class);
    }
    checkNameNotUsed(status, statusName);
    status.setName(statusName);
    return StorageUtil.statusToDTO(daoHandler.getStatusHandler().update(StorageUtil.statusToEntity(status)),projectStorage);
  }

  @Override
  public StatusDto updateStatus(StatusDto statusDto) throws EntityNotFoundException,
                                                                  NotAllowedOperationOnEntityException {
    StatusHandler handler = daoHandler.getStatusHandler();
    StatusDto status = StorageUtil.statusToDTO(handler.find(statusDto.getId()),projectStorage);
    if (status == null) {
      throw new EntityNotFoundException(statusDto.getId(), Status.class);
    }
    checkNameNotUsed(status, statusDto.getName());
    return StorageUtil.statusToDTO(daoHandler.getStatusHandler().update(StorageUtil.statusToEntity(statusDto)),projectStorage);
  }


  /**
   * Refuses a name another status of the project carries, ignoring case as at
   * creation. When the status keeps its own name, or changes its case only,
   * another status is refused for the exact name only: a project may already
   * hold names differing by their case.
   */
  private void checkNameNotUsed(StatusDto status, String name) throws NotAllowedOperationOnEntityException {
    boolean ownName = name.equalsIgnoreCase(status.getName());
    boolean used = daoHandler.getStatusHandler()
                             .getStatuses(status.getProject().getId())
                             .stream()
                             .filter(other -> other.getId() != status.getId())
                             .anyMatch(other -> ownName ? name.equals(other.getName())
                                                        : name.equalsIgnoreCase(other.getName()));
    if (used) {
      throw new NotAllowedOperationOnEntityException(status.getId(), Status.class, "duplicate status name");
    }
  }

  private Status findAltStatus(Status st, Project project) {
    List<Status> allSt = new LinkedList<Status>(daoHandler.getStatusHandler().getStatuses(project.getId()));
    Collections.sort(allSt);

    Status other = null;
    for (int i = 0; i < allSt.size(); i++) {
      if (allSt.get(i).equals(st)) {
        if (i > 0) {
          other = allSt.get(i - 1);
        } else if (i + 1 < allSt.size()) {
          other = allSt.get(i + 1);
        }
        break;
      }
    }
    return other;
  }
}
