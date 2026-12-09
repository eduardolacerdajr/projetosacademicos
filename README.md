# Projetos Acadêmicos — microsserviços

O projeto foi separado em três aplicações Spring Boot independentes. Cada aplicação tem seu próprio `pom.xml`, porta e arquivo SQLite; as referências entre agregados são armazenadas como IDs, sem chaves estrangeiras entre serviços.

| Serviço | Diretório | Porta padrão | Banco padrão | Responsabilidade |
|---|---|---:|---|---|
| gateway-service | `servicos/gateway-service` | 8081 | — | Ponto de entrada GraphQL; encaminha operações aos serviços de domínio |
| alunos-service | `servicos/alunos-service` | 8083 | `alunos.db` | Cadastro, consulta e manutenção de alunos e endereços |
| professores-service | `servicos/professores-service` | 8084 | `professores.db` | Cadastro, consulta e manutenção de professores e endereços |
| projetos-service | `servicos/projetos-service` | 8082 | `projetos.db` | Projetos, vínculos de alunos/professor e páginas Thymeleaf |

## Executar

Com Java 11 ou superior, a partir da raiz, inicie cada serviço em seu próprio terminal:

# Linux
```sh
sh mvnw -f servicos/alunos-service/pom.xml spring-boot:run
sh mvnw -f servicos/professores-service/pom.xml spring-boot:run
sh mvnw -f servicos/projetos-service/pom.xml spring-boot:run
sh mvnw -f servicos/gateway-service/pom.xml spring-boot:run
```

# Windows

```PowerShell
.\mvnw.cmd -f servicos/alunos-service/pom.xml spring-boot:run
.\mvnw.cmd -f servicos/professores-service/pom.xml spring-boot:run
.\mvnw.cmd -f servicos/projetos-service/pom.xml spring-boot:run
.\mvnw.cmd -f servicos/gateway-service/pom.xml spring-boot:run
```

A interface web fica em `http://localhost:8082/home`. Os endereços dos serviços de alunos e professores podem ser sobrescritos por `ALUNOS_SERVICE_URL` e `PROFESSORES_SERVICE_URL`. As variáveis `ALUNOS_DATABASE_URL`, `PROFESSORES_DATABASE_URL` e `PROJETOS_DATABASE_URL` configuram cada banco SQLite separadamente; `SERVER_PORT` altera a porta da aplicação iniciada.

Para compilar todos os módulos pelo agregador Maven da raiz: `sh mvnw verify`.

## APIs

- Alunos: `/api/v1/alunos`, `/api/v1/alunos/{id}`, `/api/v1/alunos/matricula/{matricula}`
- Professores: `/api/v1/professores`, `/api/v1/professores/{id}`, `/api/v1/professores/matricula/{matricula}`
- Projetos: `/api/v1/projetos`, `/api/v1/projetos/{id}`, `/api/v1/projetos/titulo/{titulo}`, `/api/v1/projetos/professor/{id}`, `/api/v1/projetos/aluno/{id}`
- WebSocket do serviço de projetos: `ws://localhost:8082/ws-chat` (STOMP). No CONNECT, informe os cabeçalhos `participante-tipo` (`ALUNO` ou `PROFESSOR`) e `participante-id`; assine `/topic/projetos/{id}/chat` e envie `{"texto": "..."}` para `/app/projetos/{id}/chat`. Só o professor responsável e os alunos do projeto são aceitos.
- Chat (REST de apoio): `GET /api/v1/projetos/{id}/participantes` e `GET /api/v1/projetos/{id}/mensagens?limite=50` (este exige os mesmos cabeçalhos `participante-tipo` e `participante-id`). Ao remover um projeto, o histórico do chat é apagado junto.
- Tela do chat: `http://localhost:8082/chat` (opcionalmente `?projetoId={id}`). O cliente STOMP é carregado do jsDelivr.
- Chat (REST de apoio): `GET /api/v1/projetos/{id}/participantes` e `GET /api/v1/projetos/{id}/mensagens?limite=50` (este exige os mesmos cabeçalhos `participante-tipo` e `participante-id`). Ao remover um projeto, o histórico do chat é apagado junto.
- Tela do chat: `http://localhost:8082/chat` (opcionalmente `?projetoId={id}`). O cliente STOMP é carregado do jsDelivr.
No serviço de projetos, use `professorResponsavelId` e `alunosIds` (lista de IDs) para referenciar entidades gerenciadas pelos demais serviços. O formulário do serviço de projetos consulta os serviços de alunos e professores via HTTP para montar as opções.

## Gateway GraphQL

O `gateway-service` expõe `POST http://localhost:8081/graphql` (corpo JSON com `query`, e opcionalmente `variables` e `operationName`). Ele não possui banco nem regras de negócio: cada operação é encaminhada por HTTP à API REST do serviço dono do dado, e as respostas são repassadas sem DTOs próprios. As APIs REST existentes continuam inalteradas.

- Schema: `servicos/gateway-service/src/main/resources/graphql/schema.graphqls`
- `cliente/`: clientes HTTP de cada serviço (`AlunosClient`, `ProfessoresClient`, `ProjetosClient`)
- `resolver/`: um resolver por tipo (`AlunoResolver`, `ProfessorResolver`, `ProjetoResolver`) registrando suas Queries, Mutations e campos relacionais
- Orquestração: `Projeto.professorResponsavel` e `Projeto.alunos` são resolvidos nos serviços de professores e alunos; `Aluno.projetos` e `Professor.projetos` no serviço de projetos
- URLs dos serviços: `ALUNOS_SERVICE_URL`, `PROFESSORES_SERVICE_URL` e `PROJETOS_SERVICE_URL`

Exemplos (com os quatro serviços no ar):

**Linux / macOS / Git Bash**

```sh
curl -X POST http://localhost:8081/graphql -H 'Content-Type: application/json' \
  -d '{"query":"{ projetos { titulo professorResponsavel { nome } alunos { nome } } }"}'
```

```sh
curl -X POST http://localhost:8081/graphql -H 'Content-Type: application/json' \
  -d '{"query":"mutation { criarAluno(input: {matricula: \"202401\", nome: \"Maria Souza\"}) { id nome } }"}'
```

**Windows (PowerShell)**

```powershell
Invoke-RestMethod -Uri http://localhost:8081/graphql -Method Post -ContentType 'application/json' `
  -Body '{"query":"{ projetos { titulo professorResponsavel { nome } alunos { nome } } }"}' |
  ConvertTo-Json -Depth 10
```

```powershell
Invoke-RestMethod -Uri http://localhost:8081/graphql -Method Post -ContentType 'application/json' `
  -Body '{"query":"mutation { criarAluno(input: {matricula: \"202401\", nome: \"Maria Souza\"}) { id nome } }"}' |
  ConvertTo-Json -Depth 10
```

No PowerShell, `curl` é um alias de `Invoke-WebRequest`; por isso os exemplos acima usam `Invoke-RestMethod`.

Testes do gateway:

| Sistema | Comando |
|---|---|
| Linux / macOS / Git Bash | `sh mvnw -f servicos/gateway-service/pom.xml test` |
| Windows (PowerShell / CMD) | `.\mvnw.cmd -f servicos/gateway-service/pom.xml test` |

## Dados existentes

Os serviços usam bancos separados por padrão para manter o isolamento de persistência. O banco monolítico `projetos_academicos.db` não é importado automaticamente; faça backup e migre os dados explicitamente antes de descartar o banco antigo. O esquema inicial em `etc/` é legado e não é executado pelos novos serviços.
