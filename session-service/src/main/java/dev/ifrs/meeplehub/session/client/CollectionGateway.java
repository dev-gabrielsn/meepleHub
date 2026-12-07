package dev.ifrs.meeplehub.session.client;

import java.util.List;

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

import dev.ifrs.meeplehub.session.exception.ConflictException;
import dev.ifrs.meeplehub.session.exception.DependencyUnavailableException;
import dev.ifrs.meeplehub.session.exception.NotFoundException;
import dev.ifrs.meeplehub.session.observability.ServiceMetrics;

@ApplicationScoped
public class CollectionGateway {

    static final String MUST_OWN = "O usuário precisa possuir o jogo na biblioteca com status OWNED ou PLAYED.";

    private static final Logger LOG = Logger.getLogger(CollectionGateway.class);

    @Inject
    @RestClient
    CollectionClient collectionClient;

    @Inject
    Instance<CollectionGateway> self;

    @Inject
    ServiceMetrics metrics;

    public void requireUser(Long userId) {
        try {
            self.get().getUser(userId);
            record("success");
        } catch (WebApplicationException exception) {
            throw failure(exception, "Usuário não encontrado.");
        } catch (DependencyUnavailableException exception) {
            record("unavailable");
            throw exception;
        }
    }

    public void requireOwnedOrPlayed(Long userId, Long gameId) {
        List<LibraryEntryView> entries;
        try {
            entries = self.get().getLibrary(userId);
            record("success");
        } catch (WebApplicationException exception) {
            throw failure(exception, "Usuário não encontrado.");
        } catch (DependencyUnavailableException exception) {
            record("unavailable");
            throw exception;
        }
        boolean playable = entries != null && entries.stream().anyMatch(entry -> playable(entry, gameId));
        if (!playable) {
            throw new ConflictException(MUST_OWN);
        }
    }

    @Timeout(2000)
    @Retry(maxRetries = 2, delay = 200, abortOn = WebApplicationException.class)
    @CircuitBreaker(requestVolumeThreshold = 4, failureRatio = 0.5, delay = 10000, successThreshold = 2,
            skipOn = WebApplicationException.class)
    @Fallback(fallbackMethod = "userUnavailable", applyOn = {
            TimeoutException.class,
            CircuitBreakerOpenException.class,
            ProcessingException.class
    })
    public CollectionUser getUser(Long userId) {
        return collectionClient.getById(userId);
    }

    @Timeout(2000)
    @Retry(maxRetries = 2, delay = 200, abortOn = WebApplicationException.class)
    @CircuitBreaker(requestVolumeThreshold = 4, failureRatio = 0.5, delay = 10000, successThreshold = 2,
            skipOn = WebApplicationException.class)
    @Fallback(fallbackMethod = "libraryUnavailable", applyOn = {
            TimeoutException.class,
            CircuitBreakerOpenException.class,
            ProcessingException.class
    })
    public List<LibraryEntryView> getLibrary(Long userId) {
        return collectionClient.library(userId);
    }

    private CollectionUser userUnavailable(Long userId, Throwable cause) {
        LOG.warn("Entrada em fallback do collection", cause);
        throw new DependencyUnavailableException("collection", cause);
    }

    private List<LibraryEntryView> libraryUnavailable(Long userId, Throwable cause) {
        LOG.warn("Entrada em fallback do collection", cause);
        throw new DependencyUnavailableException("collection", cause);
    }

    private RuntimeException failure(WebApplicationException exception, String notFoundMessage) {
        if (status(exception) == 404) {
            record("not_found");
            return new NotFoundException(notFoundMessage);
        }
        record("unavailable");
        LOG.error("Falha de comunicação com collection", exception);
        return exception;
    }

    private void record(String outcome) {
        LOG.infof("Chamada a collection concluída outcome=%s", outcome);
        metrics.downstream("collection", outcome);
    }

    private boolean playable(LibraryEntryView entry, Long gameId) {
        return entry != null
                && gameId.equals(entry.gameId)
                && ("OWNED".equals(entry.status) || "PLAYED".equals(entry.status));
    }

    private int status(WebApplicationException exception) {
        if (exception.getResponse() == null) {
            return 0;
        }
        return exception.getResponse().getStatus();
    }
}
