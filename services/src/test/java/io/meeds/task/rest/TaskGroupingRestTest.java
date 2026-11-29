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
package io.meeds.task.rest;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.springframework.security.access.annotation.Secured;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;

import io.meeds.task.model.TaskGroupOption;
import io.meeds.task.service.TaskGroupExtensionService;
import jakarta.servlet.http.HttpServletRequest;

@RunWith(MockitoJUnitRunner.class)
public class TaskGroupingRestTest {

  @Mock
  private TaskGroupExtensionService taskGroupExtensionService;

  private MockMvc                   mockMvc;

  private final Identity            john = new Identity("john");

  @Before
  public void setUp() {
    mockMvc = MockMvcBuilders.standaloneSetup(new TaskGroupingRest(taskGroupExtensionService)).build();
    ConversationState.setCurrent(new ConversationState(john));
  }

  @After
  public void tearDown() {
    ConversationState.setCurrent(null);
  }

  /** The options answer for the caller, sent private and no-store. */
  @Test
  public void getGroupOptionsAnswersTheOptionsPrivateAndNoStore() throws Exception {
    when(taskGroupExtensionService.getGroupOptions(eq(5L), eq(john), any())).thenReturn(List.of(new TaskGroupOption("ext:forms.field:3.7",
                                                                                                                     "Client")));

    mockMvc.perform(get("/groupings/5"))
           .andExpect(status().isOk())
           .andExpect(header().string("Cache-Control", "no-store, private"))
           .andExpect(jsonPath("$[0].key").value("ext:forms.field:3.7"))
           .andExpect(jsonPath("$[0].label").value("Client"));
  }

  /**
   * A project missing, hidden from the caller, or a request with no caller
   * answer one 404, so no answer tells a hidden board from a missing one; the
   * refusal is sent private and no-store too.
   */
  @Test
  public void getGroupOptionsAnswers404PrivateAndNoStore() throws Exception {
    when(taskGroupExtensionService.getGroupOptions(anyLong(),
                                                   nullable(Identity.class),
                                                   any())).thenThrow(new ObjectNotFoundException("Project 5 not found"));

    mockMvc.perform(get("/groupings/5"))
           .andExpect(status().isNotFound())
           .andExpect(header().string("Cache-Control", "no-store, private"))
           .andExpect(jsonPath("$.message").value(TaskGroupingRest.PROJECT_NOT_FOUND_CODE));
  }

  /**
   * A failing plugin answers 500, never a list silently missing its options,
   * with a fixed message code and the same cache control.
   */
  @Test
  public void getGroupOptionsAnswers500PrivateAndNoStore() throws Exception {
    when(taskGroupExtensionService.getGroupOptions(anyLong(), nullable(Identity.class), any())).thenThrow(new IllegalStateException("/internal"));

    mockMvc.perform(get("/groupings/5"))
           .andExpect(status().isInternalServerError())
           .andExpect(header().string("Cache-Control", "no-store, private"))
           .andExpect(jsonPath("$.message").value(TaskGroupingRest.ERROR_CODE));
  }

  /**
   * The endpoint is reachable anonymously through the platform's filter chain,
   * which permits an anonymous authentication on /rest/ and relies on method
   * security, so {@code @Secured} is the whole guard. A standalone MockMvc
   * setup registers no method-security proxy and cannot kill the mutant that
   * removes the annotation; this assertion can.
   */
  @Test
  public void theEndpointIsSecuredForUsers() throws Exception {
    Secured secured = TaskGroupingRest.class.getMethod("getGroupOptions", HttpServletRequest.class, long.class)
                                            .getAnnotation(Secured.class);

    assertNotNull(secured);
    assertArrayEquals(new String[] { "users" }, secured.value());
  }

}
