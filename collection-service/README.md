# collection-service

Usuários, login, biblioteca e avaliações. Porta HTTP `8082`.

O par RSA em `security/privateKey.pem` e `security/publicKey.pem`, copiado para o classpath deste serviço, é de desenvolvimento. Não use essas chaves em produção.

Na primeira subida, se `admin@meeplehub.local` ainda não existir, o serviço cria o usuário administrador de desenvolvimento:

- email: `admin@meeplehub.local`
- username: `admin`
- senha: `admin123`
- papel: `ADMIN`

Com o Postgres do Compose:

```shell
.\mvnw.cmd quarkus:dev
```

Sem Docker:

```shell
.\mvnw.cmd quarkus:dev "-Dquarkus.profile=h2"
```
