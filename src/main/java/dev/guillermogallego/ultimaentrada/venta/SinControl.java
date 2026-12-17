package dev.guillermogallego.ultimaentrada.venta;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionOperations;

/**
 * Mira si quedan, y si quedan vende. Está dentro de una transacción y aun así vende de más:
 * con READ COMMITTED, dos compras pueden leer el mismo número antes de que ninguna lo cambie.
 */
@Component
@Order(1)
class SinControl implements Estrategia {

    private final Taquilla taquilla;
    private final TransactionOperations transaccion;

    SinControl(Taquilla taquilla, TransactionOperations transaccion) {
        this.taquilla = taquilla;
        this.transaccion = transaccion;
    }

    @Override
    public String id() {
        return "sin-control";
    }

    @Override
    public Compra comprar(long id, Cliente cliente) {
        return transaccion.execute(estado -> {
            Evento evento = taquilla.leer(id);
            if (!evento.quedan()) return Compra.unica(false);
            cliente.pensar();
            taquilla.entregar(id, cliente);
            taquilla.apuntar(id, evento.vendidas() + 1);
            return Compra.unica(true);
        });
    }
}
