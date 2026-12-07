package dev.ifrs.meeplehub.collection.exception;

import jakarta.annotation.Priority;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

import com.fasterxml.jackson.databind.exc.InvalidFormatException;

@Provider
@Priority(Priorities.USER - 2)
public class InvalidFormatExceptionMapper implements ExceptionMapper<InvalidFormatException> {

    @Override
    public Response toResponse(InvalidFormatException exception) {
        if (exception.getTargetType() != null && exception.getTargetType().isEnum()) {
            return ApiErrors.of(400, "Bad Request", "Valor inválido.");
        }
        return ApiErrors.of(400, "Bad Request", "JSON inválido.");
    }
}
