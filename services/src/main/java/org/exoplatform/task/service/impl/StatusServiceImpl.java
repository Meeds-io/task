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

import org.apache.commons.lang3.StringUtils;
import org.exoplatform.commons.api.persistence.ExoTransactional;
import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.utils.PropertyManager;
import org.exoplatform.services.listener.ListenerService;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.security.Identity;
import org.exoplatform.task.dao.DAOHandler;
import org.exoplatform.task.domain.Status;
import org.exoplatform.task.dto.ProjectDto;
import org.exoplatform.task.dto.StatusDto;
import org.exoplatform.task.exception.EntityNotFoundException;
import org.exoplatform.task.exception.NotAllowedOperationOnEntityException;
import org.exoplatform.task.service.StatusService;
import org.exoplatform.task.storage.ProjectStorage;
import org.exoplatform.task.storage.StatusStorage;
import org.exoplatform.task.util.StorageUtil;

import io.meeds.common.ContainerTransactional;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Objects;


@Singleton
public class StatusServiceImpl implements StatusService {

    @Inject
    private DAOHandler daoHandler;

    @Inject
    private StatusStorage statusStorage;

    @Inject
    private ProjectStorage projectStorage;

    private ListenerService listenerService;

    private String[] DEFAULT_STATUS = {"ToDo", "InProgress", "WaitingOn", "Done"};

    private static Log LOG = ExoLogger.getExoLogger(StatusServiceImpl.class);

    public StatusServiceImpl(DAOHandler daoHandler, StatusStorage statusStorage, ProjectStorage projectStorage, ListenerService listenerService) {
        this.daoHandler = daoHandler;
        this.statusStorage = statusStorage;
        this.projectStorage = projectStorage;
        this.listenerService = listenerService;
    }

    public StatusServiceImpl(DAOHandler daoHandler) {
        String status = PropertyManager.getProperty("exo.tasks.default.workflow");
        if (status != null) {
            List<String> stList = new LinkedList<String>();
            for (String s : status.split(",")) {
                s = s.trim();
                if (!s.isEmpty()) {
                    stList.add(s);
                }
            }

            if (!stList.isEmpty()) {
                DEFAULT_STATUS = stList.toArray(new String[stList.size()]);
            }
        }
        this.daoHandler = daoHandler;
    }

    private List<String> getDefaultStatus() {
        return Arrays.asList(DEFAULT_STATUS);
    }

    @Override
    @ExoTransactional
    public void createInitialStatuses(ProjectDto proj) {
        for (String s : getDefaultStatus()) {
            createStatus(proj, s);
        }
    }

    @Override
    public StatusDto getStatus(long statusId) {
        return statusStorage.getStatus(statusId);
    }

    @Override
    public StatusDto getDefaultStatus(long projectId) {
        return statusStorage.getDefaultStatus(projectId);
    }

    @Override
    public List<StatusDto> getStatuses(long projectId) {
        return statusStorage.getStatuses(projectId);
    }

    @Override
    public Map<Long, List<StatusDto>> getStatusesByProjectIds(List<Long> projectIds) {
        return statusStorage.getStatusesByProjectIds(projectIds);
    }

    @Override
    @ExoTransactional
    public StatusDto createStatus(ProjectDto project, String name) {
        if (name == null || (name = name.trim()).isEmpty() || project == null) {
            throw new IllegalArgumentException("project must be not null and status must not be null or empty");
        }
        StatusDto status = statusStorage.createStatus(project, name);
        try {
            listenerService.broadcast("exo.project.projectModified", null, project);
        } catch (Exception e) {
            LOG.error("Error while broadcasting status creation event", e);
        }
        return status;
    }

    @Override
    @Deprecated(since = "8.0", forRemoval = true)
    @ExoTransactional
    public StatusDto createStatus(ProjectDto project, String name, int rank) throws  NotAllowedOperationOnEntityException {
        if (name == null || (name = name.trim()).isEmpty() || project == null) {
            throw new IllegalArgumentException("project must be not null and status must not be null or empty");
        }
        try {
            listenerService.broadcast("exo.project.projectModified", null, project);
        } catch (Exception e) {
            LOG.error("Error while broadcasting status creation event", e);
        }
        return statusStorage.createStatus(project, name, rank);
    }

    @Override
    @Deprecated(since = "8.0", forRemoval = true)
    public void removeStatus(long statusId) throws Exception {
        deleteStatus(statusId);
    }

    @Override
    @Deprecated(since = "8.0", forRemoval = true)
    public StatusDto updateStatus(long statusId,
                                  String name) throws EntityNotFoundException, NotAllowedOperationOnEntityException {
        return renameStatus(statusId, name);
    }

    @Override
    @Deprecated(since = "8.0", forRemoval = true)
    @ExoTransactional
    public StatusDto updateStatus(StatusDto statusDto) throws EntityNotFoundException, NotAllowedOperationOnEntityException {
        String name = statusDto.getName();
        if (name == null || (name = name.trim()).isEmpty()) {
            throw new IllegalArgumentException("status name can't be null or empty");
        }
        StatusDto storedStatus = statusStorage.getStatus(statusDto.getId());
        if (storedStatus == null) {
            throw new EntityNotFoundException(statusDto.getId(), Status.class);
        }
        storedStatus.setName(statusDto.getName());
        storedStatus.setRank(statusDto.getRank());
        StatusDto updatedStatus = statusStorage.updateStatus(storedStatus);
        try {
            listenerService.broadcast("exo.project.projectModified", this, updatedStatus.getProject());
        } catch (Exception e) {
            LOG.error("Error while broadcasting status update event", e);
        }
        return updatedStatus;
    }

    @Override
    public StatusDto getStatus(long statusId, Identity identity) throws ObjectNotFoundException {
        StatusDto status = getExistingStatus(statusId);
        // A status that does not exist and a status the user can't view are
        // refused alike
        if (identity == null || !status.getProject().canView(identity)) {
            throw new ObjectNotFoundException("Status with id " + statusId + " does not exist");
        }
        return status;
    }

    @Override
    public StatusDto createStatus(long projectId, String name, Identity identity) throws ObjectNotFoundException,
                                                                                 IllegalAccessException {
        ProjectDto project = getExistingProject(projectId);
        checkCanEditStatuses(project, identity);
        return createStatus(project, name);
    }

    @Override
    public void addStatuses(List<StatusDto> statuses, Identity identity) throws ObjectNotFoundException,
                                                                        IllegalAccessException,
                                                                        EntityNotFoundException,
                                                                        NotAllowedOperationOnEntityException {
        writeStatuses(statuses, identity, true);
    }

    @Override
    public void moveStatuses(List<StatusDto> statuses, Identity identity) throws ObjectNotFoundException,
                                                                         IllegalAccessException,
                                                                         EntityNotFoundException,
                                                                         NotAllowedOperationOnEntityException {
        writeStatuses(statuses, identity, false);
    }

    @Override
    public StatusDto updateStatus(long statusId, String name, Identity identity) throws ObjectNotFoundException,
                                                                                IllegalAccessException,
                                                                                EntityNotFoundException,
                                                                                NotAllowedOperationOnEntityException {
        checkCanEditStatuses(getExistingStatus(statusId).getProject(), identity);
        return renameStatus(statusId, name);
    }

    @Override
    public void removeStatus(long statusId, Identity identity) throws ObjectNotFoundException,
                                                              IllegalAccessException,
                                                              Exception {
        StatusDto status = getExistingStatus(statusId);
        if (identity == null || !status.getProject().canEdit(identity)) {
            throw new IllegalAccessException("The user can't edit the project of the status " + statusId);
        }
        deleteStatus(statusId);
        broadcastProjectModified(status.getProject());
    }

    /**
     * Writes the statuses sent for the project of the first entry, after the
     * whole list has been checked: the user can edit that project, and each
     * entry with an id names a status of it. Of an existing status, only the
     * name and the rank are written, and only when its rank changes.
     */
    private void writeStatuses(List<StatusDto> statuses,
                               Identity identity,
                               boolean newAllowed) throws ObjectNotFoundException,
                                                   IllegalAccessException,
                                                   EntityNotFoundException,
                                                   NotAllowedOperationOnEntityException {
        if (statuses == null || statuses.isEmpty() || statuses.stream().anyMatch(Objects::isNull)
            || statuses.get(0).getProject() == null) {
            throw new IllegalArgumentException("task.status.list.mandatory");
        }
        ProjectDto project = getExistingProject(statuses.get(0).getProject().getId());
        checkCanEditStatuses(project, identity);

        List<StatusDto> changes = new ArrayList<>();
        for (StatusDto status : statuses) {
            if (status.getId() == null) {
                if (!newAllowed) {
                    throw new IllegalArgumentException("task.status.list.newNotAllowed");
                }
                changes.add(status);
            } else {
                StatusDto storedStatus = getExistingStatus(status.getId());
                if (storedStatus.getProject().getId() != project.getId()) {
                    throw new IllegalArgumentException("task.status.list.severalProjects");
                }
                if (!Objects.equals(storedStatus.getRank(), status.getRank())) {
                    storedStatus.setName(StringUtils.trim(status.getName()));
                    storedStatus.setRank(status.getRank());
                    changes.add(storedStatus);
                }
            }
        }
        if (changes.stream().anyMatch(change -> StringUtils.isBlank(change.getName()) || change.getRank() == null)) {
            throw new IllegalArgumentException("task.status.nameAndRank.mandatory");
        }

        writeStatusesAtomically(project, changes).forEach(written -> broadcastProjectModified(written.getProject()));
    }

    /**
     * Writes the checked statuses in one transaction: a status refused midway
     * rolls back the ones written before it. The events are left to the caller,
     * which broadcasts them once this method returned.
     */
    @ContainerTransactional(atomic = true)
    protected List<StatusDto> writeStatusesAtomically(ProjectDto project,
                                                      List<StatusDto> changes) throws EntityNotFoundException,
                                                                               NotAllowedOperationOnEntityException {
        List<StatusDto> written = new ArrayList<>();
        for (StatusDto change : changes) {
            if (change.getId() == null) {
                written.add(statusStorage.createStatus(project, change.getName().trim(), change.getRank()));
            } else {
                written.add(statusStorage.updateStatus(change));
            }
        }
        return written;
    }

    private void broadcastProjectModified(ProjectDto project) {
        try {
            listenerService.broadcast("exo.project.projectModified", null, project);
        } catch (Exception e) {
            LOG.error("Error while broadcasting status update event", e);
        }
    }

    /**
     * The columns of a project are changed by those who can edit it and, for a
     * sub-project, its parent.
     */
    private void checkCanEditStatuses(ProjectDto project, Identity identity) throws IllegalAccessException {
        ProjectDto parent = project.getParent();
        if (identity == null || !project.canEdit(identity) || (parent != null && !parent.canEdit(identity))) {
            throw new IllegalAccessException("The user can't edit the project " + project.getId());
        }
    }

    private StatusDto getExistingStatus(long statusId) throws ObjectNotFoundException {
        StatusDto status = statusStorage.getStatus(statusId);
        if (status == null) {
            throw new ObjectNotFoundException("Status with id " + statusId + " does not exist");
        }
        return status;
    }

    private ProjectDto getExistingProject(long projectId) throws ObjectNotFoundException {
        ProjectDto project;
        try {
            project = projectStorage.getProject(projectId);
        } catch (EntityNotFoundException e) {
            project = null;
        }
        if (project == null) {
            throw new ObjectNotFoundException("Project with id " + projectId + " does not exist");
        }
        return project;
    }

    @ExoTransactional
    private void deleteStatus(long statusID) throws Exception {
        statusStorage.removeStatus(statusID, false);
    }

    @ExoTransactional
    private StatusDto renameStatus(long id,
                                   String name) throws EntityNotFoundException, NotAllowedOperationOnEntityException {
        if (name == null || (name = name.trim()).isEmpty()) {
            throw new IllegalArgumentException("status name can't be null or empty");
        }
        StatusDto statusDto = statusStorage.updateStatus(id, name);
        try {
            listenerService.broadcast("exo.project.projectModified", null, statusDto.getProject());
        } catch (Exception e) {
            LOG.error("Error while broadcasting status update event", e);
        }
        return statusDto;
    }

}
