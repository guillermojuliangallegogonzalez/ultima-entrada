package dev.guillermogallego.ultimaentrada.venta;

import dev.guillermogallego.ultimaentrada.venta.Compra.Estado;
import java.util.Optional;
import org.springframework.core.annotation.Order;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * El mismo código ingenuo con el aislamiento más alto. PostgreSQL detecta que el resultado no
 * equivale a hacer las ventas de una en una y cancela las que sobran, que hay que repetir.
 */
@Component
@Order(3)
class Serializable implements Estrategia {

    private final Taquilla taquilla;
    private final TransactionTemplate transaccion;

    Serializable(Taquilla taquilla, PlatformTransactionManager gestor) {
        this.taquilla = taquilla;
        this.transaccion = new TransactionTemplate(gestor);
        this.transaccion.setIsolationLevel(TransactionDefinition.ISOLATION_SERIALIZABLE);
    }

    @Override
    public String id() {
        return "serializable";
    }

    @Override
    public Compra comprar(long id, Cliente cliente) {
        return Reintentos.hastaLograrlo(() -> {
            try {
                return Optional.of(transaccion.execute(estado -> {
                    Evento evento = taquilla.leer(id);
                    if (!evento.quedan()) return Estado.AGOTADA;
                    cliente.pensar();
                    taquilla.entregar(id, cliente);
                    taquilla.apuntar(id, evento.vendidas() + 1);
                    return Estado.VENDIDA;
                }));
            } catch (ConcurrencyFailureException choque) {
                // También puede saltar al confirmar, cuando ya parecía vendida
                return Optional.empty();
            }
        });
    }
}
