package dev.ifrs.meeplehub.catalog.observability;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import io.micrometer.core.instrument.MeterRegistry;

@ApplicationScoped
public class ServiceMetrics {

    @Inject
    MeterRegistry registry;

    @Inject
    @ConfigProperty(name = "quarkus.application.name")
    String service;

    public void operation(String operation) {
        registry.counter("meeplehub.operations", "service", service, "operation", operation).increment();
    }
}
