package dev.guillermogallego.ultimaentrada.venta;

import java.util.List;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Stream;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * La venta sin control, de una en una gracias a un cerrojo en memoria, como con synchronized.
 * Funciona con un servidor. Con dos, cada uno tiene su propio cerrojo y no sabe nada del otro.
 *
 * <p>El cerrojo se coge antes de abrir la transacción y se suelta después de confirmarla. Al
 * revés, otro podría leer entre que se suelta y que se confirma.
 */
@Component
@Order(2)
class CerrojoJava implements Estrategia {

    private final SinControl venta;
    /** Uno por servidor simulado: en la realidad estarían en máquinas distintas. */
    private final List<ReentrantLock> cerrojos = Stream.generate(ReentrantLock::new).limit(8).toList();

    CerrojoJava(SinControl venta) {
        this.venta = venta;
    }

    @Override
    public String id() {
        return "cerrojo-java";
    }

    @Override
    public Compra comprar(long id, Cliente cliente) {
        ReentrantLock cerrojo = cerrojos.get(cliente.servidor() % cerrojos.size());
        cerrojo.lock();
        try {
            return venta.comprar(id, cliente);
        } finally {
            cerrojo.unlock();
        }
    }
}
