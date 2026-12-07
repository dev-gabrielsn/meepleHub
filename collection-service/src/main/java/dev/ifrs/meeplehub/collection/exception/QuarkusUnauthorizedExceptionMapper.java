package dev.ifrs.meeplehub.collection.exception;

import jakarta.annotation.Priority;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

@Provider
@Priority(1)
public class QuarkusUnauthorizedExceptionMapper implements ExceptionMapper<io.quarkus.security.UnauthorizedException> {

    @Override
    public Response toResponse(io.quarkus.security.UnauthorizedException exception) {
        return ApiErrors.of(401, "Unauthorized", "Não autenticado.");
    }
}
