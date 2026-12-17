# Documentação de Testes — O Planeta Diário

---

## 1. Visão Geral e Arquitetura do Sistema Testado

### 1.1 Problema Resolvido
O **Planeta Diário** é uma plataforma digital que integra notícias globais em tempo real com análises técnicas de especialistas. Para combater a desinformação e contextualizar manchetes brutas, o sistema oferece um ecossistema de **Dossiês**, no qual criadores de conteúdo qualificados (jornalistas, médicos, engenheiros, juristas, entre outros) publicam análises fundamentadas vinculadas às notícias do dia, enquanto leitores acompanham o feed e interagem por meio de comentários.

### 1.2 Stack Tecnológica
- **Backend:** Java 21, Spring Boot 3.5.6 (`spring-boot-starter-web`, `spring-boot-starter-data-jpa`, `spring-boot-starter-security`, `spring-boot-starter-validation`, `spring-boot-starter-oauth2-resource-server`, `spring-boot-starter-actuator`), Lombok e Spring Cache (`@Cacheable` / `@CacheEvict`).
- **Banco de Dados:** PostgreSQL (versão 16.14 observada em execução de regressão, gerenciado via Hibernate 6.6 / Spring Data JPA e pool HikariCP).
- **Segurança:** Autenticação *stateless* com JWT assinado assimetricamente via chaves RSA (`app.key` e `app.pub`) e senhas protegidas com `BCryptPasswordEncoder`.
- **Frontend:** Vue.js 3 (`^3.5.32`), Vite (`^8.0.8`), Vue Router (`^5.0.4`), Pinia (`^3.0.4`), Axios (`^1.16.0`) e Tailwind CSS (`^4.3.0`).
- **Integração Externa:** GNews API v4 (`/top-headlines` e `/search`).
- **Automação de Testes:** JUnit 5, Mockito, Spring MockMvc e Cypress `16.2.0` (Electron 146 headless / Node `v26.1.0`).

### 1.3 Fluxo entre Frontend, API REST e GNews API
1. **Frontend (SPA Vue.js):** Consome a API REST do backend por meio do cliente Axios configurado em `planeta-diario-front/src/services/api.js` (`baseURL` dinâmica na porta `8080`). Interceptores de requisição anexam automaticamente o header `Authorization: Bearer <token>` armazenado no `localStorage` para rotas protegidas (excluindo `/auth/**` e `/api/news/**`), e interceptores de resposta removem o token em caso de `401 Unauthorized`.
2. **API REST (Spring Boot):**
   - `SecurityConfig` define política `STATELESS`, libera `/auth/**`, `GET /api/news/**`, `GET /api/publicacoes/recentes` e requisições `OPTIONS`, exigindo autenticação JWT para os demais endpoints.
   - Controllers (`AuthController`, `PublicacaoController`, `ComentarioController`, `UsuarioController`, `NoticiaController`) validam entradas com Jakarta Validation (`@Valid`) e delegam regras de negócio às camadas de serviço.
   - `GlobalExceptionHandler` (`@RestControllerAdvice`) padroniza respostas de erro (`400`, `401`, `409`, `429`, `503`).
3. **Integração GNews API:** `NoticiaController` (`/api/news/top/{categoria}` e `/api/news/busca/{termo}`) aciona `GnewsServiceImpl`, que utiliza cache local (`topHeadlines`) antes de consultar `GnewsClient` via `RestTemplate` nos endpoints externos da GNews. Caso a GNews falhe ou retorne `429 Too Many Requests` e o frontend receba erro, `HomePage.vue` ativa o modo de contingência (`MODO OFFLINE`) mantendo o layout íntegro.

---

## 2. Módulos e Fluxos Avaliados (RF01 a RF04)

| Requisito | Casos de Uso | Módulo / Fluxo | Comportamento Verificado |
| :--- | :--- | :--- | :--- |
| **RF01 — Gestão de Acesso** | UC01, UC02, UC03, UC04 | Cadastro, Autenticação JWT, Perfil e Logout | Cadastro com validação de unicidade de e-mail/username (`POST /auth/register`, retorno `201` ou `409` sem `500`), confirmação de senha e redirecionamento para `/login`. Login aceita `username` ou `email` (`POST /auth/login`), retorna `accessToken` JWT (`200 OK`) salvo no `localStorage`. Logout remove o token e redireciona para `/login`; rotas privadas (`/perfil`, `/dossies/novo`) bloqueiam acesso sem sessão via `router.beforeEach`. |
| **RF02 — Dossiês Especializados** | UC05, UC06, UC07, UC08 | Publicação, Validação, Eventos Pub/Sub e Comentários | Criação de dossiês em `POST /api/publicacoes` restrita a usuários autenticados, com `@Valid` em `PublicacaoRequest` (`@NotBlank` para `titulo`, `conteudo` e `noticiaUrlRef`) e bloqueio prévio no frontend (`NoticiaPage.vue`) para campos vazios ou apenas espaços. Publicação dispara `NovaPublicacaoEvent` via `ApplicationEventPublisher` (Pub/Sub) e invalida caches (`@CacheEvict`). Listagem pública e comentada via endpoints de publicações e comentários. |
| **RF03 — Feed e Busca** | UC09, UC10, UC11 | Feed Principal, Categorias e Busca Textual | Renderização da manchete principal, notícias secundárias e dossiês recentes (`GET /api/news/top/general` e `GET /api/publicacoes/recentes`). Troca dinâmica de categoria (ex.: `Tecnologia` -> `GET /api/news/top/technology`). Campo de busca textual em `HomePage.vue` dispara `GET /api/news/busca/{termo}` e renderiza componente de **Empty State** (`"Nenhuma notícia encontrada"`) quando `articles` retorna vazio, sem quebra de layout. |
| **RF04 — Integração Externa** | UC12, UC13 | Sincronização GNews, Cache Local e Contingência | Consumo dos endpoints da GNews com tradução de categorias PT->EN em `GnewsServiceImpl`. Cache `@Cacheable("topHeadlines")` aplicado tanto para categorias quanto para buscas por termo (`key = "'busca:' + #termo"`). Tratamento de `RestClientException` / `429` no `GlobalExceptionHandler` (`429`/`503`, evitando `500`) e fallback visual `MODO OFFLINE` no frontend. |

---

## 3. Estratégia e Automação de Testes (IEEE 829)

A especificação documentada em `docs/ESPECIFICACAO_TESTES.md` segue a estrutura da norma **IEEE 829** (rastreabilidade entre requisitos RF01–RF04, casos de uso UC01–UC13 e casos de teste `CT-PD-001` a `CT-PD-006`), combinando técnicas de caixa-preta e testes automatizados em dois níveis:

### 3.1 Técnicas de Teste Aplicadas
- **Partição de Equivalência:**
  - *Classe Válida:* Cadastro com dados inéditos (`CT-PD-001`) e autenticação com credenciais válidas (`CT-PD-003`).
  - *Classe Inválida:* Cadastro com e-mail já existente esperando `409 Conflict` (`CT-PD-002`) e busca textual por termo inexistente esperando Empty State (`CT-PD-006`).
- **Análise de Valor Limite:**
  - *Limite Inferior (0 caracteres / apenas espaços):* Tentativa de publicação de dossiê com título vazio ou preenchido apenas com espaços (`CT-PD-005`), validando rejeição na UI e retorno `400 Bad Request` no backend.
- **Análise de Transição de Estados:**
  - *Autenticado -> Deslogado (`CT-PD-004`):* Remoção imediata do JWT do `localStorage` no logout e bloqueio subsequente de acesso direto à rota privada `/dossies/novo` com redirecionamento para `/login`.
- **BDD (Behavior-Driven Development):**
  - Cenário Dado/Quando/Então aplicado ao fluxo de autenticação (`CT-PD-003`).

### 3.2 Testes Unitários e de Integração (Backend)
Executados com Maven Surefire (`JUnit 5`, `Mockito` e `MockMvc` via `@WebMvcTest` / `@SpringBootTest`):
- `AuthControllerTest` (4 testes): valida `CT-PD-001` (`201 Created`), `CT-PD-002` (`409 Conflict`, garantindo ausência de `500`), `CT-PD-003` por `username` (`200 OK` + formato JWT) e `CT-PD-003` por `email`.
- `PublicacaoControllerTest` (1 teste): valida `CT-PD-005` garantindo `400 Bad Request` e que `publicacaoService.criarPublicacao` nunca seja invocado com título vazio.
- `GnewsResilienciaTest` (3 testes): valida cache quente servindo `200 OK` mesmo após `429` subsequente no `GnewsClient`, e tratamento controlado (`200 []`, `429` ou `503`, nunca `404`/`500`) para `429` sem cache em `/api/news/top/{categoria}` e `/api/news/busca/{termo}`.
- `PlanetaDiarioApplicationTests` (1 teste): valida inicialização completa do contexto Spring Boot com JPA/Hibernate e conexão PostgreSQL.

### 3.3 Testes End-to-End (Frontend — Cypress 16.2.0)
Executados em `planeta-diario-front/cypress/e2e/` com chamadas à API isoladas via `cy.intercept` (evitando consumo de cota da GNews):
- `01-autenticacao.cy.js` (7 testes): cobre `CT-PD-001` (sucesso, confirmação de senha, redirecionamento para `/login`), `CT-PD-002` (bloqueio com `409` e `"E-mail já em uso"`), `CT-PD-003` (JWT no `localStorage` e ida ao feed) e `CT-PD-004` (logout e proteção de `/dossies/novo`).
- `02-dossies.cy.js` (2 testes): cobre `CT-PD-005` com título vazio e variante com título contendo apenas espaços, garantindo bloqueio na UI sem disparo de `POST /api/publicacoes`.
- `03-feed-busca.cy.js` (4 testes): cobre `UC09` (feed com manchete, secundárias e dossiês), `UC10` (filtro para categoria `Tecnologia`), contingência em `429` da GNews (`MODO OFFLINE`) e `CT-PD-006` (Empty State `"Nenhuma notícia encontrada"`).

---

## 4. Evolução dos Resultados (Antes vs. Depois)

Durante a execução da suíte de testes contra o código original, foram identificados **8 defeitos (`DEF-001` a `DEF-008`)** entre backend e frontend. A tabela abaixo resume cada defeito, o comportamento anterior, a correção aplicada e o estado após a regressão:

| ID | Defeito Identificado (Antes) | Correção Aplicada (Depois) |
| :--- | :--- | :--- |
| **DEF-001** | `AuthServiceImpl.registrar()` lançava `IllegalArgumentException` para e-mail/username duplicado sem tratamento global, gerando `HTTP 500`; `AuthPage.vue` exibia erro genérico. | Criada `UsuarioDuplicadoException` e `GlobalExceptionHandler` retornando `HTTP 409 Conflict` (`"E-mail já em uso"`); `AuthPage.vue` trata explicitamente o status `409`. |
| **DEF-002** | Tela de cadastro (`AuthPage.vue`) não possuía campo de confirmação de senha, exibindo mensagem divergente da especificação e sem redirecionar para `/login`. | Adicionado campo `confirmacaoSenha` com validação de igualdade, mensagem `"Conta criada com sucesso!..."` e `router.push('/login')`. |
| **DEF-003** | `LoginRequest` e `AuthServiceImpl.login()` aceitavam apenas `username`, falhando na especificação de login por `email`. | `LoginRequest` passou a aceitar `username` e `email` via `identificador()`; `AuthServiceImpl` consulta `findByUsername(...).or(() -> findByEmail(...))`. |
| **DEF-004** | Logout em `ProfilePage.vue` redirecionava para `/` e `router/index.js` não protegia `/perfil` nem declarava/protegia `/dossies/novo`. | `ProfilePage.vue` redireciona para `/login` no logout; `router/index.js` adicionou `/dossies/novo`, `meta: { requiresAuth: true }` e guardião `router.beforeEach`. |
| **DEF-005** | `PublicacaoController.criar()` não possuía `@Valid` (ignorando `@NotBlank`), e `NoticiaPage.vue` permitia submissão com título/conteúdo em branco ou só espaços. | Adicionado `@Valid` no controller + handler `MethodArgumentNotValidException` (`400 Bad Request`) em `GlobalExceptionHandler`; `NoticiaPage.vue` valida `.trim()` antes do `POST`. |
| **DEF-006** | `HomePage.vue` não possuía barra de busca textual nem estado visual para consultas sem resultados (`Empty State`). | Adicionado `<input type="search">` conectado a `/api/news/busca/{termo}` e bloco `buscaVazia` exibindo `"Nenhuma notícia encontrada"`. |
| **DEF-007** | `GnewsServiceImpl.buscarNoticiasPorTermo()` não utilizava cache local, consumindo cota da GNews a cada busca repetida. | Adicionada anotação `@Cacheable(value = "topHeadlines", key = "'busca:' + #termo")` em `GnewsServiceImpl`. |
| **DEF-008** | Exceções da GNews API (`RestClientException` / `429 Too Many Requests`) não eram tratadas pelo `GlobalExceptionHandler`, podendo resultar em `HTTP 500` ou `404`. | Adicionado `@ExceptionHandler(RestClientException.class)` em `GlobalExceptionHandler` retornando `429` ou `503` de forma controlada. |

### 4.1 Métricas Finais de Regressão

Os logs finais de execução comprovam **100% de aprovação** após as correções:

| Suíte | Fonte do Registro | Executados | Aprovados | Falhas / Erros / Ignorados | Tempo Total |
| :--- | :--- | :---: | :---: | :---: | :---: |
| **Backend (Maven / JUnit 5)** | `target/regression_backend.log` | 9 | 9 | 0 | 15,143 s |
| — `AuthControllerTest` | | 4 | 4 | 0 | 5,335 s |
| — `PublicacaoControllerTest` | | 1 | 1 | 0 | 0,729 s |
| — `PlanetaDiarioApplicationTests` | | 1 | 1 | 0 | 5,849 s |
| — `GnewsResilienciaTest` | | 3 | 3 | 0 | 0,595 s |
| **Frontend (Cypress 16.2.0)** | `planeta-diario-front/cypress-regression.log` | 13 | 13 | 0 | 14 s |
| — `01-autenticacao.cy.js` | | 7 | 7 | 0 | 9 s |
| — `02-dossies.cy.js` | | 2 | 2 | 0 | 1 s |
| — `03-feed-busca.cy.js` | | 4 | 4 | 0 | 3 s |
| **Total Consolidado** | | **22** | **22** | **0** | — |
