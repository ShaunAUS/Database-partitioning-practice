CREATE SEQUENCE IF NOT EXISTS metrics_id_seq;
CREATE TABLE metrics (
    id           BIGINT           NOT NULL DEFAULT nextval('metrics_id_seq'),
    device_id    BIGINT           NOT NULL,
    metric_value DOUBLE PRECISION NOT NULL,
    created_at   TIMESTAMP        NOT NULL,
    PRIMARY KEY (id, device_id)
) PARTITION BY HASH (device_id);
CREATE TABLE metrics_p0 PARTITION OF metrics FOR VALUES WITH (MODULUS 4, REMAINDER 0);
CREATE TABLE metrics_p1 PARTITION OF metrics FOR VALUES WITH (MODULUS 4, REMAINDER 1);
CREATE TABLE metrics_p2 PARTITION OF metrics FOR VALUES WITH (MODULUS 4, REMAINDER 2);
CREATE TABLE metrics_p3 PARTITION OF metrics FOR VALUES WITH (MODULUS 4, REMAINDER 3);
CREATE INDEX idx_metrics_device_id ON metrics (device_id);
