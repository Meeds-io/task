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
package io.meeds.task.mcp.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@JsonInclude(value = Include.NON_EMPTY)
public class ProjectStatus {

  @JsonProperty("status_id")
  private long   id;

  private String name;

  /**
   * The name the board shows the user, in their language: a default status's
   * label (« In Progress » for {@code InProgress}), else its name. Two
   * columns may show the same label under different names.
   */
  private String label;

  @JsonProperty("column_position")
  private int    columnPosition;

  /**
   * @param id the status's id
   * @param name its name: the stored name, or, for a task's own status, the
   *          label the board shows
   * @param columnPosition its place on the board, from 0
   */
  public ProjectStatus(long id, String name, int columnPosition) {
    this(id, name, null, columnPosition);
  }

}
