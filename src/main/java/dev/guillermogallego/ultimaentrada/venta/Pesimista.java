package dev.guillermogallego.ultimaentrada.venta;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionOperations;

/**
 * Bloquea la fila al leerla con SELECT … FOR UPDATE. Los demás esperan su turno en la base de
 * datos, así que lo que se ha leído sigue siendo cierto al escribir.
 */
@Component
@Order(5)
class Pesimista implements Estrategia {

    private final Taquilla taquilla;
    private final TransactionOperations transaccion;

    Pesimista(Taquilla taquilla, TransactionOperations transaccion) {
        this.taquilla = taquilla;
        this.transaccion = transaccion;
    }

    @Override
    public String id() {
        return "pesimista";
    }

    @Override
    public Compra comprar(long id, Cliente cliente) {
        return transaccion.execute(estado -> {
            Evento evento = taquilla.leerBloqueando(id);
            if (!evento.quedan()) return Compra.unica(false);
            cliente.pensar();
            taquilla.entregar(id, cliente);
            taquilla.apuntar(id, evento.vendidas() + 1);
            return Compra.unica(true);
        });
    }
}
