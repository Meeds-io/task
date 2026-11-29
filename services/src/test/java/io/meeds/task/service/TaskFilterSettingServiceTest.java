/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2026 Meeds Association contact@meeds.io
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
import static org.junit.Assert.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.commons.api.settings.SettingService;
import org.exoplatform.commons.api.settings.SettingValue;
import org.exoplatform.commons.api.settings.data.Context;
import org.exoplatform.commons.api.settings.data.Scope;
import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.services.security.Identity;
import org.exoplatform.task.dto.ProjectDto;
import org.exoplatform.task.exception.EntityNotFoundException;
import org.exoplatform.task.service.ProjectService;

import io.meeds.task.model.TaskFilterSetting;
import io.meeds.task.storage.TaskFilterSettingStorage;

@RunWith(MockitoJUnitRunner.class)
public class TaskFilterSettingServiceTest {

  private static final String      USERNAME = "john";

  private static final long        PROJECT_ID = 5L;

  @Mock
  private SettingService           settingService;

  @Mock
  private ProjectService           projectService;

  @Mock
  private UserACL                  userAcl;

  @Mock
  private ProjectDto               project;

  @Mock
  private Identity                 identity;

  private TaskFilterSettingService taskFilterSettingService;

  private TaskGroupExtensionService taskGroupExtensionService;

  @Before
  public void setUp() {
    taskGroupExtensionService = new TaskGroupExtensionService(projectService);
    taskFilterSettingService = new TaskFilterSettingService(new TaskFilterSettingStorage(settingService),
                                                            projectService,
                                                            userAcl,
                                                            taskGroupExtensionService);
  }

  @Test
  public void saveSettingRefusesAnUnknownGroupBy() {
    TaskFilterSetting setting = new TaskFilterSetting(0, "list", "' OR 1=1", "title");

    IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                      () -> taskFilterSettingService.saveSetting(setting, USERNAME));

    assertEquals("task.filter.groupBy.invalid", exception.getMessage());
    verify(settingService, never()).set(any(), any(), anyString(), any());
  }

  @Test
  public void saveSettingRefusesAnUnknownOrderBy() {
    TaskFilterSetting setting = new TaskFilterSetting(0, "list", "dueDate", "createdBy");

    IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                      () -> taskFilterSettingService.saveSetting(setting, USERNAME));

    assertEquals("task.filter.orderBy.invalid", exception.getMessage());
    verify(settingService, never()).set(any(), any(), anyString(), any());
  }

  @Test
  public void saveSettingRefusesAnUnknownTabView() {
    TaskFilterSetting setting = new TaskFilterSetting(0, "../../other", "dueDate", "title");

    IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                      () -> taskFilterSettingService.saveSetting(setting, USERNAME));

    assertEquals("task.filter.tabView.invalid", exception.getMessage());
    verify(settingService, never()).set(any(), any(), anyString(), any());
  }

  @Test
  public void saveSettingRefusesANegativeProjectId() {
    TaskFilterSetting setting = new TaskFilterSetting(-2, "list", "dueDate", "title");

    IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                      () -> taskFilterSettingService.saveSetting(setting, USERNAME));

    assertEquals("task.filter.projectId.invalid", exception.getMessage());
    verify(settingService, never()).set(any(), any(), anyString(), any());
  }

  @Test
  public void saveSettingRefusesAProjectTheUserCannotView() throws Exception {
    TaskFilterSetting setting = new TaskFilterSetting(PROJECT_ID, "board", "dueDate", "title");
    when(projectService.getProject(PROJECT_ID)).thenReturn(project);
    when(userAcl.getUserIdentity(USERNAME)).thenReturn(identity);
    when(project.canView(identity)).thenReturn(false);

    assertHidden( () -> taskFilterSettingService.saveSetting(setting, USERNAME));

    verify(settingService, never()).set(any(), any(), anyString(), any());
  }

  @Test
  public void saveSettingRefusesAProjectThatDoesNotExist() throws Exception {
    TaskFilterSetting setting = new TaskFilterSetting(PROJECT_ID, "board", "dueDate", "title");
    when(projectService.getProject(PROJECT_ID)).thenThrow(new EntityNotFoundException(PROJECT_ID, ProjectDto.class));

    assertHidden(() -> taskFilterSettingService.saveSetting(setting, USERNAME));

    verify(settingService, never()).set(any(), any(), anyString(), any());
  }

  @Test
  public void saveSettingRefusesAProjectWhenTheUserHasNoAclIdentity() throws Exception {
    TaskFilterSetting setting = new TaskFilterSetting(PROJECT_ID, "board", "dueDate", "title");
    when(projectService.getProject(PROJECT_ID)).thenReturn(project);
    when(userAcl.getUserIdentity(USERNAME)).thenReturn(null);

    assertHidden( () -> taskFilterSettingService.saveSetting(setting, USERNAME));

    verify(project, never()).canView(any());
    verify(settingService, never()).set(any(), any(), anyString(), any());
  }

  @Test
  public void saveSettingAnswersTheProjectRefusalBeforeTheValueRefusal() throws Exception {
    TaskFilterSetting setting = new TaskFilterSetting(PROJECT_ID, "board", "' OR 1=1", "title");
    when(projectService.getProject(PROJECT_ID)).thenReturn(project);
    when(userAcl.getUserIdentity(USERNAME)).thenReturn(identity);
    when(project.canView(identity)).thenReturn(false);

    assertHidden( () -> taskFilterSettingService.saveSetting(setting, USERNAME));

    verify(settingService, never()).set(any(), any(), anyString(), any());
  }

  @Test
  public void saveSettingStoresTheFilterOfAViewableProject() throws Exception {
    TaskFilterSetting setting = new TaskFilterSetting(PROJECT_ID, "board", "dueDate", "title");
    when(projectService.getProject(PROJECT_ID)).thenReturn(project);
    when(userAcl.getUserIdentity(USERNAME)).thenReturn(identity);
    when(project.canView(identity)).thenReturn(true);

    TaskFilterSetting saved = taskFilterSettingService.saveSetting(setting, USERNAME);

    assertEquals(setting, saved);
    ArgumentCaptor<SettingValue> value = ArgumentCaptor.forClass(SettingValue.class);
    verify(settingService).set(eq(Context.USER.id(USERNAME)),
                               eq(Scope.APPLICATION.id("task-5-board")),
                               eq("filterTask"),
                               value.capture());
    JSONObject stored = new JSONObject(value.getValue().getValue().toString());
    assertEquals("dueDate", stored.getString("groupBy"));
    assertEquals("title", stored.getString("orderBy"));
    assertEquals("5", stored.getString("projectId"));
    assertEquals("board", stored.getString("tabView"));
  }

  @Test
  public void saveSettingStoresTheTasksFilterUnderTheNoProjectScope() throws Exception {
    TaskFilterSetting setting = new TaskFilterSetting(0, "list", "assignee", "priority");

    taskFilterSettingService.saveSetting(setting, USERNAME);

    verify(settingService).set(eq(Context.USER.id(USERNAME)),
                               eq(Scope.APPLICATION.id("task-None-list")),
                               eq("filterTask"),
                               any());
  }

  @Test
  public void getSettingReturnsTheStoredFilter() throws Exception {
    doReturn(storedValue("{\"groupBy\":\"assignee\",\"orderBy\":\"priority\"}")).when(settingService)
                                                                                 .get(Context.USER.id(USERNAME),
                                                                                      Scope.APPLICATION.id("task-None-list"),
                                                                                      "filterTask");

    TaskFilterSetting setting = taskFilterSettingService.getSetting(0, "list", USERNAME);

    assertEquals(new TaskFilterSetting(0, "list", "assignee", "priority"), setting);
  }

  @Test
  public void getSettingDropsAValueWrittenAroundTheEndpoint() throws Exception {
    doReturn(storedValue("{\"groupBy\":\"' OR 1=1\",\"orderBy\":\"drop\"}")).when(settingService)
                                                                            .get(Context.USER.id(USERNAME),
                                                                                 Scope.APPLICATION.id("task-None-list"),
                                                                                 "filterTask");

    TaskFilterSetting setting = taskFilterSettingService.getSetting(0, "list", USERNAME);

    assertEquals(new TaskFilterSetting(0, "list", "", ""), setting);
  }

  @Test
  public void getSettingReturnsAnEmptyFilterWhenNothingIsStored() throws Exception {
    TaskFilterSetting setting = taskFilterSettingService.getSetting(0, "list", USERNAME);

    assertEquals(new TaskFilterSetting(0, "list", "", ""), setting);
  }

  @Test
  public void getSettingAnswersTheProjectRefusalBeforeTheTabViewRefusal() throws Exception {
    when(projectService.getProject(PROJECT_ID)).thenReturn(project);
    when(userAcl.getUserIdentity(USERNAME)).thenReturn(identity);
    when(project.canView(identity)).thenReturn(false);

    assertHidden(
                 () -> taskFilterSettingService.getSetting(PROJECT_ID, "../../other", USERNAME));

    verify(settingService, never()).get(any(), any(), anyString());
  }

  @Test
  public void getSettingRefusesAProjectTheUserCannotView() throws Exception {
    when(projectService.getProject(PROJECT_ID)).thenReturn(project);
    when(userAcl.getUserIdentity(USERNAME)).thenReturn(identity);
    when(project.canView(identity)).thenReturn(false);

    assertHidden( () -> taskFilterSettingService.getSetting(PROJECT_ID, "list", USERNAME));

    verify(settingService, never()).get(any(), any(), anyString());
  }

  /**
   * A well-formed contributed key of a registered plugin is saved as sent,
   * whether or not the option is offered now: only its syntax is checked.
   */
  @Test
  public void saveSettingStoresAWellFormedExtensionKey() throws Exception {
    registerFormsPlugin();
    viewableProject();
    TaskFilterSetting setting = new TaskFilterSetting(PROJECT_ID, "board", "ext:forms.field:3.7", "title");

    TaskFilterSetting saved = taskFilterSettingService.saveSetting(setting, USERNAME);

    assertEquals("ext:forms.field:3.7", saved.groupBy());
    ArgumentCaptor<SettingValue> value = ArgumentCaptor.forClass(SettingValue.class);
    verify(settingService).set(any(), any(), eq("filterTask"), value.capture());
    assertEquals("ext:forms.field:3.7", new JSONObject(value.getValue().getValue().toString()).getString("groupBy"));
  }

  /**
   * A contributed key its plugin finds malformed is refused, and so is any
   * contributed key outside a project.
   */
  @Test
  public void saveSettingRefusesAMalformedExtensionKeyOrOneOutsideAProject() throws Exception {
    io.meeds.task.plugin.TaskGroupPlugin plugin = registerFormsPlugin();
    when(plugin.isWellFormed("x.y")).thenReturn(false);
    viewableProject();

    IllegalArgumentException malformed =
                                        assertThrows(IllegalArgumentException.class,
                                                     () -> taskFilterSettingService.saveSetting(new TaskFilterSetting(PROJECT_ID,
                                                                                                                      "board",
                                                                                                                      "ext:forms.field:x.y",
                                                                                                                      ""),
                                                                                                USERNAME));
    IllegalArgumentException noProject =
                                        assertThrows(IllegalArgumentException.class,
                                                     () -> taskFilterSettingService.saveSetting(new TaskFilterSetting(0,
                                                                                                                      "list",
                                                                                                                      "ext:forms.field:3.7",
                                                                                                                      ""),
                                                                                                USERNAME));

    assertEquals("task.filter.groupBy.invalid", malformed.getMessage());
    assertEquals("task.filter.groupBy.invalid", noProject.getMessage());
    verify(settingService, never()).set(any(), any(), anyString(), any());
  }

  /**
   * An option key holding {@code &} is refused on save even when the plugin's
   * own syntax check accepts it.
   */
  @Test
  public void saveSettingRefusesAnExtensionKeyOutsideTheCharsetWhateverThePluginSays() throws Exception {
    registerFormsPlugin();
    viewableProject();

    IllegalArgumentException exception =
                                       assertThrows(IllegalArgumentException.class,
                                                    () -> taskFilterSettingService.saveSetting(new TaskFilterSetting(PROJECT_ID,
                                                                                                                     "board",
                                                                                                                     "ext:forms.field:3&7",
                                                                                                                     ""),
                                                                                               USERNAME));

    assertEquals("task.filter.groupBy.invalid", exception.getMessage());
  }

  /**
   * A contributed key whose plugin is not registered is saved as {@code ""},
   * so a sort-only change from a browser still holding it is no error.
   */
  @Test
  public void saveSettingStoresAnExtensionKeyOfNoPluginAsEmpty() throws Exception {
    viewableProject();

    TaskFilterSetting saved = taskFilterSettingService.saveSetting(new TaskFilterSetting(PROJECT_ID,
                                                                                         "board",
                                                                                         "ext:forms.field:3.7",
                                                                                         "title"),
                                                                   USERNAME);

    assertEquals("", saved.groupBy());
    assertEquals("title", saved.orderBy());
  }

  /**
   * A stored contributed key reads back unchanged while its plugin is
   * registered, and as {@code ""} once it is gone.
   */
  @Test
  public void getSettingReadsAStoredExtensionKeyOnlyWhileItsPluginIsRegistered() throws Exception {
    viewableProject();
    doReturn(storedValue("{\"groupBy\":\"ext:forms.field:3.7\",\"orderBy\":\"title\"}")).when(settingService)
                                                                                         .get(Context.USER.id(USERNAME),
                                                                                              Scope.APPLICATION.id("task-5-board"),
                                                                                              "filterTask");

    assertEquals("", taskFilterSettingService.getSetting(PROJECT_ID, "board", USERNAME).groupBy());
    registerFormsPlugin();
    assertEquals("ext:forms.field:3.7", taskFilterSettingService.getSetting(PROJECT_ID, "board", USERNAME).groupBy());
  }

  /**
   * Registers a grouping plugin under {@code forms.field} that accepts the
   * option key {@code 3.7}.
   */
  private io.meeds.task.plugin.TaskGroupPlugin registerFormsPlugin() {
    io.meeds.task.plugin.TaskGroupPlugin plugin = org.mockito.Mockito.mock(io.meeds.task.plugin.TaskGroupPlugin.class,
                                                                          org.mockito.Mockito.withSettings().lenient());
    when(plugin.getId()).thenReturn("forms.field");
    when(plugin.isWellFormed("3.7")).thenReturn(true);
    taskGroupExtensionService.addPlugin(plugin);
    return plugin;
  }

  /**
   * Stubs the project as one the user views.
   */
  private void viewableProject() throws Exception {
    when(projectService.getProject(PROJECT_ID)).thenReturn(project);
    when(userAcl.getUserIdentity(USERNAME)).thenReturn(identity);
    when(project.canView(identity)).thenReturn(true);
  }

  /**
   * Asserts that a refusal is the one a missing project gets, so a hidden
   * project is not told from a missing one.
   */
  private static void assertHidden(org.junit.function.ThrowingRunnable call) {
    ObjectNotFoundException exception = assertThrows(ObjectNotFoundException.class, call);
    assertEquals("task.filter.project.notFound", exception.getMessage());
  }

  private SettingValue<String> storedValue(String json) {
    return SettingValue.create(json);
  }

}
