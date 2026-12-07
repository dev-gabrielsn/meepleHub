# MeepleHub

O MeepleHub é um backend para quem coleciona jogos de tabuleiro e registra partidas. A pessoa consulta o catálogo, guarda uma biblioteca pessoal, avalia jogos e mantém o histórico das partidas, com participantes e estatísticas. São três serviços Quarkus independentes, cada um com o próprio banco PostgreSQL. O cliente HTTP fala com os três. Não há gateway, mensageria nem frontend.

## Arquitetura

```mermaid
flowchart LR
  Cliente[Cliente HTTP]
  Cliente --> Catalog[Catalog Service]
  Cliente --> Collection[Collection Service]
  Cliente --> Session[Game Session Service]
  Collection -->|"GET /games/{id}"| Catalog
  Session -->|"GET /games/{id}"| Catalog
  Session -->|"GET /users/{id} e GET /users/{id}/library"| Collection
  Catalog --> CatalogDB[(catalog)]
  Collection --> CollectionDB[(collection)]
  Session --> SessionDB[(session)]
```

O Catalog Service guarda o catálogo global de jogos e categorias no banco `catalog` (`localhost:5432`) e não chama outro serviço. O Collection Service guarda usuários, autenticação, biblioteca e avaliações no banco `collection` (`localhost:5433`), referencia o jogo só pelo `gameId` e consulta o Catalog antes de gravar biblioteca ou avaliação. O Game Session Service guarda partidas, participantes e estatísticas no banco `session` (`localhost:5434`), referencia `gameId` e `userId`, e consulta o Catalog e o Collection antes de registrar uma partida.

## Pré-requisitos

Java 21, Maven e Docker. Cada serviço traz o Maven Wrapper (`mvnw.cmd`); com o Java 21 no `PATH`, não é preciso instalar o Maven à parte. `java -version` precisa mostrar 21: o projeto compila com `maven.compiler.release` 21, e um JDK anterior no `PATH` faz o `mvnw.cmd` falhar. O Docker sobe o PostgreSQL 16. Usuário e senha do Postgres, só para desenvolvimento: `meeplehub` / `meeplehub`.

## Subir os bancos e os serviços

Na raiz do repositório:

```powershell
docker compose up -d
```

Isso sobe três Postgres: `catalog` na porta `5432`, `collection` na `5433` e `session` na `5434`.

Cada serviço fica num terminal próprio, a partir da pasta dele. Espere o log indicar que a porta HTTP está escutando antes de chamar a API.

```powershell
cd catalog-service
.\mvnw.cmd quarkus:dev
```

Catalog em `http://localhost:8081`.

```powershell
cd collection-service
.\mvnw.cmd quarkus:dev
```

Collection em `http://localhost:8082`.

```powershell
cd session-service
.\mvnw.cmd quarkus:dev
```

Session em `http://localhost:8083`.

## Sem Docker

Com o perfil `h2`, cada serviço usa um arquivo H2 próprio (`./data/catalog`, `./data/collection` ou `./data/session`, relativo à pasta do serviço) e recria o esquema a cada subida. As portas HTTP continuam `8081`, `8082` e `8083`, e as chamadas entre serviços também.

```powershell
.\mvnw.cmd quarkus:dev "-Dquarkus.profile=h2"
```

## Credencial de desenvolvimento

Na primeira subida do Collection, se o email ainda não existir, o serviço semeia um administrador local: `admin@meeplehub.local` / `admin123`, username `admin`, papel `ADMIN`. Essa senha é semente de desenvolvimento.

O login devolve o token e o `userId` usados nos exemplos abaixo. Os exemplos usam `Invoke-RestMethod`, e o JSON vai entre aspas simples.

```powershell
$login = Invoke-RestMethod -Method Post -Uri http://localhost:8082/auth/login -ContentType "application/json" -Body '{"email":"admin@meeplehub.local","password":"admin123"}'
$login
$headers = @{ Authorization = "Bearer $($login.token)" }
```

Resposta `200`:

```json
{ "token": "...", "userId": 1, "role": "ADMIN" }
```

O header das chamadas protegidas é `Authorization: Bearer <token>`.

## Chaves

O par RSA de desenvolvimento está em `security/privateKey.pem` (PKCS#8) e `security/publicKey.pem`. A chave privada usada para assinar fica em `collection-service/src/main/resources/privateKey.pem`. A chave pública usada para validar está em `src/main/resources/publicKey.pem` dos três serviços. Essas chaves servem só para desenvolvimento.

## Health e métricas

Estes caminhos não exigem token. Troque a porta pelo serviço (`8081`, `8082` ou `8083`):

- `GET /q/health`
- `GET /q/health/live`
- `GET /q/health/ready`
- `GET /q/metrics`

```powershell
Invoke-RestMethod http://localhost:8081/q/health
Invoke-RestMethod http://localhost:8082/q/health/live
Invoke-RestMethod http://localhost:8083/q/health/ready
Invoke-WebRequest -Uri http://localhost:8081/q/metrics -UseBasicParsing
```

O readiness do Collection consulta o liveness do Catalog. O do Session consulta o liveness do Catalog e do Collection. Com um vizinho fora do ar, o processo continua no ar (`/q/health/live` fica `UP`) e o readiness fica `DOWN`.

## Fluxos

Os exemplos usam o administrador semeado. A leitura do catálogo é pública. A escrita do catálogo exige o papel `ADMIN`. Biblioteca, avaliação e partida exigem que o `sub` do token seja o dono do recurso; o papel `ADMIN` não ignora essa regra.

### Login

O comando da seção anterior. Guarde `$login.token` e `$login.userId`.

### Catálogo e inclusão na biblioteca

`GET /games` não leva token:

```powershell
Invoke-RestMethod http://localhost:8081/games
```

Cadastro do jogo, com o token de administrador:

```powershell
$game = Invoke-RestMethod -Method Post -Uri http://localhost:8081/games -Headers $headers -ContentType "application/json" -Body '{"title":"Azul","minPlayers":2,"maxPlayers":4,"minPlayTime":30,"maxPlayTime":45,"categories":["Abstrato"]}'
$game
```

Inclusão na biblioteca do próprio usuário. O status `OWNED` ou `PLAYED` é o que autoriza registrar partida desse jogo:

```powershell
$libraryBody = '{"gameId":' + $game.id + ',"status":"OWNED"}'
Invoke-RestMethod -Method Post -Uri "http://localhost:8082/users/$($login.userId)/library" -Headers $headers -ContentType "application/json" -Body $libraryBody
```

### Registro de partida

`playedAt` é obrigatório e não pode estar no futuro. O `ownerId` sai do token. O corpo traz ao menos um participante; `winner` é obrigatório.

```powershell
$playedAt = "2026-01-15T18:00:00Z"
$body = '{"gameId":' + $game.id + ',"playedAt":"' + $playedAt + '","duration":40,"location":"Casa","notes":"Primeira partida","players":[{"userId":' + $login.userId + ',"score":80,"position":1,"winner":true}]}'
Invoke-RestMethod -Method Post -Uri http://localhost:8083/sessions -Headers $headers -ContentType "application/json" -Body $body
```

## Endpoints

`POST` responde `201` com o recurso criado, `GET` e `PUT` respondem `200`, `DELETE` responde `204` sem corpo. Corpo de erro:

```json
{
  "status": 409,
  "error": "Conflict",
  "message": "O usuário já possui este jogo na biblioteca."
}
```

| Situação | Status |
| --- | --- |
| JSON inválido ou Bean Validation | 400 |
| Sem token, ou token inválido, num endpoint protegido | 401 |
| Token válido de outra pessoa, ou papel insuficiente | 403 |
| Recurso local inexistente, jogo inexistente no catálogo, usuário inexistente | 404 |
| Duplicidade (biblioteca, avaliação, participante, username, email) | 409 |
| Catalog ou Collection indisponível numa operação que precisa deles | 503 |
| Falha inesperada | 500 |

### Catalog Service — porta 8081

| Método e caminho | Função | Acesso |
| --- | --- | --- |
| `POST /games` | Cadastra jogo e resolve categorias pelo nome | `ADMIN` |
| `GET /games` | Lista jogos, ordenados por título | público |
| `GET /games/{id}` | Detalhe | público |
| `PUT /games/{id}` | Atualiza os campos e substitui a lista de categorias | `ADMIN` |
| `DELETE /games/{id}` | Remove o jogo. Não avisa os outros serviços e não apaga categoria | `ADMIN` |
| `GET /games/search` | Pesquisa. Exige ao menos um parâmetro: `title`, `minPlayers`, `maxPlayers`, `maxPlayTime` | público |
| `GET /categories` | Lista categorias ordenadas por nome | público |

O JSON de escrita envia `categories` como lista de nomes. O de leitura devolve `categories` como lista de `{ "id", "name" }`.

### Collection Service — porta 8082

| Método e caminho | Função | Acesso |
| --- | --- | --- |
| `POST /users` | Cria usuário com papel `USER`. O cliente não escolhe o papel | público |
| `GET /users/{id}` | Usuário sem a senha | autenticado |
| `POST /auth/login` | Troca email e senha por JWT | público |
| `POST /users/{userId}/library` | Adiciona jogo. Corpo: `gameId`, `status` | dono |
| `GET /users/{userId}/library` | Lista a biblioteca | dono |
| `GET /users/{userId}/library/{gameId}` | Uma entrada | dono |
| `PUT /users/{userId}/library/{gameId}` | Troca o `status` | dono |
| `DELETE /users/{userId}/library/{gameId}` | Remove a entrada | dono |
| `POST /users/{userId}/ratings` | Cria avaliação. Corpo: `gameId`, `score`, `comment` | dono |
| `GET /users/{userId}/ratings` | Avaliações do usuário | dono |
| `GET /ratings/game/{gameId}` | Avaliações do jogo | autenticado |
| `PUT /ratings/{id}` | Atualiza `score` e `comment` | autor da avaliação |
| `DELETE /ratings/{id}` | Remove a avaliação | autor da avaliação |

Dono significa: o `userId` do caminho, ou o autor da avaliação, é o `sub` do token. `status` da biblioteca é `OWNED`, `WISHLIST`, `PLAYED` ou `TRADE`. `score` vai de 1 a 10.

### Game Session Service — porta 8083

| Método e caminho | Função | Acesso |
| --- | --- | --- |
| `POST /sessions` | Registra a partida e os participantes iniciais. Corpo: `gameId`, `playedAt`, `duration`, `location`, `notes`, `players` | autenticado; `ownerId` = `sub` |
| `GET /sessions/{id}` | Detalhe, com a lista de participantes | autenticado |
| `PUT /sessions/{id}` | Atualiza `playedAt`, `duration`, `location` e `notes` | dono da partida |
| `DELETE /sessions/{id}` | Remove a partida e os participantes | dono da partida |
| `GET /users/{userId}/sessions` | Partidas em que esse usuário é o `ownerId` | o próprio usuário |
| `GET /games/{gameId}/sessions` | Partidas daquele jogo | autenticado |
| `POST /sessions/{sessionId}/players` | Inclui participante. Corpo: `userId`, `score`, `position`, `winner` | dono da partida |
| `GET /sessions/{sessionId}/players` | Lista participantes | autenticado |
| `PUT /sessions/{sessionId}/players/{playerId}` | Atualiza `score`, `position` e `winner`. `playerId` é o id da linha do participante | dono da partida |
| `GET /users/{userId}/statistics` | Estatísticas calculadas só com o banco de partidas | o próprio usuário |

Para registrar a partida, o responsável precisa ter o jogo na biblioteca com status `OWNED` ou `PLAYED`. Sem essa entrada, a resposta é `409`.

## Testes

Cada suíte usa o perfil `test`, com H2 em memória, e não precisa do Docker. Collection e Session apontam o REST Client para um WireMock. Rode um serviço por vez, na pasta dele:

```powershell
cd catalog-service
.\mvnw.cmd test
```

```powershell
cd collection-service
.\mvnw.cmd test
```

```powershell
cd session-service
.\mvnw.cmd test
```

## Encerrar

Interrompa cada `quarkus:dev` com Ctrl+C. Na raiz, `docker compose down` para os bancos.

## Referências

O projeto não segue um tutorial-base. As funcionalidades são as da proposta, e a regra das cinco funcionalidades adicionais não se aplica a um acréscimo sobre um exemplo pronto.

A implementação usou o material de REST Client da disciplina e o guia de diagrama de componentes citados na proposta, além da documentação do Quarkus 3.40 (o projeto usa a versão 3.40.2) para REST, REST Client, JWT, fault tolerance, health, Micrometer e Panache:

- Machado, Rodrigo Prestes. Rest Client. Disponível em: https://pw2.rpmhub.dev/topicos/rest-client/rest-client.html
- What is Component Diagram? Visual Paradigm. Disponível em: https://www.visual-paradigm.com/guide/uml-unified-modeling-language/what-is-component-diagram/
- Quarkus 3.40 — Writing REST services with Quarkus REST: https://quarkus.io/version/3.40/guides/rest
- Quarkus 3.40 — Using the REST Client: https://quarkus.io/version/3.40/guides/rest-client
- Quarkus 3.40 — Using JWT RBAC: https://quarkus.io/version/3.40/guides/security-jwt
- Quarkus 3.40 — SmallRye Fault Tolerance: https://quarkus.io/version/3.40/guides/smallrye-fault-tolerance
- Quarkus 3.40 — SmallRye Health: https://quarkus.io/version/3.40/guides/smallrye-health
- Quarkus 3.40 — Micrometer Metrics: https://quarkus.io/version/3.40/guides/telemetry-micrometer
- Quarkus 3.40 — Simplified Hibernate ORM with Panache: https://quarkus.io/version/3.40/guides/hibernate-orm-panache
