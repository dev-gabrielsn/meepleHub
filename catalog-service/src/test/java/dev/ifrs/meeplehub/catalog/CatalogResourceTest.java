package dev.ifrs.meeplehub.catalog;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.smallrye.jwt.build.Jwt;

import jakarta.inject.Inject;

import dev.ifrs.meeplehub.catalog.entity.Game;

@QuarkusTest
class CatalogResourceTest {

    private static final PrivateKey PRIVATE_KEY = loadPrivateKey();

    @Inject
    MeterRegistry registry;

    @BeforeEach
    void clean() {
        QuarkusTransaction.requiringNew().run(() -> {
            var em = Game.getEntityManager();
            em.createNativeQuery("delete from game_categories").executeUpdate();
            em.createNativeQuery("delete from games").executeUpdate();
            em.createNativeQuery("delete from categories").executeUpdate();
        });
    }

    @Test
    void cadastraJogoComCategoriaNova() {
        admin()
                .body(game("Catan", 3, 4, 60, 120, "Estrategia"))
                .when()
                .post("/games")
                .then()
                .statusCode(201)
                .body("id", notNullValue())
                .body("title", equalTo("Catan"))
                .body("minPlayers", equalTo(3))
                .body("maxPlayers", equalTo(4))
                .body("categories", hasSize(1))
                .body("categories[0].id", notNullValue())
                .body("categories[0].name", equalTo("Estrategia"));
    }

    @Test
    void reutilizaCategoriaExistente() {
        Integer categoryId = admin()
                .body(game("Catan", 3, 4, 60, 120, "Estrategia"))
                .when()
                .post("/games")
                .then()
                .statusCode(201)
                .extract()
                .path("categories[0].id");

        admin()
                .body(game("Azul", 2, 4, 30, 45, "Estrategia"))
                .when()
                .post("/games")
                .then()
                .statusCode(201)
                .body("categories", hasSize(1))
                .body("categories[0].id", equalTo(categoryId))
                .body("categories[0].name", equalTo("Estrategia"));

        given()
                .when()
                .get("/categories")
                .then()
                .statusCode(200)
                .body("$", hasSize(1))
                .body("[0].id", equalTo(categoryId))
                .body("[0].name", equalTo("Estrategia"));
    }

    @Test
    void listaJogosPorTituloEDetalhaPorId() {
        Integer azulId = admin()
                .body(game("Azul", 2, 4, 30, 45, "Abstrato"))
                .when()
                .post("/games")
                .then()
                .statusCode(201)
                .extract()
                .path("id");
        admin()
                .body(game("Catan", 3, 4, 60, 120, "Estrategia"))
                .when()
                .post("/games")
                .then()
                .statusCode(201);

        given()
                .when()
                .get("/games")
                .then()
                .statusCode(200)
                .body("title", contains("Azul", "Catan"));

        given()
                .when()
                .get("/games/{id}", azulId)
                .then()
                .statusCode(200)
                .body("id", equalTo(azulId))
                .body("title", equalTo("Azul"))
                .body("description", equalTo("Uma descrição"))
                .body("year", equalTo(2020))
                .body("publisher", equalTo("Editora"))
                .body("minPlayers", equalTo(2))
                .body("maxPlayers", equalTo(4))
                .body("minPlayTime", equalTo(30))
                .body("maxPlayTime", equalTo(45))
                .body("ageRating", equalTo(10))
                .body("categories[0].name", equalTo("Abstrato"));
    }

    @Test
    void detalheInexistenteResponde404() {
        given()
                .when()
                .get("/games/{id}", 99999)
                .then()
                .statusCode(404)
                .body("status", equalTo(404))
                .body("error", equalTo("Not Found"))
                .body("message", equalTo("Jogo não encontrado."));
    }

    @Test
    void atualizaJogadoresDuracaoECategorias() {
        Integer id = admin()
                .body(game("Catan", 3, 4, 60, 120, "Estrategia"))
                .when()
                .post("/games")
                .then()
                .statusCode(201)
                .extract()
                .path("id");

        admin()
                .body(game("Catan", 2, 6, 45, 90, "Familia"))
                .when()
                .put("/games/{id}", id)
                .then()
                .statusCode(200)
                .body("id", equalTo(id))
                .body("minPlayers", equalTo(2))
                .body("maxPlayers", equalTo(6))
                .body("minPlayTime", equalTo(45))
                .body("maxPlayTime", equalTo(90))
                .body("categories", hasSize(1))
                .body("categories[0].name", equalTo("Familia"));

        given()
                .when()
                .get("/categories")
                .then()
                .statusCode(200)
                .body("name", contains("Estrategia", "Familia"));
    }

    @Test
    void atualizacaoDeIdInexistenteResponde404() {
        admin()
                .body(game("Catan", 3, 4, 60, 120))
                .when()
                .put("/games/{id}", 99999)
                .then()
                .statusCode(404)
                .body("status", equalTo(404))
                .body("error", equalTo("Not Found"))
                .body("message", equalTo("Jogo não encontrado."));
    }

    @Test
    void removeJogoEMantemCategoria() {
        Integer id = admin()
                .body(game("Catan", 3, 4, 60, 120, "Estrategia"))
                .when()
                .post("/games")
                .then()
                .statusCode(201)
                .extract()
                .path("id");

        admin()
                .when()
                .delete("/games/{id}", id)
                .then()
                .statusCode(204);

        given()
                .when()
                .get("/games/{id}", id)
                .then()
                .statusCode(404)
                .body("status", equalTo(404));

        given()
                .when()
                .get("/categories")
                .then()
                .statusCode(200)
                .body("name", contains("Estrategia"));
    }

    @Test
    void remocaoDeIdInexistenteResponde404() {
        admin()
                .when()
                .delete("/games/{id}", 99999)
                .then()
                .statusCode(404)
                .body("error", equalTo("Not Found"));
    }

    @Test
    void pesquisaTituloSemDiferenciarMaiusculas() {
        admin()
                .body(game("Catan", 3, 4, 60, 120, "Estrategia"))
                .when()
                .post("/games")
                .then()
                .statusCode(201);
        admin()
                .body(game("Azul", 2, 4, 30, 45, "Abstrato"))
                .when()
                .post("/games")
                .then()
                .statusCode(201);

        given()
                .when()
                .get("/games/search?title=cAt")
                .then()
                .statusCode(200)
                .body("title", contains("Catan"));
    }

    @Test
    void pesquisaQuantidadeExataDeJogadores() {
        criarJogosDePesquisa();

        given()
                .when()
                .get("/games/search?minPlayers=2")
                .then()
                .statusCode(200)
                .body("title", contains("Duo", "Epic"));

        given()
                .when()
                .get("/games/search?maxPlayers=8")
                .then()
                .statusCode(200)
                .body("title", contains("Party"));
    }

    @Test
    void pesquisaIntervaloDeJogadores() {
        criarJogosDePesquisa();

        given()
                .when()
                .get("/games/search?minPlayers=3&maxPlayers=5")
                .then()
                .statusCode(200)
                .body("title", contains("Epic", "Party"));
    }

    @Test
    void pesquisaPorDuracaoMaxima() {
        criarJogosDePesquisa();

        given()
                .when()
                .get("/games/search?maxPlayTime=40")
                .then()
                .statusCode(200)
                .body("title", contains("Duo"));
    }

    @Test
    void pesquisaComFiltrosCombinados() {
        criarJogosDePesquisa();

        given()
                .when()
                .get("/games/search?title=par&minPlayers=4&maxPlayers=6&maxPlayTime=45")
                .then()
                .statusCode(200)
                .body("title", contains("Party"));
    }

    @Test
    void pesquisaSemParametroResponde400() {
        given()
                .when()
                .get("/games/search")
                .then()
                .statusCode(400)
                .body("status", equalTo(400))
                .body("error", equalTo("Bad Request"))
                .body("message", equalTo("Informe ao menos um parâmetro de pesquisa."));
    }

    @Test
    void pesquisaComMinPlayersMaiorQueMaxPlayersResponde400() {
        given()
                .when()
                .get("/games/search?minPlayers=5&maxPlayers=2")
                .then()
                .statusCode(400)
                .body("status", equalTo(400))
                .body("error", equalTo("Bad Request"))
                .body("message", equalTo("minPlayers não pode ser maior que maxPlayers."));
    }

    @Test
    void cadastroInvalidoResponde400() {
        admin()
                .body(game("Catan", 5, 2, 60, 120))
                .when()
                .post("/games")
                .then()
                .statusCode(400)
                .body("status", equalTo(400))
                .body("error", equalTo("Bad Request"))
                .body("message", equalTo("maxPlayers deve ser maior ou igual a minPlayers."));

        admin()
                .body("""
                        {
                          "title": "",
                          "minPlayers": 2,
                          "maxPlayers": 4,
                          "minPlayTime": 30,
                          "maxPlayTime": 60
                        }
                        """)
                .when()
                .post("/games")
                .then()
                .statusCode(400)
                .body("status", equalTo(400))
                .body("error", equalTo("Bad Request"))
                .body("message", containsString("title"));

        admin()
                .body(game("Catan", 2, 4, 90, 30))
                .when()
                .post("/games")
                .then()
                .statusCode(400)
                .body("message", equalTo("maxPlayTime deve ser maior ou igual a minPlayTime."));

        given()
                .when()
                .get("/games")
                .then()
                .statusCode(200)
                .body("$", empty());
    }

    @Test
    void listaCategoriasEmOrdemDeNome() {
        admin()
                .body(game("Party Game", 4, 8, 20, 40, "Party", "Familiar"))
                .when()
                .post("/games")
                .then()
                .statusCode(201);

        given()
                .when()
                .get("/categories")
                .then()
                .statusCode(200)
                .body("name", contains("Familiar", "Party"));
    }

    @Test
    void jsonInvalidoResponde400() {
        admin()
                .body("{")
                .when()
                .post("/games")
                .then()
                .statusCode(400)
                .body("status", equalTo(400))
                .body("error", equalTo("Bad Request"))
                .body("message", equalTo("JSON inválido."));
    }

    @Test
    void leituraPublicaEEscritaSoParaAdmin() {
        given()
                .when()
                .get("/games")
                .then()
                .statusCode(200);
        given()
                .when()
                .get("/categories")
                .then()
                .statusCode(200);
        given()
                .when()
                .get("/games/search?title=nenhum")
                .then()
                .statusCode(200)
                .body("$", empty());

        given()
                .contentType(ContentType.JSON)
                .body(game("Catan", 3, 4, 60, 120))
                .when()
                .post("/games")
                .then()
                .statusCode(401)
                .body("status", equalTo(401))
                .body("error", equalTo("Unauthorized"));

        user()
                .body(game("Catan", 3, 4, 60, 120))
                .when()
                .post("/games")
                .then()
                .statusCode(403)
                .body("status", equalTo(403))
                .body("error", equalTo("Forbidden"));

        Integer id = admin()
                .body(game("Catan", 3, 4, 60, 120, "Estrategia"))
                .when()
                .post("/games")
                .then()
                .statusCode(201)
                .extract()
                .path("id");

        user()
                .body(game("Catan", 2, 5, 30, 90))
                .when()
                .put("/games/{id}", id)
                .then()
                .statusCode(403)
                .body("error", equalTo("Forbidden"));
        user()
                .when()
                .delete("/games/{id}", id)
                .then()
                .statusCode(403)
                .body("error", equalTo("Forbidden"));

        admin()
                .body(game("Catan", 2, 5, 30, 90, "Familia"))
                .when()
                .put("/games/{id}", id)
                .then()
                .statusCode(200)
                .body("maxPlayers", equalTo(5))
                .body("categories[0].name", equalTo("Familia"));
        admin()
                .when()
                .delete("/games/{id}", id)
                .then()
                .statusCode(204);

        given()
                .when()
                .get("/games/{id}", id)
                .then()
                .statusCode(404);
        given()
                .when()
                .get("/games")
                .then()
                .statusCode(200)
                .body("$", empty());
    }

    @Test
    void tokenInvalidoOuExpiradoResponde401() {
        given()
                .header("Authorization", "Bearer token-invalido")
                .contentType(ContentType.JSON)
                .body(game("Catan", 3, 4, 60, 120))
                .when()
                .post("/games")
                .then()
                .statusCode(401)
                .body("status", equalTo(401))
                .body("error", equalTo("Unauthorized"));

        String expired = Jwt.issuer("https://meeplehub")
                .subject("1")
                .upn("1")
                .groups("ADMIN")
                .expiresAt(Instant.now().minusSeconds(600))
                .sign(PRIVATE_KEY);
        given()
                .header("Authorization", "Bearer " + expired)
                .contentType(ContentType.JSON)
                .body(game("Catan", 3, 4, 60, 120))
                .when()
                .post("/games")
                .then()
                .statusCode(401)
                .body("status", equalTo(401))
                .body("error", equalTo("Unauthorized"));

        given()
                .when()
                .get("/games")
                .then()
                .statusCode(200)
                .body("$", empty());
    }

    @Test
    void falhaInesperadaResponde500SemPilha() {
        given()
                .when()
                .get("/__test/boom")
                .then()
                .statusCode(500)
                .body("status", equalTo(500))
                .body("error", equalTo("Internal Server Error"))
                .body("message", equalTo("Falha inesperada."))
                .body("message", not(containsString("segredo-interno")));
    }

    @Test
    void healthEMetricasDepoisDoCadastro() {
        given()
                .when()
                .get("/q/health/live")
                .then()
                .statusCode(200)
                .body("status", equalTo("UP"))
                .body("checks.find { it.name == 'catalog-service' }.status", equalTo("UP"));
        given()
                .when()
                .get("/q/health/ready")
                .then()
                .statusCode(200)
                .body("status", equalTo("UP"))
                .body("checks.name", hasItem("Database connections health check"));

        double before = operationCount();
        admin()
                .body(game("Metrica", 2, 4, 30, 60))
                .when()
                .post("/games")
                .then()
                .statusCode(201);
        assertTrue(operationCount() > before);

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

    private double operationCount() {
        return registry.find("meeplehub.operations").counters().stream().mapToDouble(Counter::count).sum();
    }

    private void criarJogosDePesquisa() {
        admin().body(game("Duo", 2, 2, 15, 30)).when().post("/games").then().statusCode(201);
        admin().body(game("Party", 4, 8, 20, 45)).when().post("/games").then().statusCode(201);
        admin().body(game("Epic", 1, 4, 90, 180)).when().post("/games").then().statusCode(201);
    }

    private String game(String title, int minPlayers, int maxPlayers, int minPlayTime, int maxPlayTime, String... categories) {
        StringBuilder categoryJson = new StringBuilder();
        for (int i = 0; i < categories.length; i++) {
            if (i > 0) {
                categoryJson.append(',');
            }
            categoryJson.append('"').append(categories[i]).append('"');
        }
        return """
                {
                  "title": "%s",
                  "description": "Uma descrição",
                  "year": 2020,
                  "minPlayers": %d,
                  "maxPlayers": %d,
                  "minPlayTime": %d,
                  "maxPlayTime": %d,
                  "ageRating": 10,
                  "publisher": "Editora",
                  "categories": [%s]
                }
                """.formatted(title, minPlayers, maxPlayers, minPlayTime, maxPlayTime, categoryJson);
    }

    private io.restassured.specification.RequestSpecification admin() {
        return bearer(token(1, "ADMIN"));
    }

    private io.restassured.specification.RequestSpecification user() {
        return bearer(token(2, "USER"));
    }

    private io.restassured.specification.RequestSpecification bearer(String token) {
        return given().header("Authorization", "Bearer " + token).contentType(ContentType.JSON);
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
