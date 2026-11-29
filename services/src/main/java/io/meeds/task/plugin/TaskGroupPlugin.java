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

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.exoplatform.services.security.Identity;

import io.meeds.task.model.TaskGroupOption;
import io.meeds.task.model.TaskGroups;

/**
 * A grouping of a project board's cards that another add-on contributes to
 * the board's « Group by ». It registers with
 * {@link io.meeds.task.service.TaskGroupExtensionService#addPlugin}, which
 * calls it only once the viewer is known to view the project, and only with
 * the ids of tasks the viewer's own query returned.
 */
public interface TaskGroupPlugin {

  /**
   * Returns the id the board's grouping key names the plugin by, unique among
   * the plugins.
   *
   * @return the plugin id, in {@code [A-Za-z0-9._-]}, such as
   *         {@code forms.field}
   */
  String getId();

  /**
   * Lists the groupings the plugin offers the viewer on a project board.
   *
   * @param projectId the board's project
   * @param viewer the user who opens the board's « Group by »
   * @param locale the viewer's locale, for the labels
   * @return the options, empty when the plugin offers none
   */
  List<TaskGroupOption> getGroupOptions(long projectId, Identity viewer, Locale locale);

  /**
   * Checks the syntax of an option key, so a malformed stored grouping is
   * refused when it is saved. It does not check that the option is offered
   * now.
   *
   * @param optionKey the key, as a client sent it
   * @return true when the key has the shape of one of the plugin's options
   */
  boolean isWellFormed(String optionKey);

  /**
   * Groups a page of a project's tasks by one of the plugin's options.
   *
   * @param projectId the board's project
   * @param optionKey the option's key
   * @param taskIds the ids of the page's tasks, which the viewer's query
   *          returned
   * @param viewer the user who views the board
   * @param locale the viewer's locale, for the labels
   * @return the groups, empty when the option is not offered to the viewer on
   *         this board (the page is then shown ungrouped)
   */
  Optional<TaskGroups> group(long projectId, String optionKey, List<Long> taskIds, Identity viewer, Locale locale);

}
