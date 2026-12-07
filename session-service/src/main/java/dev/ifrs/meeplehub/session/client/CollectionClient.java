package dev.ifrs.meeplehub.session.client;

import java.util.List;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import org.eclipse.microprofile.rest.client.annotation.RegisterClientHeaders;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

@Path("/users")
@RegisterRestClient
@RegisterClientHeaders(AuthorizationHeadersFactory.class)
public interface CollectionClient {

    @GET
    @Path("/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    CollectionUser getById(@PathParam("id") Long id);

    @GET
    @Path("/{userId}/library")
    @Produces(MediaType.APPLICATION_JSON)
    List<LibraryEntryView> library(@PathParam("userId") Long userId);
}
