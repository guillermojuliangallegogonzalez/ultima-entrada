package dev.guillermogallego.ultimaentrada.carrera;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

/** Qué estrategia se prueba y con cuánta gente. */
public record Configuracion(
        @NotBlank String estrategia,
        @Min(1) @Max(5000) int compradores,
        @Min(1) @Max(1000) int aforo,
        @Min(1) @Max(8) int servidores,
        @Min(0) @Max(50) int pausaMs) {}
