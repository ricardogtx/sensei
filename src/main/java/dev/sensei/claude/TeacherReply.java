package dev.sensei.claude;

import tools.jackson.databind.JsonNode;

/**
 * @param output structured output, already validated by Claude Code against the turn's schema
 * @author ricardogtx
 */
public record TeacherReply(String sessionId, JsonNode output) {
}
