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

import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.portal.application.localization.LocalizationFilter;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;

import io.meeds.task.model.TaskGroupOption;
import io.meeds.task.service.TaskGroupExtensionService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;

/**
 * The groupings other add-ons offer on a project board's « Group by ».
 */
@RestController
@Tag(name = "/groupings", description = "Groupings other add-ons offer on a project board")
public class TaskGroupingRest {

  /** The message code of a project missing or hidden from the caller. */
  public static final String              PROJECT_NOT_FOUND_CODE = "task.groupings.project.notFound";

  /** The message code of a plugin failure. */
  public static final String              ERROR_CODE             = "task.groupings.error";

  private static final Log                LOG                    = ExoLogger.getLogger(TaskGroupingRest.class);

  private final TaskGroupExtensionService taskGroupExtensionService;

  /**
   * @param taskGroupExtensionService the registry the endpoint delegates to
   */
  @Autowired
  public TaskGroupingRest(TaskGroupExtensionService taskGroupExtensionService) {
    this.taskGroupExtensionService = taskGroupExtensionService;
  }

  /**
   * Answers the groupings other add-ons offer the caller on a project board,
   * each with its grouping key. Every answer depends on the caller, so each is
   * sent private and no-store, the refusals included.
   *
   * @param request the request, for the caller's locale
   * @param projectId the board's project
   * @return 200 with the options (empty when no plugin offers one), 404 when
   *         the project does not exist or the caller may not view it, 500 when
   *         a plugin fails
   */
  @Secured("users")
  @GetMapping(path = "/groupings/{projectId}", produces = MediaType.APPLICATION_JSON_VALUE)
  @Operation(method = "GET",
             summary = "Lists the groupings other add-ons offer on a project board",
             description = "This returns the options the board's Group by shows after the built-in ones")
  @ApiResponses(value = {
      @ApiResponse(responseCode = "200", description = "Request fulfilled"),
      @ApiResponse(responseCode = "404", description = "Project not found, or not viewable by the caller"),
      @ApiResponse(responseCode = "500", description = "A contributing add-on failed") })
  public ResponseEntity<Object> getGroupOptions(HttpServletRequest request,
                                                @Parameter(description = "Project id", required = true)
                                                @PathVariable("projectId")
                                                long projectId) {
    try {
      List<TaskGroupOption> options = taskGroupExtensionService.getGroupOptions(projectId, currentIdentity(), locale(request));
      return ResponseEntity.ok().cacheControl(privateNoStore()).body(options);
    } catch (ObjectNotFoundException e) {
      return refusal(HttpStatus.NOT_FOUND, PROJECT_NOT_FOUND_CODE);
    } catch (RuntimeException e) {
      LOG.warn("Could not list the groupings of project {}", projectId, e);
      return refusal(HttpStatus.INTERNAL_SERVER_ERROR, ERROR_CODE);
    }
  }

  /**
   * @return the caller's identity, {@code null} when there is none
   */
  private Identity currentIdentity() {
    ConversationState state = ConversationState.getCurrent();
    return state == null ? null : state.getIdentity();
  }

  /**
   * @param request the request
   * @return the caller's portal locale, else the request's
   */
  private Locale locale(HttpServletRequest request) {
    Locale locale = LocalizationFilter.getCurrentLocale();
    return locale == null ? request.getLocale() : locale;
  }

  /**
   * @param status the refusal's status
   * @param messageCode the refusal's message code
   * @return the refusal, sent private and no-store
   */
  private ResponseEntity<Object> refusal(HttpStatus status, String messageCode) {
    return ResponseEntity.status(status).cacheControl(privateNoStore()).body(Map.of("message", messageCode));
  }

  /**
   * @return no-store, private
   */
  private static CacheControl privateNoStore() {
    return CacheControl.noStore().cachePrivate();
  }

}
