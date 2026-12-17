package dev.guillermogallego.ultimaentrada.venta;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** El SQL que comparten las estrategias. Ninguna de estas operaciones abre transacción. */
@Repository
public class Taquilla {

    private final JdbcClient bd;

    Taquilla(JdbcClient bd) {
        this.bd = bd;
    }

    public long abrir(int aforo) {
        return bd.sql("INSERT INTO evento (aforo) VALUES (?) RETURNING id").param(aforo).query(Long.class).single();
    }

    public void cerrar(long evento) {
        bd.sql("DELETE FROM evento WHERE id = ?").param(evento).update();
    }

    public Evento leer(long evento) {
        return bd.sql("SELECT id, aforo, vendidas, version FROM evento WHERE id = ?").param(evento).query(Evento.class).single();
    }

    /** Las entradas que de verdad tiene alguien, diga lo que diga el contador. */
    public int contarEntradas(long evento) {
        return bd.sql("SELECT count(*) FROM entrada WHERE evento_id = ?").param(evento).query(Integer.class).single();
    }

    Evento leerBloqueando(long evento) {
        return bd.sql("SELECT id, aforo, vendidas, version FROM evento WHERE id = ? FOR UPDATE").param(evento).query(Evento.class).single();
    }

    void entregar(long evento, Cliente cliente) {
        bd.sql("INSERT INTO entrada (evento_id, comprador) VALUES (?, ?)").params(evento, cliente.numero()).update();
    }

    void apuntar(long evento, int vendidas) {
        bd.sql("UPDATE evento SET vendidas = ? WHERE id = ?").params(vendidas, evento).update();
    }

    /** Solo apunta si nadie ha tocado el evento desde que se leyó. */
    boolean apuntarSiNadieHaCambiado(Evento leido) {
        return bd.sql("UPDATE evento SET vendidas = ?, version = version + 1 WHERE id = ? AND version = ?")
                        .params(leido.vendidas() + 1, leido.id(), leido.version())
                        .update()
                == 1;
    }

    /** Comprueba y resta en la misma sentencia. */
    boolean apuntarSiQuedan(long evento) {
        return bd.sql("UPDATE evento SET vendidas = vendidas + 1 WHERE id = ? AND vendidas < aforo").param(evento).update() == 1;
    }
}
