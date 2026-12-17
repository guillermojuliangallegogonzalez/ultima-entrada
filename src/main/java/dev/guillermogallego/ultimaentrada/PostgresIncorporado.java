package dev.guillermogallego.ultimaentrada;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.io.IOException;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** Arranca un PostgreSQL temporal, salvo que se pida uno externo. Se borra al salir. */
@Configuration
@Profile("!externa")
class PostgresIncorporado {

    private static final String USUARIO = "postgres";

    @Bean(destroyMethod = "close")
    EmbeddedPostgres postgres() throws IOException {
        return EmbeddedPostgres.builder()
                .setServerConfig("max_connections", "60")
                // Los datos son de usar y tirar; así el disco no decide quién gana
                .setServerConfig("fsync", "off")
                .start();
    }

    @Bean
    JdbcConnectionDetails conexion(EmbeddedPostgres postgres) {
        return new JdbcConnectionDetails() {
            @Override
            public String getUsername() {
                return USUARIO;
            }

            @Override
            public String getPassword() {
                return USUARIO;
            }

            @Override
            public String getJdbcUrl() {
                return postgres.getJdbcUrl(USUARIO, USUARIO);
            }
        };
    }
}
