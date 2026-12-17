CREATE TABLE course (
    id            INTEGER PRIMARY KEY AUTOINCREMENT,
    slug          VARCHAR(60)  NOT NULL UNIQUE,
    name          VARCHAR(120) NOT NULL,
    description   TEXT,
    teacher_skill VARCHAR(120) NOT NULL,
    position      INTEGER      NOT NULL DEFAULT 0,
    active        BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE lesson (
    id                INTEGER PRIMARY KEY AUTOINCREMENT,
    course_id         BIGINT       NOT NULL REFERENCES course (id),
    number            INTEGER      NOT NULL,
    title             VARCHAR(200) NOT NULL,
    topic             VARCHAR(200),
    status            VARCHAR(20)  NOT NULL,
    intro_markdown    TEXT,
    claude_session_id VARCHAR(64),
    summary_markdown  TEXT,
    created_at        TIMESTAMP NOT NULL,
    updated_at        TIMESTAMP NOT NULL,
    UNIQUE (course_id, number)
);

CREATE TABLE question (
    id                   INTEGER PRIMARY KEY AUTOINCREMENT,
    lesson_id            BIGINT      NOT NULL REFERENCES lesson (id) ON DELETE CASCADE,
    position             INTEGER     NOT NULL,
    section              VARCHAR(120),
    type                 VARCHAR(20) NOT NULL,
    prompt_markdown      TEXT        NOT NULL,
    options_json         TEXT,
    answer_key           TEXT,
    UNIQUE (lesson_id, position)
);

CREATE TABLE answer (
    id                INTEGER PRIMARY KEY AUTOINCREMENT,
    question_id       BIGINT  NOT NULL REFERENCES question (id) ON DELETE CASCADE,
    attempt           INTEGER NOT NULL,
    response_text     TEXT    NOT NULL,
    verdict           VARCHAR(20),
    feedback_markdown TEXT,
    submitted_at      TIMESTAMP NOT NULL,
    corrected_at      TIMESTAMP,
    UNIQUE (question_id, attempt)
);

CREATE TABLE lesson_message (
    id               INTEGER PRIMARY KEY AUTOINCREMENT,
    lesson_id        BIGINT      NOT NULL REFERENCES lesson (id) ON DELETE CASCADE,
    role             VARCHAR(20) NOT NULL,
    content_markdown TEXT        NOT NULL,
    created_at       TIMESTAMP NOT NULL
);

CREATE TABLE weak_point (
    id              INTEGER PRIMARY KEY AUTOINCREMENT,
    course_id       BIGINT       NOT NULL REFERENCES course (id),
    title           VARCHAR(200) NOT NULL,
    detail_markdown TEXT,
    priority        INTEGER      NOT NULL DEFAULT 100,
    status          VARCHAR(20)  NOT NULL,
    streak          INTEGER      NOT NULL DEFAULT 0,
    updated_at      TIMESTAMP NOT NULL
);

CREATE TABLE vocabulary_item (
    id            INTEGER PRIMARY KEY AUTOINCREMENT,
    course_id     BIGINT       NOT NULL REFERENCES course (id),
    term          VARCHAR(200) NOT NULL,
    meaning       TEXT         NOT NULL,
    next_review   DATE         NOT NULL,
    interval_days INTEGER      NOT NULL DEFAULT 1,
    created_at    TIMESTAMP NOT NULL,
    UNIQUE (course_id, term)
);

CREATE TABLE target_error (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    course_id   BIGINT       NOT NULL REFERENCES course (id),
    wrong_form  VARCHAR(300) NOT NULL,
    right_form  VARCHAR(300) NOT NULL,
    rule        TEXT         NOT NULL,
    priority    BOOLEAN      NOT NULL DEFAULT FALSE,
    active      BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE audit_event (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    lesson_id  BIGINT REFERENCES lesson (id) ON DELETE SET NULL,
    created_at TIMESTAMP NOT NULL,
    kind       VARCHAR(30) NOT NULL,
    tool_name  VARCHAR(120),
    detail     TEXT,
    decision   VARCHAR(20)
);

CREATE INDEX idx_lesson_course ON lesson (course_id);
CREATE INDEX idx_question_lesson ON question (lesson_id);
CREATE INDEX idx_answer_question ON answer (question_id);
CREATE INDEX idx_message_lesson ON lesson_message (lesson_id);
CREATE INDEX idx_vocab_review ON vocabulary_item (course_id, next_review);
CREATE INDEX idx_audit_created ON audit_event (created_at);

INSERT INTO course (slug, name, description, teacher_skill, position)
VALUES ('english', 'English', 'English for work and everyday life.', 'english-teacher', 1);
