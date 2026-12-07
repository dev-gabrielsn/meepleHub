package dev.ifrs.meeplehub.session.resource;

import java.util.List;

import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import io.quarkus.security.Authenticated;
import io.smallrye.common.annotation.Blocking;

import dev.ifrs.meeplehub.session.dto.SessionResponse;
import dev.ifrs.meeplehub.session.dto.StatisticsResponse;
import dev.ifrs.meeplehub.session.service.SessionService;

@Path("/users/{userId}")
@Blocking
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class UserSessionResource {

    @Inject
    SessionService sessionService;

    @GET
    @Path("/sessions")
    @Authenticated
    public List<SessionResponse> sessions(@PathParam("userId") Long userId) {
        return sessionService.listByOwner(userId);
    }

    @GET
    @Path("/statistics")
    @Authenticated
    public StatisticsResponse statistics(@PathParam("userId") Long userId) {
        return sessionService.statistics(userId);
    }
}
