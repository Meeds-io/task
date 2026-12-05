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
import static org.junit.Assert.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Date;
import java.util.Set;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.test.util.ReflectionTestUtils;

import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.container.PortalContainer;
import org.exoplatform.container.component.RequestLifeCycle;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceService;
import org.exoplatform.task.AbstractTest;
import org.exoplatform.task.dao.DAOHandler;
import org.exoplatform.task.domain.Comment;
import org.exoplatform.task.domain.Project;
import org.exoplatform.task.domain.Status;
import org.exoplatform.task.domain.Task;
import org.exoplatform.task.service.CommentService;
import org.exoplatform.task.service.ProjectService;
import org.exoplatform.task.service.TaskService;

/**
 * Pins the space of a project, of a task and of a task comment as the
 * resolvers read it on a thread that holds no persistence context, as a
 * digital worker's run asks from (EXO-95283): the task, its status and its project are read in a
 * context the resolver opens, so a task of a project managed through a space
 * belongs to that space, rather than failing on the task's lazy fields and
 * reading as no space.
 */
public class SpaceScopeResolverPersistenceTest extends AbstractTest {

  private DAOHandler                    daoHandler;

  private TaskSpaceScopeResolver        taskResolver;

  private TaskCommentSpaceScopeResolver commentResolver;

  private ProjectSpaceScopeResolver     projectResolver;

  /**
   * Gives the resolvers the platform's task, project and comment services and a space
   * 12 for the group {@code /spaces/alpha}.
   */
  @Before
  public void init() {
    PortalContainer container = PortalContainer.getInstance();
    ExoContainerContext.setCurrentContainer(container);
    daoHandler = container.getComponentInstanceOfType(DAOHandler.class);
    SpaceService spaceService = mock(SpaceService.class);
    Space alpha = mock(Space.class);
    when(alpha.getId()).thenReturn("12");
    when(spaceService.getSpaceByGroupId("/spaces/alpha")).thenReturn(alpha);
    taskResolver = new TaskSpaceScopeResolver();
    ReflectionTestUtils.setField(taskResolver, "taskService", container.getComponentInstanceOfType(TaskService.class));
    ReflectionTestUtils.setField(taskResolver, "spaceService", spaceService);
    commentResolver = new TaskCommentSpaceScopeResolver();
    ReflectionTestUtils.setField(commentResolver,
                                 "commentService",
                                 container.getComponentInstanceOfType(CommentService.class));
    ReflectionTestUtils.setField(commentResolver, "taskSpaceScopeResolver", taskResolver);
    projectResolver = new ProjectSpaceScopeResolver();
    ReflectionTestUtils.setField(projectResolver,
                                 "projectService",
                                 container.getComponentInstanceOfType(ProjectService.class));
    ReflectionTestUtils.setField(projectResolver, "taskSpaceScopeResolver", taskResolver);
  }

  /**
   * Removes what the test wrote.
   */
  @After
  public void cleanData() {
    deleteAll();
  }

  /**
   * A project managed through space 12, its task with a coworker and the
   * task's comment belong to space 12 when asked with no persistence context
   * open; a personal task and its comment belong to none. Mutant: the
   * persistence context a resolver opens dropped, so the detached entity's
   * lazy collections fail to load and it reads as no space.
   */
  @Test
  public void projectTaskAndCommentSpaceAreReadWithNoPersistenceContextOpen() {
    Project project = new Project();
    project.setName("Renewals");
    project.setManager(Set.of("manager:/spaces/alpha"));
    project = daoHandler.getProjectHandler().create(project);
    Status status = new Status();
    status.setName("To do");
    status.setRank(1);
    status.setProject(project);
    status = daoHandler.getStatusHandler().create(status);
    Task task = task("Renew the contract");
    task.setStatus(status);
    task.setCoworker(Set.of("mary"));
    task = daoHandler.getTaskHandler().create(task);
    Comment comment = daoHandler.getCommentHandler().create(comment(task));
    Task personal = daoHandler.getTaskHandler().create(task("Book the room"));
    Comment personalComment = daoHandler.getCommentHandler().create(comment(personal));
    RequestLifeCycle.restartTransaction();
    RequestLifeCycle.end();
    try {
      assertEquals(Long.valueOf(12), projectResolver.spaceOf(String.valueOf(project.getId())));
      assertEquals(Long.valueOf(12), taskResolver.spaceOf(String.valueOf(task.getId())));
      assertEquals(Long.valueOf(12), commentResolver.spaceOf(String.valueOf(comment.getId())));
      assertNull(taskResolver.spaceOf(String.valueOf(personal.getId())));
      assertNull(commentResolver.spaceOf(String.valueOf(personalComment.getId())));
      assertNull(commentResolver.spaceOf(String.valueOf(comment.getId() + 1000)));
    } finally {
      RequestLifeCycle.begin(PortalContainer.getInstance());
    }
  }

  /**
   * @param title the task's title
   * @return a new task with that title, created by john
   */
  private static Task task(String title) {
    Task task = new Task();
    task.setTitle(title);
    task.setCreatedBy("john");
    task.setCreatedTime(new Date());
    return task;
  }

  /**
   * @param task the comment's task
   * @return a new comment of that task, by john
   */
  private static Comment comment(Task task) {
    Comment comment = new Comment();
    comment.setTask(task);
    comment.setAuthor("john");
    comment.setComment("Signed?");
    return comment;
  }

}
