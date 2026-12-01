CREATE TABLE inicializacion_local (edicion INT PRIMARY KEY);
INSERT INTO inicializacion_local(edicion) VALUES (0);
ALTER TABLE producto ADD COLUMN fuente VARCHAR(300);
