package dev.guillermogallego.ultimaentrada.carrera;

/**
 * Cómo ha terminado.
 *
 * @param entradas entradas que tiene alguien, contadas en la base de datos
 * @param contador lo que dice la columna «vendidas» del evento
 * @param deMas entradas vendidas por encima del aforo
 * @param esperaMedianaMs la mitad de la gente ha esperado menos que esto
 * @param esperaP95Ms noventa y cinco de cada cien han esperado menos que esto
 */
public record Resultado(
        Marcador marcador, int entradas, int contador, int deMas, long esperaMedianaMs, long esperaP95Ms) {}
