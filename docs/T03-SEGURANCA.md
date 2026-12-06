# T03 — Autenticação e permissões

## Iniciar a demonstração

Com JDK 21 selecionado e PostgreSQL disponível:

```sh
docker compose up -d --wait
./mvnw spring-boot:run -Dspring-boot.run.profiles=demo
```

A migração V3 cria a tabela de usuários. O perfil demo cria contas fictícias
com hashes BCrypt e dois motoristas. O processo não altera senhas já cadastradas.

| Login | Senha fictícia | Perfil |
| --- | --- | --- |
| operador.demo | OperadorDemo!2026 | OPERADOR |
| motorista.demo | MotoristaDemo!2026 | MOTORISTA |
| motorista2.demo | Motorista2Demo!2026 | MOTORISTA |
| diretor.demo | DiretorDemo!2026 | DIRETOR |

Sem o perfil demo, essas contas não autenticam e não são criadas automaticamente.
A tela Angular continua sendo a fundação da T01; login visual entra na T05.

## Fluxo HTTP com curl

Execute no mesmo terminal. Python 3 é usado apenas para extrair o token JSON.
O arquivo temporário mantém o cookie de sessão. A chamada de login usa formulário.

```sh
LOGITRACK_COOKIES=$(mktemp)
LOGITRACK_CSRF=$(curl -fsS -c "$LOGITRACK_COOKIES" -b "$LOGITRACK_COOKIES" \
  http://localhost:8080/api/auth/csrf | python3 -c 'import json,sys; print(json.load(sys.stdin)["token"])')

curl -i -c "$LOGITRACK_COOKIES" -b "$LOGITRACK_COOKIES" \
  -H "X-CSRF-TOKEN: $LOGITRACK_CSRF" \
  --data-urlencode 'username=operador.demo' \
  --data-urlencode 'password=OperadorDemo!2026' \
  http://localhost:8080/api/auth/login

# O login retorna 204 e troca o identificador da sessão. Renove o token CSRF.
LOGITRACK_CSRF=$(curl -fsS -c "$LOGITRACK_COOKIES" -b "$LOGITRACK_COOKIES" \
  http://localhost:8080/api/auth/csrf | python3 -c 'import json,sys; print(json.load(sys.stdin)["token"])')

curl -i -b "$LOGITRACK_COOKIES" http://localhost:8080/api/auth/me
curl -i -b "$LOGITRACK_COOKIES" http://localhost:8080/api/fretes

curl -i -X POST -b "$LOGITRACK_COOKIES" \
  -H "X-CSRF-TOKEN: $LOGITRACK_CSRF" -H 'Content-Type: application/json' \
  -d '{"placa":"ABC1D23","modelo":"Caminhão demo"}' \
  http://localhost:8080/api/veiculos

curl -i -X POST -c "$LOGITRACK_COOKIES" -b "$LOGITRACK_COOKIES" \
  -H "X-CSRF-TOKEN: $LOGITRACK_CSRF" http://localhost:8080/api/auth/logout

# Após logout, esta chamada retorna 401.
curl -i -b "$LOGITRACK_COOKIES" http://localhost:8080/api/auth/me
```

Para as demais escritas da T02, envie o mesmo cookie e o token renovado. Para
leituras basta o cookie. Use sempre o mesmo hostname (localhost ou 127.0.0.1)
para que o cookie seja enviado corretamente.

## Matriz de acesso

| Recurso | Anônimo | OPERADOR | MOTORISTA | DIRETOR |
| --- | --- | --- | --- | --- |
| GET /api/health e /api/auth/csrf | Permitido | Permitido | Permitido | Permitido |
| GET /api/auth/me | 401 | Própria sessão | Própria sessão | Própria sessão |
| GET /api/fretes e /api/fretes/{id} | 401 | Todos | Somente próprios | 403 |
| Consultar veículos e motoristas | 401 | Permitido | 403 | 403 |
| Criar veículos, motoristas e fretes | 401 | Permitido com CSRF | 403 | 403 |
| Alterar status de frete | 401 | Permitido com CSRF | 403 | 403 |

Um filtro motoristaId de outra pessoa e a consulta de frete alheio retornam
403. A listagem do motorista já inclui apenas seus dados, inclusive os totais.
DIRETOR ainda não tem endpoint de indicadores: ele será implementado na T07.

A sessão expira após 20 minutos de inatividade e também termina no logout ou
reinício da API. Sem sessão válida, o cliente recebe 401. Escritas autenticadas
sem token CSRF válido recebem 403; credenciais erradas ou contas desabilitadas
recebem 401. Erros de segurança usam application/problem+json, sem redirects.

## Validação

Em 06/12/2026, `./mvnw --batch-mode --no-transfer-progress verify` concluiu com
BUILD SUCCESS: 39 testes, zero falhas e zero erros, usando JDK 21 e PostgreSQL
isolado. A validação foi feita em uma cópia de trabalho antes de aplicar os
mesmos arquivos à branch. Nenhum banco local recebeu dados de demonstração.


`./mvnw verify` executa a regressão da T02 autenticada como operador e os testes
HTTP da T03. Os testes usam PostgreSQL isolado, cookies reais e o filtro de login;
não usam autenticação simulada para a matriz HTTP. A suíte verifica isolamento
por motorista, 401/403, escritas por perfil, CSRF, rotação de sessão, logout,
flags do cookie, ausência de CORS permissivo e criação idempotente de demos.

Veja o [ADR de segurança](adr/0002-autenticacao-e-autorizacao.md) para as decisões
sobre sessões, CSRF, CORS e limitações. O [OpenAPI](openapi.yaml) foi atualizado.

## Revisão do trabalho assistido por IA

O fluxo utiliza o filtro de autenticação do Spring para persistência de sessão,
rotação do identificador e limpeza do CSRF, evitando reimplementar essas etapas
em um controller de login. Testes HTTP verificam esses comportamentos.

Na revisão, foi identificado que apenas condicionar a criação dos usuários ao
perfil demo não impediria logins futuros dessas contas em outro perfil. Foi
adicionado o marcador demo no banco e o filtro na consulta de autenticação, com
teste de rejeição fora do perfil. Essa mudança foi validada pela suíte completa.
