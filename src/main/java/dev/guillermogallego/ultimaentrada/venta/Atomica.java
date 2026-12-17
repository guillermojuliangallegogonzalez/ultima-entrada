package dev.guillermogallego.ultimaentrada.venta;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionOperations;

/**
 * No lee antes: pregunta y resta en un solo UPDATE. El trabajo lento va delante, fuera de la
 * transacción, y la fila queda bloqueada lo mínimo. A cambio, ese trabajo se hace también para
 * quien se quedará sin entrada.
 */
@Component
@Order(6)
class Atomica implements Estrategia {

    private final Taquilla taquilla;
    private final TransactionOperations transaccion;

    Atomica(Taquilla taquilla, TransactionOperations transaccion) {
        this.taquilla = taquilla;
        this.transaccion = transaccion;
    }

    @Override
    public String id() {
        return "atomica";
    }

    @Override
    public Compra comprar(long id, Cliente cliente) {
        cliente.pensar();
        return transaccion.execute(estado -> {
            if (!taquilla.apuntarSiQuedan(id)) return Compra.unica(false);
            taquilla.entregar(id, cliente);
            return Compra.unica(true);
        });
    }
}
