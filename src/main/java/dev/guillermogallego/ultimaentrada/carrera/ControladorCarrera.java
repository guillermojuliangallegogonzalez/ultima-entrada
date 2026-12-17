package dev.guillermogallego.ultimaentrada.carrera;

import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.Semaphore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api")
class ControladorCarrera {

    private static final Logger log = LoggerFactory.getLogger(ControladorCarrera.class);

    private final Carrera carrera;
    /** De una en una: dos a la vez se robarían conexiones y las medidas no valdrían. */
    private final Semaphore turno = new Semaphore(1);

    ControladorCarrera(Carrera carrera) {
        this.carrera = carrera;
    }

    @GetMapping("/estrategias")
    List<String> estrategias() {
        return carrera.estrategias();
    }

    /** Va contando la venta según ocurre: varios «avance» y un «final». */
    @PostMapping(path = "/carreras", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    SseEmitter correr(@Valid @RequestBody Configuracion configuracion) {
        carrera.buscar(configuracion.estrategia());
        if (!turno.tryAcquire()) {
            throw new ErrorResponseException(
                    HttpStatus.CONFLICT, ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Ya hay una venta en marcha."), null);
        }
        var emisor = new SseEmitter();
        Thread.ofVirtual().name("carrera").start(() -> {
            try {
                Resultado resultado = carrera.correr(configuracion, marcador -> enviar(emisor, "avance", marcador));
                enviar(emisor, "final", resultado);
                emisor.complete();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                emisor.completeWithError(e);
            } catch (RuntimeException e) {
                log.error("No se ha podido terminar la venta", e);
                emisor.completeWithError(e);
            } finally {
                turno.release();
            }
        });
        return emisor;
    }

    /** Si quien miraba se ha ido, la venta termina igualmente. */
    private static void enviar(SseEmitter emisor, String nombre, Object datos) {
        try {
            emisor.send(SseEmitter.event().name(nombre).data(datos, MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException e) {
            log.debug("Nadie escucha la venta", e);
        }
    }

    @ExceptionHandler
    ProblemDetail noExiste(IllegalArgumentException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }
}
