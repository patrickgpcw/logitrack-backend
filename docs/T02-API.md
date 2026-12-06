# T02 — Fretes e API REST

## Executar e experimentar

Inicie o banco com `docker compose up -d --wait` e a API com
`./mvnw spring-boot:run`, usando JDK 21. Se uma instância da T01 estiver aberta,
encerre-a antes: a T02 precisa reiniciar para aplicar a migração V2 e carregar
os novos endpoints. O frontend não foi alterado nesta tarefa.

O [OpenAPI](openapi.yaml) documenta os campos e as respostas. A partir da T03, a API exige autenticação: obtenha a sessão e o token CSRF
conforme o [guia de segurança](T03-SEGURANCA.md) antes de executar os exemplos
abaixo. Adicione `-b "$LOGITRACK_COOKIES"` às chamadas e
`-H "X-CSRF-TOKEN: $LOGITRACK_CSRF"` às escritas.

| Método | Caminho | Resultado |
| --- | --- | --- |
| POST | `/api/veiculos` | Cadastra placa e modelo |
| GET | `/api/veiculos` | Lista veículos com paginação |
| GET | `/api/veiculos/{id}` | Consulta veículo |
| POST | `/api/motoristas` | Cadastra nome do motorista |
| GET | `/api/motoristas` | Lista motoristas com paginação |
| GET | `/api/motoristas/{id}` | Consulta motorista |
| POST | `/api/fretes` | Cria frete PLANEJADO |
| GET | `/api/fretes` | Lista e filtra fretes |
| GET | `/api/fretes/{id}` | Consulta frete |
| PATCH | `/api/fretes/{id}/status` | Altera status |

### 1. Cadastrar veículo e motorista

```sh
curl -i -X POST http://localhost:8080/api/veiculos \
  -H 'Content-Type: application/json' \
  -d '{"placa":"ABC1D23","modelo":"Caminhão refrigerado"}'

curl -i -X POST http://localhost:8080/api/motoristas \
  -H 'Content-Type: application/json' \
  -d '{"nome":"Motorista Demo"}'
```

Cada criação retorna HTTP 201, o recurso e o cabeçalho `Location`. Copie os
UUIDs retornados para a próxima chamada. Repetir a placa retorna HTTP 409.

### 2. Criar um frete

Substitua os dois UUIDs abaixo pelos IDs criados:

```sh
curl -i -X POST http://localhost:8080/api/fretes \
  -H 'Content-Type: application/json' \
  -d '{
    "veiculoId":"UUID_DO_VEICULO",
    "motoristaId":"UUID_DO_MOTORISTA",
    "origem":"São Paulo",
    "destino":"Curitiba",
    "tipoCarga":"CONGELADA",
    "prazo":"2026-11-01T15:00:00Z",
    "custoContratado":1234.50
  }'
```

### 3. Listar e iniciar a viagem

```sh
curl 'http://localhost:8080/api/fretes?status=PLANEJADO&tipoCarga=CONGELADA&page=0&size=20'

curl -i -X PATCH http://localhost:8080/api/fretes/UUID_DO_FRETE/status \
  -H 'Content-Type: application/json' \
  -d '{"status":"EM_TRANSITO"}'
```

Para concluir, envie `ENTREGUE` ao mesmo endpoint. Para cancelar um frete ainda
PLANEJADO, envie `CANCELADO`. Não há edição geral ou exclusão nesta etapa.

## Regras e decisões

- PLANEJADO permite EM_TRANSITO ou CANCELADO. EM_TRANSITO permite ENTREGUE.
  ENTREGUE e CANCELADO são terminais. Repetir o estado atual retorna 409.
- Vários fretes podem ser planejados para um veículo; apenas um pode estar
  EM_TRANSITO. A entrega libera o veículo para o próximo frete.
- O motorista precisa existir. Nesta etapa não há restrição de viagens
  simultâneas por motorista; a regra acordada limita o veículo.
- Tipos de carga: GERAL, REFRIGERADA e CONGELADA. Custo em BRL, não negativo,
  com até 12 dígitos inteiros e 2 decimais; valores excedentes são rejeitados.
- Prazo exige data/hora com offset e retorna em UTC. Prazos passados são
  aceitos para cadastro histórico; detecção de atraso entra na T06.
- Placas brasileiras antigas e Mercosul são aceitas sem hífen; letras são
  convertidas para maiúsculas e espaços externos removidos. Nome, modelo,
  origem e destino também têm espaços externos removidos.
- `page` começa em zero; `size` vai de 1 a 100, padrão 20. A resposta contém
  `content`, `page`, `size`, `totalElements` e `totalPages`. Página excedente
  retorna lista vazia. O total de páginas para lista vazia é zero.
- Filtros de frete: `status`, `tipoCarga`, `veiculoId` e `motoristaId`, combinados
  com AND. Ordem estável: criação e ID decrescentes. Veículos usam placa e ID;
  motoristas usam nome e ID. A paginação é por offset, sem garantia de snapshot
  entre requisições diferentes quando ocorrem novas inserções.

## Consistência e erros

A migração V2 cria tabelas, chaves estrangeiras, restrições e um índice único
parcial para veículos com frete EM_TRANSITO. A atualização bloqueia a linha do
frete com `SELECT FOR UPDATE` durante a transação; o índice resolve a disputa
entre fretes diferentes pelo mesmo veículo. Uma falha desfaz a atualização.

As consultas paginadas executam contagem e leitura no mesmo snapshot com
REPEATABLE_READ. Os writes usam o isolamento padrão READ_COMMITTED do PostgreSQL.

O histórico do Flyway fica explicitamente no schema `public`. Isso evita que
um reinício procure o histórico no schema `logitrack`, cujo nome coincide com
o usuário do banco, e tente reaplicar a migração V1 já executada.

Entradas inválidas retornam 400; recursos e referências ausentes, 404;
transições proibidas, placas duplicadas e veículos em uso, 409. Erros usam
`application/problem+json` com `type`, `title`, `status` e `detail`. Validações
de campos incluem `errors`, sem retornar SQL ou detalhes internos do banco.

## Validação

Em 22/10/2026, `./mvnw --batch-mode --no-transfer-progress verify` terminou
com BUILD SUCCESS: 25 testes, zero falhas, zero erros e zero ignorados, usando
JDK 21 e PostgreSQL 17.6. O YAML do OpenAPI foi parseado e suas referências
locais verificadas.

Execute `./mvnw verify` com Docker ativo. Os testes HTTP usam PostgreSQL isolado
via Testcontainers e não gravam dados de demonstração no banco local.

A suíte cobre migrações, saúde, a matriz das 16 transições, criação e leitura,
normalização da placa, conversão de fuso, filtros, paginação, referências
ausentes, valores inválidos, duplicidade de placa, liberação de veículo após
entrega e concorrência. As disputas HTTP são disparadas por duas threads
sincronizadas e verificam uma resposta 200 e outra 409.

Não houve teste de carga nem alteração do frontend. Git está configurado;
esta etapa está na branch local `feat/t02-fretes`.

Na revisão do trabalho assistido por IA, uma string JSON incorreta do teste foi
corrigida antes da execução. A verificação de transições foi convertida para
uma tabela explícita de 16 resultados esperados, evitando reproduzir no teste
a condição booleana da implementação. A suíte completa foi executada novamente.
