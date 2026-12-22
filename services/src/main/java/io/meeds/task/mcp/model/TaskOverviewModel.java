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
package io.meeds.task.mcp.model;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Every task a {@code list_assigned_tasks} call selects, counted by due
 * period, by priority and by board, for an answer that does not read the
 * pages after the first one (EXO-98009).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonPropertyOrder({ "due_periods", "priorities", "projects", "projects_not_listed", "personal_count" })
public class TaskOverviewModel {

  /**
   * The five due periods, always in this order: overdue, open tasks only,
   * this week, next week, later, no due date.
   */
  @JsonProperty("due_periods")
  private List<TaskOverviewCountModel> duePeriods;

  /**
   * The four priorities, always from high to none, the tasks saved with no
   * priority counted under none.
   */
  private List<TaskOverviewCountModel> priorities;

  /**
   * The boards holding the most of these tasks, the most first,
   * {@value io.meeds.task.mcp.TaskMcpTool#MAX_OVERVIEW_PROJECTS} at most.
   */
  private List<TaskOverviewCountModel> projects;

  /** The boards holding such tasks that {@code projects} leaves out. */
  @JsonProperty("projects_not_listed")
  private int                          projectsNotListed;

  /** The personal tasks among them, on no board. */
  @JsonProperty("personal_count")
  private long                         personalCount;

}
