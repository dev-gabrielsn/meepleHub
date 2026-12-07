package dev.ifrs.meeplehub.collection.observability;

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

    public void downstream(String target, String outcome) {
        registry.counter("meeplehub.downstream.calls", "service", service, "target", target, "outcome", outcome)
                .increment();
    }
}
