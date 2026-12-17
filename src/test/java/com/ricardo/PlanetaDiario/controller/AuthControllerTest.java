package com.ricardo.PlanetaDiario.controller;

import com.ricardo.PlanetaDiario.entities.Usuario;
import com.ricardo.PlanetaDiario.entities.enums.TipoUsuario;
import com.ricardo.PlanetaDiario.repository.UsuarioRepository;
import com.ricardo.PlanetaDiario.service.AuthServiceImpl;
import com.ricardo.PlanetaDiario.service.JwtService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(AuthServiceImpl.class)
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UsuarioRepository usuarioRepository;

    @MockitoBean
    private BCryptPasswordEncoder passwordEncoder;

    @MockitoBean
    private JwtService jwtService;

    private static final String CADASTRO_JSON = """
            {"nome":"Ana Clara","username":"anaclara","email":"anaclara@planetadiario.com",
             "senha":"Senha@123","tipo":"COMUM"}
            """;

    @Test
    @DisplayName("CT-PD-001: cadastro valido retorna 201")
    void ctPd001_cadastroValido_retorna201() throws Exception {
        when(usuarioRepository.existsByEmail(anyString())).thenReturn(false);
        when(usuarioRepository.existsByUsername(anyString())).thenReturn(false);
        when(passwordEncoder.encode(anyString())).thenReturn("hash");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> {
            Usuario u = inv.getArgument(0);
            u.setId(UUID.randomUUID());
            return u;
        });

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CADASTRO_JSON))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("CT-PD-002: e-mail duplicado retorna 409, nunca 500")
    void ctPd002_emailDuplicado_retorna409() throws Exception {
        when(usuarioRepository.existsByEmail("anaclara@planetadiario.com")).thenReturn(true);

        int status;
        try {
            MvcResult result = mockMvc.perform(post("/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(CADASTRO_JSON)).andReturn();
            status = result.getResponse().getStatus();
        } catch (Exception e) {
            // excecao nao tratada propaga no MockMvc: equivale a HTTP 500 em producao
            status = 500;
        }
        assertNotEquals(500, status, "BUG: excecao nao tratada resulta em HTTP 500");
        assertTrue(status == 409, "Esperado 409 Conflict, obtido " + status);
    }

    @Test
    @DisplayName("CT-PD-003: login valido retorna 200 + JWT (fluxo real por username)")
    void ctPd003_loginValido_retorna200EJwt() throws Exception {
        Usuario usuario = new Usuario();
        usuario.setId(UUID.randomUUID());
        usuario.setUsername("redator");
        usuario.setSenha("hash");
        usuario.setTipo(TipoUsuario.CRIADOR_DE_CONTEUDO);

        when(usuarioRepository.findByUsername("redator")).thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("Redator@123", "hash")).thenReturn(true);
        when(jwtService.gerarToken(usuario)).thenReturn("aaa.bbb.ccc");
        when(jwtService.getExpiracaoEmSegundos()).thenReturn(7200L);

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"redator\",\"password\":\"Redator@123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value(org.hamcrest.Matchers.matchesPattern("^[^.]+\\.[^.]+\\.[^.]+$")));
    }

    @Test
    @DisplayName("CT-PD-003 (divergencia): spec exige login por e-mail; codigo aceita so username")
    void ctPd003_loginPorEmail_deveSerAceito() throws Exception {
        Usuario usuario = new Usuario();
        usuario.setId(UUID.randomUUID());
        usuario.setUsername("redator");
        usuario.setEmail("redator@planetadiario.com");
        usuario.setSenha("hash");
        usuario.setTipo(TipoUsuario.CRIADOR_DE_CONTEUDO);

        when(usuarioRepository.findByEmail("redator@planetadiario.com")).thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("Redator@123", "hash")).thenReturn(true);
        when(jwtService.gerarToken(usuario)).thenReturn("aaa.bbb.ccc");

        int status;
        try {
            status = mockMvc.perform(post("/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"redator@planetadiario.com\",\"password\":\"Redator@123\"}"))
                    .andReturn().getResponse().getStatus();
        } catch (Exception e) {
            status = 500;
        }
        assertTrue(status == 200,
                "DEFEITO: spec exige login por e-mail; LoginRequest so aceita username. Status=" + status);
    }
}
