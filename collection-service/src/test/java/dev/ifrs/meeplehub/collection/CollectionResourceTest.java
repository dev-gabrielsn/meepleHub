package dev.ifrs.meeplehub.collection;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.http.Fault;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import io.smallrye.faulttolerance.api.CircuitBreakerMaintenance;
import io.smallrye.jwt.build.Jwt;

import jakarta.inject.Inject;

import dev.ifrs.meeplehub.collection.entity.LibraryEntry;
import dev.ifrs.meeplehub.collection.entity.Rating;
import dev.ifrs.meeplehub.collection.entity.User;

@QuarkusTest
@QuarkusTestResource(CatalogWireMockResource.class)
class CollectionResourceTest {

    private static final Set<String> USER_FIELDS = Set.of("id", "username", "email", "role");
    private static final Set<String> LIBRARY_FIELDS = Set.of("id", "userId", "gameId", "status", "addedAt");
    private static final Set<String> RATING_FIELDS = Set.of("id", "userId", "gameId", "score", "comment", "createdAt");
    private static final PrivateKey PRIVATE_KEY = loadPrivateKey();

    WireMockServer catalog;

    @Inject
    CircuitBreakerMaintenance circuitBreakers;

    @Inject
    MeterRegistry registry;

    @BeforeEach
    void clean() {
        circuitBreakers.resetAll();
        catalog.resetAll();
        QuarkusTransaction.requiringNew().run(() -> {
            Rating.deleteAll();
            LibraryEntry.deleteAll();
            User.delete("email <> ?1", "admin@meeplehub.local");
        });
    }

    @Test
    void cadastraFazLoginEUsaOToken() {
        long userId = register("ana", "ana@email.com", false);
        ValidatableResponse login = given()
                .contentType(ContentType.JSON)
                .body(loginBody("ana@email.com", "senha1234"))
                .when()
                .post("/auth/login")
                .then()
                .statusCode(200)
                .body("userId", equalTo((int) userId))
                .body("role", equalTo("USER"))
                .body("token", notNullValue());
        String token = login.extract().path("token");

        Map<String, Object> user = auth(token)
                .when()
                .get("/users/{id}", userId)
                .then()
                .statusCode(200)
                .extract()
                .jsonPath()
                .getMap("$");
        assertEquals(USER_FIELDS, user.keySet());
        assertEquals("ana", user.get("username"));
        assertEquals("USER", user.get("role"));
    }

    @Test
    void cadastroComPapelAdminGravaUser() {
        long userId = register("bia", "bia@email.com", true);
        Map<String, Object> user = auth(login("bia@email.com"))
                .when()
                .get("/users/{id}", userId)
                .then()
                .statusCode(200)
                .extract()
                .jsonPath()
                .getMap("$");
        assertEquals("USER", user.get("role"));
        assertEquals(USER_FIELDS, user.keySet());
    }

    @Test
    void loginInvalidoResponde401() {
        register("carla", "carla@email.com", false);
        given()
                .contentType(ContentType.JSON)
                .body(loginBody("carla@email.com", "errada123"))
                .when()
                .post("/auth/login")
                .then()
                .statusCode(401)
                .body("status", equalTo(401))
                .body("error", equalTo("Unauthorized"))
                .body("message", equalTo("Credencial inválida."));
    }

    @Test
    void bibliotecaEAvaliacaoSemTokenResponde401() {
        long userId = register("dora", "dora@email.com", false);
        given()
                .contentType(ContentType.JSON)
                .body("{\"gameId\":1,\"status\":\"OWNED\"}")
                .when()
                .post("/users/{userId}/library", userId)
                .then()
                .statusCode(401)
                .body("status", equalTo(401))
                .body("error", equalTo("Unauthorized"));
        given()
                .contentType(ContentType.JSON)
                .body("{\"gameId\":1,\"score\":8}")
                .when()
                .post("/users/{userId}/ratings", userId)
                .then()
                .statusCode(401)
                .body("status", equalTo(401))
                .body("error", equalTo("Unauthorized"));
    }

    @Test
    void outroUsuarioEAdminNaoAlteramBibliotecaNemAvaliacao() {
        long ownerId = register("eva", "eva@email.com", false);
        register("fabi", "fabi@email.com", false);
        String ownerToken = login("eva@email.com");
        String otherToken = login("fabi@email.com");
        String adminToken = login("admin@meeplehub.local", "admin123");
        stubGame(15, 200);

        Integer ratingId = auth(ownerToken)
                .body("{\"gameId\":15,\"score\":8,\"comment\":\"boa\"}")
                .when()
                .post("/users/{userId}/ratings", ownerId)
                .then()
                .statusCode(201)
                .extract()
                .path("id");
        auth(ownerToken)
                .body("{\"gameId\":15,\"status\":\"OWNED\"}")
                .when()
                .post("/users/{userId}/library", ownerId)
                .then()
                .statusCode(201);

        assertForbidden(auth(otherToken)
                .body("{\"gameId\":15,\"status\":\"WISHLIST\"}")
                .when()
                .post("/users/{userId}/library", ownerId));
        assertForbidden(auth(otherToken)
                .body("{\"status\":\"TRADE\"}")
                .when()
                .put("/users/{userId}/library/{gameId}", ownerId, 15));
        assertForbidden(auth(otherToken)
                .when()
                .delete("/users/{userId}/library/{gameId}", ownerId, 15));
        assertForbidden(auth(adminToken)
                .body("{\"status\":\"TRADE\"}")
                .when()
                .put("/users/{userId}/library/{gameId}", ownerId, 15));
        assertForbidden(auth(adminToken)
                .when()
                .delete("/users/{userId}/library/{gameId}", ownerId, 15));
        assertForbidden(auth(otherToken)
                .body("{\"score\":1,\"comment\":\"nao\"}")
                .when()
                .put("/ratings/{id}", ratingId));
        assertForbidden(auth(otherToken)
                .when()
                .delete("/ratings/{id}", ratingId));
        assertForbidden(auth(adminToken)
                .body("{\"score\":1,\"comment\":\"nao\"}")
                .when()
                .put("/ratings/{id}", ratingId));
        assertForbidden(auth(adminToken)
                .when()
                .delete("/ratings/{id}", ratingId));
        assertForbidden(auth(otherToken)
                .when()
                .get("/users/{userId}/library", ownerId));
        assertForbidden(auth(adminToken)
                .when()
                .get("/users/{userId}/library", ownerId));
        assertForbidden(auth(otherToken)
                .when()
                .get("/users/{userId}/library/{gameId}", ownerId, 15));
        assertForbidden(auth(adminToken)
                .when()
                .get("/users/{userId}/library/{gameId}", ownerId, 15));
        assertForbidden(auth(otherToken)
                .when()
                .get("/users/{userId}/ratings", ownerId));
        assertForbidden(auth(adminToken)
                .when()
                .get("/users/{userId}/ratings", ownerId));
        assertForbidden(auth(otherToken)
                .body("{\"gameId\":15,\"score\":3}")
                .when()
                .post("/users/{userId}/ratings", ownerId));
        assertForbidden(auth(adminToken)
                .body("{\"gameId\":16,\"status\":\"OWNED\"}")
                .when()
                .post("/users/{userId}/library", ownerId));
        assertForbidden(auth(adminToken)
                .body("{\"gameId\":15,\"score\":2}")
                .when()
                .post("/users/{userId}/ratings", ownerId));

        auth(ownerToken)
                .when()
                .get("/users/{userId}/library", ownerId)
                .then()
                .statusCode(200)
                .body("gameId", hasItem(15))
                .body("status", hasItem("OWNED"));
        auth(ownerToken)
                .when()
                .get("/users/{userId}/ratings", ownerId)
                .then()
                .statusCode(200)
                .body("id", hasItem(ratingId))
                .body("score", hasItem(8));
        auth(otherToken)
                .when()
                .get("/users/{id}", ownerId)
                .then()
                .statusCode(200)
                .body("id", equalTo((int) ownerId))
                .body("username", equalTo("eva"))
                .body("role", equalTo("USER"));
        auth(adminToken)
                .when()
                .get("/users/{id}", ownerId)
                .then()
                .statusCode(200)
                .body("id", equalTo((int) ownerId));

        auth(ownerToken)
                .when()
                .get("/users/{userId}/library/{gameId}", ownerId, 15)
                .then()
                .statusCode(200)
                .body("status", equalTo("OWNED"));
        auth(ownerToken)
                .when()
                .get("/ratings/game/{gameId}", 15)
                .then()
                .statusCode(200)
                .body("[0].id", equalTo(ratingId))
                .body("[0].score", equalTo(8))
                .body("[0].userId", equalTo((int) ownerId));
        assertEquals(1L, countLibrary(ownerId, 15));
        assertEquals(1L, countRatings(ownerId, 15));
    }

    @Test
    void incluiJogoQuandoCatalogoResponde200() {
        long userId = register("gabi", "gabi@email.com", false);
        String token = login("gabi@email.com");
        stubGame(21, 200);

        Map<String, Object> entry = auth(token)
                .body("{\"gameId\":21,\"status\":\"OWNED\"}")
                .when()
                .post("/users/{userId}/library", userId)
                .then()
                .statusCode(201)
                .body("userId", equalTo((int) userId))
                .body("gameId", equalTo(21))
                .body("status", equalTo("OWNED"))
                .body("addedAt", notNullValue())
                .extract()
                .jsonPath()
                .getMap("$");
        assertEquals(LIBRARY_FIELDS, entry.keySet());
        catalog.verify(WireMock.getRequestedFor(WireMock.urlEqualTo("/games/21"))
                .withHeader("Authorization", WireMock.matching("Bearer .+")));
    }

    @Test
    void jogoInexistenteNaoGravaBiblioteca() {
        long userId = register("helo", "helo@email.com", false);
        String token = login("helo@email.com");
        stubGame(404, 404);

        auth(token)
                .body("{\"gameId\":404,\"status\":\"OWNED\"}")
                .when()
                .post("/users/{userId}/library", userId)
                .then()
                .statusCode(404)
                .body("status", equalTo(404))
                .body("error", equalTo("Not Found"))
                .body("message", equalTo("Jogo não encontrado."));

        assertEquals(0L, countLibrary(userId, 404));
        catalog.verify(1, WireMock.getRequestedFor(WireMock.urlEqualTo("/games/404")));
    }

    @Test
    void jogoInexistenteNaoGravaAvaliacao() {
        long userId = register("iris", "iris@email.com", false);
        String token = login("iris@email.com");
        stubGame(405, 404);

        auth(token)
                .body("{\"gameId\":405,\"score\":7,\"comment\":\"x\"}")
                .when()
                .post("/users/{userId}/ratings", userId)
                .then()
                .statusCode(404)
                .body("error", equalTo("Not Found"));

        assertEquals(0L, countRatings(userId, 405));
        catalog.verify(1, WireMock.getRequestedFor(WireMock.urlEqualTo("/games/405")));
    }

    @Test
    void catalogoIndisponivelNaoGravaBiblioteca() {
        long userId = register("olga", "olga@email.com", false);
        String token = login("olga@email.com");
        stubGameFault(80);

        auth(token)
                .body("{\"gameId\":80,\"status\":\"OWNED\"}")
                .when()
                .post("/users/{userId}/library", userId)
                .then()
                .statusCode(503)
                .body("status", equalTo(503))
                .body("error", equalTo("Service Unavailable"))
                .body("message", equalTo("O serviço catalog está indisponível."));

        assertEquals(0L, countLibrary(userId, 80));
        catalog.verify(3, WireMock.getRequestedFor(WireMock.urlEqualTo("/games/80")));
    }

    @Test
    void catalogoIndisponivelNaoGravaAvaliacao() {
        long userId = register("paula", "paula@email.com", false);
        String token = login("paula@email.com");
        stubGameFault(81);

        auth(token)
                .body("{\"gameId\":81,\"score\":8,\"comment\":\"x\"}")
                .when()
                .post("/users/{userId}/ratings", userId)
                .then()
                .statusCode(503)
                .body("status", equalTo(503))
                .body("error", equalTo("Service Unavailable"))
                .body("message", equalTo("O serviço catalog está indisponível."));

        assertEquals(0L, countRatings(userId, 81));
        catalog.verify(3, WireMock.getRequestedFor(WireMock.urlEqualTo("/games/81")));
    }

    @Test
    void catalogoComErro500NaoGravaBiblioteca() {
        long userId = register("rita", "rita@email.com", false);
        String token = login("rita@email.com");
        catalog.stubFor(WireMock.get(WireMock.urlEqualTo("/games/82"))
                .willReturn(WireMock.aResponse()
                        .withStatus(500)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"status\":500,\"error\":\"Internal Server Error\",\"message\":\"falha no catalogo\"}")));

        auth(token)
                .body("{\"gameId\":82,\"status\":\"OWNED\"}")
                .when()
                .post("/users/{userId}/library", userId)
                .then()
                .statusCode(500)
                .body("status", equalTo(500))
                .body("error", equalTo("Internal Server Error"));

        assertEquals(0L, countLibrary(userId, 82));
        catalog.verify(1, WireMock.getRequestedFor(WireMock.urlEqualTo("/games/82")));
    }

    @Test
    void circuitoAbertoResponde503MesmoComCatalogoNoAr() {
        long userId = register("sara", "sara@email.com", false);
        String token = login("sara@email.com");
        stubGameFault(83);

        for (int attempt = 0; attempt < 6; attempt++) {
            auth(token)
                    .body("{\"gameId\":83,\"status\":\"OWNED\"}")
                    .when()
                    .post("/users/{userId}/library", userId)
                    .then()
                    .statusCode(503);
        }

        catalog.resetAll();
        stubGame(83, 200);
        auth(token)
                .body("{\"gameId\":83,\"status\":\"PLAYED\"}")
                .when()
                .post("/users/{userId}/library", userId)
                .then()
                .statusCode(503)
                .body("status", equalTo(503))
                .body("error", equalTo("Service Unavailable"))
                .body("message", equalTo("O serviço catalog está indisponível."));

        catalog.verify(0, WireMock.getRequestedFor(WireMock.urlEqualTo("/games/83")));
        assertEquals(0L, countLibrary(userId, 83));
    }

    @Test
    void segundoInsertDoMesmoJogoResponde409() {
        long userId = register("julia", "julia@email.com", false);
        String token = login("julia@email.com");
        stubGame(30, 200);
        auth(token)
                .body("{\"gameId\":30,\"status\":\"WISHLIST\"}")
                .when()
                .post("/users/{userId}/library", userId)
                .then()
                .statusCode(201);

        auth(token)
                .body("{\"gameId\":30,\"status\":\"OWNED\"}")
                .when()
                .post("/users/{userId}/library", userId)
                .then()
                .statusCode(409)
                .body("status", equalTo(409))
                .body("error", equalTo("Conflict"))
                .body("message", equalTo("O usuário já possui este jogo na biblioteca."));

        assertEquals(1L, countLibrary(userId, 30));
        catalog.verify(1, WireMock.getRequestedFor(WireMock.urlEqualTo("/games/30")));
    }

    @Test
    void trocaStatusERemoveDaBiblioteca() {
        long userId = register("lia", "lia@email.com", false);
        String token = login("lia@email.com");
        stubGame(31, 200);
        auth(token)
                .body("{\"gameId\":31,\"status\":\"OWNED\"}")
                .when()
                .post("/users/{userId}/library", userId)
                .then()
                .statusCode(201);

        auth(token)
                .body("{\"status\":\"PLAYED\"}")
                .when()
                .put("/users/{userId}/library/{gameId}", userId, 31)
                .then()
                .statusCode(200)
                .body("status", equalTo("PLAYED"))
                .body("gameId", equalTo(31));
        auth(token)
                .when()
                .get("/users/{userId}/library/{gameId}", userId, 31)
                .then()
                .statusCode(200)
                .body("status", equalTo("PLAYED"));
        auth(token)
                .when()
                .delete("/users/{userId}/library/{gameId}", userId, 31)
                .then()
                .statusCode(204);
        auth(token)
                .when()
                .get("/users/{userId}/library/{gameId}", userId, 31)
                .then()
                .statusCode(404)
                .body("error", equalTo("Not Found"));
        assertEquals(0L, countLibrary(userId, 31));
    }

    @Test
    void umaAvaliacaoPorParUsuarioJogo() {
        long userId = register("maria", "maria@email.com", false);
        String token = login("maria@email.com");
        stubGame(40, 200);
        Integer ratingId = auth(token)
                .body("{\"gameId\":40,\"score\":6,\"comment\":\"ok\"}")
                .when()
                .post("/users/{userId}/ratings", userId)
                .then()
                .statusCode(201)
                .extract()
                .path("id");

        auth(token)
                .body("{\"gameId\":40,\"score\":9}")
                .when()
                .post("/users/{userId}/ratings", userId)
                .then()
                .statusCode(409)
                .body("message", equalTo("O usuário já avaliou este jogo."));

        Map<String, Object> updated = auth(token)
                .body("{\"score\":9,\"comment\":\"melhor\",\"userId\":999,\"gameId\":999}")
                .when()
                .put("/ratings/{id}", ratingId)
                .then()
                .statusCode(200)
                .body("score", equalTo(9))
                .body("comment", equalTo("melhor"))
                .body("userId", equalTo((int) userId))
                .body("gameId", equalTo(40))
                .extract()
                .jsonPath()
                .getMap("$");
        assertEquals(RATING_FIELDS, updated.keySet());
        assertEquals(1L, countRatings(userId, 40));
        catalog.verify(1, WireMock.getRequestedFor(WireMock.urlEqualTo("/games/40")));
    }

    @Test
    void notaZeroENotaOnzeResponde400() {
        long userId = register("nina", "nina@email.com", false);
        String token = login("nina@email.com");
        stubGame(41, 200);

        auth(token)
                .body("{\"gameId\":41,\"score\":0}")
                .when()
                .post("/users/{userId}/ratings", userId)
                .then()
                .statusCode(400)
                .body("status", equalTo(400))
                .body("error", equalTo("Bad Request"));
        auth(token)
                .body("{\"gameId\":41,\"score\":11}")
                .when()
                .post("/users/{userId}/ratings", userId)
                .then()
                .statusCode(400)
                .body("error", equalTo("Bad Request"));
        assertEquals(0L, countRatings(userId, 41));
    }

    @Test
    void outroUsuarioAutenticadoVeAvaliacaoDoJogo() {
        long ownerId = register("olga", "olga@email.com", false);
        register("paula", "paula@email.com", false);
        String ownerToken = login("olga@email.com");
        String otherToken = login("paula@email.com");
        stubGame(50, 200);
        auth(ownerToken)
                .body("{\"gameId\":50,\"score\":10,\"comment\":\"obra\"}")
                .when()
                .post("/users/{userId}/ratings", ownerId)
                .then()
                .statusCode(201);

        Map<String, Object> seen = auth(otherToken)
                .when()
                .get("/ratings/game/{gameId}", 50)
                .then()
                .statusCode(200)
                .extract()
                .jsonPath()
                .getMap("[0]");
        assertEquals(RATING_FIELDS, seen.keySet());
        assertEquals(10, seen.get("score"));
        assertEquals((int) ownerId, seen.get("userId"));
        assertEquals(50, seen.get("gameId"));
        assertFalse(seen.containsKey("title"));
        assertFalse(seen.containsKey("publisher"));
    }

    @Test
    void getUsuarioNaoTrazSenhaNemHash() {
        long userId = register("rita", "rita@email.com", false);
        String body = auth(login("rita@email.com"))
                .when()
                .get("/users/{id}", userId)
                .then()
                .statusCode(200)
                .extract()
                .asString();
        assertFalse(body.contains("password"));
        assertFalse(body.contains("senha1234"));
        assertFalse(body.contains("$2a$"));
        assertFalse(body.contains("$2b$"));
    }

    @Test
    void entradaInexistenteNaBibliotecaResponde404() {
        long userId = register("sara", "sara@email.com", false);
        auth(login("sara@email.com"))
                .when()
                .get("/users/{userId}/library/{gameId}", userId, 77)
                .then()
                .statusCode(404)
                .body("status", equalTo(404))
                .body("error", equalTo("Not Found"));
    }

    @Test
    void statusInvalidoResponde400() {
        long userId = register("tina", "tina@email.com", false);
        auth(login("tina@email.com"))
                .body("{\"gameId\":1,\"status\":\"EMPRESTADO\"}")
                .when()
                .post("/users/{userId}/library", userId)
                .then()
                .statusCode(400)
                .body("error", equalTo("Bad Request"));
        assertEquals(0L, countLibrary(userId, 1));
    }

    @Test
    void tokenInvalidoOuExpiradoResponde401() {
        long userId = register("uma", "uma@email.com", false);
        given()
                .when()
                .get("/users/{id}", userId)
                .then()
                .statusCode(401)
                .body("status", equalTo(401))
                .body("error", equalTo("Unauthorized"));
        given()
                .header("Authorization", "Bearer token-invalido")
                .when()
                .get("/users/{id}", userId)
                .then()
                .statusCode(401)
                .body("status", equalTo(401))
                .body("error", equalTo("Unauthorized"));

        String subject = Long.toString(userId);
        String expired = Jwt.issuer("https://meeplehub")
                .subject(subject)
                .upn(subject)
                .groups("USER")
                .expiresAt(Instant.now().minusSeconds(600))
                .sign(PRIVATE_KEY);
        given()
                .header("Authorization", "Bearer " + expired)
                .when()
                .get("/users/{id}", userId)
                .then()
                .statusCode(401)
                .body("status", equalTo(401))
                .body("error", equalTo("Unauthorized"));
    }

    @Test
    void conflitoDeUsernameOuEmailResponde409() {
        register("vera", "vera@email.com", false);
        given()
                .contentType(ContentType.JSON)
                .body(userBody("vera", "outra@email.com", false))
                .when()
                .post("/users")
                .then()
                .statusCode(409)
                .body("error", equalTo("Conflict"));
        given()
                .contentType(ContentType.JSON)
                .body(userBody("outra", "vera@email.com", false))
                .when()
                .post("/users")
                .then()
                .statusCode(409)
                .body("error", equalTo("Conflict"));
    }

    @Test
    void healthLiveUpECatalogoDeTesteDown() {
        given()
                .when()
                .get("/q/health/live")
                .then()
                .statusCode(200)
                .body("status", equalTo("UP"))
                .body("checks.find { it.name == 'collection-service' }.status", equalTo("UP"));
        given()
                .when()
                .get("/q/health/ready")
                .then()
                .statusCode(503)
                .body("status", equalTo("DOWN"))
                .body("checks.find { it.name == 'Database connections health check' }.status", equalTo("UP"))
                .body("checks.find { it.name == 'catalog' }.status", equalTo("DOWN"));
    }

    @Test
    void metricasDeEscritaEChamadaAoCatalogo() {
        double operationsBefore = count("meeplehub.operations", "operation", null);
        double successBefore = count("meeplehub.downstream.calls", "outcome", "success");
        double notFoundBefore = count("meeplehub.downstream.calls", "outcome", "not_found");

        long userId = register("nara", "nara@email.com", false);
        String token = login("nara@email.com");
        stubGame(77, 200);
        auth(token)
                .body("{\"gameId\":77,\"status\":\"OWNED\"}")
                .when()
                .post("/users/{userId}/library", userId)
                .then()
                .statusCode(201);
        stubGame(78, 404);
        auth(token)
                .body("{\"gameId\":78,\"status\":\"OWNED\"}")
                .when()
                .post("/users/{userId}/library", userId)
                .then()
                .statusCode(404);

        assertTrue(count("meeplehub.operations", "operation", null) > operationsBefore);
        assertTrue(count("meeplehub.downstream.calls", "outcome", "success") > successBefore);
        assertTrue(count("meeplehub.downstream.calls", "outcome", "not_found") > notFoundBefore);

        String metrics = given()
                .when()
                .get("/q/metrics")
                .then()
                .statusCode(200)
                .extract()
                .asString();
        assertTrue(metrics.contains("http_server_requests"));
        assertTrue(metrics.contains("meeplehub_operations"));
        assertTrue(metrics.contains("meeplehub_downstream_calls"));
        assertTrue(metrics.contains("outcome=\"success\""));
        assertTrue(metrics.contains("outcome=\"not_found\""));
    }

    private double count(String name, String tag, String value) {
        var search = registry.find(name);
        if (value != null) {
            search = search.tag(tag, value);
        }
        return search.counters().stream().mapToDouble(Counter::count).sum();
    }

    private long register(String username, String email, boolean sendAdminRole) {
        Integer id = given()
                .contentType(ContentType.JSON)
                .body(userBody(username, email, sendAdminRole))
                .when()
                .post("/users")
                .then()
                .statusCode(201)
                .body("role", equalTo("USER"))
                .body("password", equalTo(null))
                .extract()
                .path("id");
        return id.longValue();
    }

    private String login(String email) {
        return login(email, "senha1234");
    }

    private String login(String email, String password) {
        return given()
                .contentType(ContentType.JSON)
                .body(loginBody(email, password))
                .when()
                .post("/auth/login")
                .then()
                .statusCode(200)
                .extract()
                .path("token");
    }

    private io.restassured.specification.RequestSpecification auth(String token) {
        return given().header("Authorization", "Bearer " + token).contentType(ContentType.JSON);
    }

    private void assertForbidden(io.restassured.response.Response response) {
        response.then()
                .statusCode(403)
                .body("status", equalTo(403))
                .body("error", equalTo("Forbidden"));
    }

    private void stubGameFault(long gameId) {
        catalog.stubFor(WireMock.get(WireMock.urlEqualTo("/games/" + gameId))
                .willReturn(WireMock.aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)));
    }

    private void stubGame(long gameId, int status) {
        String body = status == 200
                ? "{\"id\":" + gameId + ",\"title\":\"Catan\",\"publisher\":\"Kosmos\"}"
                : "{\"status\":404,\"error\":\"Not Found\",\"message\":\"Jogo não encontrado.\"}";
        catalog.stubFor(WireMock.get(WireMock.urlEqualTo("/games/" + gameId))
                .willReturn(WireMock.aResponse()
                        .withStatus(status)
                        .withHeader("Content-Type", "application/json")
                        .withBody(body)));
    }

    private long countLibrary(long userId, long gameId) {
        return QuarkusTransaction.requiringNew()
                .call(() -> LibraryEntry.count("userId = ?1 and gameId = ?2", userId, gameId));
    }

    private long countRatings(long userId, long gameId) {
        return QuarkusTransaction.requiringNew()
                .call(() -> Rating.count("userId = ?1 and gameId = ?2", userId, gameId));
    }

    private String userBody(String username, String email, boolean sendAdminRole) {
        String role = sendAdminRole ? ",\"role\":\"ADMIN\"" : "";
        return "{\"username\":\"" + username + "\",\"email\":\"" + email + "\",\"password\":\"senha1234\"" + role + "}";
    }

    private static PrivateKey loadPrivateKey() {
        try {
            String pem = Files.readString(privateKeyPath());
            String body = pem.replace("-----BEGIN PRIVATE KEY-----", "")
                    .replace("-----END PRIVATE KEY-----", "")
                    .replaceAll("\\s", "");
            return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(body)));
        } catch (Exception exception) {
            throw new IllegalStateException("Não foi possível ler security/privateKey.pem", exception);
        }
    }

    private static Path privateKeyPath() {
        Path dir = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        for (int i = 0; i < 5 && dir != null; i++) {
            Path candidate = dir.resolve("security").resolve("privateKey.pem");
            if (Files.isRegularFile(candidate)) {
                return candidate;
            }
            dir = dir.getParent();
        }
        throw new IllegalStateException("security/privateKey.pem não encontrado");
    }

    private String loginBody(String email, String password) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
    }
}
