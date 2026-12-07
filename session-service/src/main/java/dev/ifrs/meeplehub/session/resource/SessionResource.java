package dev.ifrs.meeplehub.session.resource;

import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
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

import dev.ifrs.meeplehub.session.dto.SessionRequest;
import dev.ifrs.meeplehub.session.dto.SessionResponse;
import dev.ifrs.meeplehub.session.dto.SessionUpdateRequest;
import dev.ifrs.meeplehub.session.service.SessionService;

@Path("/sessions")
@Blocking
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class SessionResource {

    @Inject
    SessionService sessionService;

    @POST
    @Authenticated
    public Response create(@Valid SessionRequest request) {
        SessionResponse created = sessionService.create(request);
        return Response.status(Response.Status.CREATED).entity(created).build();
    }

    @GET
    @Path("/{id}")
    @Authenticated
    public SessionResponse get(@PathParam("id") Long id) {
        return sessionService.get(id);
    }

    @PUT
    @Path("/{id}")
    @Authenticated
    public SessionResponse update(@PathParam("id") Long id, @Valid SessionUpdateRequest request) {
        return sessionService.update(id, request);
    }

    @DELETE
    @Path("/{id}")
    @Authenticated
    public Response delete(@PathParam("id") Long id) {
        sessionService.delete(id);
        return Response.noContent().build();
    }
}
