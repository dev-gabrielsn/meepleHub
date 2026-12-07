package dev.ifrs.meeplehub.catalog;

import jakarta.annotation.security.PermitAll;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;

@Path("/__test/boom")
public class BoomResource {

    @GET
    @PermitAll
    public String boom() {
        throw new IllegalStateException("segredo-interno");
    }
}
