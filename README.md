# La última entrada

Mil personas intentan comprar a la vez una de las cien entradas de un concierto. Este proyecto vende esas entradas de seis formas distintas, con **Spring Boot** y un **PostgreSQL** de verdad, y enseña cuáles venden el mismo asiento a varias personas.

![Seis tarjetas con mil puntos cada una. En las dos primeras, los puntos rojos son entradas vendidas de más](docs/venta.webp)

Solo hace falta Java 21 o posterior. La base de datos arranca con la aplicación:

```bash
git clone https://github.com/guillermojuliangallegogonzalez/ultima-entrada.git
cd ultima-entrada
./mvnw spring-boot:run
```

Y abre <http://localhost:8080>.

## Qué pasa con cada una

1.000 compradores, 100 entradas, 3 servidores y 2 ms de trabajo entre mirar si quedan y vender. Es la mediana de tres ventas en un Mac con 10 núcleos; en otro equipo cambiarán los tiempos, pero no quién vende de más.

| Estrategia | Entradas vendidas | Tiempo | Reintentos |
| --- | ---: | ---: | ---: |
| [Mirar y vender](src/main/java/dev/guillermogallego/ultimaentrada/venta/SinControl.java) | **1.000** | 127 ms | 0 |
| [Cerrojo en Java](src/main/java/dev/guillermogallego/ultimaentrada/venta/CerrojoJava.java) | **300** | 375 ms | 0 |
| [Transacción serializable](src/main/java/dev/guillermogallego/ultimaentrada/venta/Serializable.java) | 100 | 264 ms | 1.812 |
| [Bloqueo optimista](src/main/java/dev/guillermogallego/ultimaentrada/venta/Optimista.java) | 100 | 242 ms | 1.900 |
| [Bloqueo pesimista](src/main/java/dev/guillermogallego/ultimaentrada/venta/Pesimista.java) | 100 | 383 ms | 0 |
| [Un solo `UPDATE`](src/main/java/dev/guillermogallego/ultimaentrada/venta/Atomica.java) | 100 | 28 ms | 0 |

**Una transacción no basta.** «Mirar y vender» está dentro de una. Con `READ COMMITTED`, muchos leen que queda sitio antes de que nadie lo apunte. Lo peor es que el contador se pisa a sí mismo: acaba diciendo que se han vendido unas 50.

**`synchronized` engaña.** Con un servidor funciona. Con tres se venden 300, justo el triple, porque cada uno tiene su propio cerrojo. Es un fallo que no sale en el ordenador de quien programa.

**Reintentar no sale gratis.** Las estrategias que no bloquean hacen casi 1.900 intentos de más para vender 100 entradas. Van bien cuando los choques son raros, y aquí son constantes.

**La más simple gana, pero juega con ventaja.** El `UPDATE … WHERE vendidas < aforo` comprueba y resta en un paso, así que los 2 ms de trabajo quedan fuera de la transacción. Si ese trabajo necesitara el dato leído, no se podría hacer así y lo razonable sería el bloqueo pesimista.

## Cómo está hecho

- **Un hilo virtual por comprador.** Todos esperan detrás de la misma barrera y salen a la vez. Se reparten 20 conexiones, como en un servidor real.
- **La verdad está en las filas.** Al terminar se cuentan las entradas de la tabla, en lugar de fiarse del contador.
- **SQL a la vista.** Usa `JdbcClient` en vez de JPA: el proyecto trata justo de lo que JPA esconde.
- **Los reintentos esperan un tiempo al azar, cada vez mayor.** Si todos esperasen lo mismo, volverían a chocar juntos. A los 60 intentos se rinden.
- **En directo.** El servidor va contando la venta con *server-sent events* mientras ocurre.

Las pruebas abren ventas reales: 600 personas para 50 entradas con tres servidores. Las cuatro estrategias correctas tienen que vender 50 exactas, y las otras dos tienen que fallar como se espera.

```bash
./mvnw verify
```

## Con tu propia base de datos

```bash
SPRING_PROFILES_ACTIVE=externa BD_URL=jdbc:postgresql://localhost:5432/pruebas BD_USUARIO=yo BD_CLAVE=secreta ./mvnw spring-boot:run
```

Crea dos tablas, `evento` y `entrada`. Usa una base de datos de pruebas.

## Límites

- Los «servidores» son simulados: cada uno tiene su cerrojo, pero comparten proceso y conexiones.
- El PostgreSQL incorporado no espera al disco (`fsync` apagado), así que los tiempos sirven para comparar entre ellos y no como medida absoluta.
- No hay pagos, reservas que caducan ni asientos numerados.

Hecho por [Guillermo Gallego](https://www.guillermogallego.dev).
