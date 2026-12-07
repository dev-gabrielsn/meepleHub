package dev.ifrs.meeplehub.collection.client;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.WebApplicationException;

import org.eclipse.microprofile.faulttolerance.CircuitBreaker;
import org.eclipse.microprofile.faulttolerance.Fallback;
import org.eclipse.microprofile.faulttolerance.Retry;
import org.eclipse.microprofile.faulttolerance.Timeout;
import org.eclipse.microprofile.faulttolerance.exceptions.CircuitBreakerOpenException;
import org.eclipse.microprofile.faulttolerance.exceptions.TimeoutException;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.jboss.logging.Logger;

import dev.ifrs.meeplehub.collection.exception.DependencyUnavailableException;
import dev.ifrs.meeplehub.collection.exception.NotFoundException;
import dev.ifrs.meeplehub.collection.observability.ServiceMetrics;

@ApplicationScoped
public class CatalogGateway {

    private static final Logger LOG = Logger.getLogger(CatalogGateway.class);

    @Inject
    @RestClient
    CatalogClient catalogClient;

    @Inject
    Instance<CatalogGateway> self;

    @Inject
    ServiceMetrics metrics;

    public void requireGame(Long gameId) {
        try {
            self.get().getGame(gameId);
            record("success");
        } catch (WebApplicationException exception) {
            throw failure(exception);
        } catch (DependencyUnavailableException exception) {
            record("unavailable");
            throw exception;
        }
    }

    @Timeout(2000)
    @Retry(maxRetries = 2, delay = 200, abortOn = WebApplicationException.class)
    @CircuitBreaker(requestVolumeThreshold = 4, failureRatio = 0.5, delay = 10000, successThreshold = 2,
            skipOn = WebApplicationException.class)
    @Fallback(fallbackMethod = "gameUnavailable", applyOn = {
            TimeoutException.class,
            CircuitBreakerOpenException.class,
            ProcessingException.class
    })
    public CatalogGame getGame(Long gameId) {
        return catalogClient.getById(gameId);
    }

    private CatalogGame gameUnavailable(Long gameId, Throwable cause) {
        LOG.warn("Entrada em fallback do catalog", cause);
        throw new DependencyUnavailableException("catalog", cause);
    }

    private RuntimeException failure(WebApplicationException exception) {
        if (status(exception) == 404) {
            record("not_found");
            return new NotFoundException("Jogo não encontrado.");
        }
        record("unavailable");
        LOG.error("Falha de comunicação com catalog", exception);
        return exception;
    }

    private void record(String outcome) {
        LOG.infof("Chamada a catalog concluída outcome=%s", outcome);
        metrics.downstream("catalog", outcome);
    }

    private int status(WebApplicationException exception) {
        if (exception.getResponse() == null) {
            return 0;
        }
        return exception.getResponse().getStatus();
    }
}
