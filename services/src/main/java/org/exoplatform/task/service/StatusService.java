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
import org.exoplatform.task.dto.ProjectDto;
import org.exoplatform.task.dto.StatusDto;
import org.exoplatform.task.exception.EntityNotFoundException;
import org.exoplatform.task.exception.NotAllowedOperationOnEntityException;

import java.util.List;
import java.util.Map;

public interface StatusService {

    /**
     * Create initial statuses for given <code>project</code>.
     * <p>
     * The initial statuses can be configured via a system exo property <code>exo.tasks.default.status</code>.
     * If it's not configured, the default <code>{"To Do", "In Progress", "Waiting On", "Done"}</code> will be used.
     *
     * @param project The given project.
     */
    void createInitialStatuses(ProjectDto project);

    /**
     * Return the <code>Status</code> with given <code>statusId</code>.
     *
     * @param statusId The status id.
     * @return The status of the given statusId.
     */
    StatusDto getStatus(long statusId);

    /**
     * Return the default status of the project which is ideally the first step in the project workflow.
     *
     * @param projectId The project id.
     * @return The default status of the given project.
     */
    StatusDto getDefaultStatus(long projectId);

    /**
     * Return the list of statuses from a project with given <code>projectId</code>.
     *
     * @param projectId The project id.
     * @return The status of the given project.
     */
    List<StatusDto> getStatuses(long projectId);

    /**
     * Returns the statuses of several projects, read at once and without any
     * permission check: the caller passes projects the user may view.
     *
     * @param projectIds The project ids.
     * @return The statuses of each project having some, lowest rank first,
     *         without their project.
     */
    Map<Long, List<StatusDto>> getStatusesByProjectIds(List<Long> projectIds);

    /**
     * Create a status at the end of the given project, unless one already
     * carries that name. The caller checks that the user can edit the project.
     *
     * @param project The project.
     * @param status The name of the new status.
     * @return The status of the project carrying that name.
     */
    StatusDto createStatus(ProjectDto project, String status);

    /**
     * Create a status of the given project at a rank. The caller checks that
     * the user can edit the project.
     *
     * @param project The project.
     * @param status The name of the new status.
     * @param rank The rank of the new status.
     * @return The new status.
     * @throws NotAllowedOperationOnEntityException when the name is already used
     *           in the project.
     * @deprecated since 8.0, for removal. Use
     *             {@link #addStatuses(List, Identity)}, which checks the right.
     */
    @Deprecated(since = "8.0", forRemoval = true)
    StatusDto createStatus(ProjectDto project, String status, int rank) throws NotAllowedOperationOnEntityException;

    /**
     * Delete a status, moving its tasks to a neighbouring one. The caller checks
     * that the user can edit the project.
     *
     * @param statusId The status id.
     * @deprecated since 8.0, for removal. Use
     *             {@link #removeStatus(long, Identity)}, which checks the right.
     */
    @Deprecated(since = "8.0", forRemoval = true)
    void removeStatus(long statusId) throws Exception;

    /**
     * Rename a status. The caller checks that the user can edit the project.
     *
     * @param statusId The status id.
     * @param statusName The new name.
     * @return The renamed status.
     * @deprecated since 8.0, for removal. Use
     *             {@link #updateStatus(long, String, Identity)}, which checks
     *             the right.
     */
    @Deprecated(since = "8.0", forRemoval = true)
    StatusDto updateStatus(long statusId, String statusName) throws EntityNotFoundException, NotAllowedOperationOnEntityException;

    /**
     * Write the name and the rank of the status named by the given one, which
     * stays in its project. The caller checks that the user can edit the
     * project.
     *
     * @param status The status id, with its name and rank.
     * @return The written status.
     * @deprecated since 8.0, for removal. Use
     *             {@link #moveStatuses(List, Identity)} or
     *             {@link #updateStatus(long, String, Identity)}, which check the
     *             right.
     */
    @Deprecated(since = "8.0", forRemoval = true)
    StatusDto updateStatus(StatusDto status) throws EntityNotFoundException, NotAllowedOperationOnEntityException;

    /**
     * Return the <code>Status</code> with given <code>statusId</code> to a user
     * who can view its project.
     *
     * @param statusId The status id.
     * @param identity The user reading the status.
     * @return The status of the given statusId.
     * @throws ObjectNotFoundException when the status does not exist or the
     *           user can't view its project.
     */
    StatusDto getStatus(long statusId, Identity identity) throws ObjectNotFoundException;

    /**
     * Create a status at the end of a project. The columns of a project are
     * changed by those who can edit it.
     *
     * @param projectId The project id.
     * @param statusName The name of the new status.
     * @param identity The user creating the status.
     * @return The status of the project carrying that name.
     * @throws ObjectNotFoundException when the project does not exist.
     * @throws IllegalAccessException when the user can't edit the project.
     * @throws IllegalArgumentException when the name is blank.
     */
    StatusDto createStatus(long projectId, String statusName, Identity identity) throws ObjectNotFoundException,
                                                                                 IllegalAccessException;

    /**
     * Add statuses to a project. The list holds the statuses of one project, the
     * one named by its first entry: an entry without id is created with its name
     * and rank, and an entry whose rank changes takes its name and rank. The
     * columns of a project are changed by those who can edit it. The whole list
     * is checked before the first write, then written in one transaction.
     *
     * @param statuses The statuses of the project.
     * @param identity The user adding the statuses.
     * @throws ObjectNotFoundException when the project or a status of the list
     *           does not exist.
     * @throws IllegalAccessException when the user can't edit the project.
     * @throws IllegalArgumentException when the list is invalid, with a message
     *           code.
     * @throws NotAllowedOperationOnEntityException when a name is already used
     *           in the project.
     */
    void addStatuses(List<StatusDto> statuses, Identity identity) throws ObjectNotFoundException,
                                                                 IllegalAccessException,
                                                                 EntityNotFoundException,
                                                                 NotAllowedOperationOnEntityException;

    /**
     * Change the order of the statuses of a project: every entry of the list
     * names an existing status of the project of the first one, and an entry
     * whose rank changes takes its name and rank. The columns of a project are
     * changed by those who can edit it. The whole list is checked before the
     * first write, then written in one transaction.
     *
     * @param statuses The statuses of the project, with their new ranks.
     * @param identity The user moving the statuses.
     * @throws ObjectNotFoundException when the project or a status of the list
     *           does not exist.
     * @throws IllegalAccessException when the user can't edit the project.
     * @throws IllegalArgumentException when the list is invalid, with a message
     *           code.
     * @throws NotAllowedOperationOnEntityException when a name is already used
     *           in the project.
     */
    void moveStatuses(List<StatusDto> statuses, Identity identity) throws ObjectNotFoundException,
                                                                  IllegalAccessException,
                                                                  EntityNotFoundException,
                                                                  NotAllowedOperationOnEntityException;

    /**
     * Rename a status. The columns of a project are changed by those who can
     * edit it.
     *
     * @param statusId The status id.
     * @param statusName The new name.
     * @param identity The user renaming the status.
     * @return The renamed status.
     * @throws ObjectNotFoundException when the status does not exist.
     * @throws IllegalAccessException when the user can't edit the project of the
     *           status.
     * @throws IllegalArgumentException when the name is blank.
     */
    StatusDto updateStatus(long statusId, String statusName, Identity identity) throws ObjectNotFoundException,
                                                                                IllegalAccessException,
                                                                                EntityNotFoundException,
                                                                                NotAllowedOperationOnEntityException;

    /**
     * Delete a status, moving its tasks to a neighbouring one. The user needs
     * the right to edit the project of the status.
     *
     * @param statusId The status id.
     * @param identity The user deleting the status.
     * @throws ObjectNotFoundException when the status does not exist.
     * @throws IllegalAccessException when the user can't edit the project of the
     *           status.
     */
    void removeStatus(long statusId, Identity identity) throws ObjectNotFoundException, IllegalAccessException, Exception;

}
