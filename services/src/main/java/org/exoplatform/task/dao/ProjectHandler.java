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
}
