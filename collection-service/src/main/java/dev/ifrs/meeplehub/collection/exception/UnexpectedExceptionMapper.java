package dev.ifrs.meeplehub.collection.exception;

import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

import com.fasterxml.jackson.core.JsonProcessingException;

import org.jboss.logging.Logger;

@Provider
public class UnexpectedExceptionMapper implements ExceptionMapper<Exception> {

    private static final Logger LOG = Logger.getLogger(UnexpectedExceptionMapper.class);

    @Override
    public Response toResponse(Exception exception) {
        if (exception instanceof WebApplicationException web) {
            if (isJsonProblem(web) || (web.getResponse().getStatus() == 400 && !web.getResponse().hasEntity())) {
                return ApiErrors.of(400, "Bad Request", "JSON inválido.");
            }
            int status = web.getResponse().getStatus();
            if (status == 401) {
                return ApiErrors.of(401, "Unauthorized", "Não autenticado.");
            }
            if (status == 403) {
                return ApiErrors.of(403, "Forbidden", "Acesso negado.");
            }
            if (web.getResponse().hasEntity()) {
                return web.getResponse();
            }
            return ApiErrors.of(status, reason(status), web.getMessage() == null ? reason(status) : web.getMessage());
        }
        LOG.error("Falha inesperada ao processar a requisição", exception);
        return ApiErrors.of(500, "Internal Server Error", "Falha inesperada.");
    }

    private boolean isJsonProblem(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof JsonProcessingException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private String reason(int status) {
        Response.Status resolved = Response.Status.fromStatusCode(status);
        return resolved == null ? "Error" : resolved.getReasonPhrase();
    }
}
