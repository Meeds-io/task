/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2027 Meeds Association contact@meeds.io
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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import org.junit.Before;
import org.junit.Test;
import org.junit.function.ThrowingRunnable;
import org.junit.runner.RunWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.portal.config.UserACL;
import org.exoplatform.services.security.Identity;
import org.exoplatform.task.dto.CommentDto;
import org.exoplatform.task.dto.LabelDto;
import org.exoplatform.task.dto.ProjectDto;
import org.exoplatform.task.dto.TaskDto;
import org.exoplatform.task.service.CommentService;
import org.exoplatform.task.service.LabelService;

import io.meeds.mcp.server.util.McpToolRights;
import io.meeds.task.plugin.TaskAclPlugin;

/**
 * The deletion of a comment or of a label its user has no right to delete is
 * refused before they are asked to approve it (EXO-98516).
 */
@RunWith(MockitoJUnitRunner.class)
public class TaskRightsPrecheckTest {

  private static final String USER    = "samuel";

  @Mock
  private CommentService      commentService;

  @Mock
  private LabelService        labelService;

  @Mock
  private UserACL             userAcl;

  @InjectMocks
  private TaskRightsPrecheck  precheck;

  private final CommentDto    comment = new CommentDto();

  private final LabelDto      label   = new LabelDto();

  private final ProjectDto    project = new ProjectDto();

  @Before
  public void setUp() {
    TaskDto task = new TaskDto();
    task.setId(7L);
    comment.setId(50);
    comment.setAuthor("mary");
    comment.setTask(task);
    project.setManager(Set.of("mary"));
    project.setParticipator(Set.of("mary"));
    label.setId(9);
    label.setName("Urgent");
    label.setProject(project);
    lenient().when(commentService.getComment(50)).thenReturn(comment);
    lenient().when(labelService.getLabel(9)).thenReturn(label);
    lenient().when(userAcl.getUserIdentity(USER)).thenReturn(new Identity(USER));
  }

  /** Mutants: one tool forgotten; another one checked. */
  @Test
  public void checksTheRightsOfTheTwoDeletions() {
    for (String tool : new String[] { "delete_task_comment", "delete_project_label" }) {
      assertTrue(tool, precheck.supports(tool));
      assertTrue(tool, precheck.checksRights(tool));
    }
    assertFalse(precheck.supports("update_project_label"));
    assertFalse(precheck.supports(null));
  }

  /** The author may, even without the right to edit the task. */
  @Test
  public void theAuthorMayDeleteTheirComment() {
    comment.setAuthor(USER);
    deleteComment(50);
  }

  /** Who can edit the task may delete anyone's comment. */
  @Test
  public void whoCanEditTheTaskMayDeleteAComment() {
    when(userAcl.hasEditPermission(TaskAclPlugin.OBJECT_TYPE, "7", USER)).thenReturn(true);
    deleteComment(50);
  }

  /** Who only sees the task is told who can, by role. */
  @Test
  public void whoOnlySeesTheTaskIsToldWhoCan() {
    when(userAcl.hasAccessPermission(TaskAclPlugin.OBJECT_TYPE, "7", USER)).thenReturn(true);
    String refusal = refusal(() -> deleteComment(50));
    assertTrue(refusal, refusal.contains("delete this comment. Its author, or someone who can edit the task, can."));
    assertFalse("never a person", refusal.contains("mary"));
  }

  /** What they can't see reads as what doesn't exist. */
  @Test
  public void aCommentTheyCantSeeReadsAsNone() {
    assertEquals(McpToolRights.NOT_FOUND, refusal(() -> deleteComment(50)));
    assertEquals(McpToolRights.NOT_FOUND, refusal(() -> deleteComment(51)));
  }

  /** Who can edit the project may delete its labels. */
  @Test
  public void whoCanEditTheProjectMayDeleteALabel() {
    project.setManager(Set.of(USER));
    deleteLabel(9);
  }

  /** A participant is told who can, by role. */
  @Test
  public void aParticipantIsToldWhoCanDeleteALabel() {
    project.setParticipator(Set.of(USER));
    String refusal = refusal(() -> deleteLabel(9));
    assertTrue(refusal, refusal.contains("delete the label 'Urgent'. Someone who can edit the project can."));
  }

  /** A label they can't see reads as none, and its name isn't told. */
  @Test
  public void aLabelTheyCantSeeReadsAsNone() {
    assertEquals(McpToolRights.NOT_FOUND, refusal(() -> deleteLabel(9)));
    assertEquals(McpToolRights.NOT_FOUND, refusal(() -> deleteLabel(10)));
    when(userAcl.getUserIdentity(USER)).thenReturn(null);
    assertEquals(McpToolRights.NOT_FOUND, refusal(() -> deleteLabel(9)));
  }

  /** A label of no project is its owner's alone. */
  @Test
  public void aPersonalLabelIsItsOwners() {
    label.setProject(null);
    label.setUsername("mary");
    assertEquals(McpToolRights.NOT_FOUND, refusal(() -> deleteLabel(9)));
    label.setUsername(USER);
    deleteLabel(9);
  }

  /** The tool tells what it needs itself. */
  @Test
  public void aCallWithoutAnIdIsLeftToTheTool() {
    precheck.check("delete_task_comment", new HashMap<>(), USER);
    precheck.check("delete_project_label", new HashMap<>(), USER);
    verifyNoInteractions(commentService, labelService);
  }

  /**
   * @param id a comment
   */
  private void deleteComment(long id) {
    precheck.check("delete_task_comment", Map.of("commentId", id), USER);
  }

  /**
   * @param id a label
   */
  private void deleteLabel(long id) {
    precheck.check("delete_project_label", Map.of("labelId", id), USER);
  }

  /**
   * @param call a refused call
   * @return what the assistant reads
   */
  private static String refusal(ThrowingRunnable call) {
    return assertThrows(IllegalArgumentException.class, call).getMessage();
  }

}
