package dev.guillermogallego.ultimaentrada.carrera;

import dev.guillermogallego.ultimaentrada.venta.Cliente;
import dev.guillermogallego.ultimaentrada.venta.Compra;
import dev.guillermogallego.ultimaentrada.venta.Estrategia;
import dev.guillermogallego.ultimaentrada.venta.Taquilla;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Abre la venta de golpe para todos los compradores y cuenta lo que pasa. */
@Service
public class Carrera {

    private static final Logger log = LoggerFactory.getLogger(Carrera.class);
    private static final Duration ENTRE_AVISOS = Duration.ofMillis(50);

    private final Taquilla taquilla;
    private final List<Estrategia> estrategias;

    Carrera(Taquilla taquilla, List<Estrategia> estrategias) {
        this.taquilla = taquilla;
        this.estrategias = estrategias;
    }

    public List<String> estrategias() {
        return estrategias.stream().map(Estrategia::id).toList();
    }

    public Estrategia buscar(String id) {
        return estrategias.stream()
                .filter(e -> e.id().equals(id))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No hay ninguna estrategia «%s».".formatted(id)));
    }

    public Resultado correr(Configuracion c, Consumer<Marcador> alAvanzar) throws InterruptedException {
        Estrategia estrategia = buscar(c.estrategia());
        long evento = taquilla.abrir(c.aforo());
        try {
            return correr(c, estrategia, evento, alAvanzar);
        } finally {
            taquilla.cerrar(evento);
        }
    }

    private Resultado correr(Configuracion c, Estrategia estrategia, long evento, Consumer<Marcador> alAvanzar)
            throws InterruptedException {
        var cuenta = new Cuenta();
        long[] esperas = new long[c.compradores()];
        var salida = new CountDownLatch(1);
        var meta = new CountDownLatch(c.compradores());

        // Un hilo virtual por comprador: miles esperando apenas cuestan memoria
        try (ExecutorService hilos = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < c.compradores(); i++) {
                var cliente = new Cliente(i, i % c.servidores(), c.pausaMs());
                hilos.execute(() -> {
                    try {
                        salida.await();
                        long antes = System.nanoTime();
                        cuenta.anotar(intentar(estrategia, evento, cliente));
                        esperas[cliente.numero()] = System.nanoTime() - antes;
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    } finally {
                        meta.countDown();
                    }
                });
            }

            long inicio = System.nanoTime();
            salida.countDown();
            while (!meta.await(ENTRE_AVISOS.toMillis(), TimeUnit.MILLISECONDS)) alAvanzar.accept(cuenta.marcador(inicio));

            Marcador ultimo = cuenta.marcador(inicio);
            int entradas = taquilla.contarEntradas(evento);
            Arrays.sort(esperas);
            return new Resultado(
                    ultimo,
                    entradas,
                    taquilla.leer(evento).vendidas(),
                    Math.max(0, entradas - c.aforo()),
                    percentil(esperas, 50),
                    percentil(esperas, 95));
        }
    }

    /** Devuelve null si ha fallado por algo que la estrategia no esperaba. */
    private static Compra intentar(Estrategia estrategia, long evento, Cliente cliente) {
        try {
            return estrategia.comprar(evento, cliente);
        } catch (RuntimeException e) {
            log.warn("Ha fallado una compra con {}", estrategia.id(), e);
            return null;
        }
    }

    static long percentil(long[] ordenadosNs, int porcentaje) {
        int i = (int) Math.ceil(ordenadosNs.length * porcentaje / 100.0) - 1;
        return TimeUnit.NANOSECONDS.toMillis(ordenadosNs[Math.max(0, i)]);
    }

    /** Contadores que tocan miles de hilos a la vez. */
    private static final class Cuenta {

        private final AtomicInteger vendidas = new AtomicInteger();
        private final AtomicInteger agotadas = new AtomicInteger();
        private final AtomicInteger rendidas = new AtomicInteger();
        private final AtomicInteger errores = new AtomicInteger();
        private final AtomicInteger reintentos = new AtomicInteger();

        void anotar(Compra compra) {
            if (compra == null) {
                errores.incrementAndGet();
                return;
            }
            reintentos.addAndGet(compra.intentos() - 1);
            (switch (compra.estado()) {
                        case VENDIDA -> vendidas;
                        case AGOTADA -> agotadas;
                        case RENDIDA -> rendidas;
                    })
                    .incrementAndGet();
        }

        Marcador marcador(long inicio) {
            int v = vendidas.get();
            int a = agotadas.get();
            int r = rendidas.get();
            int e = errores.get();
            return new Marcador(v + a + r + e, v, a, r, e, reintentos.get(), TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - inicio));
        }
    }
}
