package dev.guillermogallego.ultimaentrada.venta;

public record Evento(long id, int aforo, int vendidas, int version) {

    boolean quedan() {
        return vendidas < aforo;
    }
}
