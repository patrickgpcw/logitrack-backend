# ADR 0002 — Sessões HTTP e autorização por recurso

Data: 06/12/2026. Status: aceito.

## Contexto

O MVP usa um backend modular e um Angular servido pelo mesmo domínio via proxy.
Precisamos demonstrar Spring Security e isolamento dos dados do motorista com
uma implementação pequena e verificável. JWT, refresh tokens e um provedor de
identidade externo não são necessários para esse fluxo local.

## Decisão

Usar Spring Security com autenticação por formulário processada pelo filtro
padrão, com respostas 204/401, sem redirecionamentos. As credenciais vêm do
PostgreSQL; BCrypt com custo 12 protege as senhas. Não há cadastro público de
usuários nem endpoint para conceder perfis.

A sessão fica na memória do backend, expira após 20 minutos de inatividade e é
invalidada no logout. O identificador é rotacionado ao autenticar. JSESSIONID
usa HttpOnly e SameSite=Lax; somente cookies identificam sessões, sem IDs em URL.
No HTTP local, Secure é false; em HTTPS deve-se definir SESSION_COOKIE_SECURE=true.
Reiniciar o backend encerra as sessões. Múltiplas instâncias exigirão uma decisão
futura sobre armazenamento compartilhado ou afinidade de sessão.

CSRF permanece habilitado para escritas, incluindo login e logout. O token é
armazenado na sessão, com a proteção de mascaramento padrão do Spring. O cliente
obtém o token via GET /api/auth/csrf e o envia no header X-CSRF-TOKEN. Depois de
login ou logout, precisa obter um token novo. O Angular da T05 deverá implementar
esse header; nesta estratégia não há cookie XSRF-TOKEN para leitura automática.

Não habilitar CORS: frontend e backend usam o mesmo domínio através de /api.
Não são emitidos headers permitindo origens externas. Requisições não
reconhecidas são negadas por padrão; /api/health e /api/auth/csrf são públicos.

As regras são aplicadas no filtro HTTP e nos métodos do serviço. OPERADOR pode
operar veículos, motoristas e fretes; MOTORISTA apenas consulta os próprios
fretes. O motoristaId de filtros não pode ampliar o vínculo do usuário: a
restrição ocorre antes da consulta, incluindo contagem e paginação. Consultar
um frete de outro motorista retorna 403. DIRETOR acessa apenas sua sessão nesta
etapa; indicadores agregados serão implementados na T07.

## Usuários de demonstração

O perfil demo cria quatro contas fictícias e dois motoristas. A criação é
idempotente e não redefine senhas existentes. As contas recebem demo=true e
não autenticam fora do perfil demo, mesmo que permaneçam no banco. As migrações
não inserem credenciais. Contas normais exigem provisionamento administrativo
fora da API, com hash e vínculo válidos.

## Consequências e limites

Uma sessão mantém o perfil carregado no login; mudar ou desabilitar a conta no
banco não revoga sessões já abertas imediatamente. Essas mudanças passam a valer
no próximo login; revogação central de sessões fica para uma evolução. A API
não fornece alteração de contas nesta etapa. Também não há recuperação de senha,
MFA, limitação de tentativas ou deploy de produção.

Referências: [sessões do Spring Security](https://docs.spring.io/spring-security/reference/servlet/authentication/session-management.html)
e [proteção CSRF](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html).
