package com.ricardo.PlanetaDiario.controller;

import com.ricardo.PlanetaDiario.dto.PublicacaoRequest;
import com.ricardo.PlanetaDiario.service.PublicacaoService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@WebMvcTest(PublicacaoController.class)
@AutoConfigureMockMvc(addFilters = false)
class PublicacaoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PublicacaoService publicacaoService;

    @Test
    @DisplayName("CT-PD-005: titulo vazio retorna 400 e nao grava, nunca 500/201")
    void ctPd005_tituloVazio_retorna400() throws Exception {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "none")
                .subject(UUID.randomUUID().toString())
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();
        var auth = new JwtAuthenticationToken(jwt, AuthorityUtils.NO_AUTHORITIES);

        int status;
        try {
            status = mockMvc.perform(post("/api/publicacoes")
                            .principal(auth)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"titulo\":\"\",\"conteudo\":\"Texto longo\",\"noticiaUrlRef\":\"http://x\"}"))
                    .andReturn().getResponse().getStatus();
        } catch (Exception e) {
            status = 500;
        }

        verify(publicacaoService, never()).criarPublicacao(any(PublicacaoRequest.class), any(UUID.class));
        assertEquals(400, status, "BUG: titulo em branco nao e validado (@Valid ausente). Status=" + status);
    }
}
