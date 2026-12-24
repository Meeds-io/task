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
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.spy;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import org.exoplatform.commons.persistence.impl.EntityManagerService;
import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.container.PortalContainer;
import org.exoplatform.container.component.RequestLifeCycle;
import org.exoplatform.services.listener.Event;
import org.exoplatform.services.listener.Listener;
import org.exoplatform.services.listener.ListenerService;
import org.exoplatform.services.security.Identity;
import org.exoplatform.task.AbstractTest;
import org.exoplatform.task.dao.DAOHandler;
import org.exoplatform.task.domain.Status;
import org.exoplatform.task.dto.ProjectDto;
import org.exoplatform.task.dto.StatusDto;
import org.exoplatform.task.exception.EntityNotFoundException;
import org.exoplatform.task.exception.NotAllowedOperationOnEntityException;
import org.exoplatform.task.service.impl.StatusServiceImpl;
import org.exoplatform.task.storage.ProjectStorage;
import org.exoplatform.task.storage.StatusStorage;

/**
 * {@link StatusService#addStatuses} and {@link StatusService#moveStatuses}
 * against the real database: the checked list is written in one transaction, so
 * a status refused midway rolls back the ones written before it, and the events
 * are broadcast once the transaction is committed.
 */
public class StatusServiceAtomicWriteTest extends AbstractTest {

  private static final String        JOHN = "john";

  /** One listener for the class, since a registered listener cannot be removed. */
  private static final List<Boolean> TRANSACTION_ACTIVE_AT_BROADCAST = new ArrayList<>();

  private static boolean             listenerRegistered;

  private final Identity             john = new Identity(JOHN);

  private PortalContainer            container;

  private StatusService              statusService;

  private ProjectService             projectService;

  private ListenerService            listenerService;

  private DAOHandler                 daoHandler;

  private ProjectDto                 project;

  private StatusDto                  first;

  private StatusDto                  second;

  @Before
  public void init() throws Exception {
    container = PortalContainer.getInstance();
    ExoContainerContext.setCurrentContainer(container);
    statusService = container.getComponentInstanceOfType(StatusService.class);
    projectService = container.getComponentInstanceOfType(ProjectService.class);
    listenerService = container.getComponentInstanceOfType(ListenerService.class);
    daoHandler = container.getComponentInstanceOfType(DAOHandler.class);
    if (!listenerRegistered) {
      EntityManagerService entityManagerService = container.getComponentInstanceOfType(EntityManagerService.class);
      listenerService.addListener("exo.project.projectModified", new Listener<>() {
        @Override
        public void onEvent(Event<Object, Object> event) {
          TRANSACTION_ACTIVE_AT_BROADCAST.add(entityManagerService.getEntityManager().getTransaction().isActive());
        }
      });
      listenerRegistered = true;
    }

    ProjectDto newProject = new ProjectDto();
    newProject.setName("Project of the statuses");
    newProject.setManager(new HashSet<>(Set.of(JOHN)));
    newProject.setParticipator(new HashSet<>());
    project = projectService.createProject(newProject);
    first = statusService.createStatus(project, "First");
    second = statusService.createStatus(project, "Second");
    RequestLifeCycle.restartTransaction();
    TRANSACTION_ACTIVE_AT_BROADCAST.clear();
  }

  @After
  public void cleanData() {
    deleteAll();
  }

  @Test
  public void theListIsStoredAndBroadcastOnceCommitted() throws Exception {
    statusService.addStatuses(List.of(entry(first.getId(), "First", 1),
                                      entry(second.getId(), "Second", 0),
                                      entry(null, "Third", 2)),
                              john);

    RequestLifeCycle.restartTransaction();
    assertStored(first, "First", 1);
    assertStored(second, "Second", 0);
    assertEquals(3, storedCount());
    assertEquals(List.of(false, false, false), TRANSACTION_ACTIVE_AT_BROADCAST);
  }

  @Test
  public void aMoveRefusedMidwayLeavesEveryNameAndRank() {
    List<StatusDto> entries = List.of(entry(first.getId(), "First", 1), entry(second.getId(), "First", 0));

    assertThrows(NotAllowedOperationOnEntityException.class, () -> statusService.moveStatuses(entries, john));

    RequestLifeCycle.restartTransaction();
    assertStored(first, "First", 0);
    assertStored(second, "Second", 1);
    assertTrue(TRANSACTION_ACTIVE_AT_BROADCAST.isEmpty());
  }

  @Test
  public void anAddRefusedMidwayCreatesNothingAndKeepsEveryRank() {
    List<StatusDto> entries = List.of(entry(first.getId(), "First", 2), entry(null, "Second", 0));

    assertThrows(NotAllowedOperationOnEntityException.class, () -> statusService.addStatuses(entries, john));

    RequestLifeCycle.restartTransaction();
    assertStored(first, "First", 0);
    assertStored(second, "Second", 1);
    assertEquals(2, storedCount());
    assertTrue(TRANSACTION_ACTIVE_AT_BROADCAST.isEmpty());
  }

  @Test
  public void aStatusDeletedAfterTheCheckLeavesEveryOtherOne() throws Exception {
    StatusStorage statusStorage = spy(container.getComponentInstanceOfType(StatusStorage.class));
    // Deletes the second status once the check has read it
    doAnswer(invocation -> {
      Object read = invocation.callRealMethod();
      daoHandler.getStatusHandler().delete(daoHandler.getStatusHandler().find(second.getId()));
      return read;
    }).when(statusStorage).getStatus(second.getId());
    StatusService service = new StatusServiceImpl(daoHandler,
                                                  statusStorage,
                                                  container.getComponentInstanceOfType(ProjectStorage.class),
                                                  listenerService);
    List<StatusDto> entries = List.of(entry(first.getId(), "First", 1), entry(second.getId(), "Second", 0));

    assertThrows(EntityNotFoundException.class, () -> service.moveStatuses(entries, john));

    RequestLifeCycle.restartTransaction();
    assertStored(first, "First", 0);
    assertNull(daoHandler.getStatusHandler().find(second.getId()));
    assertTrue(TRANSACTION_ACTIVE_AT_BROADCAST.isEmpty());
  }

  private StatusDto entry(Long id, String name, int rank) {
    StatusDto status = new StatusDto();
    status.setId(id);
    status.setName(name);
    status.setRank(rank);
    status.setProject(project);
    return status;
  }

  private void assertStored(StatusDto status, String name, int rank) {
    Status stored = daoHandler.getStatusHandler().find(status.getId());
    assertEquals(name, stored.getName());
    assertEquals(Integer.valueOf(rank), stored.getRank());
  }

  private int storedCount() {
    return daoHandler.getStatusHandler().getStatuses(project.getId()).size();
  }
}
