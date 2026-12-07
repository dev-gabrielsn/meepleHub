package dev.ifrs.meeplehub.collection.observability;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import org.eclipse.microprofile.health.HealthCheckResponse;

final class LiveProbe {

    private LiveProbe() {
    }

    static HealthCheckResponse check(String name, String url) {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(1))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(1))
                .GET()
                .build();
        try {
            HttpResponse<Void> response = client.send(request, HttpResponse.BodyHandlers.discarding());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                return HealthCheckResponse.named(name).up().build();
            }
            return HealthCheckResponse.named(name).down().build();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return HealthCheckResponse.named(name).down().build();
        } catch (Exception exception) {
            return HealthCheckResponse.named(name).down().build();
        }
    }
}
