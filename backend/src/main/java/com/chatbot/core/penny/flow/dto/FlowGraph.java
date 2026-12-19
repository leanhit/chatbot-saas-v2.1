package com.chatbot.core.penny.flow.dto;

import java.util.List;
import java.util.Map;

/**
 * FlowGraph — typed graph JSON cho chatbot flow (Epic 3.3).
 * Chỉ chứa data typed; không cho phép Java class/script.
 */
public record FlowGraph(
        List<FlowNode> nodes,
        List<FlowEdge> edges
) {
    public record FlowNode(
            String id,
            String type,          // START, MESSAGE, QUESTION, CONDITION, ACTION, HANDOFF, END
            String label,
            Map<String, Object> config
    ) {}

    public record FlowEdge(
            String id,
            String source,
            String target,
            String condition       // optional: keyword/expression matched against user input
    ) {}
}
