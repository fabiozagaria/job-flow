-- La request accetta fino a 500 caratteri: con 255 quelli più lunghi davano errore 500.
ALTER TABLE pdf_job_inputs ALTER COLUMN text_body TYPE VARCHAR(500);
