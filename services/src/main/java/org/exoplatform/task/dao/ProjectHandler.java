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
package org.exoplatform.task.dao;

import org.exoplatform.services.security.Identity;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.exoplatform.commons.api.persistence.GenericDAO;
import org.exoplatform.commons.utils.ListAccess;
import org.exoplatform.task.domain.Project;

public interface ProjectHandler extends GenericDAO<Project, Long> {

    /**
     * Reads several projects with their managers and participants loaded, in
     * one query.
     *
     * @param projectIds the project ids
     * @return the managed projects found, in no given order; empty for no id
     */
    List<Project> findByIdsWithMembers(Collection<Long> projectIds);

    List<Project> findCollaboratedProjects(Identity user, String keyword,int offset ,int limit);

    List<Project> findNotEmptyProjects(List<String> memberships, String keyword,int offset ,int limit);

    /**
     * Same as {@link #findNotEmptyProjects(List, String, int, int)}, selecting
     * also the given projects whatever their memberships.
     */
    List<Project> findNotEmptyProjects(List<String> memberships, List<Long> projectIds, String keyword, int offset, int limit);

    int countCollaboratedProjects(Identity user, String keyword);

    int countNotEmptyProjects(List<String> memberships, String keyword);

    int countNotEmptyProjects(List<String> memberships, List<Long> projectIds, String keyword);

    public <T> List<T> selectProjectField(ProjectQuery query, String fieldName);

  /**
   * Reads, in one statement, the manager entries of every project that names a
   * user by id as manager or, unless {@code managerOnly}, as participant. It
   * checks no access: {@code ProjectDto#isMemberOfProjectSpaces} tells from
   * these entries which of the projects grant the user a right.
   *
   * @param userName the id of the user
   * @param managerOnly true to read only the projects naming the user as manager
   * @return the manager entries of each of these projects, by project id, empty
   *         for a project without manager
   */
  Map<Long, Set<String>> findManagersOfProjectsNamingUser(String userName, boolean managerOnly);
  
  /**
   * Updates only the last modified date of the project, without touching any
   * other stored attribute. A project that does not exist is left as is.
   *
   * @param projectId the project id
   * @param lastModifiedDate the new last modified date, in milliseconds
   */
  void updateLastModifiedDate(long projectId, long lastModifiedDate);

  Project removeProject(long projectId, boolean deleteChild);

  ListAccess<Project> findSubProjects(Project project);

  ListAccess<Project> findAllByMembershipsAndKeyword(List<String> membership, String keyword, OrderBy order);

  ListAccess<Project> findProjects(ProjectQuery query);

  /**
   * Reads the managers of several projects at once. It checks no access.
   *
   * @param projectIds the projects
   * @return the managers of each of them that has any
   */
  Map<Long, Set<String>> findManagers(Collection<Long> projectIds);

  /**
   * Reads the participators of several projects at once. It checks no access.
   *
   * @param projectIds the projects
   * @return the participators of each of them that has any
   */
  Map<Long, Set<String>> findParticipators(Collection<Long> projectIds);
}
