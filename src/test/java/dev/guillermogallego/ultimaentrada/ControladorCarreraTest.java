package dev.guillermogallego.ultimaentrada;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
class ControladorCarreraTest {

    @Autowired
    MockMvc mvc;

    private static MockHttpServletRequestBuilder carrera(String estrategia, int compradores) {
        return post("/api/carreras").contentType(MediaType.APPLICATION_JSON).content("""
                {"estrategia": "%s", "compradores": %d, "aforo": 10, "servidores": 1, "pausaMs": 0}
                """.formatted(estrategia, compradores));
    }

    @Test
    void enumeraLasEstrategiasEnOrden() throws Exception {
        mvc.perform(get("/api/estrategias"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").value("sin-control"))
                .andExpect(jsonPath("$.length()").value(6));
    }

    @Test
    void cuentaLaVentaHastaElFinal() throws Exception {
        var enMarcha = mvc.perform(carrera("atomica", 100)).andExpect(request().asyncStarted()).andReturn();
        enMarcha.getAsyncResult(30_000);
        String eventos = mvc.perform(asyncDispatch(enMarcha)).andReturn().getResponse().getContentAsString();

        assertThat(eventos).contains("event:final").contains("\"entradas\":10");
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 5001})
    void rechazaCantidadesSinSentido(int compradores) throws Exception {
        mvc.perform(carrera("atomica", compradores)).andExpect(status().isBadRequest());
    }

    @Test
    void rechazaEstrategiasQueNoExisten() throws Exception {
        mvc.perform(carrera("magia", 10)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").value("No hay ninguna estrategia «magia»."));
    }
}
