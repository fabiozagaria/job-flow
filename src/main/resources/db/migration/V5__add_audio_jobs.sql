-- Terzo tipo di lavoro: URL YouTube -> MP3. Stessa gerarchia JOINED degli altri.
CREATE TABLE audio_job_inputs (
    id  BIGINT       PRIMARY KEY REFERENCES job_inputs (id),
    url VARCHAR(255) NOT NULL
);

CREATE TABLE audio_job_results (
    id          BIGINT       PRIMARY KEY REFERENCES job_results (id),
    description VARCHAR(255) NOT NULL
);
