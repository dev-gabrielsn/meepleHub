package dev.ifrs.meeplehub.catalog.exception;

import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import dev.ifrs.meeplehub.catalog.dto.ErrorResponse;

public final class ApiErrors {

    private ApiErrors() {
    }

    public static Response of(int status, String error, String message) {
        ErrorResponse body = new ErrorResponse();
        body.status = status;
        body.error = error;
        body.message = message;
        return Response.status(status).type(MediaType.APPLICATION_JSON).entity(body).build();
    }
}
