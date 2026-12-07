package dev.ifrs.meeplehub.session.observability;

import jakarta.enterprise.context.ApplicationScoped;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.health.HealthCheck;
import org.eclipse.microprofile.health.HealthCheckResponse;
import org.eclipse.microprofile.health.Readiness;

@Readiness
@ApplicationScoped
public class CollectionReadinessCheck implements HealthCheck {

    @ConfigProperty(name = "meeplehub.health.collection-url")
    String collectionUrl;

    @Override
    public HealthCheckResponse call() {
        return LiveProbe.check("collection", collectionUrl);
    }
}
