package dev.ifrs.meeplehub.catalog.resource;

import java.util.List;

import jakarta.annotation.security.PermitAll;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import io.smallrye.common.annotation.Blocking;

import dev.ifrs.meeplehub.catalog.dto.CategoryResponse;
import dev.ifrs.meeplehub.catalog.service.CategoryService;

@Path("/categories")
@Blocking
@Produces(MediaType.APPLICATION_JSON)
public class CategoryResource {

    @Inject
    CategoryService categoryService;

    @GET
    @PermitAll
    public List<CategoryResponse> list() {
        return categoryService.list();
    }
}
