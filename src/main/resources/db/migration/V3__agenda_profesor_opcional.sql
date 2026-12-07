-- Una clase puede crearse sin profesor y asignárselo después.
-- La clave foránea sigue: si hay profesor, tiene que existir.
ALTER TABLE agenda ALTER COLUMN id_profesor DROP NOT NULL;
