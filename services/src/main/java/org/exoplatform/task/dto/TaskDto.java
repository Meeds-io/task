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
package org.exoplatform.task.dto;

import java.io.Serializable;
import java.util.Date;
import java.util.HashSet;
import java.util.Set;

import org.exoplatform.task.domain.Priority;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TaskDto implements Serializable {

  private static final long serialVersionUID = -1137676834189711097L;

  private long        id;

  private String      title;

  private String      description;

  private Priority    priority;

  private String      context;

  private String      assignee;

  private StatusDto   status;

  private int         rank;

  private boolean     completed;

  private Set<String> coworker;

  private Set<String> watcher;

  private String      createdBy;

  private Date        createdTime;

  private Date        startDate;

  private Date        endDate;

  private Date        dueDate;

  private String      activityId;

  private boolean     favorite;

  /**
   * Whether the reader the task was read for may edit it. Set, for that
   * reader, on the task the card read returns and on every row a read with
   * details returns (the lists and boards), and null on any other read and on
   * a write's answer; never stored, never read by a write.
   */
  private Boolean     editable;

  /**
   * Whether the reader the task was read for may comment on it: anyone who may
   * edit it, and its creator outside the space of its project when the task
   * keeps its creator's access. Set and null on the same reads as
   * {@link #editable}; never stored, never read by a write.
   */
  private Boolean     commentable;

  public TaskDto clone() { // NOSONAR
    return new TaskDto(id,
                       title,
                       description,
                       priority,
                       context,
                       assignee,
                       status,
                       rank,
                       completed,
                       coworker == null ? null : new HashSet<>(coworker),
                       watcher == null ? null : new HashSet<>(watcher),
                       createdBy,
                       createdTime,
                       startDate,
                       endDate,
                       dueDate,
                       activityId,
                       favorite,
                       editable,
                       commentable);
  }

}
