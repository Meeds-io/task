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

import org.exoplatform.services.security.Identity;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.exoplatform.task.dao.OrderBy;
import org.exoplatform.task.dao.ProjectQuery;
import org.exoplatform.task.dto.ProjectDto;
import org.exoplatform.task.exception.EntityNotFoundException;


public interface ProjectService {

    /**
     * Return the project with given <code>projectId</code>.
     *
     * @param projectId the project id.
     * @return get the given project.
     * @throws EntityNotFoundException when user is not authorized to get project.
     */
    ProjectDto getProject(Long projectId) throws EntityNotFoundException;

    /**
     * Reads several projects at once with their managers and participants, in
     * one query, for a caller that checks {@link ProjectDto#canView} or
     * {@link ProjectDto#canEdit} on each project of a page. No permission is
     * checked here. The projects come without their parent, in no given order.
     *
     * @param projectIds the project ids, those of one page
     * @return the projects found; an id with no project is left out
     */
    List<ProjectDto> getProjects(Collection<Long> projectIds);

    List<ProjectDto> findCollaboratedProjects(Identity user, String keyword, int offset, int limit);

    List<ProjectDto> findNotEmptyProjects(List<String> memberships, String keyword, int offset, int limit);

    /**
     * Same as {@link #findNotEmptyProjects(List, String, int, int)}, selecting
     * also the given projects whatever their memberships.
     */
    List<ProjectDto> findNotEmptyProjects(List<String> memberships, List<Long> projectIds, String keyword, int offset, int limit);

    int countCollaboratedProjects(Identity user, String keyword);

    int countNotEmptyProjects(List<String> memberships, String keyword);

    int countNotEmptyProjects(List<String> memberships, List<Long> projectIds, String keyword);

    int countProjects(List<String> memberships, String keyword);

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

    /**
     * Update the project.
     * <p>
     * It should throws EntityNotFoundException if the project has been removed OR not existed from database.
     * <p>
     * It broadcasts {@link org.exoplatform.task.util.TaskUtil#PROJECT_MEMBERS_UPDATED}
     * as {@link #updateProject(ProjectDto)} does.
     *
     * @param project the given project.

     */
    void updateProjectNoReturn(ProjectDto project);
    /**
     * Update the project.
     * <p>
     * It should throws EntityNotFoundException if the project has been removed OR not existed from database.
     * <p>
     * The update is one transaction. When it changes the managers or the
     * participants, {@link org.exoplatform.task.util.TaskUtil#PROJECT_MEMBERS_UPDATED}
     * is broadcast inside it, before its commit.
     *
     * @param project the given project.
     * @return The updated project.
     */
    ProjectDto updateProject(ProjectDto project);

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
     * Clone a project with given <code>projectId</code>. If <code>cloneTask</code> is true,
     * it will also clone all non-completed tasks from the project.
     *
     * @param projectId The id of a project which it copies from.
     * @param cloneTask If false, it will clone only project metadata.
     *                  Otherwise, it also clones all non-completed tasks from the project.
     * @return The cloned project.
     * @throws EntityNotFoundException when user is not authorized to clone project.
     */
    ProjectDto cloneProject(long projectId, boolean cloneTask) throws EntityNotFoundException, Exception;

    /**
     * Return a list of children of a parent project with given <code>parentId</code>.
     *
     * @param parentId The parent id of a project.
     * @param offset term to offset results.
     * @param limit term to limit results.
     * @return The list of children of a parent project.
     */
    List<ProjectDto> getSubProjects(long parentId,int offset ,int limit);

    List<ProjectDto> findProjects(ProjectQuery query,int offset ,int limit);

    int countProjects(ProjectQuery query);

    /**
     * Reads, in one statement, the manager entries of every project that names
     * a user by id as manager or, unless {@code managerOnly}, as participant.
     * It checks no access: see
     * {@code ProjectUtil#getProjectIdsNamingUser} for the projects that grant
     * the user a right.
     *
     * @param userName the id of the user
     * @param managerOnly true to read only the projects naming the user as manager
     * @return the manager entries of each of these projects, by project id,
     *         empty for a project without manager
     * @throws IllegalStateException when the read fails
     */
    Map<Long, Set<String>> getManagersOfProjectsNamingUser(String userName, boolean managerOnly);

    List<ProjectDto> findProjects(List<String> memberships, String keyword, OrderBy order,int offset ,int limit);
}
