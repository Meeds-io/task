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
package org.exoplatform.task.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import jakarta.persistence.PersistenceException;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import org.exoplatform.commons.persistence.impl.EntityManagerService;
import org.exoplatform.container.PortalContainer;
import org.exoplatform.container.component.RequestLifeCycle;
import org.exoplatform.services.security.Identity;
import org.exoplatform.services.security.MembershipEntry;
import org.exoplatform.task.AbstractTest;
import org.exoplatform.task.dao.DAOHandler;
import org.exoplatform.task.dao.ProjectHandler;
import org.exoplatform.task.dao.ProjectQuery;
import org.exoplatform.task.domain.Project;
import org.exoplatform.task.dto.ProjectDto;
import org.exoplatform.task.service.ProjectService;
import org.exoplatform.task.storage.ProjectStorage;
import org.exoplatform.task.storage.impl.ProjectStorageImpl;

/**
 * The projects that name a user by id and grant the user a right, read on the
 * test database.
 */
public class ProjectsNamingUserTest extends AbstractTest {

  private static final String USER  = "John.Doe";

  private static final String TEAM  = "/spaces/team";

  private static final String OTHER = "/spaces/other";

  private final Identity      user  = new Identity(USER,
                                                   new HashSet<>(Arrays.asList(MembershipEntry.parse("redactor:" + TEAM),
                                                                               MembershipEntry.parse("member:/platform/users"))));

  private DAOHandler          daoHandler;

  private ProjectService      projectService;

  @Before
  public void setup() {
    PortalContainer container = PortalContainer.getInstance();
    daoHandler = container.getComponentInstanceOfType(DAOHandler.class);
    projectService = container.getComponentInstanceOfType(ProjectService.class);
  }

  @After
  public void tearDown() {
    deleteAll();
  }

  @Test
  public void theProjectsNamingAUserAreThoseWhoseRightTheUserKeeps() {
    long managed = createProject(set(USER), set());
    long participating = createProject(set("mary"), set(USER));
    long withoutManager = createProject(set(), set(USER));
    long namedTwice = createProject(set(USER, "manager:" + TEAM), set(USER));
    long ofOneSpaceOfTwo = createProject(set(USER, "manager:" + TEAM, "manager:" + OTHER), set());
    // the participant entries decide nothing about the spaces of a project
    long sharedWithAnotherSpace = createProject(set(USER), set("member:" + OTHER));
    // projects of a space the user is not a member of
    createProject(set(USER, "manager:" + OTHER), set());
    createProject(set("manager:" + OTHER), set(USER));
    // projects naming the user by no id, and by another id: MySQL compares two
    // ids that differ by their case as equal, unlike this database
    createProject(set("manager:" + TEAM), set("member:" + TEAM));
    createProject(set(USER.toLowerCase(Locale.ROOT)), set(USER.toLowerCase(Locale.ROOT)));

    assertNamingUser(Arrays.asList(managed,
                                   participating,
                                   withoutManager,
                                   namedTwice,
                                   ofOneSpaceOfTwo,
                                   sharedWithAnotherSpace),
                     false);
    assertNamingUser(Arrays.asList(managed, namedTwice, ofOneSpaceOfTwo, sharedWithAnotherSpace), true);
  }

  @Test
  public void theProjectsNamingAUserAreReadInOneStatementWhateverTheirNumber() {
    List<Long> named = new ArrayList<>();
    List<Long> statements = new ArrayList<>();
    for (int count : new int[] { 0, 10, 40 }) {
      while (named.size() < count) {
        named.add(createNamingProject(named.size()));
      }
      statements.add(countStatements(() -> ProjectUtil.getProjectIdsNamingUser(projectService, user)));
      statements.add(countStatements(() -> ProjectUtil.getProjectIdsNamingUser(projectService, user, true)));
      assertNamingUser(named, false);
    }

    assertEquals("statements for 0, 10 and 40 projects, each read for the named and for the managed projects",
                 Collections.nCopies(6, 1L),
                 statements);
  }

  /**
   * The user's id is compared by equality: Hibernate keeps the SQL translation
   * of such a query, not the one of a query with a list parameter.
   */
  @Test
  public void theTranslationOfTheReadIsKeptForTheNextUser() {
    for (boolean managerOnly : new boolean[] { false, true }) {
      projectService.getManagersOfProjectsNamingUser(USER, managerOnly);
      Statistics statistics = restartedStatistics();
      projectService.getManagersOfProjectsNamingUser("mary", managerOnly);
      // a hit for the reading of the query and one for its SQL translation
      assertEquals(2, statistics.getQueryPlanCacheHitCount());
    }
  }

  @Test
  public void aFailingReadIsNotAnsweredAsNoProject() {
    DAOHandler failing = mock(DAOHandler.class);
    ProjectHandler projects = mock(ProjectHandler.class);
    when(failing.getProjectHandler()).thenReturn(projects);
    PersistenceException cause = new PersistenceException("no database");
    when(projects.findManagersOfProjectsNamingUser(USER, false)).thenThrow(cause);
    ProjectStorage storage = new ProjectStorageImpl(failing);

    IllegalStateException failure = assertThrows(IllegalStateException.class,
                                                 () -> storage.getManagersOfProjectsNamingUser(USER, false));
    // The callers answer this text, thus never the one of the database
    assertEquals("The projects of the user can't be read", failure.getMessage());
    assertSame(cause, failure.getCause());
  }

  /** Asserts the ids, and that reading the projects whole, then filtering them, gives the same ones. */
  private void assertNamingUser(List<Long> expected, boolean managerOnly) {
    restartRequest();
    List<Long> ids = ProjectUtil.getProjectIdsNamingUser(projectService, user, managerOnly);
    assertEquals(sorted(expected), sorted(ids));
    assertEquals(sorted(idsOfTheProjectsReadWhole(managerOnly)), sorted(ids));
  }

  private List<Long> idsOfTheProjectsReadWhole(boolean managerOnly) {
    ProjectQuery query = new ProjectQuery();
    if (managerOnly) {
      query.setManager(Collections.singletonList(USER));
    } else {
      query.setMembership(Collections.singletonList(USER));
    }
    return projectService.findProjects(query, 0, -1)
                         .stream()
                         .filter(project -> project.isMemberOfProjectSpaces(user))
                         .map(ProjectDto::getId)
                         .toList();
  }

  /** A project that names the user and grants the user a right, of one of four shapes. */
  private long createNamingProject(int number) {
    return switch (number % 4) {
    case 0 -> createProject(set(USER), set());
    case 1 -> createProject(set("mary"), set(USER));
    case 2 -> createProject(set(USER, "manager:" + TEAM), set(USER));
    default -> createProject(set("manager:" + TEAM, "manager:" + OTHER), set(USER));
    };
  }

  private long createProject(Set<String> managers, Set<String> participators) {
    Project project = new Project("Project", null, null, managers, participators);
    return daoHandler.getProjectHandler().create(project).getId();
  }

  private long countStatements(Runnable read) {
    Statistics statistics = restartedStatistics();
    read.run();
    return statistics.getPrepareStatementCount();
  }

  /** The statistics of Hibernate, cleared, in a new request. */
  private Statistics restartedStatistics() {
    restartRequest();
    Statistics statistics = PortalContainer.getInstance()
                                           .getComponentInstanceOfType(EntityManagerService.class)
                                           .getEntityManager()
                                           .getEntityManagerFactory()
                                           .unwrap(SessionFactory.class)
                                           .getStatistics();
    statistics.setStatisticsEnabled(true);
    statistics.clear();
    return statistics;
  }

  private void restartRequest() {
    RequestLifeCycle.end();
    RequestLifeCycle.begin(PortalContainer.getInstance());
  }

  private static Set<String> set(String... values) {
    return new HashSet<>(Arrays.asList(values));
  }

  private static List<Long> sorted(List<Long> ids) {
    return ids.stream().sorted().toList();
  }
}
