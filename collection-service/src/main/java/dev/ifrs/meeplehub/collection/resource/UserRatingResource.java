package dev.ifrs.meeplehub.collection.resource;

import java.util.List;

import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import io.quarkus.security.Authenticated;
import io.smallrye.common.annotation.Blocking;

import dev.ifrs.meeplehub.collection.dto.RatingRequest;
import dev.ifrs.meeplehub.collection.dto.RatingResponse;
import dev.ifrs.meeplehub.collection.service.RatingService;

@Path("/users/{userId}/ratings")
@Blocking
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class UserRatingResource {

    @Inject
    RatingService ratingService;

    @POST
    @Authenticated
    public Response create(@PathParam("userId") Long userId, @Valid RatingRequest request) {
        RatingResponse created = ratingService.create(userId, request);
        return Response.status(Response.Status.CREATED).entity(created).build();
    }

    @GET
    @Authenticated
    public List<RatingResponse> list(@PathParam("userId") Long userId) {
        return ratingService.listByUser(userId);
    }
}
