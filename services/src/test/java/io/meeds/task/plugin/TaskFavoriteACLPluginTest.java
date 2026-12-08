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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.MockitoAnnotations;

import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.services.security.Identity;
import org.exoplatform.services.security.MembershipEntry;
import org.exoplatform.social.core.metadata.favorite.FavoriteServiceImpl;
import org.exoplatform.social.metadata.MetadataService;
import org.exoplatform.social.metadata.favorite.FavoriteService;
import org.exoplatform.task.domain.Task;
import org.exoplatform.task.dto.ProjectDto;
import org.exoplatform.task.dto.StatusDto;
import org.exoplatform.task.dto.TaskDto;
import org.exoplatform.task.exception.EntityNotFoundException;
import org.exoplatform.task.service.TaskService;

import jakarta.annotation.PostConstruct;

/**
 * A task is marked as favorite only by a user who can view it: a task the user
 * cannot view and a task that does not exist are refused alike.
 */
public class TaskFavoriteACLPluginTest {

  private static final long          TASK_ID = 12L;

  @Mock
  private FavoriteService            favoriteService;

  @Mock
  private TaskService                taskService;

  @InjectMocks
  private TaskFavoriteACLPlugin      plugin;

  private ProjectDto                 project;

  private MockedStatic<CommonsUtils> commonsUtils;

  /**
   * A task created by mary, in a project nobody here can view, with no
   * assignee, coworker or mention.
   *
   * @throws EntityNotFoundException never, the stubbing signature only
   */
  @Before
  public void setUp() throws EntityNotFoundException {
    MockitoAnnotations.openMocks(this);
    project = mock(ProjectDto.class);
    StatusDto status = mock(StatusDto.class);
    when(status.getProject()).thenReturn(project);
    TaskDto task = mock(TaskDto.class);
    when(task.getId()).thenReturn(TASK_ID);
    when(task.getStatus()).thenReturn(status);
    when(task.getCreatedBy()).thenReturn("mary");
    when(taskService.getTask(TASK_ID)).thenReturn(task);
    when(taskService.getMentionedUsers(TASK_ID)).thenReturn(Set.of());
    when(taskService.getCoworker(TASK_ID)).thenReturn(Set.of());
    UserACL userAcl = mock(UserACL.class);
    when(userAcl.getAdminGroups()).thenReturn("/platform/administrators");
    commonsUtils = mockStatic(CommonsUtils.class);
    commonsUtils.when(() -> CommonsUtils.getService(UserACL.class)).thenReturn(userAcl);
    plugin.init();
  }

  /**
   * Releases the static lookup.
   */
  @After
  public void tearDown() {
    commonsUtils.close();
  }

  /**
   * The plugin registers itself for the {@code task} favorites. Mutant: the
   * registration removed, or another entity type.
   */
  @Test
  public void testRegistration() {
    verify(favoriteService).addFavoriteACLPlugin(plugin);
    assertEquals("task", plugin.getEntityType());
  }

  /**
   * The registration runs at startup: the framework calls {@code init}, a test
   * calling it by hand cannot see the annotation removed. Mutant: the
   * {@code @PostConstruct} removed.
   *
   * @throws Exception never, the reflection signature only
   */
  @Test
  public void testRegistrationRunsAtStartup() throws Exception {
    assertTrue(TaskFavoriteACLPlugin.class.getMethod("init").isAnnotationPresent(PostConstruct.class));
  }

  /**
   * The creator of the task keeps adding it to their favorites. Mutant: the
   * view right replaced by a refusal.
   */
  @Test
  public void testTheCreatorOfATaskCanFavoriteIt() {
    assertTrue(plugin.canCreateFavorite(identity("mary"), "12"));
  }

  /**
   * A member of the task's project keeps adding its tasks to their favorites.
   */
  @Test
  public void testAMemberOfTheProjectCanFavoriteATaskOfTheProject() {
    Identity john = identity("john");
    when(project.canView(john)).thenReturn(true);
    assertTrue(plugin.canCreateFavorite(john, "12"));
  }

  /**
   * A user mentioned in the task keeps adding it to their favorites.
   */
  @Test
  public void testAMentionedUserCanFavoriteTheTask() {
    when(taskService.getMentionedUsers(TASK_ID)).thenReturn(Set.of("sam"));
    assertTrue(plugin.canCreateFavorite(identity("sam"), "12"));
  }

  /**
   * A platform administrator keeps adding any task to their favorites.
   */
  @Test
  public void testAPlatformAdministratorCanFavoriteTheTask() {
    Identity admin = new Identity("root", List.of(new MembershipEntry("/platform/administrators", "member")));
    assertTrue(plugin.canCreateFavorite(admin, "12"));
  }

  /**
   * A task the user cannot view is refused. Mutant: the view right removed,
   * the plugin answering {@code true} for a task that exists.
   */
  @Test
  public void testAUserWhoCannotViewTheTaskCannotFavoriteIt() {
    assertFalse(plugin.canCreateFavorite(identity("john"), "12"));
  }

  /**
   * A task that does not exist is refused, with the answer of a task the user
   * cannot view. Mutant: the not-found case answering {@code true}.
   *
   * @throws EntityNotFoundException never, the stubbing signature only
   */
  @Test
  public void testAMissingTaskIsRefused() throws EntityNotFoundException {
    when(taskService.getTask(99L)).thenThrow(new EntityNotFoundException(99L, Task.class));
    assertFalse(plugin.canCreateFavorite(identity("mary"), "99"));
  }

  /**
   * A store answering no task is refused like a missing one.
   *
   * @throws EntityNotFoundException never, the stubbing signature only
   */
  @Test
  public void testANullTaskIsRefused() throws EntityNotFoundException {
    when(taskService.getTask(98L)).thenReturn(null);
    assertFalse(plugin.canCreateFavorite(identity("mary"), "98"));
  }

  /**
   * Without an identity nothing is allowed, and no task is read. Mutant: the
   * identity guard removed.
   *
   * @throws EntityNotFoundException never, the verification signature only
   */
  @Test
  public void testNoIdentityIsRefusedWithoutLookup() throws EntityNotFoundException {
    assertFalse(plugin.canCreateFavorite(null, "12"));
    verify(taskService, never()).getTask(anyLong());
  }

  /**
   * An identifier that is not a task number is refused with no lookup, an
   * out-of-range number included. Mutant: the number format failure left
   * uncaught, or the identifier read leniently ({@code +12}, or digits other
   * than ASCII ones).
   *
   * @throws EntityNotFoundException never, the verification signature only
   */
  @Test
  public void testMalformedIdsAreRefusedWithoutLookup() throws EntityNotFoundException {
    Identity mary = identity("mary");
    assertFalse(plugin.canCreateFavorite(mary, "abc"));
    assertFalse(plugin.canCreateFavorite(mary, "12abc"));
    assertFalse(plugin.canCreateFavorite(mary, "+12"));
    assertFalse(plugin.canCreateFavorite(mary, "-12"));
    assertFalse(plugin.canCreateFavorite(mary, "1.2"));
    assertFalse(plugin.canCreateFavorite(mary, " "));
    assertFalse(plugin.canCreateFavorite(mary, ""));
    assertFalse(plugin.canCreateFavorite(mary, null));
    assertFalse(plugin.canCreateFavorite(mary, "99999999999999999999"));
    assertFalse(plugin.canCreateFavorite(mary, "١٢"));
    verify(taskService, never()).getTask(anyLong());
  }

  /**
   * The favorite service the REST endpoint asks answers through this plugin
   * for the {@code task} type: a task the user cannot view and a task that does
   * not exist are refused, a task the user can view is allowed. Mutant: the
   * plugin registered under another type, which leaves the service answering
   * {@code true} for every task.
   *
   * @throws EntityNotFoundException never, the stubbing signature only
   */
  @Test
  public void testTheFavoriteServiceAnswersThroughThePlugin() throws EntityNotFoundException {
    when(taskService.getTask(99L)).thenThrow(new EntityNotFoundException(99L, Task.class));
    FavoriteServiceImpl service = new FavoriteServiceImpl(mock(MetadataService.class));
    service.addFavoriteACLPlugin(plugin);
    assertTrue(service.canCreateFavorite(identity("mary"), "task", "12"));
    assertFalse(service.canCreateFavorite(identity("john"), "task", "12"));
    assertFalse(service.canCreateFavorite(identity("mary"), "task", "99"));
  }

  /**
   * @param userId a user
   * @return the user's identity, a member of the platform's users only
   */
  private static Identity identity(String userId) {
    return new Identity(userId, List.of(new MembershipEntry("/platform/users", "member")));
  }

}
