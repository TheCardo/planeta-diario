// Funcionalidade 3 - Feed e Busca (UC09, UC11) | CT-PD-006
// GNews API 100% mockada para nao consumir cota.

const artigos = Array.from({ length: 10 }, (_, i) => ({
  id: `id${i}`,
  title: `Manchete Mock ${i}`,
  description: `Resumo mock ${i}`,
  url: `https://exemplo.com/n${i}`,
  image: '',
  publishedAt: '2026-11-30T12:00:00Z',
  source: { name: 'Fonte Mock', url: 'https://exemplo.com' },
}));

describe('Funcionalidade 3 - Feed e Busca', () => {
  beforeEach(() => {
    cy.clearLocalStorage();
    cy.intercept('GET', '**/api/publicacoes/recentes', {
      statusCode: 200,
      body: [{ id: 'd1', titulo: 'Dossie Mock', autorNome: 'Redator', autorUsername: 'redator', noticiaUrlRef: 'https://exemplo.com/n1' }],
    }).as('recentes');
  });

  it('UC09: carrega o feed principal com manchete, secundarias e dossies', () => {
    cy.intercept('GET', '**/api/news/top/general', { statusCode: 200, body: { totalArticles: 10, articles: artigos } }).as('top');
    cy.visit('/');
    cy.wait('@top');
    cy.contains('h1', 'Manchete Mock 0').should('be.visible');
    cy.contains('h3', 'Manchete Mock 1').should('be.visible');
    cy.contains('Dossie Mock').should('be.visible');
  });

  it('UC10: troca de categoria dispara GET /api/news/top/technology', () => {
    cy.intercept('GET', '**/api/news/top/*', { statusCode: 200, body: { totalArticles: 10, articles: artigos } }).as('top');
    cy.visit('/');
    cy.wait('@top');
    cy.contains('button', 'Tecnologia').click();
    cy.wait('@top').its('request.url').should('include', '/api/news/top/technology');
  });

  it('GNews 429: feed cai para modo de contingencia sem quebrar o layout', () => {
    cy.intercept('GET', '**/api/news/top/*', { statusCode: 429, body: { message: 'limit' } }).as('top');
    cy.visit('/');
    cy.wait('@top');
    cy.contains('MODO OFFLINE').should('be.visible');
    cy.contains('O Planeta Diário').should('be.visible');
  });

  it('CT-PD-006: busca por termo inexistente exibe Empty State', () => {
    cy.intercept('GET', '**/api/news/top/*', { statusCode: 200, body: { totalArticles: 10, articles: artigos } });
    cy.intercept('GET', '**/api/news/busca/*', { statusCode: 200, body: { totalArticles: 0, articles: [] } }).as('busca');
    cy.visit('/');

    cy.get('input[type="search"], input[placeholder*="usca" i], input[placeholder*="esquis" i]', { timeout: 3000 })
      .should('exist')
      .first()
      .type('xyzqwertyunexistente{enter}');

    cy.wait('@busca');
    cy.contains('Nenhuma notícia encontrada').should('be.visible');
    cy.contains('O Planeta Diário').should('be.visible');
  });
});
