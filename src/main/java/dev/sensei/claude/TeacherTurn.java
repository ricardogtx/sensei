package dev.sensei.claude;

/**
 * One request to the teacher.
 *
 * @param lessonId  lesson this turn belongs to (for auditing and approvals)
 * @param sessionId Claude Code session id; the same id is reused for the whole lesson
 * @param resume    false for the first turn of a session, true afterwards
 * @param prompt    full prompt (instructions + clearly fenced untrusted data)
 * @param schema    JSON Schema the answer must follow
 * @author ricardogtx
 */
public record TeacherTurn(Long lessonId, String sessionId, boolean resume, String prompt, String schema) {
}
