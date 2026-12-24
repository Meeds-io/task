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

import java.util.function.LongConsumer;

import org.exoplatform.commons.utils.ListAccess;
import org.exoplatform.task.dao.OrderBy;
import org.exoplatform.task.dao.ProjectQuery;
import org.exoplatform.task.domain.Project;
import org.exoplatform.task.dto.ProjectDto;
import org.exoplatform.task.exception.EntityNotFoundException;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

public interface ProjectStorage {

    /**
     * Return the project with given <code>projectId</code>.
     *
     * @param projectId the project id.
     * @return get the given project.
     * @throws EntityNotFoundException when user is not authorized to get project.
     */
    ProjectDto getProject(Long projectId) throws EntityNotFoundException;

    /**
     * Reads several projects with their managers and participants in one query,
     * without their parent.
     *
     * @param projectIds the project ids
     * @return the projects found, in no given order
     */
    List<ProjectDto> getProjects(Collection<Long> projectIds);

    Set<String> getManager(long projectId);

    Set<String> getParticipator(long projectId);

    /**
     * Create a project with given <code>project</code> model object.
     *
     * @param project the given project.
     * @return create the given project.
     */
    ProjectDto createProject(ProjectDto project);

    /**
     * Create a sub-project with given <code>project</code> model object and parent project ID.
     *
     * @param project  the project metadata to create.
     * @param parentId parent project ID
     * @return Create a sub-project.
     * @throws EntityNotFoundException the project associated with <code>parentId</code> doesn't exist.
     */
    ProjectDto createProject(ProjectDto project, long parentId) throws EntityNotFoundException;


    ProjectDto updateProject(ProjectDto project);

    void updateProjectNoReturn(ProjectDto project);

    /**
     * Updates the last modified date of the project with given id, leaving
     * every other stored attribute (managers, participants, settings) as is.
     * A project that does not exist is left as is.
     *
     * @param projectId the project id
     * @param lastModifiedDate the new last modified date, in milliseconds
     */
    void updateProjectLastModifiedDate(long projectId, long lastModifiedDate);

    /**
     * Remove the project with given <code>projectId</code>,
     * and also its descendants if <code>deleteChild</code> is true.
     *
     * @param projectId   the given project id.
     * @param deleteChild delete Child.
     * @throws EntityNotFoundException when user is not authorized to remove project.
     */
    void removeProject(long projectId, boolean deleteChild) throws EntityNotFoundException;

    /**
     * Removes the project with the given <code>projectId</code>, and also its
     * descendants if <code>deleteChild</code> is true, reporting what was
     * deleted as it is deleted. The project's own tasks are deleted one by one,
     * each committing as its deletion returns; the descendants' tasks are
     * deleted with the project.
     *
     * @param projectId the project id
     * @param deleteChild true to delete the descendants, false to attach them to
     *          the project's parent
     * @param onTaskRemoved called with the id of each deleted task, once its
     *          deletion has returned
     * @param onProjectRemoved called with the id of the project and of each
     *          deleted descendant, once the project's deletion has returned.
     *          Only tasks and projects are reported, and only those found by
     *          the reads made before each deletion. A task created under the
     *          project after the read that would have found it, or, when
     *          <code>deleteChild</code> is true, a sub-project created after
     *          the descendants were read, is deleted without being reported.
     *          When <code>deleteChild</code> is false, the children are kept.
     * @throws EntityNotFoundException when the project does not exist
     */
    void removeProject(long projectId,
                       boolean deleteChild,
                       LongConsumer onTaskRemoved,
                       LongConsumer onProjectRemoved) throws EntityNotFoundException;

    /**
     * Return a list of children of a parent project with given <code>parentId</code>.
     *
     * @param parentId The parent id of a project.
     * @param offset term to offset results.
     * @param limit term to limit results.
     * @return The list of children of a parent project.
     * @throws Exception when can't get sub projects.
     */
    List<ProjectDto> getSubProjects(long parentId,int offset ,int limit) throws Exception;

    List<ProjectDto> findProjects(ProjectQuery query,int offset ,int limit);

    int countProjects(ProjectQuery query);

    /**
     * Reads, in one statement, the manager entries of every project that names
     * a user by id as manager or, unless {@code managerOnly}, as participant.
     * It checks no access.
     *
     * @param userName the id of the user
     * @param managerOnly true to read only the projects naming the user as manager
     * @return the manager entries of each of these projects, by project id,
     *         empty for a project without manager
     * @throws IllegalStateException when the read fails: it is never answered as
     *           a user no project names
     */
    Map<Long, Set<String>> getManagersOfProjectsNamingUser(String userName, boolean managerOnly);

    List<ProjectDto> findProjects(List<String> memberships, String keyword, OrderBy order,int offset ,int limit);

    List<ProjectDto> findCollaboratedProjects(Identity user, String keyword,int offset ,int limit);

    List<ProjectDto> findNotEmptyProjects(List<String> memberships, String keyword,int offset ,int limit);

    List<ProjectDto> findNotEmptyProjects(List<String> memberships, List<Long> projectIds, String keyword, int offset, int limit);

    int countCollaboratedProjects(Identity user, String keyword);

    int countNotEmptyProjects(List<String> memberships, String keyword);

    int countNotEmptyProjects(List<String> memberships, List<Long> projectIds, String keyword);

    int countProjects(List<String> memberships, String keyword);

    /**
     * Reads the managers of several projects at once. It checks no access: give
     * it only the projects of what a list returns to its user.
     *
     * @param projectIds the projects
     * @return the managers of each of them that has any
     */
    Map<Long, Set<String>> getManagers(Collection<Long> projectIds);

    /**
     * Reads the participators of several projects at once. It checks no access:
     * give it only the projects of what a list returns to its user.
     *
     * @param projectIds the projects
     * @return the participators of each of them that has any
     */
    Map<Long, Set<String>> getParticipators(Collection<Long> projectIds);

}
