package dev.guillermogallego.ultimaentrada.venta;

import dev.guillermogallego.ultimaentrada.venta.Compra.Estado;
import java.util.Optional;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionOperations;

/**
 * No bloquea: confía en que no habrá choques y lo comprueba al escribir con un número de
 * versión, como hace {@code @Version} en JPA. Si otro se ha adelantado, empieza de nuevo.
 */
@Component
@Order(4)
class Optimista implements Estrategia {

    private final Taquilla taquilla;
    private final TransactionOperations transaccion;

    Optimista(Taquilla taquilla, TransactionOperations transaccion) {
        this.taquilla = taquilla;
        this.transaccion = transaccion;
    }

    @Override
    public String id() {
        return "optimista";
    }

    @Override
    public Compra comprar(long id, Cliente cliente) {
        return Reintentos.hastaLograrlo(() -> transaccion.execute(estado -> {
            Evento evento = taquilla.leer(id);
            if (!evento.quedan()) return Optional.of(Estado.AGOTADA);
            cliente.pensar();
            if (!taquilla.apuntarSiNadieHaCambiado(evento)) return Optional.empty();
            taquilla.entregar(id, cliente);
            return Optional.of(Estado.VENDIDA);
        }));
    }
}
