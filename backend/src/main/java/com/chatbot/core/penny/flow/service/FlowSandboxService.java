package com.chatbot.core.penny.flow.service;

import com.chatbot.core.penny.flow.dto.FlowGraph;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * FlowSandboxService — dry-run flow graph với input mẫu (Epic 3.3).
 * Không side-effect: chỉ simulate traversal, trả về path + messages.
 */
@Service
public class FlowSandboxService {

    public record DryRunResult(
            boolean completed,
            List<String> path,
            List<String> messages,
            String endNodeId,
            String error
    ) {}

    private static final int MAX_STEPS = 50;

    public DryRunResult dryRun(FlowGraph graph, String input) {
        if (graph == null || graph.nodes() == null || graph.nodes().isEmpty()) {
            return new DryRunResult(false, List.of(), List.of(), null, "Empty graph");
        }
        Map<String, FlowGraph.FlowNode> nodeMap = new HashMap<>();
        for (FlowGraph.FlowNode n : graph.nodes()) {
            if (n.id() != null) nodeMap.put(n.id(), n);
        }
        Map<String, List<FlowGraph.FlowEdge>> outgoing = new HashMap<>();
        for (FlowGraph.FlowEdge e : graph.edges() != null ? graph.edges() : List.<FlowGraph.FlowEdge>of()) {
            outgoing.computeIfAbsent(e.source(), k -> new ArrayList<>()).add(e);
        }

        String current = graph.nodes().stream()
                .filter(n -> "START".equals(n.type()))
                .findFirst()
                .map(FlowGraph.FlowNode::id)
                .orElse(null);
        if (current == null) {
            return new DryRunResult(false, List.of(), List.of(), null, "No START node");
        }

        List<String> path = new ArrayList<>();
        List<String> messages = new ArrayList<>();
        String inputLower = input != null ? input.toLowerCase() : "";

        for (int step = 0; step < MAX_STEPS; step++) {
            FlowGraph.FlowNode node = nodeMap.get(current);
            if (node == null) {
                return new DryRunResult(false, path, messages, current, "Node not found: " + current);
            }
            path.add(node.id() + "(" + node.type() + ")");

            switch (node.type() == null ? "" : node.type()) {
                case "MESSAGE" -> {
                    Object text = node.config() != null ? node.config().get("text") : null;
                    if (text != null) messages.add(text.toString());
                }
                case "QUESTION" -> {
                    Object q = node.config() != null ? node.config().get("question") : null;
                    if (q != null) messages.add(q.toString());
                }
                case "END" -> {
                    return new DryRunResult(true, path, messages, node.id(), null);
                }
                default -> { }
            }

            // Chọn edge: ưu tiên edge có condition match input, sau đó edge không condition
            List<FlowGraph.FlowEdge> outs = outgoing.getOrDefault(current, List.of());
            FlowGraph.FlowEdge next = outs.stream()
                    .filter(e -> e.condition() != null && !e.condition().isBlank()
                            && inputLower.contains(e.condition().toLowerCase()))
                    .findFirst()
                    .orElseGet(() -> outs.stream()
                            .filter(e -> e.condition() == null || e.condition().isBlank())
                            .findFirst()
                            .orElse(null));
            if (next == null) {
                return new DryRunResult(false, path, messages, current,
                        "No matching outgoing edge from " + current);
            }
            current = next.target();
        }
        return new DryRunResult(false, path, messages, current, "Exceeded max steps (" + MAX_STEPS + ")");
    }
}
