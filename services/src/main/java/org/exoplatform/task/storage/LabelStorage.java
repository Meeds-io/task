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

import java.util.List;
import java.util.Map;

import org.exoplatform.services.security.Identity;
import org.exoplatform.task.dto.LabelDto;
import org.exoplatform.task.dto.TaskDto;
import org.exoplatform.task.exception.EntityNotFoundException;

import io.meeds.task.domain.LabelField;

public interface LabelStorage {

  List<LabelDto> findLabelsByUser(String username, int offset, int limit);

  List<LabelDto> findLabelsByProject(long projectId, Identity currentUser, ProjectStorage projectStorage, int offset, int limit);

  List<LabelDto> findLabelsByTask(TaskDto task, long projectId, Identity currentUser, ProjectStorage projectStorage, int offset, int limit);

  /**
   * The list form of
   * {@link #findLabelsByTask(TaskDto, long, Identity, ProjectStorage, int, int)}
   * for the project of each task's status. It checks no access: give it only
   * the tasks that a list returns to the user.
   *
   * @param tasks the tasks
   * @param currentUser the user the labels are answered to
   * @param projectStorage the storage of the projects
   * @return the labels by task identifier; a task without labels may have no
   *         entry
   */
  Map<Long, List<LabelDto>> findLabelsByTasks(List<TaskDto> tasks, Identity currentUser, ProjectStorage projectStorage);

  LabelDto getLabel(long labelId);

  LabelDto createLabel(LabelDto label);

  LabelDto updateLabel(LabelDto label, List<LabelField> fields) throws EntityNotFoundException;

  void removeLabel(long labelId);

  void addTaskToLabel(TaskDto task, Long labelId) throws EntityNotFoundException;

  void removeTaskFromLabel(TaskDto task, Long labelId) throws EntityNotFoundException;
}
