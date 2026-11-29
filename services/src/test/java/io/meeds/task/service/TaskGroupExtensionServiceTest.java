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
package io.meeds.task.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.services.security.Identity;
import org.exoplatform.task.dto.ProjectDto;
import org.exoplatform.task.exception.EntityNotFoundException;
import org.exoplatform.task.model.GroupKey;
import org.exoplatform.task.service.ProjectService;

import io.meeds.task.model.TaskGroup;
import io.meeds.task.model.TaskGroupOption;
import io.meeds.task.model.TaskGroups;
import io.meeds.task.plugin.TaskGroupPlugin;

@RunWith(MockitoJUnitRunner.class)
public class TaskGroupExtensionServiceTest {

  private static final long         PROJECT_ID = 5L;

  private static final String       KEY        = "ext:forms.field:3.7";

  @Mock
  private ProjectService            projectService;

  @Mock
  private ProjectDto                project;

  @Mock
  private TaskGroupPlugin           plugin;

  private final Identity            viewer     = new Identity("john");

  private TaskGroupExtensionService service;

  @Before
  public void setUp() {
    service = new TaskGroupExtensionService(projectService);
    when(plugin.getId()).thenReturn("forms.field");
    service.addPlugin(plugin);
  }

  /**
   * A viewer who does not view the project, a missing project and a missing
   * viewer are refused alike, before any plugin call, on the options and on
   * the grouping.
   */
  @Test
  public void noPluginCallWithoutProjectView() throws Exception {
    when(projectService.getProject(PROJECT_ID)).thenReturn(project);
    when(project.canView(viewer)).thenReturn(false);
    when(projectService.getProject(6L)).thenThrow(new EntityNotFoundException(6L, ProjectDto.class));
    when(plugin.isWellFormed("3.7")).thenReturn(true);

    assertThrows(ObjectNotFoundException.class, () -> service.getGroupOptions(PROJECT_ID, viewer, Locale.ENGLISH));
    assertThrows(ObjectNotFoundException.class, () -> service.getGroupOptions(6L, viewer, Locale.ENGLISH));
    assertThrows(ObjectNotFoundException.class, () -> service.getGroupOptions(PROJECT_ID, null, Locale.ENGLISH));
    assertTrue(service.group(PROJECT_ID, KEY, List.of(1L), Long::longValue, viewer, Locale.ENGLISH).isEmpty());
    assertTrue(service.group(6L, KEY, List.of(1L), Long::longValue, viewer, Locale.ENGLISH).isEmpty());
    assertTrue(service.group(PROJECT_ID, KEY, List.of(1L), Long::longValue, null, Locale.ENGLISH).isEmpty());

    verify(plugin, never()).getGroupOptions(anyLong(), nullable(Identity.class), any());
    verify(plugin, never()).group(anyLong(), anyString(), anyList(), nullable(Identity.class), any());
  }

  /** A second plugin under a registered id is refused. */
  @Test
  public void aDuplicateIdIsRefused() {
    TaskGroupPlugin other = mock(TaskGroupPlugin.class);
    when(other.getId()).thenReturn("forms.field");

    assertThrows(IllegalArgumentException.class, () -> service.addPlugin(other));
  }

  /**
   * A plugin id holding a character that would make a grouping key
   * ambiguous, or that the board's unencoded query string would corrupt, is
   * refused at registration.
   */
  @Test
  public void aPluginIdOutsideItsCharsetIsRefused() {
    for (String id : List.of("a:b", "a&b", "a#b", "a+b", "a b")) {
      TaskGroupPlugin other = mock(TaskGroupPlugin.class);
      when(other.getId()).thenReturn(id);
      assertThrows(id, IllegalArgumentException.class, () -> service.addPlugin(other));
      assertFalse(id, service.hasPlugin("ext:" + id + ":k"));
    }
    TaskGroupPlugin valid = mock(TaskGroupPlugin.class);
    when(valid.getId()).thenReturn("Valid.id_2-x");
    service.addPlugin(valid);
    assertTrue(service.hasPlugin("ext:Valid.id_2-x:k"));
  }

  /**
   * The cards the plugin left out go to « No value », last, valued
   * {@code ext:none}; a plugin group labelled « No value » keeps its own
   * value and its cards; a card in two groups is in each; a group no card
   * holds is left out; the plugin's order is kept, with ranks following it.
   */
  @Test
  public void groupsKeepThePluginOrderAndAppendNoValue() throws Exception {
    viewable();
    when(plugin.isWellFormed("3.7")).thenReturn(true);
    List<TaskGroup> groups = List.of(new TaskGroup("zeta", "Zeta"),
                                     new TaskGroup("empty", "Empty"),
                                     new TaskGroup("nv", "No value"),
                                     new TaskGroup("alpha", "Alpha"));
    Map<Long, List<String>> taskGroups = Map.of(1L, List.of("alpha", "zeta"), 2L, List.of("nv"), 3L, List.of("unknown"));
    when(plugin.group(eq(PROJECT_ID),
                      eq("3.7"),
                      eq(List.of(1L, 2L, 3L, 4L)),
                      eq(viewer),
                      eq(Locale.ENGLISH))).thenReturn(Optional.of(new TaskGroups(groups, taskGroups)));

    Map<GroupKey, List<Long>> result = service.group(PROJECT_ID,
                                                     KEY,
                                                     List.of(1L, 2L, 3L, 4L),
                                                     Long::longValue,
                                                     viewer,
                                                     Locale.ENGLISH)
                                              .orElseThrow();

    List<GroupKey> keys = new ArrayList<>(result.keySet());
    assertEquals(List.of("ext:forms.field:zeta", "ext:forms.field:nv", "ext:forms.field:alpha", "ext:none"),
                 keys.stream().map(GroupKey::getValue).toList());
    assertEquals(List.of(0, 1, 2, 3), keys.stream().map(GroupKey::getRank).toList());
    assertEquals(List.of(1L), result.get(keys.get(0)));
    assertEquals("No value", keys.get(1).getName());
    assertEquals("label.task.group.noValue", keys.get(3).getName());
    assertEquals(List.of(2L), result.get(keys.get(1)));
    assertEquals(List.of(1L), result.get(keys.get(2)));
    assertEquals(List.of(3L, 4L), result.get(keys.get(3)));
  }

  /** A plugin failure leaves the page ungrouped. */
  @Test
  public void aPluginFailureGivesAnUngroupedAnswer() throws Exception {
    viewable();
    when(plugin.isWellFormed("3.7")).thenReturn(true);
    when(plugin.group(anyLong(), anyString(), anyList(), any(), any())).thenThrow(new IllegalStateException("boom"));

    assertTrue(service.group(PROJECT_ID, KEY, List.of(1L), Long::longValue, viewer, Locale.ENGLISH).isEmpty());
  }

  /**
   * A plugin whose syntax check fails leaves the page ungrouped and the key
   * not well formed, never a failure of the board.
   */
  @Test
  public void aPluginSyntaxCheckFailureGivesAnUngroupedAnswer() throws Exception {
    when(plugin.isWellFormed("3.7")).thenThrow(new IllegalStateException("boom"));

    assertTrue(service.group(PROJECT_ID, KEY, List.of(1L), Long::longValue, viewer, Locale.ENGLISH).isEmpty());
    assertFalse(service.isWellFormed(KEY));
    verify(plugin, never()).group(anyLong(), anyString(), anyList(), nullable(Identity.class), any());
  }

  /**
   * A key the plugin does not accept, a key holding a character outside the
   * option charset, a key of no plugin and any key outside a project are
   * never sent to the plugin.
   */
  @Test
  public void aMalformedKeyOrNoProjectIsNeverGrouped() throws Exception {
    when(plugin.isWellFormed("bad")).thenReturn(false);
    // A well-formed key, so the calls outside a project stop at the project guard, not at the key check;
    // lenient, since the guard answers before the key is ever read
    lenient().when(plugin.isWellFormed("3.7")).thenReturn(true);

    assertTrue(service.group(PROJECT_ID, "ext:forms.field:bad", List.of(1L), Long::longValue, viewer, Locale.ENGLISH).isEmpty());
    assertTrue(service.group(PROJECT_ID, "ext:forms.field:3&7", List.of(1L), Long::longValue, viewer, Locale.ENGLISH).isEmpty());
    assertTrue(service.group(PROJECT_ID, "ext:other:3.7", List.of(1L), Long::longValue, viewer, Locale.ENGLISH).isEmpty());
    assertTrue(service.group(0, KEY, List.of(1L), Long::longValue, viewer, Locale.ENGLISH).isEmpty());
    assertTrue(service.group(-2, KEY, List.of(1L), Long::longValue, viewer, Locale.ENGLISH).isEmpty());

    verify(plugin, never()).group(anyLong(), anyString(), anyList(), nullable(Identity.class), any());
    verify(projectService, never()).getProject(any());
  }

  /**
   * The options carry their full grouping key; an option whose key holds a
   * character outside {@code [A-Za-z0-9._:-]} is dropped (and logged), even
   * when the plugin's own syntax check would accept it.
   */
  @Test
  public void anOptionOutsideTheCharsetIsDropped() throws Exception {
    viewable();
    when(plugin.getGroupOptions(PROJECT_ID, viewer, Locale.ENGLISH)).thenReturn(List.of(new TaskGroupOption("3.7", "Client"),
                                                                                        new TaskGroupOption("3&8", "Stage")));

    List<TaskGroupOption> options = service.getGroupOptions(PROJECT_ID, viewer, Locale.ENGLISH);

    assertEquals(List.of(new TaskGroupOption(KEY, "Client")), options);
  }

  /**
   * A well-formed key holds a registered plugin, an option key in the charset
   * and the plugin's own syntax; any of the three failing makes it malformed.
   */
  @Test
  public void aKeyIsWellFormedOnlyWhenAllThreeChecksPass() {
    when(plugin.isWellFormed("3.7")).thenReturn(true);

    assertTrue(service.isWellFormed(KEY));
    assertFalse(service.isWellFormed("ext:forms.field:3&7"));
    assertFalse(service.isWellFormed("ext:forms.field:"));
    assertFalse(service.isWellFormed("ext:other:3.7"));
    assertFalse(service.hasPlugin("ext:other:3.7"));
    assertTrue(service.hasPlugin("ext:forms.field:anything"));
    assertFalse(service.isExtensionKey("status"));
  }

  /**
   * The « No value » group's name is a message key of task's English
   * bundle, never an English text, so no reader of the grouped answer (the
   * board, the drawer, an assistant or a REST client) can show untranslated
   * text: the board shows the group through that key.
   */
  @Test
  public void theNoValueNameIsAKeyOfTheEnglishBundle() throws Exception {
    java.util.Properties bundle = new java.util.Properties();
    try (java.io.Reader reader = java.nio.file.Files.newBufferedReader(java.nio.file.Path.of("..",
                                                                                         "webapps",
                                                                                         "src",
                                                                                         "main",
                                                                                         "resources",
                                                                                         "locale",
                                                                                         "portlet",
                                                                                         "taskManagement_en.properties"),
                                                                       java.nio.charset.StandardCharsets.UTF_8)) {
      bundle.load(reader);
    }

    assertTrue(bundle.containsKey(TaskGroupExtensionService.NO_VALUE_NAME));
    assertEquals("label.task.group.noValue", TaskGroupExtensionService.NO_VALUE_NAME);
  }

  /**
   * Stubs the project as one the viewer views.
   */
  private void viewable() throws Exception {
    when(projectService.getProject(PROJECT_ID)).thenReturn(project);
    when(project.canView(viewer)).thenReturn(true);
  }

}
