CREATE SEQUENCE IF NOT EXISTS events_id_seq;
CREATE TABLE events (
    id         BIGINT      NOT NULL DEFAULT nextval('events_id_seq'),
    region     VARCHAR(10) NOT NULL,
    event_type VARCHAR(50) NOT NULL,
    payload    VARCHAR(500),
    created_at TIMESTAMP   NOT NULL,
    PRIMARY KEY (id, region)
) PARTITION BY LIST (region);
CREATE TABLE events_kr PARTITION OF events FOR VALUES IN ('KR');
CREATE TABLE events_us PARTITION OF events FOR VALUES IN ('US');
CREATE TABLE events_eu PARTITION OF events FOR VALUES IN ('EU');
CREATE TABLE events_default PARTITION OF events DEFAULT;
CREATE INDEX idx_events_region ON events (region);
