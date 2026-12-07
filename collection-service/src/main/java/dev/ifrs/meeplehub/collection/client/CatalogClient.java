package dev.ifrs.meeplehub.collection.client;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import org.eclipse.microprofile.rest.client.annotation.RegisterClientHeaders;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

@Path("/games")
@RegisterRestClient
@RegisterClientHeaders(AuthorizationHeadersFactory.class)
public interface CatalogClient {

    @GET
    @Path("/{id}")
    @Produces(MediaType.APPLICATION_JSON)
    CatalogGame getById(@PathParam("id") Long id);
}
