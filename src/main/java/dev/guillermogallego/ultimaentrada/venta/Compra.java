package dev.guillermogallego.ultimaentrada.venta;

/**
 * Cómo ha acabado un intento de compra.
 *
 * @param intentos veces que se ha abierto una transacción; más de una significa que ha habido choques
 */
public record Compra(Estado estado, int intentos) {

    public enum Estado {
        VENDIDA,
        AGOTADA,
        /** Ha chocado tantas veces que ha dejado de intentarlo. */
        RENDIDA
    }

    static Compra unica(boolean vendida) {
        return new Compra(vendida ? Estado.VENDIDA : Estado.AGOTADA, 1);
    }
}
