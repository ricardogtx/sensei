-- Optional hands-on exercises solved in the learner's IDE (files live in the course's practice directory).
CREATE TABLE practice_exercise (
    id                INTEGER PRIMARY KEY AUTOINCREMENT,
    course_id         BIGINT       NOT NULL REFERENCES course (id),
    number            INTEGER      NOT NULL,
    title             VARCHAR(200) NOT NULL,
    topic             VARCHAR(300) NOT NULL,
    folder            VARCHAR(80),
    class_name        VARCHAR(60),
    status            VARCHAR(20)  NOT NULL,
    tests_run         INTEGER      NOT NULL DEFAULT 0,
    tests_failed      INTEGER      NOT NULL DEFAULT 0,
    feedback_markdown TEXT,
    error             TEXT,
    created_at        TIMESTAMP NOT NULL,
    updated_at        TIMESTAMP NOT NULL,
    UNIQUE (course_id, number)
);
CREATE INDEX idx_practice_course ON practice_exercise (course_id);
