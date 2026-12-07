package dev.ifrs.meeplehub.collection.exception;

import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

import org.jboss.logging.Logger;

@Provider
public class DependencyUnavailableExceptionMapper implements ExceptionMapper<DependencyUnavailableException> {

    private static final Logger LOG = Logger.getLogger(DependencyUnavailableExceptionMapper.class);

    @Override
    public Response toResponse(DependencyUnavailableException exception) {
        LOG.error("Falha de comunicação com dependência", exception);
        return ApiErrors.of(503, "Service Unavailable", exception.getMessage());
    }
}
