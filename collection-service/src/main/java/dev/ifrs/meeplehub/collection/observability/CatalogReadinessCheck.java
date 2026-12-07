package dev.ifrs.meeplehub.collection.observability;

import jakarta.enterprise.context.ApplicationScoped;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.health.HealthCheck;
import org.eclipse.microprofile.health.HealthCheckResponse;
import org.eclipse.microprofile.health.Readiness;

@Readiness
@ApplicationScoped
public class CatalogReadinessCheck implements HealthCheck {

    @ConfigProperty(name = "meeplehub.health.catalog-url")
    String catalogUrl;

    @Override
    public HealthCheckResponse call() {
        return LiveProbe.check("catalog", catalogUrl);
    }
}
