package dev.ifrs.meeplehub.collection.observability;

import java.util.Set;

import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.container.ContainerResponseFilter;
import jakarta.ws.rs.ext.Provider;

import org.jboss.logging.Logger;

@Provider
public class AccessLogFilter implements ContainerResponseFilter {

    private static final Logger LOG = Logger.getLogger(AccessLogFilter.class);
    private static final Set<Integer> RULE_REFUSAL = Set.of(400, 401, 403, 404, 409);

    @Override
    public void filter(ContainerRequestContext request, ContainerResponseContext response) {
        String method = request.getMethod();
        String path = request.getUriInfo().getRequestUri().getPath();
        int status = response.getStatus();
        String user = user(request);
        if (user == null) {
            LOG.infof("Requisição %s %s status=%d", method, path, status);
        } else {
            LOG.infof("Requisição %s %s status=%d usuario=%s", method, path, status, user);
        }
        if (RULE_REFUSAL.contains(status)) {
            LOG.warnf("Recusa de regra %s %s status=%d", method, path, status);
        }
    }

    private String user(ContainerRequestContext request) {
        if (request.getSecurityContext() == null || request.getSecurityContext().getUserPrincipal() == null) {
            return null;
        }
        String name = request.getSecurityContext().getUserPrincipal().getName();
        if (name == null || name.isBlank()) {
            return null;
        }
        return name;
    }
}
