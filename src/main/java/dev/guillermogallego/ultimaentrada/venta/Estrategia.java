package dev.guillermogallego.ultimaentrada.venta;

/** Una forma de vender una entrada cuando muchos la quieren a la vez. */
public interface Estrategia {

    String id();

    Compra comprar(long evento, Cliente cliente);
}
