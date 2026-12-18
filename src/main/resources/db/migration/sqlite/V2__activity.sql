-- One row per study action; drives the daily goal and the streak.
CREATE TABLE activity (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    course_id  BIGINT      NOT NULL REFERENCES course (id),
    day        DATE        NOT NULL,
    kind       VARCHAR(20) NOT NULL,
    created_at TIMESTAMP   NOT NULL
);
CREATE INDEX idx_activity_day ON activity (day);
