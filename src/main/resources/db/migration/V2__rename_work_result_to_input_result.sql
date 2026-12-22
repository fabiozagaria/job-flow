-- Work/Result diventano JobInput/JobResult. Solo rinomine: i dati restano dove sono.
ALTER TABLE works RENAME TO job_inputs;
ALTER TABLE generate_pdf_works RENAME TO pdf_job_inputs;
ALTER TABLE results RENAME TO job_results;
ALTER TABLE generated_pdf_results RENAME TO pdf_job_results;

ALTER TABLE jobs RENAME COLUMN work_id TO input_id;

-- Il risultato non ripete il testo ricevuto: descrive cosa è stato prodotto.
ALTER TABLE pdf_job_results RENAME COLUMN text_body TO description;
