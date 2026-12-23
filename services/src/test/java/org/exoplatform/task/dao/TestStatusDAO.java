/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2025 Meeds Association contact@meeds.io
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
import static org.junit.Assert.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.exoplatform.container.PortalContainer;
import org.exoplatform.container.component.RequestLifeCycle;
import org.exoplatform.task.AbstractTest;
import org.exoplatform.task.domain.Project;
import org.exoplatform.task.domain.Status;
import org.exoplatform.task.domain.Task;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

public class TestStatusDAO extends AbstractTest {

  private StatusHandler sDAO;
  private ProjectHandler pDAO;
  private TaskHandler tDAO;
  private DAOHandler daoHandler;

  @Before
  public void setup() {
    PortalContainer container = PortalContainer.getInstance();
    
    daoHandler = (DAOHandler) container.getComponentInstanceOfType(DAOHandler.class);
    sDAO = daoHandler.getStatusHandler();
    pDAO = daoHandler.getProjectHandler();
    tDAO = daoHandler.getTaskHandler();
  }

  @After
  public void tearDown() {
    deleteAll();
  }

  @Test
  public void testFindHighestRank() {
    Status s1 = createStatus("s1");
    s1.setRank(0);
    Status s2 = createStatus("s2");
    s2.setRank(1);
    Project p = createProject("p", s1, s2);
    p = pDAO.create(p);
    s1.setProject(p);
    s2.setProject(p);
    sDAO.create(s1);
    sDAO.create(s2);
    
    Status s = sDAO.findHighestRankStatusByProject(p.getId());
    Assert.assertEquals(s2.getId(), s.getId());
  }

  @Test
  public void testFindByName() {
    Status s1 = createStatus("s1");
    Project p = createProject("p", s1);
    p = pDAO.create(p);
    s1.setProject(p);
    sDAO.create(s1);
    
    Status s = sDAO.findByName(s1.getName(), p.getId());
    Assert.assertEquals(s1.getId(), s.getId());
  }
  
  //We need this test for TA-343
  @Test
  public void testRemoveStatus() {
      Status s1 = createStatus("s1");
      Status s2 = createStatus("s2");
      Project p = createProject("p", s1, s2);
      p = pDAO.create(p);
      s1.setProject(p);
      s2.setProject(p);
      sDAO.create(s1);
      sDAO.create(s2);
      
      Task t = new Task();
      t.setTitle("testTitle");
      t.setStatus(s2);
      tDAO.create(t);

      RequestLifeCycle.restartTransaction();

      StatusHandler handler = daoHandler.getStatusHandler();
      Status st = handler.find(s2.getId());      
      //
      daoHandler.getTaskHandler().updateStatus(st, s1);
      RequestLifeCycle.restartTransaction();

      st = handler.find(s2.getId());
      st.setProject(null);
      handler.delete(st);

      RequestLifeCycle.restartTransaction();

      t = tDAO.find(t.getId());
      Assert.assertNotNull(t);
      Assert.assertEquals(s1.getName(), t.getStatus().getName());
  }
  
  private Project createProject(String name, Status ...status) {
    Set<String> managers = new HashSet<String>();
    managers.add("root");

    Set<String> participators = new HashSet<String>();
    participators.add("demo");

    Set<Status> tmp = new HashSet<Status>();
    Project project = new Project(name, "des", tmp, managers, participators);    
    if (status != null) {
      for (Status st : status) {
        st.setProject(project);
        tmp.add(st);
      }
    }

    return project;
  }

  private Status createStatus(String name) {
    Status st = new Status();
    st.setName(name);
    st.setRank(1);
    return st;
  }

  /**
   * The statuses of several projects come in one read, lowest rank first, as
   * {project id, status id, name, rank}. A project without status and a
   * project that was not asked for give no row.
   */
  @Test
  public void testFindStatusesByProjects() {
    Status done = createStatus("done");
    done.setRank(1);
    Status todo = createStatus("todo");
    todo.setRank(0);
    Project project = pDAO.create(createProject("p", done, todo));
    sDAO.create(done);
    sDAO.create(todo);
    Status other = createStatus("other");
    Project otherProject = pDAO.create(createProject("other", other));
    sDAO.create(other);
    Status notAsked = createStatus("notAsked");
    pDAO.create(createProject("notAsked", notAsked));
    sDAO.create(notAsked);
    Project empty = pDAO.create(createProject("empty"));

    List<Object[]> rows = sDAO.findStatusesByProjects(List.of(project.getId(), otherProject.getId(), empty.getId()));

    assertEquals(3, rows.size());
    assertEquals(List.of(project.getId() + ":" + todo.getId() + ":todo:0", project.getId() + ":" + done.getId() + ":done:1"),
                 rows.stream()
                     .filter(row -> row[0].equals(project.getId()))
                     .map(row -> row[0] + ":" + row[1] + ":" + row[2] + ":" + row[3])
                     .toList());
    assertEquals(1, rows.stream().filter(row -> row[0].equals(otherProject.getId())).count());
    assertTrue(sDAO.findStatusesByProjects(List.of()).isEmpty());
  }
}
