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
package io.meeds.task.mcp;

/**
 * A move of a task to a column refused in the words the model reads: both or
 * neither of a status id and name given, or a name several columns of the
 * task's board have. Its type tells such a refusal apart from a failure of a
 * service the move is resolved with, so the precheck relays only the
 * refusals it wrote (EXO-95105); the tool sees an
 * {@link IllegalArgumentException} as before.
 */
class TaskStatusMoveRefusedException extends IllegalArgumentException {

  private static final long serialVersionUID = 4529168346123590107L;

  /**
   * @param message the refusal, as the model reads it
   */
  TaskStatusMoveRefusedException(String message) {
    super(message);
  }

}
