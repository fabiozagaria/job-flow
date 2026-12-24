-- Secondo tipo di lavoro: conversione JPG -> PNG. Stessa gerarchia JOINED del PDF.
CREATE TABLE image_job_inputs (
    id        BIGINT       PRIMARY KEY REFERENCES job_inputs (id),
    file_name VARCHAR(255) NOT NULL
);

CREATE TABLE image_job_results (
    id          BIGINT       PRIMARY KEY REFERENCES job_results (id),
    description VARCHAR(255) NOT NULL
);
