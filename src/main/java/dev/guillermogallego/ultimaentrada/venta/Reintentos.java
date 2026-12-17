package dev.guillermogallego.ultimaentrada.venta;

import dev.guillermogallego.ultimaentrada.venta.Compra.Estado;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Supplier;

/** Repite una compra que ha chocado con otra, esperando cada vez un poco más. */
final class Reintentos {

    static final int MAXIMO = 60;
    private static final long PRIMERA_ESPERA_NS = 1_000_000;
    private static final long ESPERA_MAXIMA_NS = 50_000_000;

    private Reintentos() {}

    /** @param intento devuelve vacío si ha chocado y hay que volver a probar */
    static Compra hastaLograrlo(Supplier<Optional<Estado>> intento) {
        for (int n = 1; n <= MAXIMO; n++) {
            Optional<Estado> estado = intento.get();
            if (estado.isPresent()) return new Compra(estado.get(), n);
            esperar(n);
        }
        return new Compra(Estado.RENDIDA, MAXIMO);
    }

    /** Al azar dentro del margen: si todos esperasen lo mismo, volverían a chocar juntos. */
    private static void esperar(int intento) {
        long margen = Math.min(ESPERA_MAXIMA_NS, PRIMERA_ESPERA_NS << Math.min(intento, 16));
        LockSupport.parkNanos(ThreadLocalRandom.current().nextLong(margen));
    }
}
