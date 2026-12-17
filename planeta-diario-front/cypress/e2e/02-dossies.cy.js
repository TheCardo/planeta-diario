// Funcionalidade 2 - Dossies (UC05) | CT-PD-005

const abrirNoticiaComoCriador = () => {
  cy.intercept('GET', '**/api/usuarios/me', {
    statusCode: 200,
    body: { id: 'u1', nome: 'Redator', username: 'redator', tipo: 'CRIADOR_DE_CONTEUDO' },
  });
  cy.intercept('GET', '**/api/publicacoes/noticia*', { statusCode: 200, body: [] });
  cy.intercept('POST', '**/api/publicacoes', { statusCode: 201, body: {} }).as('publicar');

  cy.visit('/noticia', {
    onBeforeLoad: (win) => {
      win.localStorage.setItem('token', 'aaa.bbb.ccc');
      win.sessionStorage.setItem(
        'noticiaAtual',
        JSON.stringify({ id: 'https://exemplo.com/n1', titulo: 'Noticia Mock', resumo: 'Resumo', autor: 'Agencia', imagem: '' }),
      );
    },
  });
};

describe('Funcionalidade 2 - Dossies', () => {
  beforeEach(() => {
    abrirNoticiaComoCriador();
    cy.contains('Redigir Novo Dossiê').should('be.visible');
  });

  it('CT-PD-005: titulo vazio e bloqueado na UI (sem POST)', () => {
    cy.get('textarea').type('Texto longo');
    cy.contains('button', 'Publicar Dossiê').click();

    cy.get('input[placeholder^="Título"]').then(($i) => {
      expect($i[0].checkValidity(), 'campo titulo invalido').to.be.false;
    });
    cy.get('@publicar.all').should('have.length', 0);
    cy.location('pathname').should('eq', '/noticia');
  });

  it('CT-PD-005 (variante): titulo so com espacos tambem deve ser bloqueado', () => {
    cy.get('input[placeholder^="Título"]').type('     ');
    cy.get('textarea').type('Texto longo');
    cy.contains('button', 'Publicar Dossiê').click();
    cy.get('@publicar.all').should('have.length', 0);
  });
});
