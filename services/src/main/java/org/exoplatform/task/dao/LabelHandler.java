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

import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.exoplatform.commons.api.persistence.GenericDAO;
import org.exoplatform.commons.utils.ListAccess;
import org.exoplatform.task.domain.Label;

public interface LabelHandler extends GenericDAO<Label, Long> {
  /**
   * @param username user name
   * @return List of labels
   */
  ListAccess<Label> findLabelsByUser(String username);
  
  ListAccess<Label> findLabelsByProject(long projectId);

  ListAccess<Label> findLabelsByTask(long taskId, long projectId);

  ListAccess<Label> findLabels(LabelQuery query);

  /**
   * Reads the labels of several tasks at once: those of the project of each
   * task's status, ordered by label identifier. It checks no access: give it
   * only the identifiers of the tasks that a list returns to its user.
   *
   * @param taskIds the tasks
   * @return the labels of each of them that has any
   */
  Map<Long, List<Label>> findLabelsByTaskIds(Collection<Long> taskIds);
}

