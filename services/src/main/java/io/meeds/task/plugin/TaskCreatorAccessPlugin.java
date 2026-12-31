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

import java.util.Collection;
import java.util.Set;

/**
 * Lets another add-on keep, for some tasks, the access of their creator when
 * the creator is not a member of the space of the task's project. Without it,
 * such a creator neither sees the task nor comments on it. With it, the
 * creator sees the task and comments on it, and still neither edits nor
 * deletes it.
 * <p>
 * A plugin registers itself through
 * {@link org.exoplatform.task.service.TaskService#addCreatorAccessPlugin(TaskCreatorAccessPlugin)}.
 * It holds no business logic: it delegates to a Service of its add-on.
 */
public interface TaskCreatorAccessPlugin {

  /**
   * Tells, among some tasks, those whose creator keeps access to them from
   * outside their space. It is asked about the tasks only: that the reader is
   * their creator is checked by the caller.
   *
   * @param taskIds the ids of the tasks, at least one
   * @return the ids of those whose creator keeps access, empty when none
   */
  Set<Long> getKeptTaskIds(Collection<Long> taskIds);

}
