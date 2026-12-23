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
package org.exoplatform.task.service;

/**
 * The data of the {@link org.exoplatform.task.util.TaskUtil#TASK_PROJECT_CHANGED}
 * event: a task that left a project for another one.
 *
 * @param taskId the task id
 * @param formerProjectId the id of the project the task left, 0 when it had none
 * @param newProjectId the id of the project the task is in now, 0 when it has
 *          none; an update that gives no status keeps the project
 */
public record TaskProjectPayload(long taskId, long formerProjectId, long newProjectId) {
}
