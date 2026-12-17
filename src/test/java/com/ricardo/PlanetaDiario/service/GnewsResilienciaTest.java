package com.ricardo.PlanetaDiario.service;

import com.ricardo.PlanetaDiario.client.GnewsClient;
import com.ricardo.PlanetaDiario.controller.NoticiaController;
import com.ricardo.PlanetaDiario.dto.NoticiaResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

@WebMvcTest(NoticiaController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({GnewsServiceImpl.class, GnewsResilienciaTest.CacheConfig.class})
class GnewsResilienciaTest {

    @org.springframework.boot.test.context.TestConfiguration
    @EnableCaching
    static class CacheConfig {
        @Bean
        CacheManager cacheManager() {
            return new ConcurrentMapCacheManager("topHeadlines");
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GnewsClient gnewsClient;

    @Autowired
    private NoticiaService noticiaService;

    @Test
    @DisplayName("GNews 429 com cache quente: serve cache local (HTTP 200)")
    void gnews429_comCacheQuente_servePeloCache() throws Exception {
        var quente = new NoticiaResponse(1, List.of());
        when(gnewsClient.getNoticiasPorCategoriasEmAlta("technology"))
                .thenReturn(quente)
                .thenThrow(new HttpClientErrorException(HttpStatus.TOO_MANY_REQUESTS));

        // 1a chamada popula cache
        assertNotNull(noticiaService.buscarNoticiasPorCategoriasEmAlta("tecnologia"));
        // 2a chamada: cache atende, GNews nao e consultada
        assertEquals(quente, noticiaService.buscarNoticiasPorCategoriasEmAlta("tecnologia"));
        mockMvc.perform(get("/api/news/top/tecnologia"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
    }

    @Test
    @DisplayName("GNews 429 sem cache: resposta tratada (200 [] ou 503/429), nunca 404/500")
    void gnews429_semCache_respostaTratada() throws Exception {
        when(gnewsClient.getNoticiasPorCategoriasEmAlta("sports"))
                .thenThrow(new HttpClientErrorException(HttpStatus.TOO_MANY_REQUESTS));

        int status;
        String body = "";
        try {
            var res = mockMvc.perform(get("/api/news/top/esportes")).andReturn().getResponse();
            status = res.getStatus();
            body = res.getContentAsString();
        } catch (Exception e) {
            status = 500; // excecao propagada
        }
        assertNotEquals(500, status, "BUG: 429 da GNews gera HTTP 500 nao tratado");
        assertNotEquals(404, status, "BUG: 429 da GNews e convertido em 404 (resultado nulo)");
        assertTrue(status == 503 || status == 429
                        || (status == 200 && body.replaceAll("\\s", "").contains("\"articles\":[]")),
                "Esperado 200 com lista vazia ou 503/429; obtido " + status);
    }

    @Test
    @DisplayName("GNews 429 em busca por termo: resposta tratada, nunca 404/500")
    void gnews429_buscaPorTermo_respostaTratada() throws Exception {
        when(gnewsClient.getNoticiasPorTermoDeCategoria("brasil"))
                .thenThrow(new HttpClientErrorException(HttpStatus.TOO_MANY_REQUESTS));

        int status;
        try {
            status = mockMvc.perform(get("/api/news/busca/brasil")).andReturn().getResponse().getStatus();
        } catch (Exception e) {
            status = 500;
        }
        assertTrue(status == 503 || status == 429 || status == 200,
                "Esperado 200 ([]), 503 ou 429; obtido " + status);
    }
}
