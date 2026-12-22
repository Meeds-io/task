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

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * One line of a {@link TaskOverviewModel}: how many of the tasks a listing
 * selects are in a due period, of a priority or on a board (EXO-98009).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonPropertyOrder({ "key", "name", "project_id", "project_name", "count" })
public class TaskOverviewCountModel {

  /** The due period or the priority, absent for a board. */
  @JsonInclude(Include.NON_NULL)
  private String key;

  /** The due period's name, as the answer may quote it, absent otherwise. */
  @JsonInclude(Include.NON_NULL)
  private String name;

  /** The board, absent for a due period or a priority. */
  @JsonProperty("project_id")
  @JsonInclude(Include.NON_NULL)
  private Long   projectId;

  /** The board's name, absent for a due period or a priority. */
  @JsonProperty("project_name")
  @JsonInclude(Include.NON_NULL)
  private String projectName;

  /** The tasks the listing selects that are in it. */
  private long   count;

}
