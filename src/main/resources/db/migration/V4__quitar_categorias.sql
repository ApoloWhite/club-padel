-- El club decidió no usar categorías de jugadores: se quitan del socio y se borra la tabla.
-- (Las migraciones anteriores no se tocan nunca: Flyway las tiene registradas con su firma.)
ALTER TABLE socio DROP COLUMN id_categoria;
DROP TABLE categoria;
