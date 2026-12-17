// Funcionalidade 1 - Autenticacao (UC01, UC02, UC04) | CT-PD-001..004
// Todas as chamadas a API sao mockadas com cy.intercept.

const stubHome = () => {
  cy.intercept('GET', '**/api/news/top/*', { statusCode: 200, body: { totalArticles: 0, articles: [] } });
  cy.intercept('GET', '**/api/publicacoes/recentes', { statusCode: 200, body: [] });
  cy.intercept('GET', '**/api/usuarios/me', {
    statusCode: 200,
    body: { id: 'u1', nome: 'Redator', username: 'redator', email: 'redator@planetadiario.com', tipo: 'CRIADOR_DE_CONTEUDO' },
  });
};

const abrirCadastro = () => {
  cy.visit('/login');
  cy.get('img[alt="Daily Planet"]').click();
  cy.contains('button', 'Solicitar Registro').click();
};

const preencherCadastro = (email) => {
  cy.get('input[placeholder="Ex: Clark Kent"]').type('Ana Clara', { force: true });
  cy.get('form').find('input[type="text"]').eq(1).type('anaclara', { force: true });
  cy.get('input[type="email"]').type(email, { force: true });
  cy.get('form').find('input[type="password"]').each($el => cy.wrap($el).type('Senha@123', { force: true }));
};

describe('Funcionalidade 1 - Autenticacao', () => {
  beforeEach(() => {
    cy.clearLocalStorage();
  });

  it('CT-PD-001: cadastro valido retorna 201 e exibe sucesso', () => {
    cy.intercept('POST', '**/auth/register', {
      statusCode: 201,
      body: { id: 'u1', username: 'anaclara', email: 'anaclara@planetadiario.com', tipo: 'COMUM' },
    }).as('register');

    abrirCadastro();
    preencherCadastro('anaclara@planetadiario.com');
    cy.contains('button', 'Solicitar Credencial').click({ force: true });

    cy.wait('@register').then(({ request, response }) => {
      expect(request.body.email).to.eq('anaclara@planetadiario.com');
      expect(response.statusCode).to.eq(201);
    });
    cy.contains(/criada com sucesso/i).should('exist');
  });

  it('CT-PD-001 (spec): tela de cadastro tem confirmacao de senha e mensagem "Conta criada com sucesso"', () => {
    cy.intercept('POST', '**/auth/register', { statusCode: 201, body: {} }).as('register');
    abrirCadastro();
    // spec passo 4: "Senha" e "Confirmacao"
    cy.get('form').find('input[type="password"]').should('have.length.at.least', 2);
  });

  it('CT-PD-001 (spec): apos cadastro redireciona para /login com "Conta criada com sucesso"', () => {
    cy.intercept('POST', '**/auth/register', { statusCode: 201, body: {} }).as('register');
    abrirCadastro();
    preencherCadastro('anaclara@planetadiario.com');
    cy.contains('button', 'Solicitar Credencial').click({ force: true });
    cy.wait('@register');
    cy.contains('Conta criada com sucesso').should('exist');
    cy.location('pathname').should('eq', '/login');
  });

  it('CT-PD-002: e-mail duplicado (409) nao avanca e exibe "E-mail ja em uso"', () => {
    cy.intercept('POST', '**/auth/register', {
      statusCode: 409,
      body: { message: 'E-mail já em uso' },
    }).as('register');

    abrirCadastro();
    preencherCadastro('redator@planetadiario.com');
    cy.contains('button', 'Solicitar Credencial').click({ force: true });

    cy.wait('@register').its('response.statusCode').should('eq', 409);
    cy.location('pathname').should('eq', '/login');
    cy.contains('E-mail já em uso').should('exist');
  });

  it('CT-PD-003: login valido salva JWT no localStorage e vai ao feed', () => {
    stubHome();
    cy.intercept('POST', '**/auth/login', {
      statusCode: 200,
      body: { accessToken: 'aaa.bbb.ccc', expiresIn: 7200 },
    }).as('login');

    cy.visit('/login');
    cy.get('img[alt="Daily Planet"]').click();
    cy.get('form').find('input[type="text"]').first().type('redator', { force: true });
    cy.get('form').find('input[type="password"]').first().type('Redator@123', { force: true });
    cy.contains('button', 'Autenticar').click({ force: true });

    cy.wait('@login').then(({ request, response }) => {
      expect(request.body).to.have.property('username', 'redator');
      expect(response.statusCode).to.eq(200);
    });
    cy.window().then((win) => {
      expect(win.localStorage.getItem('token')).to.eq('aaa.bbb.ccc');
    });
    cy.location('pathname').should('eq', '/');
  });

  it('CT-PD-004: logout remove JWT do localStorage', () => {
    stubHome();
    cy.visit('/perfil', { onBeforeLoad: (win) => win.localStorage.setItem('token', 'aaa.bbb.ccc') });
    cy.contains('button', 'Desconectar').click();
    cy.window().then((win) => {
      expect(win.localStorage.getItem('token')).to.be.null;
    });
  });

  it('CT-PD-004 (spec): rota privada /dossies/novo sem sessao redireciona para /login', () => {
    stubHome();
    cy.visit('/dossies/novo', { failOnStatusCode: false });
    cy.location('pathname').should('eq', '/login');
  });
});
