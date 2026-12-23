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
package org.exoplatform.task.dao;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mockStatic;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import jakarta.persistence.EntityManager;

import org.junit.Test;
import org.mockito.MockedStatic;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.testcontainers.containers.JdbcDatabaseContainer;
import org.testcontainers.mariadb.MariaDBContainer;
import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

import org.exoplatform.commons.persistence.impl.EntityManagerHolder;
import org.exoplatform.task.dao.jpa.ProjectDAOImpl;
import org.exoplatform.task.dao.jpa.TaskDAOImpl;
import org.exoplatform.task.db.TaskChangelogs;
import org.exoplatform.task.domain.Project;
import org.exoplatform.task.domain.Task;

/**
 * {@link TaskHandler#markCompleted} and
 * {@link ProjectHandler#findByIdsWithMembers} on real PostgreSQL 16, MySQL 8.0
 * and MariaDB 11.4, on the schema the changelogs create (run with
 * {@code -Prun-its}).
 */
public class BulkQueriesIT {

  @Test
  public void testBulkQueriesOnPostgreSql() throws Exception {
    try (PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16")) {
      assertBulkQueries(postgres);
    }
  }

  @Test
  public void testBulkQueriesOnMySql() throws Exception {
    try (MySQLContainer mysql = new MySQLContainer("mysql:8.0")) {
      assertBulkQueries(mysql);
    }
  }

  @Test
  public void testBulkQueriesOnMariaDb() throws Exception {
    try (MariaDBContainer mariadb = new MariaDBContainer("mariadb:11.4")) {
      assertBulkQueries(mariadb);
    }
  }

  /**
   * Seeds three projects and three open tasks, then runs both statements through
   * the DAOs.
   *
   * @param container the database, not started
   * @throws Exception when the database cannot be reached
   */
  private void assertBulkQueries(JdbcDatabaseContainer<?> container) throws Exception {
    container.start();
    try (Connection connection = DriverManager.getConnection(container.getJdbcUrl(),
                                                              container.getUsername(),
                                                              container.getPassword());
        Statement statement = connection.createStatement()) {
      TaskChangelogs.updateAll(connection);
      statement.execute("INSERT INTO TASK_PROJECTS (PROJECT_ID, NAME) VALUES (1, 'Board'), (2, 'Empty'), (3, 'Other')");
      statement.execute("INSERT INTO TASK_PROJECT_MANAGERS (PROJECT_ID, MANAGER) VALUES (1, 'john'), (1, 'mary'), (3, 'john')");
      statement.execute("INSERT INTO TASK_PROJECT_PARTICIPATORS (PROJECT_ID, PARTICIPATOR) VALUES (1, 'james'), (1, 'paul')");
      statement.execute("INSERT INTO TASK_TASKS (TASK_ID, TITLE, COMPLETED, TASK_RANK)"
          + " VALUES (1, 'One', false, 0), (2, 'Two', false, 0), (3, 'Three', false, 0)");
    }
    LocalContainerEntityManagerFactoryBean factory = new LocalContainerEntityManagerFactoryBean();
    factory.setDataSource(new DriverManagerDataSource(container.getJdbcUrl(), container.getUsername(), container.getPassword()));
    factory.setPackagesToScan("org.exoplatform.task.domain");
    factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
    Properties properties = new Properties();
    properties.setProperty("hibernate.hbm2ddl.auto", "none");
    factory.setJpaProperties(properties);
    factory.afterPropertiesSet();
    try (EntityManager entityManager = factory.getObject().createEntityManager();
        MockedStatic<EntityManagerHolder> holder = mockStatic(EntityManagerHolder.class)) {
      holder.when(EntityManagerHolder::get).thenReturn(entityManager);
      assertProjects(entityManager);
      assertCompletion(entityManager);
    } finally {
      factory.destroy();
    }
  }

  private void assertProjects(EntityManager entityManager) {
    ProjectHandler projects = new ProjectDAOImpl();
    Map<Long, Project> found = projects.findByIdsWithMembers(List.of(1L, 2L, 99L))
                                       .stream()
                                       .collect(Collectors.toMap(Project::getId, Function.identity()));
    assertEquals(Set.of(1L, 2L), found.keySet());
    assertEquals(Set.of("john", "mary"), Set.copyOf(found.get(1L).getManager()));
    assertEquals(Set.of("james", "paul"), Set.copyOf(found.get(1L).getParticipator()));
    assertTrue(found.get(2L).getManager().isEmpty());
  }

  private void assertCompletion(EntityManager entityManager) {
    TaskHandler tasks = new TaskDAOImpl();
    Task held = entityManager.find(Task.class, 1L);
    assertFalse(held.isCompleted());
    entityManager.getTransaction().begin();
    tasks.markCompleted(List.of(1L, 2L));
    entityManager.getTransaction().commit();
    assertTrue("the task the session held is refreshed", held.isCompleted());
    entityManager.clear();
    assertTrue(entityManager.find(Task.class, 2L).isCompleted());
    assertFalse(entityManager.find(Task.class, 3L).isCompleted());
  }

}
