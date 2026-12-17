package dev.guillermogallego.ultimaentrada;

import static org.assertj.core.api.Assertions.assertThat;

import dev.guillermogallego.ultimaentrada.carrera.Carrera;
import dev.guillermogallego.ultimaentrada.carrera.Configuracion;
import dev.guillermogallego.ultimaentrada.carrera.Resultado;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** Cada prueba abre una venta de verdad contra PostgreSQL. */
@SpringBootTest
class CarreraTest {

    @Autowired
    Carrera carrera;

    private Resultado correr(String estrategia, int compradores, int aforo, int servidores) throws InterruptedException {
        return carrera.correr(new Configuracion(estrategia, compradores, aforo, servidores, 2), marcador -> {});
    }

    @ParameterizedTest
    @ValueSource(strings = {"serializable", "optimista", "pesimista", "atomica"})
    void vendeJustoElAforoAunqueHayaVariosServidores(String estrategia) throws InterruptedException {
        Resultado r = correr(estrategia, 600, 50, 3);

        assertThat(r.marcador().errores()).isZero();
        assertThat(r.deMas()).isZero();
        // Nadie se rinde mientras quedan entradas: si sobran, es que alguien ha chocado demasiado
        assertThat(r.entradas()).isEqualTo(50);
        assertThat(r.contador()).isEqualTo(50);
        assertThat(r.marcador().vendidas()).isEqualTo(50);
        assertThat(r.marcador().atendidos()).isEqualTo(600);
    }

    @ParameterizedTest
    @ValueSource(strings = {"cerrojo-java", "serializable", "optimista", "pesimista", "atomica"})
    void siHayParaTodosNadieSeQuedaFuera(String estrategia) throws InterruptedException {
        Resultado r = correr(estrategia, 40, 100, 1);

        assertThat(r.entradas()).isEqualTo(40);
        assertThat(r.contador()).isEqualTo(40);
        assertThat(r.marcador().agotadas()).isZero();
    }

    @Test
    void sinControlVendeDeMasYElContadorNoSeEntera() throws InterruptedException {
        Resultado r = correr("sin-control", 600, 50, 1);

        assertThat(r.deMas()).isPositive();
        assertThat(r.contador()).isLessThan(r.entradas());
    }

    @ParameterizedTest
    @CsvSource({"1, false", "2, true"})
    void elCerrojoDeJavaSoloSirveConUnServidor(int servidores, boolean vendeDeMas) throws InterruptedException {
        assertThat(correr("cerrojo-java", 600, 50, servidores).deMas() > 0).isEqualTo(vendeDeMas);
    }

    @Test
    void bloquearEvitaReintentosYNoBloquearLosProvoca() throws InterruptedException {
        assertThat(correr("pesimista", 300, 50, 1).marcador().reintentos()).isZero();
        assertThat(correr("optimista", 300, 50, 1).marcador().reintentos()).isPositive();
    }
}
