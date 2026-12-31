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
package org.exoplatform.task.rest;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import javax.ws.rs.ext.RuntimeDelegate;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.services.rest.impl.RuntimeDelegateImpl;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;
import org.exoplatform.task.domain.Status;
import org.exoplatform.task.dto.StatusDto;
import org.exoplatform.task.exception.EntityNotFoundException;
import org.exoplatform.task.exception.NotAllowedOperationOnEntityException;
import org.exoplatform.task.service.StatusService;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@RunWith(MockitoJUnitRunner.class)
public class StatusRestServiceTest {

  private static final long STATUS_ID = 11L;

  private final Identity    identity  = new Identity("john");

  @Mock
  private StatusService     statusService;

  private StatusRestService statusRestService;

  @Before
  public void setUp() {
    RuntimeDelegate.setInstance(new RuntimeDelegateImpl());
    ConversationState.setCurrent(new ConversationState(identity));
    statusRestService = new StatusRestService(statusService);
  }

  @After
  public void tearDown() {
    ConversationState.setCurrent(null);
  }

  @Test
  public void getStatusAnswersNotFoundForAStatusTheServiceRefuses() throws Exception {
    StatusDto status = new StatusDto();
    when(statusService.getStatus(STATUS_ID, identity)).thenReturn(status);
    Response response = statusRestService.getStatus(STATUS_ID);
    assertEquals(200, response.getStatus());
    assertSame(status, response.getEntity());

    doThrow(new ObjectNotFoundException("missing")).when(statusService).getStatus(STATUS_ID, identity);
    assertEquals(404, statusRestService.getStatus(STATUS_ID).getStatus());
  }

  @Test
  public void addStatusAnswersTheRefusalOfTheService() throws Exception {
    List<StatusDto> statuses = List.of(new StatusDto());
    assertEquals(200, statusRestService.addStatus(statuses).getStatus());
    verify(statusService).addStatuses(statuses, identity);

    doThrow(new IllegalAccessException()).when(statusService).addStatuses(statuses, identity);
    assertEquals(401, statusRestService.addStatus(statuses).getStatus());

    doThrow(new ObjectNotFoundException("missing")).when(statusService).addStatuses(statuses, identity);
    assertEquals(404, statusRestService.addStatus(statuses).getStatus());

    for (String listCode : List.of("task.status.list.mandatory",
                                   "task.status.list.newNotAllowed",
                                   "task.status.list.severalProjects",
                                   "task.status.nameAndRank.mandatory")) {
      doThrow(new IllegalArgumentException(listCode)).when(statusService).addStatuses(statuses, identity);
      assertRefusal(400, listCode, statusRestService.addStatus(statuses));
    }

    doThrow(duplicateName()).when(statusService).addStatuses(statuses, identity);
    assertRefusal(409, "task.status.name.alreadyUsed", statusRestService.addStatus(statuses));
  }

  @Test
  public void moveStatusAnswersTheRefusalOfTheService() throws Exception {
    List<StatusDto> statuses = List.of(new StatusDto());
    assertEquals(200, statusRestService.moveStatus(statuses).getStatus());
    verify(statusService).moveStatuses(statuses, identity);

    doThrow(new IllegalAccessException()).when(statusService).moveStatuses(statuses, identity);
    assertEquals(401, statusRestService.moveStatus(statuses).getStatus());

    doThrow(new ObjectNotFoundException("missing")).when(statusService).moveStatuses(statuses, identity);
    assertEquals(404, statusRestService.moveStatus(statuses).getStatus());

    for (String listCode : List.of("task.status.list.mandatory",
                                   "task.status.list.newNotAllowed",
                                   "task.status.list.severalProjects",
                                   "task.status.nameAndRank.mandatory")) {
      doThrow(new IllegalArgumentException(listCode)).when(statusService).moveStatuses(statuses, identity);
      assertRefusal(400, listCode, statusRestService.moveStatus(statuses));
    }

    doThrow(duplicateName()).when(statusService).moveStatuses(statuses, identity);
    assertRefusal(409, "task.status.name.alreadyUsed", statusRestService.moveStatus(statuses));
  }

  @Test
  public void updateStatusRenamesTheStatusOfTheAddress() throws Exception {
    assertEquals(200, statusRestService.updateStatus(STATUS_ID, body(null)).getStatus());
    assertEquals(200, statusRestService.updateStatus(STATUS_ID, body(STATUS_ID)).getStatus());

    verify(statusService, times(2)).updateStatus(STATUS_ID, "Closed", identity);
  }

  @Test
  public void updateStatusRefusesAnIdWhichIsNotTheOneOfTheAddress() {
    assertRefusal(400, "task.status.id.mismatch", statusRestService.updateStatus(STATUS_ID, body(12L)));
    assertRefusal(400, "task.status.mandatory", statusRestService.updateStatus(STATUS_ID, null));

    verifyNoInteractions(statusService);
  }

  @Test
  public void updateStatusAnswersTheRefusalOfTheService() throws Exception {
    doThrow(new IllegalAccessException()).when(statusService).updateStatus(STATUS_ID, "Closed", identity);
    assertEquals(401, statusRestService.updateStatus(STATUS_ID, body(STATUS_ID)).getStatus());

    doThrow(new ObjectNotFoundException("missing")).when(statusService).updateStatus(STATUS_ID, "Closed", identity);
    assertEquals(404, statusRestService.updateStatus(STATUS_ID, body(STATUS_ID)).getStatus());

    doThrow(new IllegalArgumentException("invalid")).when(statusService).updateStatus(STATUS_ID, "Closed", identity);
    assertRefusal(400, "task.status.name.mandatory", statusRestService.updateStatus(STATUS_ID, body(STATUS_ID)));

    doThrow(duplicateName()).when(statusService).updateStatus(STATUS_ID, "Closed", identity);
    assertRefusal(409, "task.status.name.alreadyUsed", statusRestService.updateStatus(STATUS_ID, body(STATUS_ID)));
  }

  @Test
  public void deleteStatusAnswersTheRefusalOfTheService() throws Exception {
    assertEquals(200, statusRestService.deleteStatus(STATUS_ID).getStatus());
    verify(statusService).removeStatus(STATUS_ID, identity);

    doThrow(new IllegalAccessException()).when(statusService).removeStatus(STATUS_ID, identity);
    assertEquals(401, statusRestService.deleteStatus(STATUS_ID).getStatus());

    doThrow(new ObjectNotFoundException("missing")).when(statusService).removeStatus(STATUS_ID, identity);
    assertEquals(404, statusRestService.deleteStatus(STATUS_ID).getStatus());

    doThrow(new EntityNotFoundException(STATUS_ID, Status.class)).when(statusService).removeStatus(STATUS_ID, identity);
    assertEquals(404, statusRestService.deleteStatus(STATUS_ID).getStatus());
  }

  @Test
  public void deleteStatusRefusesTheOnlyStatusOfAProject() throws Exception {
    doThrow(new NotAllowedOperationOnEntityException(STATUS_ID, Status.class, "Delete last status")).when(statusService)
                                                                                                    .removeStatus(STATUS_ID,
                                                                                                                  identity);

    assertRefusal(409, "task.status.last.notDeletable", statusRestService.deleteStatus(STATUS_ID));
  }

  private void assertRefusal(int status, String messageCode, Response response) {
    assertEquals(status, response.getStatus());
    assertEquals(MediaType.TEXT_PLAIN, String.valueOf(response.getMetadata().getFirst("Content-Type")));
    assertEquals(messageCode, response.getEntity());
    // The board reads an answer as JSON, a code it could parse would pass for a success
    assertThrows(JacksonException.class, () -> JsonMapper.builder().build().readTree(messageCode));
  }

  private NotAllowedOperationOnEntityException duplicateName() {
    return new NotAllowedOperationOnEntityException(STATUS_ID, Status.class, "duplicate status name");
  }

  private StatusDto body(Long id) {
    StatusDto status = new StatusDto();
    status.setId(id);
    status.setName("Closed");
    return status;
  }

}
