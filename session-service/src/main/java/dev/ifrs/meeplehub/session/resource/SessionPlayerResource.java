package dev.ifrs.meeplehub.session.resource;

import java.util.List;

import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import io.quarkus.security.Authenticated;
import io.smallrye.common.annotation.Blocking;

import dev.ifrs.meeplehub.session.dto.PlayerRequest;
import dev.ifrs.meeplehub.session.dto.PlayerResponse;
import dev.ifrs.meeplehub.session.dto.PlayerUpdateRequest;
import dev.ifrs.meeplehub.session.service.SessionService;

@Path("/sessions/{sessionId}/players")
@Blocking
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class SessionPlayerResource {

    @Inject
    SessionService sessionService;

    @POST
    @Authenticated
    public Response add(@PathParam("sessionId") Long sessionId, @Valid PlayerRequest request) {
        PlayerResponse created = sessionService.addPlayer(sessionId, request);
        return Response.status(Response.Status.CREATED).entity(created).build();
    }

    @GET
    @Authenticated
    public List<PlayerResponse> list(@PathParam("sessionId") Long sessionId) {
        return sessionService.listPlayers(sessionId);
    }

    @PUT
    @Path("/{playerId}")
    @Authenticated
    public PlayerResponse update(@PathParam("sessionId") Long sessionId, @PathParam("playerId") Long playerId,
            @Valid PlayerUpdateRequest request) {
        return sessionService.updatePlayer(sessionId, playerId, request);
    }
}
