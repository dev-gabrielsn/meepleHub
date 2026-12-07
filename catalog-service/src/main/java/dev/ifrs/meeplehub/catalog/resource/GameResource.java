package dev.ifrs.meeplehub.catalog.resource;

import java.util.List;

import jakarta.annotation.security.PermitAll;
import jakarta.annotation.security.RolesAllowed;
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
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import io.smallrye.common.annotation.Blocking;

import dev.ifrs.meeplehub.catalog.dto.GameRequest;
import dev.ifrs.meeplehub.catalog.dto.GameResponse;
import dev.ifrs.meeplehub.catalog.service.GameService;

@Path("/games")
@Blocking
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class GameResource {

    @Inject
    GameService gameService;

    @POST
    @RolesAllowed("ADMIN")
    public Response create(@Valid GameRequest request) {
        GameResponse created = gameService.create(request);
        return Response.status(Response.Status.CREATED).entity(created).build();
    }

    @GET
    @PermitAll
    public List<GameResponse> list() {
        return gameService.list();
    }

    @GET
    @Path("/search")
    @PermitAll
    public List<GameResponse> search(@QueryParam("title") String title,
            @QueryParam("minPlayers") Integer minPlayers,
            @QueryParam("maxPlayers") Integer maxPlayers,
            @QueryParam("maxPlayTime") Integer maxPlayTime) {
        return gameService.search(title, minPlayers, maxPlayers, maxPlayTime);
    }

    @GET
    @Path("/{id}")
    @PermitAll
    public GameResponse get(@PathParam("id") Long id) {
        return gameService.get(id);
    }

    @PUT
    @Path("/{id}")
    @RolesAllowed("ADMIN")
    public GameResponse update(@PathParam("id") Long id, @Valid GameRequest request) {
        return gameService.update(id, request);
    }

    @DELETE
    @Path("/{id}")
    @RolesAllowed("ADMIN")
    public Response delete(@PathParam("id") Long id) {
        gameService.delete(id);
        return Response.noContent().build();
    }
}
