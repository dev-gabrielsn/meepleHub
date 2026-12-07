package dev.ifrs.meeplehub.collection.resource;

import java.util.List;

import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import io.quarkus.security.Authenticated;
import io.smallrye.common.annotation.Blocking;

import dev.ifrs.meeplehub.collection.dto.RatingResponse;
import dev.ifrs.meeplehub.collection.dto.RatingUpdateRequest;
import dev.ifrs.meeplehub.collection.service.RatingService;

@Path("/ratings")
@Blocking
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class RatingResource {

    @Inject
    RatingService ratingService;

    @GET
    @Path("/game/{gameId}")
    @Authenticated
    public List<RatingResponse> listByGame(@PathParam("gameId") Long gameId) {
        return ratingService.listByGame(gameId);
    }

    @PUT
    @Path("/{id}")
    @Authenticated
    public RatingResponse update(@PathParam("id") Long id, @Valid RatingUpdateRequest request) {
        return ratingService.update(id, request);
    }

    @DELETE
    @Path("/{id}")
    @Authenticated
    public Response delete(@PathParam("id") Long id) {
        ratingService.delete(id);
        return Response.noContent().build();
    }
}
