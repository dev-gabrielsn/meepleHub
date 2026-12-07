package dev.ifrs.meeplehub.collection.exception;

import jakarta.annotation.Priority;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

@Provider
@Priority(1)
public class JakartaForbiddenExceptionMapper implements ExceptionMapper<jakarta.ws.rs.ForbiddenException> {

    @Override
    public Response toResponse(jakarta.ws.rs.ForbiddenException exception) {
        return ApiErrors.of(403, "Forbidden", "Acesso negado.");
    }
}
