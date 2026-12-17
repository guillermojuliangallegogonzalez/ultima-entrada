package dev.guillermogallego.ultimaentrada.carrera;

/** Cómo va la venta en un momento dado. */
public record Marcador(int atendidos, int vendidas, int agotadas, int rendidas, int errores, int reintentos, long ms) {}
