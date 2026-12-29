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

import org.exoplatform.commons.api.persistence.GenericDAO;
import org.exoplatform.task.domain.Status;

import java.util.List;

public interface StatusHandler extends GenericDAO<Status, Long> {

  Status findLowestRankStatusByProject(Long projectId);

  Status findHighestRankStatusByProject(long projectId);

  Status findByName(String name, long projectID);

  List<Status> getStatuses(long projectId);

  /**
   * @param projectIds the projects
   * @return the statuses of those projects, read in one query, lowest rank
   *         first, each as {project id, status id, name, rank}
   */
  List<Object[]> findStatusesByProjects(List<Long> projectIds);
}
