package dev.ifrs.meeplehub.session;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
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
import io.restassured.response.Response;
import io.smallrye.faulttolerance.api.CircuitBreakerMaintenance;
import io.smallrye.jwt.build.Jwt;

import jakarta.inject.Inject;

import dev.ifrs.meeplehub.session.entity.GameSession;
import dev.ifrs.meeplehub.session.entity.SessionPlayer;

@QuarkusTest
@QuarkusTestResource(DownstreamWireMockResource.class)
class SessionResourceTest {

    private static final String PAST = "2024-03-15T18:00:00Z";
    private static final String FUTURE = "2099-01-01T00:00:00Z";
    private static final String MUST_OWN = "O usuário precisa possuir o jogo na biblioteca com status OWNED ou PLAYED.";
    private static final Set<String> SESSION_FIELDS = Set.of("id", "gameId", "ownerId", "playedAt", "duration",
            "location", "notes", "players");
    private static final Set<String> PLAYER_FIELDS = Set.of("id", "userId", "score", "position", "winner");
    private static final Set<String> STAT_FIELDS = Set.of("sessions", "distinctGames", "wins", "losses", "winRate",
            "mostPlayedGameId", "averageDurationMinutes");
    private static final PrivateKey PRIVATE_KEY = loadPrivateKey();

    WireMockServer downstream;

    @Inject
    CircuitBreakerMaintenance circuitBreakers;

    @Inject
    MeterRegistry registry;

    @BeforeEach
    void clean() {
        circuitBreakers.resetAll();
        downstream.resetAll();
        QuarkusTransaction.requiringNew().run(() -> {
            SessionPlayer.deleteAll();
            GameSession.deleteAll();
        });
    }

    @Test
    void caminhoFelizComStatusOwned() {
        stubGame(10, 200);
        stubLibrary(1, "[" + libraryEntry(1, 10, "OWNED") + "]");
        stubUser(1, 200);
        stubUser(2, 200);
        stubUser(3, 200);
        String owner = token(1);
        String other = token(2);

        String createdBody = auth(owner)
                .body(sessionBody(10, PAST, 90, player(1, 10, 1, true) + "," + player(2, 4, 2, false)))
                .when()
                .post("/sessions")
                .then()
                .statusCode(201)
                .body("gameId", equalTo(10))
                .body("ownerId", equalTo(1))
                .body("duration", equalTo(90))
                .body("location", equalTo("Sala"))
                .body("notes", equalTo("notas"))
                .body("players.size()", equalTo(2))
                .extract()
                .asString();
        assertFalse(createdBody.contains("Catan"));
        assertFalse(createdBody.contains("Kosmos"));
        assertFalse(createdBody.contains("email"));
        assertFalse(createdBody.contains("OWNED"));
        assertFalse(createdBody.contains("username"));

        int sessionId = auth(owner)
                .when()
                .get("/sessions/{id}", jsonId(createdBody))
                .then()
                .statusCode(200)
                .body("ownerId", equalTo(1))
                .body("gameId", equalTo(10))
                .extract()
                .path("id");
        Map<String, Object> session = auth(other)
                .when()
                .get("/sessions/{id}", sessionId)
                .then()
                .statusCode(200)
                .extract()
                .jsonPath()
                .getMap("$");
        assertEquals(SESSION_FIELDS, session.keySet());
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> players = (List<Map<String, Object>>) session.get("players");
        assertEquals(PLAYER_FIELDS, players.get(0).keySet());
        assertEquals(1, ((Number) players.get(0).get("userId")).intValue());
        int secondPlayerId = ((Number) players.get(1).get("id")).intValue();
        assertEquals(2, ((Number) players.get(1).get("userId")).intValue());

        auth(owner)
                .body("{\"playedAt\":\"" + PAST + "\",\"duration\":40,\"location\":\"Clube\",\"notes\":\"revisado\","
                        + "\"gameId\":77,\"ownerId\":88}")
                .when()
                .put("/sessions/{id}", sessionId)
                .then()
                .statusCode(200)
                .body("gameId", equalTo(10))
                .body("ownerId", equalTo(1))
                .body("duration", equalTo(40))
                .body("location", equalTo("Clube"))
                .body("notes", equalTo("revisado"));

        Map<String, Object> updatedPlayer = auth(owner)
                .body("{\"userId\":999,\"score\":8,\"position\":1,\"winner\":true}")
                .when()
                .put("/sessions/{sessionId}/players/{playerId}", sessionId, secondPlayerId)
                .then()
                .statusCode(200)
                .extract()
                .jsonPath()
                .getMap("$");
        assertEquals(PLAYER_FIELDS, updatedPlayer.keySet());
        assertEquals(secondPlayerId, ((Number) updatedPlayer.get("id")).intValue());
        assertEquals(2, ((Number) updatedPlayer.get("userId")).intValue());
        assertEquals(8, ((Number) updatedPlayer.get("score")).intValue());
        assertEquals(true, updatedPlayer.get("winner"));

        auth(owner)
                .body("{\"score\":1,\"position\":1,\"winner\":false}")
                .when()
                .put("/sessions/{sessionId}/players/{playerId}", sessionId, 999999)
                .then()
                .statusCode(404)
                .body("error", equalTo("Not Found"))
                .body("message", equalTo("Participante não encontrado."));

        auth(owner)
                .body(player(3, null, null, false))
                .when()
                .post("/sessions/{sessionId}/players", sessionId)
                .then()
                .statusCode(201)
                .body("userId", equalTo(3))
                .body("winner", equalTo(false));
        auth(owner)
                .body(player(3, 1, 1, false))
                .when()
                .post("/sessions/{sessionId}/players", sessionId)
                .then()
                .statusCode(409)
                .body("error", equalTo("Conflict"))
                .body("message", equalTo("Participante repetido na mesma partida."));

        auth(owner)
                .when()
                .get("/sessions/{sessionId}/players", sessionId)
                .then()
                .statusCode(200)
                .body("size()", equalTo(3));
        auth(other)
                .when()
                .get("/sessions/{sessionId}/players", sessionId)
                .then()
                .statusCode(200)
                .body("size()", equalTo(3));
        auth(other)
                .when()
                .get("/games/{gameId}/sessions", 10)
                .then()
                .statusCode(200)
                .body("id", hasItem(sessionId))
                .body("find { it.id == " + sessionId + " }.ownerId", equalTo(1));
        auth(owner)
                .when()
                .get("/users/{userId}/sessions", 1)
                .then()
                .statusCode(200)
                .body("id", hasItem(sessionId));
        auth(other)
                .when()
                .get("/users/{userId}/sessions", 2)
                .then()
                .statusCode(200)
                .body("size()", equalTo(0));
        assertError(auth(owner).when().get("/users/{userId}/sessions", 2), 403, "Forbidden");

        Map<String, Object> stats = auth(owner)
                .when()
                .get("/users/{userId}/statistics", 1)
                .then()
                .statusCode(200)
                .extract()
                .jsonPath()
                .getMap("$");
        assertEquals(STAT_FIELDS, stats.keySet());
        assertEquals(1, ((Number) stats.get("sessions")).intValue());
        assertEquals(1, ((Number) stats.get("wins")).intValue());
        assertDecimal(stats.get("winRate"), "1");
        assertEquals(10, ((Number) stats.get("mostPlayedGameId")).intValue());
        assertDecimal(stats.get("averageDurationMinutes"), "40");

        downstream.verify(WireMock.getRequestedFor(WireMock.urlEqualTo("/games/10"))
                .withHeader("Authorization", WireMock.matching("Bearer .+")));
        downstream.verify(WireMock.getRequestedFor(WireMock.urlEqualTo("/users/1/library"))
                .withHeader("Authorization", WireMock.matching("Bearer .+")));
        downstream.verify(WireMock.getRequestedFor(WireMock.urlEqualTo("/users/2"))
                .withHeader("Authorization", WireMock.matching("Bearer .+")));

        auth(owner)
                .when()
                .delete("/sessions/{id}", sessionId)
                .then()
                .statusCode(204);
        auth(owner)
                .when()
                .get("/sessions/{id}", sessionId)
                .then()
                .statusCode(404)
                .body("message", equalTo("Partida não encontrada."));
        assertEquals(0L, countSessions());
        assertEquals(0L, countPlayers());
    }

    @Test
    void semTokenResponde401() {
        given()
                .contentType(ContentType.JSON)
                .body(sessionBody(10, PAST, 30, player(1, null, null, true)))
                .when()
                .post("/sessions")
                .then()
                .statusCode(401)
                .body("status", equalTo(401))
                .body("error", equalTo("Unauthorized"));
        given()
                .when()
                .get("/sessions/{id}", 1)
                .then()
                .statusCode(401)
                .body("status", equalTo(401))
                .body("error", equalTo("Unauthorized"));
        assertEquals(0L, countSessions());
    }

    @Test
    void tokenInvalidoOuExpiradoResponde401() {
        given()
                .header("Authorization", "Bearer token-invalido")
                .when()
                .get("/sessions/{id}", 1)
                .then()
                .statusCode(401)
                .body("status", equalTo(401))
                .body("error", equalTo("Unauthorized"));

        String expired = Jwt.issuer("https://meeplehub")
                .subject("1")
                .upn("1")
                .groups("USER")
                .expiresAt(Instant.now().minusSeconds(600))
                .sign(PRIVATE_KEY);
        given()
                .header("Authorization", "Bearer " + expired)
                .when()
                .get("/sessions/{id}", 1)
                .then()
                .statusCode(401)
                .body("status", equalTo(401))
                .body("error", equalTo("Unauthorized"));
        assertEquals(0L, countSessions());
    }

    @Test
    void collectionResponde401ENaoGravaPartida() {
        stubGame(10, 200);
        downstream.stubFor(WireMock.get(WireMock.urlEqualTo("/users/1/library"))
                .withHeader("Authorization", WireMock.matching("Bearer .+"))
                .willReturn(WireMock.aResponse()
                        .withStatus(401)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"status\":401,\"error\":\"Unauthorized\",\"message\":\"Não autenticado.\"}")));

        auth(token(1))
                .body(sessionBody(10, PAST, 30, player(2, null, null, true)))
                .when()
                .post("/sessions")
                .then()
                .statusCode(401)
                .body("status", equalTo(401))
                .body("error", equalTo("Unauthorized"));

        assertEquals(0L, countSessions());
        assertEquals(0L, countPlayers());
        downstream.verify(WireMock.getRequestedFor(WireMock.urlEqualTo("/users/1/library"))
                .withHeader("Authorization", WireMock.matching("Bearer .+")));
    }

    @Test
    void donoErradoNaoAtualizaNemRemove() {
        prepare(1, 10, "OWNED", 2);
        int sessionId = createSession(token(1), 10, 30, player(2, 1, 1, false));
        String intruder = token(8);
        String admin = token(9, "ADMIN");
        String body = "{\"playedAt\":\"" + PAST + "\",\"duration\":15,\"location\":\"x\",\"notes\":\"y\"}";

        assertError(auth(intruder).body(body).when().put("/sessions/{id}", sessionId), 403, "Forbidden");
        assertError(auth(admin).body(body).when().put("/sessions/{id}", sessionId), 403, "Forbidden");
        assertError(auth(intruder).when().delete("/sessions/{id}", sessionId), 403, "Forbidden");
        assertError(auth(admin).when().delete("/sessions/{id}", sessionId), 403, "Forbidden");

        int playerId = auth(token(1))
                .when()
                .get("/sessions/{id}", sessionId)
                .then()
                .statusCode(200)
                .extract()
                .path("players[0].id");
        String playerBody = "{\"score\":0,\"position\":1,\"winner\":true}";
        assertError(auth(intruder).body(player(8, 0, 1, true)).when().post("/sessions/{sessionId}/players", sessionId),
                403, "Forbidden");
        assertError(auth(admin).body(player(9, 0, 1, true)).when().post("/sessions/{sessionId}/players", sessionId),
                403, "Forbidden");
        assertError(auth(intruder).body(playerBody).when().put("/sessions/{sessionId}/players/{playerId}", sessionId,
                playerId), 403, "Forbidden");
        assertError(auth(admin).body(playerBody).when().put("/sessions/{sessionId}/players/{playerId}", sessionId,
                playerId), 403, "Forbidden");
        assertError(auth(intruder).when().get("/users/{userId}/sessions", 1), 403, "Forbidden");
        assertError(auth(admin).when().get("/users/{userId}/sessions", 1), 403, "Forbidden");
        assertError(auth(admin).when().get("/users/{userId}/statistics", 1), 403, "Forbidden");

        auth(token(1))
                .when()
                .get("/sessions/{id}", sessionId)
                .then()
                .statusCode(200)
                .body("duration", equalTo(30))
                .body("ownerId", equalTo(1))
                .body("notes", equalTo("notas"))
                .body("players.size()", equalTo(1))
                .body("players[0].score", equalTo(1))
                .body("players[0].winner", equalTo(false));
        assertEquals(1L, countSessions());
        assertEquals(1L, countPlayers());
    }

    @Test
    void jogoInexistenteNaoGrava() {
        stubGame(404, 404);
        stubLibrary(1, "[]");
        stubUser(2, 200);

        auth(token(1))
                .body(sessionBody(404, PAST, 30, player(2, null, null, true)))
                .when()
                .post("/sessions")
                .then()
                .statusCode(404)
                .body("status", equalTo(404))
                .body("error", equalTo("Not Found"))
                .body("message", equalTo("Jogo não encontrado."));

        assertEquals(0L, countSessions());
        assertEquals(0L, countPlayers());
        downstream.verify(1, WireMock.getRequestedFor(WireMock.urlEqualTo("/games/404")));
        downstream.verify(0, WireMock.getRequestedFor(WireMock.urlEqualTo("/users/1/library")));
    }

    @Test
    void catalogoIndisponivelNaoGravaPartida() {
        stubGameFault(80);
        stubLibrary(1, "[" + libraryEntry(1, 80, "OWNED") + "]");
        stubUser(2, 200);

        auth(token(1))
                .body(sessionBody(80, PAST, 30, player(2, null, null, true)))
                .when()
                .post("/sessions")
                .then()
                .statusCode(503)
                .body("status", equalTo(503))
                .body("error", equalTo("Service Unavailable"))
                .body("message", equalTo("O serviço catalog está indisponível."));

        assertEquals(0L, countSessions());
        assertEquals(0L, countPlayers());
        downstream.verify(3, WireMock.getRequestedFor(WireMock.urlEqualTo("/games/80")));
        downstream.verify(0, WireMock.getRequestedFor(WireMock.urlEqualTo("/users/1/library")));
    }

    @Test
    void collectionIndisponivelNaoGravaPartida() {
        stubGame(10, 200);
        stubFault("/users/1/library");

        auth(token(1))
                .body(sessionBody(10, PAST, 30, player(2, null, null, true)))
                .when()
                .post("/sessions")
                .then()
                .statusCode(503)
                .body("status", equalTo(503))
                .body("error", equalTo("Service Unavailable"))
                .body("message", equalTo("O serviço collection está indisponível."));

        assertEquals(0L, countSessions());
        assertEquals(0L, countPlayers());
        downstream.verify(3, WireMock.getRequestedFor(WireMock.urlEqualTo("/users/1/library")));
        downstream.verify(0, WireMock.getRequestedFor(WireMock.urlEqualTo("/users/2")));
    }

    @Test
    void usuarioIndisponivelNaoGravaPartida() {
        stubGame(10, 200);
        stubLibrary(1, "[" + libraryEntry(1, 10, "OWNED") + "]");
        stubFault("/users/2");

        auth(token(1))
                .body(sessionBody(10, PAST, 30, player(2, null, null, true)))
                .when()
                .post("/sessions")
                .then()
                .statusCode(503)
                .body("status", equalTo(503))
                .body("error", equalTo("Service Unavailable"))
                .body("message", equalTo("O serviço collection está indisponível."));

        assertEquals(0L, countSessions());
        assertEquals(0L, countPlayers());
        downstream.verify(3, WireMock.getRequestedFor(WireMock.urlEqualTo("/users/2")));
    }

    @Test
    void catalogoComErro500NaoTrataComoJogoInexistente() {
        downstream.stubFor(WireMock.get(WireMock.urlEqualTo("/games/82"))
                .withHeader("Authorization", WireMock.matching("Bearer .+"))
                .willReturn(WireMock.aResponse()
                        .withStatus(500)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"status\":500,\"error\":\"Internal Server Error\",\"message\":\"falha no catalogo\"}")));
        stubLibrary(1, "[" + libraryEntry(1, 82, "OWNED") + "]");
        stubUser(2, 200);

        auth(token(1))
                .body(sessionBody(82, PAST, 30, player(2, null, null, true)))
                .when()
                .post("/sessions")
                .then()
                .statusCode(500)
                .body("status", equalTo(500))
                .body("error", equalTo("Internal Server Error"));

        assertEquals(0L, countSessions());
        assertEquals(0L, countPlayers());
        downstream.verify(1, WireMock.getRequestedFor(WireMock.urlEqualTo("/games/82")));
        downstream.verify(0, WireMock.getRequestedFor(WireMock.urlEqualTo("/users/1/library")));
    }

    @Test
    void circuitoAbertoResponde503MesmoComCatalogoNoAr() {
        stubGameFault(83);

        for (int attempt = 0; attempt < 6; attempt++) {
            auth(token(1))
                    .body(sessionBody(83, PAST, 30, player(2, null, null, true)))
                    .when()
                    .post("/sessions")
                    .then()
                    .statusCode(503);
        }

        downstream.resetAll();
        stubGame(83, 200);
        stubLibrary(1, "[" + libraryEntry(1, 83, "OWNED") + "]");
        stubUser(2, 200);
        auth(token(1))
                .body(sessionBody(83, PAST, 30, player(2, null, null, true)))
                .when()
                .post("/sessions")
                .then()
                .statusCode(503)
                .body("status", equalTo(503))
                .body("error", equalTo("Service Unavailable"))
                .body("message", equalTo("O serviço catalog está indisponível."));

        downstream.verify(0, WireMock.getRequestedFor(WireMock.urlEqualTo("/games/83")));
        assertEquals(0L, countSessions());
        assertEquals(0L, countPlayers());
    }

    @Test
    void bibliotecaVaziaNaoGrava() {
        stubGame(10, 200);
        stubLibrary(1, "[]");
        stubUser(2, 200);

        auth(token(1))
                .body(sessionBody(10, PAST, 30, player(2, null, null, true)))
                .when()
                .post("/sessions")
                .then()
                .statusCode(409)
                .body("status", equalTo(409))
                .body("error", equalTo("Conflict"))
                .body("message", equalTo(MUST_OWN));

        assertEquals(0L, countSessions());
        assertEquals(0L, countPlayers());
    }

    @Test
    void statusWishlistNaoGrava() {
        rejectLibraryStatus("WISHLIST");
    }

    @Test
    void statusTradeNaoGrava() {
        rejectLibraryStatus("TRADE");
    }

    @Test
    void statusOwnedAceito() {
        prepare(1, 11, "OWNED", 2);
        int sessionId = createSession(token(1), 11, 25, player(2, 3, 1, true));
        auth(token(1))
                .when()
                .get("/sessions/{id}", sessionId)
                .then()
                .statusCode(200)
                .body("gameId", equalTo(11))
                .body("ownerId", equalTo(1))
                .body("players.size()", equalTo(1))
                .body("players[0].userId", equalTo(2));
        String body = auth(token(1)).when().get("/sessions/{id}", sessionId).then().extract().asString();
        assertFalse(body.contains("OWNED"));
        assertFalse(body.contains("Catan"));
        assertEquals(1L, countSessions());
    }

    @Test
    void statusPlayedAceito() {
        prepare(1, 12, "PLAYED", 4);
        createSession(token(1), 12, 25, player(4, null, null, false));
        assertEquals(1L, countSessions());
        assertEquals(1L, countPlayers());
    }

    @Test
    void participanteDuplicadoNaoGrava() {
        stubGame(10, 200);
        stubLibrary(1, "[" + libraryEntry(1, 10, "OWNED") + "]");

        auth(token(1))
                .body(sessionBody(10, PAST, 30, player(2, 1, 1, true) + "," + player(2, 0, 2, false)))
                .when()
                .post("/sessions")
                .then()
                .statusCode(409)
                .body("status", equalTo(409))
                .body("error", equalTo("Conflict"))
                .body("message", equalTo("Participante repetido na mesma partida."));

        assertEquals(0L, countSessions());
        assertEquals(0L, countPlayers());
        downstream.verify(0, WireMock.getRequestedFor(WireMock.urlEqualTo("/games/10")));
    }

    @Test
    void participanteInexistenteNaoGrava() {
        stubGame(10, 200);
        stubLibrary(1, "[" + libraryEntry(1, 10, "OWNED") + "]");
        stubUser(2, 200);
        stubUser(3, 404);

        auth(token(1))
                .body(sessionBody(10, PAST, 30, player(2, null, null, false) + "," + player(3, null, null, true)))
                .when()
                .post("/sessions")
                .then()
                .statusCode(404)
                .body("status", equalTo(404))
                .body("error", equalTo("Not Found"))
                .body("message", equalTo("Usuário não encontrado."));

        assertEquals(0L, countSessions());
        assertEquals(0L, countPlayers());
        downstream.verify(1, WireMock.getRequestedFor(WireMock.urlEqualTo("/users/3")));
    }

    @Test
    void dataFuturaResponde400() {
        auth(token(1))
                .body(sessionBody(10, FUTURE, 30, player(2, null, null, true)))
                .when()
                .post("/sessions")
                .then()
                .statusCode(400)
                .body("status", equalTo(400))
                .body("error", equalTo("Bad Request"))
                .body("message", equalTo("A data da partida não pode estar no futuro."));
        assertEquals(0L, countSessions());
        downstream.verify(0, WireMock.anyRequestedFor(WireMock.anyUrl()));
    }

    @Test
    void duracaoNegativaResponde400() {
        auth(token(1))
                .body(sessionBody(10, PAST, -1, player(2, null, null, true)))
                .when()
                .post("/sessions")
                .then()
                .statusCode(400)
                .body("status", equalTo(400))
                .body("error", equalTo("Bad Request"))
                .body("message", not(equalTo(null)));
        assertEquals(0L, countSessions());
        downstream.verify(0, WireMock.anyRequestedFor(WireMock.anyUrl()));
    }

    @Test
    void listaDeJogadoresVaziaResponde400() {
        auth(token(1))
                .body(sessionBody(10, PAST, 30, ""))
                .when()
                .post("/sessions")
                .then()
                .statusCode(400)
                .body("status", equalTo(400))
                .body("error", equalTo("Bad Request"));
        assertEquals(0L, countSessions());
        downstream.verify(0, WireMock.anyRequestedFor(WireMock.anyUrl()));
    }

    @Test
    void estatisticasComVitoriaDerrotaEEmpateNoJogoMaisJogado() {
        stubGame(10, 200);
        stubGame(3, 200);
        stubLibrary(1, "[" + libraryEntry(1, 10, "OWNED") + "," + libraryEntry(1, 3, "PLAYED") + "]");
        stubUser(2, 200);

        createSession(token(1), 10, 100, player(2, 5, 1, true));
        createSession(token(1), 10, 50, player(2, 1, 2, false));
        int tied = createSession(token(1), 3, 30, player(2, 9, 1, true));
        createSession(token(1), 3, 20, player(2, 0, 2, false));

        auth(token(2))
                .when()
                .get("/sessions/{id}", tied)
                .then()
                .statusCode(200)
                .body("gameId", equalTo(3))
                .body("ownerId", equalTo(1));
        auth(token(2))
                .when()
                .get("/users/{userId}/sessions", 2)
                .then()
                .statusCode(200)
                .body("size()", equalTo(0));
        auth(token(1))
                .when()
                .get("/users/{userId}/sessions", 1)
                .then()
                .statusCode(200)
                .body("size()", equalTo(4));
        assertError(auth(token(1)).when().get("/users/{userId}/statistics", 2), 403, "Forbidden");

        Map<String, Object> stats = auth(token(2))
                .when()
                .get("/users/{userId}/statistics", 2)
                .then()
                .statusCode(200)
                .extract()
                .jsonPath()
                .getMap("$");
        assertEquals(STAT_FIELDS, stats.keySet());
        assertEquals(4, ((Number) stats.get("sessions")).intValue());
        assertEquals(2, ((Number) stats.get("distinctGames")).intValue());
        assertEquals(2, ((Number) stats.get("wins")).intValue());
        assertEquals(2, ((Number) stats.get("losses")).intValue());
        assertDecimal(stats.get("winRate"), "0.5");
        assertEquals(3, ((Number) stats.get("mostPlayedGameId")).intValue());
        assertDecimal(stats.get("averageDurationMinutes"), "50");

        Map<String, Object> ownerStats = auth(token(1))
                .when()
                .get("/users/{userId}/statistics", 1)
                .then()
                .statusCode(200)
                .extract()
                .jsonPath()
                .getMap("$");
        assertEquals(0, ((Number) ownerStats.get("sessions")).intValue());
        assertNull(ownerStats.get("mostPlayedGameId"));
    }

    @Test
    void usuarioSemPartidas() {
        Map<String, Object> stats = auth(token(50))
                .when()
                .get("/users/{userId}/statistics", 50)
                .then()
                .statusCode(200)
                .extract()
                .jsonPath()
                .getMap("$");
        assertEquals(STAT_FIELDS, stats.keySet());
        assertEquals(0, ((Number) stats.get("sessions")).intValue());
        assertEquals(0, ((Number) stats.get("distinctGames")).intValue());
        assertEquals(0, ((Number) stats.get("wins")).intValue());
        assertEquals(0, ((Number) stats.get("losses")).intValue());
        assertDecimal(stats.get("winRate"), "0");
        assertNull(stats.get("mostPlayedGameId"));
        assertDecimal(stats.get("averageDurationMinutes"), "0");
        downstream.verify(0, WireMock.anyRequestedFor(WireMock.anyUrl()));
    }

    @Test
    void responsavelForaDaListaDeJogadores() {
        prepare(1, 15, "OWNED", 2, 3);
        String body = auth(token(1))
                .body(sessionBody(15, PAST, 45, player(2, 7, 1, true) + "," + player(3, 2, 2, false)))
                .when()
                .post("/sessions")
                .then()
                .statusCode(201)
                .body("ownerId", equalTo(1))
                .body("players.size()", equalTo(2))
                .body("players.userId", not(hasItem(1)))
                .extract()
                .asString();
        assertFalse(body.contains("email"));
        assertFalse(body.contains("Catan"));
        auth(token(1))
                .when()
                .get("/users/{userId}/sessions", 1)
                .then()
                .statusCode(200)
                .body("size()", equalTo(1))
                .body("[0].ownerId", equalTo(1));
        Map<String, Object> stats = auth(token(1))
                .when()
                .get("/users/{userId}/statistics", 1)
                .then()
                .statusCode(200)
                .extract()
                .jsonPath()
                .getMap("$");
        assertEquals(0, ((Number) stats.get("sessions")).intValue());
        assertNull(stats.get("mostPlayedGameId"));
        assertEquals(1L, countSessions());
    }

    @Test
    void partidaInexistenteResponde404() {
        auth(token(1))
                .when()
                .get("/sessions/{id}", 999999)
                .then()
                .statusCode(404)
                .body("error", equalTo("Not Found"));
        auth(token(1))
                .body("{\"playedAt\":\"" + PAST + "\",\"duration\":10,\"location\":\"a\",\"notes\":\"b\"}")
                .when()
                .put("/sessions/{id}", 999999)
                .then()
                .statusCode(404)
                .body("message", equalTo("Partida não encontrada."));
        auth(token(1))
                .when()
                .delete("/sessions/{id}", 999999)
                .then()
                .statusCode(404);
        auth(token(1))
                .when()
                .get("/sessions/{sessionId}/players", 999999)
                .then()
                .statusCode(404)
                .body("message", equalTo("Partida não encontrada."));
    }

    @Test
    void healthLiveUpDependenciasDownEMetricas() {
        given()
                .when()
                .get("/q/health/live")
                .then()
                .statusCode(200)
                .body("status", equalTo("UP"))
                .body("checks.find { it.name == 'session-service' }.status", equalTo("UP"));
        given()
                .when()
                .get("/q/health/ready")
                .then()
                .statusCode(503)
                .body("checks.find { it.name == 'catalog' }.status", equalTo("DOWN"))
                .body("checks.find { it.name == 'collection' }.status", equalTo("DOWN"))
                .body("checks.find { it.name == 'Database connections health check' }.status", equalTo("UP"));

        double before = registry.find("meeplehub.operations").counters().stream().mapToDouble(Counter::count).sum();
        prepare(1, 10, "OWNED", 2);
        createSession(token(1), 10, 30, player(2, null, null, true));
        assertTrue(registry.find("meeplehub.operations").counters().stream().mapToDouble(Counter::count).sum() > before);

        String metrics = given()
                .when()
                .get("/q/metrics")
                .then()
                .statusCode(200)
                .extract()
                .asString();
        assertTrue(metrics.contains("http_server_requests"));
        assertTrue(metrics.contains("meeplehub_operations"));
    }

    private void rejectLibraryStatus(String status) {
        stubGame(10, 200);
        stubLibrary(1, "[" + libraryEntry(1, 10, status) + "]");
        stubUser(2, 200);
        auth(token(1))
                .body(sessionBody(10, PAST, 30, player(2, null, null, true)))
                .when()
                .post("/sessions")
                .then()
                .statusCode(409)
                .body("message", equalTo(MUST_OWN));
        assertEquals(0L, countSessions());
        assertEquals(0L, countPlayers());
    }

    private void prepare(long ownerId, long gameId, String status, long... playerIds) {
        stubGame(gameId, 200);
        stubLibrary(ownerId, "[" + libraryEntry(ownerId, gameId, status) + "]");
        for (long playerId : playerIds) {
            stubUser(playerId, 200);
        }
    }

    private int createSession(String token, long gameId, int duration, String players) {
        return auth(token)
                .body(sessionBody(gameId, PAST, duration, players))
                .when()
                .post("/sessions")
                .then()
                .statusCode(201)
                .extract()
                .path("id");
    }

    private int jsonId(String body) {
        return io.restassured.path.json.JsonPath.from(body).getInt("id");
    }

    private String token(long userId) {
        return token(userId, "USER");
    }

    private String token(long userId, String role) {
        String subject = Long.toString(userId);
        return Jwt.issuer("https://meeplehub")
                .subject(subject)
                .upn(subject)
                .preferredUserName("user" + userId)
                .groups(role)
                .expiresIn(3600)
                .sign(PRIVATE_KEY);
    }

    private io.restassured.specification.RequestSpecification auth(String token) {
        return given().header("Authorization", "Bearer " + token).contentType(ContentType.JSON);
    }

    private void assertError(Response response, int status, String error) {
        response.then()
                .statusCode(status)
                .body("status", equalTo(status))
                .body("error", equalTo(error));
    }

    private void assertDecimal(Object actual, String expected) {
        assertEquals(0, new BigDecimal(actual.toString()).compareTo(new BigDecimal(expected)),
                actual + " != " + expected);
    }

    private void stubGameFault(long gameId) {
        stubFault("/games/" + gameId);
    }

    private void stubFault(String path) {
        downstream.stubFor(WireMock.get(WireMock.urlEqualTo(path))
                .withHeader("Authorization", WireMock.matching("Bearer .+"))
                .willReturn(WireMock.aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)));
    }

    private void stubGame(long gameId, int status) {
        String body = status == 200
                ? "{\"id\":" + gameId + ",\"title\":\"Catan\",\"publisher\":\"Kosmos\"}"
                : "{\"status\":404,\"error\":\"Not Found\",\"message\":\"Jogo não encontrado.\"}";
        downstream.stubFor(WireMock.get(WireMock.urlEqualTo("/games/" + gameId))
                .withHeader("Authorization", WireMock.matching("Bearer .+"))
                .willReturn(WireMock.aResponse()
                        .withStatus(status)
                        .withHeader("Content-Type", "application/json")
                        .withBody(body)));
    }

    private void stubUser(long userId, int status) {
        String body = status == 200
                ? "{\"id\":" + userId + ",\"username\":\"user" + userId + "\",\"email\":\"user" + userId
                        + "@email.com\",\"role\":\"USER\"}"
                : "{\"status\":404,\"error\":\"Not Found\",\"message\":\"Usuário não encontrado.\"}";
        downstream.stubFor(WireMock.get(WireMock.urlEqualTo("/users/" + userId))
                .withHeader("Authorization", WireMock.matching("Bearer .+"))
                .willReturn(WireMock.aResponse()
                        .withStatus(status)
                        .withHeader("Content-Type", "application/json")
                        .withBody(body)));
    }

    private void stubLibrary(long userId, String json) {
        downstream.stubFor(WireMock.get(WireMock.urlEqualTo("/users/" + userId + "/library"))
                .withHeader("Authorization", WireMock.matching("Bearer .+"))
                .willReturn(WireMock.aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(json)));
    }

    private String libraryEntry(long userId, long gameId, String status) {
        return "{\"id\":1,\"userId\":" + userId + ",\"gameId\":" + gameId + ",\"status\":\"" + status
                + "\",\"addedAt\":\"2020-01-01T00:00:00Z\"}";
    }

    private String sessionBody(long gameId, String playedAt, int duration, String players) {
        return "{\"gameId\":" + gameId
                + ",\"playedAt\":\"" + playedAt + "\""
                + ",\"duration\":" + duration
                + ",\"location\":\"Sala\""
                + ",\"notes\":\"notas\""
                + ",\"ownerId\":999"
                + ",\"players\":[" + players + "]}";
    }

    private String player(long userId, Integer score, Integer position, boolean winner) {
        StringBuilder body = new StringBuilder("{\"userId\":").append(userId);
        if (score != null) {
            body.append(",\"score\":").append(score);
        }
        if (position != null) {
            body.append(",\"position\":").append(position);
        }
        body.append(",\"winner\":").append(winner).append("}");
        return body.toString();
    }

    private long countSessions() {
        return QuarkusTransaction.requiringNew().call(() -> GameSession.count());
    }

    private long countPlayers() {
        return QuarkusTransaction.requiringNew().call(() -> SessionPlayer.count());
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
}
