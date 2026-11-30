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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.List;
import java.util.ListResourceBundle;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;

import org.junit.Before;
import org.junit.Test;

import org.exoplatform.portal.config.UserACL;
import org.exoplatform.services.resources.ResourceBundleService;
import org.exoplatform.task.dto.ProjectDto;
import org.exoplatform.task.dto.StatusDto;
import org.exoplatform.task.dto.TaskDto;
import org.exoplatform.task.exception.EntityNotFoundException;
import org.exoplatform.task.service.StatusService;
import org.exoplatform.task.service.TaskService;

import io.meeds.task.plugin.TaskAclPlugin;

/**
 * A move of a task to a column is refused before its approval card when the
 * tool would refuse it, in the tool's words (EXO-95105).
 */
public class TaskStatusMovePrecheckTest {

  private static final String         MARY       = "mary";

  private static final long           TASK_ID    = 20951L;

  private static final long           PROJECT_ID = 152L;

  private final TaskService           taskService            = mock(TaskService.class);

  private final StatusService         statusService          = mock(StatusService.class);

  private final UserACL               userAcl                = mock(UserACL.class);

  private final ResourceBundleService resourceBundleService  = mock(ResourceBundleService.class);

  private final ProjectDto            project                = mock(ProjectDto.class);

  private final TaskDto               task                   = mock(TaskDto.class);

  private Locale                      userLocale             = Locale.ENGLISH;

  private final TaskStatusMovePrecheck precheck              = new TaskStatusMovePrecheck(taskService,
                                                                                         statusService,
                                                                                         userAcl,
                                                                                         resourceBundleService) {
    @Override
    Locale locale(String username) {
      return MARY.equals(username) ? userLocale : Locale.GERMAN;
    }
  };

  private StatusDto                   toDo;

  private StatusDto                   inProgress;

  private StatusDto                   waitingOn;

  @Before
  public void setUp() throws Exception {
    ResourceBundle english = bundle("To Do", "In Progress", "Waiting On");
    ResourceBundle french = bundle("À faire", "En cours", "En attente");
    when(resourceBundleService.getResourceBundle(anyString(), any(Locale.class))).thenAnswer(invocation -> Locale.FRENCH.equals(invocation.getArgument(1)) ? french : english);
    when(project.getId()).thenReturn(PROJECT_ID);
    toDo = status(1L, "ToDo", project);
    inProgress = status(2L, "InProgress", project);
    waitingOn = status(3L, "WaitingOn", project);
    when(task.getId()).thenReturn(TASK_ID);
    when(task.getStatus()).thenReturn(toDo);
    when(taskService.getTask(TASK_ID)).thenReturn(task);
    when(statusService.getStatuses(PROJECT_ID)).thenReturn(List.of(toDo, inProgress, waitingOn));
    when(userAcl.hasEditPermission(TaskAclPlugin.OBJECT_TYPE, String.valueOf(TASK_ID), MARY)).thenReturn(true);
  }

  @Test
  public void supportsTheMoveOnly() {
    assertTrue(precheck.supports("update_task_status"));
    assertFalse(precheck.supports("update_task_title"));
    assertFalse(precheck.supports(null));
  }

  /**
   * « Move task 08 to Doing »: refused before any card, the refusal naming
   * the board's columns as the board shows them and asking the assistant to
   * let the user choose. Mutants: the not-found refusal dropped (the precheck
   * passes, the card shows); the ask dropped from it.
   */
  @Test
  public void aColumnNameTheBoardDoesNotHaveIsRefusedWithTheColumns() {
    IllegalArgumentException refusal = assertThrows(IllegalArgumentException.class,
                                                    () -> precheck.check("update_task_status", arguments(TASK_ID, null, "Doing"), MARY));
    assertEquals("No column of the task's board is named \"Doing\": its columns are \"To Do\", \"In Progress\", \"Waiting On\". Ask the user which one is meant; never choose one for them.",
                 refusal.getMessage());
    verify(taskService, never()).updateTask(any());
  }

  /**
   * A column the board has passes, by its label, its stored name or its id,
   * case and spaces aside; the user's own language is read (« en cours »).
   * Mutant: the label not compared; the user's locale not passed.
   */
  @Test
  public void aColumnTheBoardHasPasses() throws Exception {
    precheck.check("update_task_status", arguments(TASK_ID, null, "In Progress"), MARY);
    precheck.check("update_task_status", arguments(TASK_ID, null, " IN progress "), MARY);
    precheck.check("update_task_status", arguments(TASK_ID, null, "inprogress"), MARY);
    when(statusService.getStatus(2L)).thenReturn(inProgress);
    precheck.check("update_task_status", arguments(TASK_ID, 2, null), MARY);
    precheck.check("update_task_status", arguments(TASK_ID, "2", null), MARY);

    userLocale = Locale.FRENCH;
    precheck.check("update_task_status", arguments(TASK_ID, null, "en cours"), MARY);
    userLocale = Locale.ENGLISH;
    assertThrows(IllegalArgumentException.class,
                 () -> precheck.check("update_task_status", arguments(TASK_ID, null, "en cours"), MARY));
    verify(taskService, never()).updateTask(any());
  }

  /**
   * A name two columns share is refused before any card, naming each by its
   * place on the board, as the user can tell them apart, with its id, then
   * asking the assistant to let the user choose (EXO-95690). Mutants: the
   * second match ignored; the position, the count or the neighbour off by
   * one; the first column's neighbour taken before it; the ask dropped.
   */
  @Test
  public void aColumnNameTwoColumnsShareIsRefusedWithTheirPlaces() {
    StatusDto requestInProgress = status(4L, "In Progress", project);
    when(statusService.getStatuses(PROJECT_ID)).thenReturn(List.of(toDo, inProgress, waitingOn, requestInProgress));
    IllegalArgumentException refusal = assertThrows(IllegalArgumentException.class,
                                                    () -> precheck.check("update_task_status", arguments(TASK_ID, null, "In Progress"), MARY));
    assertEquals(("Several columns of the task's board are named \"In Progress\":%n"
        + "- \"In Progress\" (column 2 of 4, after \"To Do\"): status_id 2%n"
        + "- \"In Progress\" (column 4 of 4, after \"Waiting On\"): status_id 4%n"
        + "Ask the user which one is meant; never choose one for them. "
        + "Name each one to the user by its place, as written here, then pass the status_id of the one the user picks.").formatted(),
                 refusal.getMessage());

    when(statusService.getStatuses(PROJECT_ID)).thenReturn(List.of(requestInProgress, toDo, inProgress));
    String firstColumn = assertThrows(IllegalArgumentException.class,
                                      () -> precheck.check("update_task_status", arguments(TASK_ID, null, "In Progress"), MARY)).getMessage();
    assertTrue(firstColumn, firstColumn.contains("- \"In Progress\" (column 1 of 3, before \"To Do\"): status_id 4"));
    assertTrue(firstColumn, firstColumn.contains("- \"In Progress\" (column 3 of 3, after \"To Do\"): status_id 2"));
    verify(taskService, never()).updateTask(any());
  }

  /**
   * A user who sees the task but can't edit it is refused before any card,
   * the right checked for the user the call runs as. Mutants: the check
   * dropped; the check made for another user.
   */
  @Test
  public void aTaskTheUserCannotEditIsRefused() {
    lenient().when(userAcl.hasEditPermission(TaskAclPlugin.OBJECT_TYPE, String.valueOf(TASK_ID), "john")).thenReturn(false);
    lenient().when(userAcl.hasAccessPermission(TaskAclPlugin.OBJECT_TYPE, String.valueOf(TASK_ID), "john")).thenReturn(true);
    IllegalArgumentException refusal = assertThrows(IllegalArgumentException.class,
                                                    () -> precheck.check("update_task_status", arguments(TASK_ID, null, "In Progress"), "john"));
    assertEquals("Task with identifier '20951' is not editable for user 'john'", refusal.getMessage());
    verify(userAcl).hasEditPermission(TaskAclPlugin.OBJECT_TYPE, String.valueOf(TASK_ID), "john");
  }

  /**
   * A user who can't even see the task is refused as for a task that does not
   * exist: the same words, naming no user, so that the refusal does not tell
   * the two apart. Mutant: the not-editable refusal given to a user who can't
   * see the task.
   */
  @Test
  public void aTaskTheUserCannotSeeIsRefusedAsAMissingOne() {
    lenient().when(userAcl.hasEditPermission(TaskAclPlugin.OBJECT_TYPE, String.valueOf(TASK_ID), "paul")).thenReturn(false);
    lenient().when(userAcl.hasAccessPermission(TaskAclPlugin.OBJECT_TYPE, String.valueOf(TASK_ID), "paul")).thenReturn(false);
    IllegalArgumentException refusal = assertThrows(IllegalArgumentException.class,
                                                    () -> precheck.check("update_task_status", arguments(TASK_ID, null, "In Progress"), "paul"));
    assertEquals("Task with identifier '20951' is not found", refusal.getMessage());
    verify(taskService, never()).updateTask(any());
  }

  /**
   * A task that doesn't exist, a column of another board or one that doesn't
   * exist, and a call naming both or neither of the id and the name, are
   * refused before any card; a column id the board doesn't have asks the
   * assistant to let the user choose. Mutants: the board comparison dropped;
   * the one-of-the-two check dropped; the ask dropped from the id refusal.
   */
  @Test
  public void otherMovesTheToolRefusesAreRefused() throws Exception {
    when(taskService.getTask(99L)).thenThrow(new EntityNotFoundException(99L, TaskDto.class));
    assertEquals("Task with identifier '99' is not found",
                 assertThrows(IllegalArgumentException.class,
                              () -> precheck.check("update_task_status", arguments(99L, null, "In Progress"), MARY)).getMessage());

    ProjectDto otherBoard = mock(ProjectDto.class);
    when(otherBoard.getId()).thenReturn(7L);
    StatusDto otherBoardStatus = status(70L, "InProgress", otherBoard);
    when(statusService.getStatus(70L)).thenReturn(otherBoardStatus);
    String otherBoardRefusal = assertThrows(IllegalArgumentException.class,
                                            () -> precheck.check("update_task_status", arguments(TASK_ID, 70, null), MARY)).getMessage();
    assertTrue(otherBoardRefusal, otherBoardRefusal.startsWith("Status with identifier '70' is not found"));
    assertTrue(otherBoardRefusal, otherBoardRefusal.endsWith(TaskStatusResolver.MSG_ASK_WHICH_COLUMN));
    assertThrows(IllegalArgumentException.class, () -> precheck.check("update_task_status", arguments(TASK_ID, 71, null), MARY));

    assertEquals(TaskStatusResolver.MSG_STATUS_ID_OR_NAME,
                 assertThrows(IllegalArgumentException.class,
                              () -> precheck.check("update_task_status", arguments(TASK_ID, 2, "In Progress"), MARY)).getMessage());
    assertEquals(TaskStatusResolver.MSG_STATUS_ID_OR_NAME,
                 assertThrows(IllegalArgumentException.class,
                              () -> precheck.check("update_task_status", arguments(TASK_ID, null, " "), MARY)).getMessage());

    when(task.getStatus()).thenReturn(null);
    assertEquals("Task '20951' is on no board, so it has no column to move to",
                 assertThrows(IllegalArgumentException.class,
                              () -> precheck.check("update_task_status", arguments(TASK_ID, null, "In Progress"), MARY)).getMessage());
  }

  /**
   * A call naming no task, or ids that are not integers, is refused with a
   * text written for the model.
   */
  @Test
  public void aCallWithoutAnIntegerIdIsRefused() {
    assertEquals(TaskStatusMovePrecheck.MSG_TASK_ID_MANDATORY,
                 assertThrows(IllegalArgumentException.class,
                              () -> precheck.check("update_task_status", arguments(null, null, "In Progress"), MARY)).getMessage());
    assertEquals("Parameter 'task_id' must be an integer id",
                 assertThrows(IllegalArgumentException.class,
                              () -> precheck.check("update_task_status", arguments("task 08", null, "In Progress"), MARY)).getMessage());
    assertEquals("Parameter 'status_id' must be an integer id",
                 assertThrows(IllegalArgumentException.class,
                              () -> precheck.check("update_task_status", arguments(TASK_ID, 2.5, null), MARY)).getMessage());
    verify(statusService, never()).getStatus(anyLong());
  }

  /**
   * A service failure while the move is resolved is no refusal: its own text
   * never reaches the model, only a fixed one, while the precheck's own
   * refusals still do. Mutant: the RuntimeException catch dropped, or the
   * refusals caught with it.
   */
  @Test
  public void aServiceFailureReachesTheModelAsAFixedTextOnly() {
    when(statusService.getStatuses(PROJECT_ID)).thenThrow(new IllegalArgumentException("could not prepare statement [select s1_0.id from TASK_STATUS]"));
    IllegalStateException failure = assertThrows(IllegalStateException.class,
                                                 () -> precheck.check("update_task_status", arguments(TASK_ID, null, "Doing"), MARY));
    assertEquals("The move of task '20951' could not be checked", failure.getMessage());
    StatusDto requestInProgress = status(4L, "In Progress", project);
    doReturn(List.of(toDo, inProgress, requestInProgress)).when(statusService).getStatuses(PROJECT_ID);
    assertTrue(assertThrows(IllegalArgumentException.class,
                            () -> precheck.check("update_task_status", arguments(TASK_ID, null, "In Progress"), MARY)).getMessage()
                                                                                                                 .startsWith("Several columns of the task's board are named \"In Progress\""));
  }

  private static Map<String, Object> arguments(Object taskId, Object statusId, Object statusName) {
    Map<String, Object> arguments = new HashMap<>();
    arguments.put("taskId", taskId);
    arguments.put("statusId", statusId);
    arguments.put("statusName", statusName);
    return arguments;
  }

  private static StatusDto status(long id, String name, ProjectDto board) {
    StatusDto status = mock(StatusDto.class);
    lenient().when(status.getId()).thenReturn(id);
    lenient().when(status.getName()).thenReturn(name);
    lenient().when(status.getRank()).thenReturn((int) id);
    lenient().when(status.getProject()).thenReturn(board);
    return status;
  }

  private static ResourceBundle bundle(String toDoLabel, String inProgressLabel, String waitingOnLabel) {
    return new ListResourceBundle() {
      @Override
      protected Object[][] getContents() {
        return new Object[][] { { "tasks.status.ToDo", toDoLabel }, { "tasks.status.InProgress", inProgressLabel },
            { "tasks.status.WaitingOn", waitingOnLabel } };
      }
    };
  }

}
