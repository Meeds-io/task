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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.services.listener.ListenerService;
import org.exoplatform.services.security.Identity;
import org.exoplatform.task.dao.DAOHandler;
import org.exoplatform.task.service.impl.TaskServiceImpl;
import org.exoplatform.task.storage.TaskStorage;

import io.meeds.task.plugin.TaskCreatorAccessPlugin;

/**
 * Pins which tasks keep the access of a creator outside their space: those a
 * registered plugin names, and none when no plugin answers or one fails
 * (EXO-97360).
 */
@RunWith(MockitoJUnitRunner.class)
public class TaskCreatorAccessTest {

  private static final Identity   USER = new Identity("creator");

  @Mock
  private TaskStorage             taskStorage;

  @Mock
  private DAOHandler              daoHandler;

  @Mock
  private ListenerService         listenerService;

  @Mock
  private TaskCreatorAccessPlugin plugin;

  @Mock
  private TaskCreatorAccessPlugin otherPlugin;

  private TaskService             taskService;

  /**
   * Builds the service with no plugin.
   */
  @Before
  public void setUp() {
    taskService = new TaskServiceImpl(taskStorage, daoHandler, listenerService);
  }

  /**
   * With no plugin, no task keeps its creator's access, and none is looked up.
   */
  @Test
  public void keepsNothingWithNoPlugin() {
    assertFalse(taskService.isCreatorAccessKept(1L));
    assertEquals(List.of(), taskService.getKeptCreatedTaskIds(USER));
    verify(taskStorage, never()).findCreatedTaskIdsOutsideSpaces(any(), anyInt());
  }

  /**
   * A task is kept when any of the plugins names it.
   */
  @Test
  public void keepsATaskAnyPluginNames() {
    taskService.addCreatorAccessPlugin(plugin);
    taskService.addCreatorAccessPlugin(otherPlugin);
    when(plugin.getKeptTaskIds(List.of(1L))).thenReturn(Set.of());
    when(otherPlugin.getKeptTaskIds(List.of(1L))).thenReturn(Set.of(1L));
    when(plugin.getKeptTaskIds(List.of(2L))).thenReturn(Set.of());
    when(otherPlugin.getKeptTaskIds(List.of(2L))).thenReturn(Set.of());

    assertTrue(taskService.isCreatorAccessKept(1L));
    assertFalse(taskService.isCreatorAccessKept(2L));
  }

  /**
   * An answer about another task than the one asked opens nothing.
   */
  @Test
  public void ignoresATaskThatWasNotAsked() {
    taskService.addCreatorAccessPlugin(plugin);
    when(plugin.getKeptTaskIds(List.of(1L))).thenReturn(Set.of(2L));

    assertFalse(taskService.isCreatorAccessKept(1L));
  }

  /**
   * A plugin that fails keeps nothing, and does not hide another one's answer.
   */
  @Test
  public void aFailingPluginKeepsNothing() {
    taskService.addCreatorAccessPlugin(plugin);
    when(plugin.getKeptTaskIds(any())).thenThrow(new IllegalStateException("failure"));
    assertFalse(taskService.isCreatorAccessKept(1L));

    taskService.addCreatorAccessPlugin(otherPlugin);
    when(otherPlugin.getKeptTaskIds(List.of(1L))).thenReturn(Set.of(1L));
    assertTrue(taskService.isCreatorAccessKept(1L));
  }

  /**
   * The kept tasks of a user are, among those created outside their spaces, the
   * ones a plugin names, asked in one call and in the order read.
   */
  @Test
  public void listsTheKeptTasksOfAUser() {
    taskService.addCreatorAccessPlugin(plugin);
    when(taskStorage.findCreatedTaskIdsOutsideSpaces(USER, TaskService.MAX_KEPT_CREATED_TASKS)).thenReturn(List.of(9L, 8L, 7L));
    when(plugin.getKeptTaskIds(List.of(9L, 8L, 7L))).thenReturn(Set.of(7L, 9L, 5L));

    assertEquals(List.of(9L, 7L), taskService.getKeptCreatedTaskIds(USER));
  }

  /**
   * A user with no task outside their spaces costs no call to the plugins, and
   * no user has no kept task.
   */
  @Test
  public void asksNoPluginAboutNoTask() {
    taskService.addCreatorAccessPlugin(plugin);
    when(taskStorage.findCreatedTaskIdsOutsideSpaces(USER, TaskService.MAX_KEPT_CREATED_TASKS)).thenReturn(List.of());

    assertEquals(List.of(), taskService.getKeptCreatedTaskIds(USER));
    assertEquals(List.of(), taskService.getKeptCreatedTaskIds(null));
    verify(plugin, never()).getKeptTaskIds(any());
  }

  /**
   * A null plugin is refused when registered, not when a task is read.
   */
  @Test
  public void refusesANullPlugin() {
    assertThrows(IllegalArgumentException.class, () -> taskService.addCreatorAccessPlugin(null));
  }
}
