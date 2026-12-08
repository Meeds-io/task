/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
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
package io.meeds.task.plugin;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import org.exoplatform.services.security.Identity;
import org.exoplatform.social.metadata.FavoriteACLPlugin;
import org.exoplatform.social.metadata.favorite.FavoriteService;
import org.exoplatform.task.dto.TaskDto;
import org.exoplatform.task.exception.EntityNotFoundException;
import org.exoplatform.task.service.TaskService;
import org.exoplatform.task.util.TaskUtil;

import jakarta.annotation.PostConstruct;

/**
 * Allows to mark a task as favorite only for users who can view it. A task
 * that does not exist and a task the user cannot view are refused alike.
 */
@Component
public class TaskFavoriteACLPlugin extends FavoriteACLPlugin {

  @Autowired
  private FavoriteService favoriteService;

  @Autowired
  private TaskService     taskService;

  @PostConstruct
  public void init() {
    favoriteService.addFavoriteACLPlugin(this);
  }

  @Override
  public String getEntityType() {
    return TaskAclPlugin.OBJECT_TYPE;
  }

  @Override
  public boolean canCreateFavorite(Identity userIdentity, String entityId) {
    if (userIdentity == null || !isTaskNumber(entityId)) {
      return false;
    }
    try {
      TaskDto task = taskService.getTask(Long.parseLong(entityId));
      return task != null && TaskUtil.hasViewPermission(taskService, task, userIdentity);
    } catch (EntityNotFoundException | NumberFormatException e) {
      return false;
    }
  }

  private static boolean isTaskNumber(String entityId) {
    return StringUtils.isNotEmpty(entityId) && entityId.chars().allMatch(c -> c >= '0' && c <= '9');
  }

}
