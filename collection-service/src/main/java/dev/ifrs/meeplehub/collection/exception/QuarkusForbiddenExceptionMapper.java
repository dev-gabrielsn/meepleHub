package dev.ifrs.meeplehub.collection.exception;

import jakarta.annotation.Priority;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

@Provider
@Priority(1)
public class QuarkusForbiddenExceptionMapper implements ExceptionMapper<io.quarkus.security.ForbiddenException> {

    @Override
    public Response toResponse(io.quarkus.security.ForbiddenException exception) {
        return ApiErrors.of(403, "Forbidden", "Acesso negado.");
    }
}
