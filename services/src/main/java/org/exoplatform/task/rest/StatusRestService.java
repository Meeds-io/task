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
package org.exoplatform.task.rest;

import java.util.List;

import javax.annotation.security.RolesAllowed;
import javax.ws.rs.*;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.rest.resource.ResourceContainer;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;
import org.exoplatform.task.dto.StatusDto;
import org.exoplatform.task.exception.EntityNotFoundException;
import org.exoplatform.task.exception.NotAllowedOperationOnEntityException;
import org.exoplatform.task.service.StatusService;

@Path("/status")
@Tag(name = "/status", description = "Managing status")
@RolesAllowed("users")
public class StatusRestService implements ResourceContainer {

  private static final Log    LOG               = ExoLogger.getLogger(StatusRestService.class);

  private static final String NAME_ALREADY_USED = "task.status.name.alreadyUsed";

  private StatusService    statusService;

  public StatusRestService(StatusService statusService) {
    this.statusService = statusService;
  }


  @GET
  @Path("{statusId}")
  @Produces(MediaType.APPLICATION_JSON)
  @RolesAllowed("users")
  @Operation(summary = "get Status by Id", method = "GET", description = "This get status by Id")
  @ApiResponses(value = { @ApiResponse(responseCode = "200", description = "Request fulfilled"),
          @ApiResponse(responseCode = "400", description = "Invalid query input"),
          @ApiResponse(responseCode = "404", description = "Resource not found") })
  public Response getStatus(@Parameter(description = "statusId", required = true) @PathParam("statusId") long statusId) {
    try {
      return Response.ok(statusService.getStatus(statusId, getCurrentIdentity())).build();
    } catch (ObjectNotFoundException e) {
      return Response.status(Response.Status.NOT_FOUND).build();
    } catch (Exception e) {
      LOG.error("Can't get Status {}", statusId,e);
      return Response.serverError().entity(e.getMessage()).build();
    }
  }


  @POST
  @Produces(MediaType.APPLICATION_JSON)
  @RolesAllowed("users")
  @Operation(summary = "Create Status", method = "POST", description = "This create new status")
  @ApiResponses(value = {
          @ApiResponse(responseCode = "200", description = "Request fulfilled"),
          @ApiResponse(responseCode = "400", description = "Invalid query input"),
          @ApiResponse(responseCode = "401", description = "Unauthorized operation"),
          @ApiResponse(responseCode = "404", description = "Resource not found"),
          @ApiResponse(responseCode = "409", description = "Status name already used in the project") })
  public Response addStatus(@RequestBody(description = "Status object to be created", required = true) List<StatusDto> status) {
    try {
      statusService.addStatuses(status, getCurrentIdentity());
      return Response.ok(Response.Status.OK).build();
    } catch (ObjectNotFoundException | EntityNotFoundException e) {
      return Response.status(Response.Status.NOT_FOUND).build();
    } catch (IllegalAccessException e) {
      return Response.status(Response.Status.UNAUTHORIZED).build();
    } catch (NotAllowedOperationOnEntityException e) {
      return textResponse(Response.Status.CONFLICT, NAME_ALREADY_USED);
    } catch (IllegalArgumentException e) {
      return textResponse(Response.Status.BAD_REQUEST, e.getMessage());
    } catch (Exception e) {
      LOG.error("Can't Create Status",e);
      return Response.serverError().entity(e.getMessage()).build();
    }
  }

  @PUT
  @Path("{statusId}")
  @Produces(MediaType.APPLICATION_JSON)
  @RolesAllowed("users")
  @Operation(summary = "Update StatusId", method = "PUT", description = "This Update status name")
  @ApiResponses(value = {
          @ApiResponse(responseCode = "200", description = "Request fulfilled"),
          @ApiResponse(responseCode = "400", description = "Invalid query input"),
          @ApiResponse(responseCode = "401", description = "Unauthorized operation"),
          @ApiResponse(responseCode = "404", description = "Resource not found"),
          @ApiResponse(responseCode = "409", description = "Status name already used in the project") })
  public Response updateStatus(@Parameter(description = "statusId", required = true) @PathParam("statusId") long statusId,
                               @RequestBody(description = "status object to be updated", required = true) StatusDto statusDto) {
    if (statusDto == null) {
      return textResponse(Response.Status.BAD_REQUEST, "task.status.mandatory");
    } else if (statusDto.getId() != null && statusDto.getId() != statusId) {
      return textResponse(Response.Status.BAD_REQUEST, "task.status.id.mismatch");
    }
    try {
      statusService.updateStatus(statusId, statusDto.getName(), getCurrentIdentity());
      return Response.ok(Response.Status.OK).build();
    } catch (ObjectNotFoundException | EntityNotFoundException e) {
      return Response.status(Response.Status.NOT_FOUND).build();
    } catch (IllegalAccessException e) {
      return Response.status(Response.Status.UNAUTHORIZED).build();
    } catch (NotAllowedOperationOnEntityException e) {
      return textResponse(Response.Status.CONFLICT, NAME_ALREADY_USED);
    } catch (IllegalArgumentException e) {
      // A rename is invalid for a blank name only
      return textResponse(Response.Status.BAD_REQUEST, "task.status.name.mandatory");
    } catch (Exception e) {
      LOG.error("Can't update Status {}", statusId,e);
      return Response.serverError().entity(e.getMessage()).build();
    }
  }


  @PUT
  @Path("move")
  @Produces(MediaType.APPLICATION_JSON)
  @RolesAllowed("users")
  @Operation(summary = "move Status", method = "PUT", description = "This moves status")
  @ApiResponses(value = {
          @ApiResponse(responseCode = "200", description = "Request fulfilled"),
          @ApiResponse(responseCode = "400", description = "Invalid query input"),
          @ApiResponse(responseCode = "401", description = "Unauthorized operation"),
          @ApiResponse(responseCode = "404", description = "Resource not found"),
          @ApiResponse(responseCode = "409", description = "Status name already used in the project") })
  public Response moveStatus(@RequestBody(description = "Status to be moved", required = true) List<StatusDto> status) {
    try {
      statusService.moveStatuses(status, getCurrentIdentity());
      return Response.ok(Response.Status.OK).build();
    } catch (ObjectNotFoundException | EntityNotFoundException e) {
      return Response.status(Response.Status.NOT_FOUND).build();
    } catch (IllegalAccessException e) {
      return Response.status(Response.Status.UNAUTHORIZED).build();
    } catch (NotAllowedOperationOnEntityException e) {
      return textResponse(Response.Status.CONFLICT, NAME_ALREADY_USED);
    } catch (IllegalArgumentException e) {
      return textResponse(Response.Status.BAD_REQUEST, e.getMessage());
    } catch (Exception e) {
      LOG.error("Can't move Status",e);
      return Response.serverError().entity(e.getMessage()).build();
    }
  }

  @DELETE
  @Path("{statusId}")
  @Consumes(MediaType.APPLICATION_JSON)
  @RolesAllowed("users")
  @Operation(summary = "Delete status", method = "DELETE",  description = "This deletes the status")
  @ApiResponses(value = {
          @ApiResponse(responseCode = "200", description = "Project deleted"),
          @ApiResponse(responseCode = "400", description = "Invalid query input"),
          @ApiResponse(responseCode = "401", description = "User not authorized to delete the Project"),
          @ApiResponse(responseCode = "404", description = "Resource not found"),
          @ApiResponse(responseCode = "409", description = "Only status of the project"),
          @ApiResponse(responseCode = "500", description = "Internal server error") })
  public Response deleteStatus(@Parameter(description = "status Id", required = true) @PathParam("statusId") Long statusId) {
    try {
      statusService.removeStatus(statusId, getCurrentIdentity());
      return Response.ok(Response.Status.OK).entity("Deleted").build();
    } catch (ObjectNotFoundException | EntityNotFoundException e) {
      return Response.status(Response.Status.NOT_FOUND).build();
    } catch (IllegalAccessException e) {
      return Response.status(Response.Status.UNAUTHORIZED).build();
    } catch (NotAllowedOperationOnEntityException e) {
      return textResponse(Response.Status.CONFLICT, "task.status.last.notDeletable");
    } catch (Exception e) {
      LOG.error("Can't delete Status {}", statusId, e);
      return Response.serverError().entity(e.getMessage()).build();
    }
  }

  private Identity getCurrentIdentity() {
    return ConversationState.getCurrent().getIdentity();
  }

  private Response textResponse(Response.Status status, String messageCode) {
    return Response.status(status).entity(messageCode).type(MediaType.TEXT_PLAIN).build();
  }

}
