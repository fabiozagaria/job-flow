-- Il motivo del fallimento sta sul job: non è un risultato. NULL per i job non falliti.
ALTER TABLE jobs ADD COLUMN failure_reason VARCHAR(255);
