package dev.ifrs.meeplehub.collection.resource;

import java.util.List;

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

import dev.ifrs.meeplehub.collection.dto.LibraryEntryRequest;
import dev.ifrs.meeplehub.collection.dto.LibraryEntryResponse;
import dev.ifrs.meeplehub.collection.dto.LibraryStatusRequest;
import dev.ifrs.meeplehub.collection.service.LibraryService;

@Path("/users/{userId}/library")
@Blocking
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class LibraryResource {

    @Inject
    LibraryService libraryService;

    @POST
    @Authenticated
    public Response add(@PathParam("userId") Long userId, @Valid LibraryEntryRequest request) {
        LibraryEntryResponse created = libraryService.add(userId, request);
        return Response.status(Response.Status.CREATED).entity(created).build();
    }

    @GET
    @Authenticated
    public List<LibraryEntryResponse> list(@PathParam("userId") Long userId) {
        return libraryService.list(userId);
    }

    @GET
    @Path("/{gameId}")
    @Authenticated
    public LibraryEntryResponse get(@PathParam("userId") Long userId, @PathParam("gameId") Long gameId) {
        return libraryService.get(userId, gameId);
    }

    @PUT
    @Path("/{gameId}")
    @Authenticated
    public LibraryEntryResponse update(@PathParam("userId") Long userId, @PathParam("gameId") Long gameId,
            @Valid LibraryStatusRequest request) {
        return libraryService.updateStatus(userId, gameId, request);
    }

    @DELETE
    @Path("/{gameId}")
    @Authenticated
    public Response delete(@PathParam("userId") Long userId, @PathParam("gameId") Long gameId) {
        libraryService.delete(userId, gameId);
        return Response.noContent().build();
    }
}
