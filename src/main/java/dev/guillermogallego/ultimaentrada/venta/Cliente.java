package dev.guillermogallego.ultimaentrada.venta;

import java.util.concurrent.locks.LockSupport;

/**
 * Quien intenta comprar.
 *
 * @param servidor copia de la aplicación que atiende su petición
 * @param pausaMs lo que tarda la aplicación entre mirar si quedan entradas y venderla
 */
public record Cliente(int numero, int servidor, int pausaMs) {

    /** Imita el trabajo de en medio: validar, calcular el precio, llamar a otro servicio… */
    void pensar() {
        if (pausaMs > 0) LockSupport.parkNanos(pausaMs * 1_000_000L);
    }
}
