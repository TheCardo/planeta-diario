# Especificação de Testes — O Planeta Diário

## 1. Regras de Negócio, Endpoints e Status HTTP Esperados (RF01–RF04 / UC01–UC13)

| RF | UC | ID | Funcionalidade | Regra de Negócio | Endpoint(s) | Status HTTP Esperados |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **RF01** (Gestão de Acesso) | **UC01** | F01 | Cadastro de Conta e Validação de Unicidade | Criar usuário com dados válidos; bloquear e-mail duplicado sem erro interno (HTTP 500), exibindo `"E-mail já em uso"`. | `POST /auth/register` | `201 Created`, `400 Bad Request`, `409 Conflict` |
| **RF01** (Gestão de Acesso) | **UC02**, **UC03** | F02 | Autenticação e Emissão de Token JWT | Validar credenciais cadastradas, emitir token JWT e armazená-lo no `localStorage`; suportar acesso a perfil autenticado/público conforme RBAC. | `POST /auth/login`<br>`GET /api/usuarios/me`<br>`PUT /api/usuarios/me`<br>`DELETE /api/usuarios/me`<br>`GET /api/usuarios/{username}` | `200 OK`, `204 No Content`, `400 Bad Request`, `401 Unauthorized` |
| **RF01** (Gestão de Acesso) | **UC04** | F03 | Logout e Invalidação de Sessão | Apagar JWT do `localStorage` imediatamente ao sair; bloquear acesso direto a rotas privadas (ex.: `/dossies/novo`) redirecionando para `/login`. | Ação de logout no frontend + rotas protegidas (`/api/**`) | `401 Unauthorized` (em tentativa de acesso privado após logout) |
| **RF02** (Dossiês Especializados) | **UC05** | F04 | Redação e Publicação de Dossiês | Apenas usuário autenticado (Criador de Conteúdo) publica dossiê; campos obrigatórios (ex.: título) não podem ficar em branco (`@NotBlank`), sem gravação indevida no banco. | `POST /api/publicacoes` | `201 Created`, `400 Bad Request`, `401 Unauthorized` |
| **RF02** (Dossiês Especializados) | **UC06** | F05 | Disparo Assíncrono de Notificação Pub/Sub | Ao publicar dossiê, disparar notificação assíncrona (Pub/Sub) sem bloquear a resposta da publicação. | `POST /api/publicacoes` (evento assíncrono interno) | `201 Created` |
| **RF02** (Dossiês Especializados) | **UC07** | F06 | Visualização Pública de Dossiês | Listar dossiês recentes, por notícia, por autor ou do próprio autor autenticado. | `GET /api/publicacoes/recentes`<br>`GET /api/publicacoes/noticia?url={url}`<br>`GET /api/publicacoes/autor/{username}`<br>`GET /api/publicacoes/meus-dossies` | `200 OK`, `401 Unauthorized` (`/meus-dossies`) |
| **RF02** (Dossiês Especializados) | **UC08** | F07 | Comentários em Dossiês por Usuários | Permitir criação de comentário validado (`@Valid`) por usuário autenticado e listagem pública por URL da notícia. | `POST /api/comentarios`<br>`GET /api/comentarios?urlNoticia={url}` | `201 Created`, `200 OK`, `400 Bad Request`, `401 Unauthorized` |
| **RF03** (Feed e Busca) | **UC09** | F08 | Renderização do Feed Principal de Notícias | Carregar e renderizar o feed principal de notícias sem falhas de layout. | `GET /api/news/top/{categoria}` | `200 OK`, `404 Not Found` |
| **RF03** (Feed e Busca) | **UC10** | F09 | Filtragem Dinâmica por Categorias | Filtrar notícias dinamicamente pela categoria selecionada. | `GET /api/news/top/{categoria}` | `200 OK`, `404 Not Found` |
| **RF03** (Feed e Busca) | **UC11** | F10 | Mecanismo de Busca Textual e Estados Vazios | Buscar notícias por termo; para consultas sem resultados, renderizar componente `"Empty State"` com `"Nenhuma notícia encontrada"`, sem HTTP 500 ou quebra de layout. | `GET /api/news/busca/{termo}` | `200 OK`, `404 Not Found` |
| **RF04** (Integração Externa) | **UC12** | F11 | Sincronização API GNews | Consumir dados externos da API GNews de forma confiável para alimentar feed e busca. | `GET /api/news/top/{categoria}`<br>`GET /api/news/busca/{termo}` (integração GNews) | `200 OK`, `404 Not Found` |
| **RF04** (Integração Externa) | **UC13** | F12 | Gerenciamento de Cache Local | Utilizar cache local no backend (e stubs no frontend em testes) como contingência contra esgotamento do limite diário da GNews API. | Camada de serviço/cache de `/api/news/**` | `200 OK` |

---

## 2. Especificação Resumida dos Casos de Teste (`CT-PD-001` a `CT-PD-006`)

### `CT-PD-001`: Cadastro de Conta com Dados Válidos (Vínculo: UC01)
- **Técnica:** Teste Funcional (Caixa-Preta) / Partição de Equivalência (Classe Válida)
- **Pré-condições:** Banco de dados operante e e-mail não existente na base.
- **Entradas:** `Nome="Ana Clara"`, `E-mail="anaclara@planetadiario.com"`, `Senha="Senha@123"`
- **Passos:**
  1. Acessar a tela inicial e clicar em `"Cadastrar"`.
  2. Preencher `"Nome Completo"` com `"Ana Clara"`.
  3. Preencher `"E-mail"` com `"anaclara@planetadiario.com"`.
  4. Preencher `"Senha"` e `"Confirmação"` com `"Senha@123"`.
  5. Clicar em `"Finalizar Cadastro"`.
- **Resultados Esperados:** Mensagem `"Conta criada com sucesso"`, redirecionamento para `/login`, retorno `HTTP 201` e conta persistida no banco.

### `CT-PD-002`: Falha no Cadastro com E-mail Duplicado (Vínculo: UC01)
- **Técnica:** Partição de Equivalência (Classe Inválida — Duplicidade)
- **Pré-condições:** E-mail `"redator@planetadiario.com"` já existe na base.
- **Entradas:** `E-mail="redator@planetadiario.com"`
- **Passos:**
  1. Acessar a tela de cadastro.
  2. Preencher os dados utilizando o e-mail `"redator@planetadiario.com"`.
  3. Clicar em `"Finalizar Cadastro"`.
- **Resultados Esperados:** Não retornar `HTTP 500`; rejeitar cadastro com `HTTP 409 Conflict` e exibir mensagem `"E-mail já em uso"`.

### `CT-PD-003`: Autenticação com Credenciais Válidas (Vínculo: UC02)
- **Técnica:** Teste Funcional (Caixa-Preta) / BDD (Behavior-Driven Development)
- **Pré-condições:** Usuário cadastrado no banco.
- **Entradas:** `E-mail="redator@planetadiario.com"`, `Senha="Redator@123"`
- **Passos:**
  1. Acessar `/login`.
  2. Inserir o e-mail e a senha cadastrados.
  3. Clicar em `"Entrar"`.
- **Resultados Esperados:** Retorno `HTTP 200 OK`, token JWT armazenado no `localStorage` e redirecionamento para o feed.
- **Cenário BDD (Gherkin):**
  - **Dado** que o usuário `"redator@planetadiario.com"` está cadastrado no sistema
  - **Quando** ele informa a senha `"Redator@123"` e aciona `"Entrar"`
  - **Então** o sistema retorna `HTTP 200 OK` com token JWT válido e redireciona para o feed

### `CT-PD-004`: Transição de Estado no Logout (Vínculo: UC04)
- **Técnica:** Análise de Transição de Estados (Autenticado -> Deslogado)
- **Pré-condições:** Usuário logado com JWT válido no `localStorage`.
- **Entradas:** N/A (Ação de clique)
- **Passos:**
  1. Clicar no avatar do usuário no cabeçalho.
  2. Clicar na opção `"Sair / Logout"`.
  3. Tentar acessar uma rota privada (ex.: `/dossies/novo`) diretamente pela URL.
- **Resultados Esperados:** JWT apagado imediatamente do `localStorage`; tentativa de acesso à rota privada redireciona para `/login` (`HTTP 401`).

### `CT-PD-005`: Publicação de Dossiê com Título em Branco (Vínculo: UC05)
- **Técnica:** Análise de Valor Limite (Limite Inferior — 0 caracteres)
- **Pré-condições:** Usuário logado como Criador de Conteúdo.
- **Entradas:** `Título=""` (vazio), `Categoria="Tecnologia"`, `Conteúdo="Texto longo"`
- **Passos:**
  1. Acessar a tela de redação.
  2. Deixar o título vazio (0 caracteres).
  3. Preencher os demais campos.
  4. Clicar em `"Publicar"`.
- **Resultados Esperados:** Interface impede submissão; backend rejeita com `HTTP 400 Bad Request` (`@NotBlank`); nenhuma gravação indevida ocorre no banco.

### `CT-PD-006`: Busca de Notícias com Termo Inexistente (Vínculo: UC11)
- **Técnica:** Partição de Equivalência (Classe Inválida / Consulta sem Resultados)
- **Pré-condições:** Feed carregado.
- **Entradas:** `Termo de busca="xyzqwertyunexistente"`
- **Passos:**
  1. Digitar um termo aleatório e inexistente no campo de busca.
  2. Pressionar `Enter`.
- **Resultados Esperados:** Interface renderiza componente `"Empty State"` com `"Nenhuma notícia encontrada"`, de forma fluida, sem erros `HTTP 500` ou quebra de layout.
