package dev.ifrs.meeplehub.collection.resource;

import jakarta.annotation.security.PermitAll;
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

import dev.ifrs.meeplehub.collection.dto.UserRequest;
import dev.ifrs.meeplehub.collection.dto.UserResponse;
import dev.ifrs.meeplehub.collection.service.UserService;

@Path("/users")
@Blocking
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class UserResource {

    @Inject
    UserService userService;

    @POST
    @PermitAll
    public Response create(@Valid UserRequest request) {
        UserResponse created = userService.create(request);
        return Response.status(Response.Status.CREATED).entity(created).build();
    }

    @GET
    @Path("/{id}")
    @Authenticated
    public UserResponse get(@PathParam("id") Long id) {
        return userService.get(id);
    }
}
