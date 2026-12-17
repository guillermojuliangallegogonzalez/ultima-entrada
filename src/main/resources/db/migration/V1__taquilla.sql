CREATE TABLE evento (
  id       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  aforo    INT NOT NULL CHECK (aforo > 0),
  vendidas INT NOT NULL DEFAULT 0,
  version  INT NOT NULL DEFAULT 0
);

-- Una fila por entrada vendida: es la verdad con la que se compara el contador de arriba
CREATE TABLE entrada (
  id        BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  evento_id BIGINT NOT NULL REFERENCES evento ON DELETE CASCADE,
  comprador INT NOT NULL,
  UNIQUE (evento_id, comprador)
);
