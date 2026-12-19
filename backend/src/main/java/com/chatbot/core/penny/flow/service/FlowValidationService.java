package com.chatbot.core.penny.flow.service;

import com.chatbot.core.penny.flow.dto.FlowGraph;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * FlowValidationService — validate flow graph trước khi publish (Epic 3.3).
 * Checks: cycle, terminal node, required params, edge integrity.
 */
@Service
public class FlowValidationService {

    private static final Set<String> VALID_TYPES = Set.of(
            "START", "MESSAGE", "QUESTION", "CONDITION", "ACTION", "HANDOFF", "END");

    public record ValidationResult(boolean valid, List<String> errors) {}

    public ValidationResult validate(FlowGraph graph) {
        List<String> errors = new ArrayList<>();
        if (graph == null) {
            return new ValidationResult(false, List.of("Graph is null"));
        }
        List<FlowGraph.FlowNode> nodes = graph.nodes() != null ? graph.nodes() : List.of();
        List<FlowGraph.FlowEdge> edges = graph.edges() != null ? graph.edges() : List.of();

        if (nodes.isEmpty()) {
            errors.add("Graph must contain at least one node");
            return new ValidationResult(false, errors);
        }

        // Node ids unique + type hợp lệ
        Map<String, FlowGraph.FlowNode> nodeMap = new HashMap<>();
        for (FlowGraph.FlowNode n : nodes) {
            if (n.id() == null || n.id().isBlank()) {
                errors.add("Node missing id");
                continue;
            }
            if (nodeMap.put(n.id(), n) != null) {
                errors.add("Duplicate node id: " + n.id());
            }
            if (n.type() == null || !VALID_TYPES.contains(n.type())) {
                errors.add("Node " + n.id() + " has invalid type: " + n.type());
            }
            validateRequiredParams(n, errors);
        }

        // Exactly one START
        long startCount = nodes.stream().filter(n -> "START".equals(n.type())).count();
        if (startCount == 0) errors.add("Graph must have exactly one START node (found 0)");
        if (startCount > 1) errors.add("Graph must have exactly one START node (found " + startCount + ")");

        // Edges reference existing nodes
        Set<String> edgeKeys = new HashSet<>();
        for (FlowGraph.FlowEdge e : edges) {
            if (e.source() == null || !nodeMap.containsKey(e.source())) {
                errors.add("Edge " + e.id() + " has invalid source: " + e.source());
            }
            if (e.target() == null || !nodeMap.containsKey(e.target())) {
                errors.add("Edge " + e.id() + " has invalid target: " + e.target());
            }
            if (e.source() != null && e.target() != null
                    && !edgeKeys.add(e.source() + "->" + e.target())) {
                errors.add("Duplicate edge: " + e.source() + " -> " + e.target());
            }
        }

        // Terminal node: ít nhất một END; node không phải END phải có outgoing edge
        Map<String, List<FlowGraph.FlowEdge>> outgoing = new HashMap<>();
        for (FlowGraph.FlowEdge e : edges) {
            outgoing.computeIfAbsent(e.source(), k -> new ArrayList<>()).add(e);
        }
        boolean hasEnd = nodes.stream().anyMatch(n -> "END".equals(n.type()));
        if (!hasEnd) errors.add("Graph must have at least one END (terminal) node");
        for (FlowGraph.FlowNode n : nodes) {
            if (n.id() == null) continue;
            boolean hasOut = outgoing.containsKey(n.id()) && !outgoing.get(n.id()).isEmpty();
            if (!hasOut && !"END".equals(n.type()) && !"START".equals(n.type())) {
                // START được phép không có outgoing nếu graph chỉ có START+END? vẫn báo
                errors.add("Node " + n.id() + " (" + n.type() + ") has no outgoing edge and is not END");
            }
        }

        // Cycle detection (DFS từ START)
        if (startCount == 1) {
            String startId = nodes.stream().filter(n -> "START".equals(n.type())).findFirst().get().id();
            if (hasCycle(startId, outgoing, nodeMap)) {
                errors.add("Graph contains a cycle");
            }
        }

        return new ValidationResult(errors.isEmpty(), errors);
    }

    private void validateRequiredParams(FlowGraph.FlowNode n, List<String> errors) {
        Map<String, Object> cfg = n.config() != null ? n.config() : Map.of();
        switch (n.type() == null ? "" : n.type()) {
            case "MESSAGE" -> require(cfg, "text", n.id(), errors);
            case "QUESTION" -> require(cfg, "question", n.id(), errors);
            case "CONDITION" -> require(cfg, "expression", n.id(), errors);
            case "ACTION" -> require(cfg, "action", n.id(), errors);
            case "HANDOFF" -> require(cfg, "target", n.id(), errors);
            default -> { }
        }
    }

    private void require(Map<String, Object> cfg, String key, String nodeId, List<String> errors) {
        Object v = cfg.get(key);
        if (v == null || v.toString().isBlank()) {
            errors.add("Node " + nodeId + " missing required config." + key);
        }
    }

    private boolean hasCycle(String startId, Map<String, List<FlowGraph.FlowEdge>> outgoing,
                             Map<String, FlowGraph.FlowNode> nodeMap) {
        Set<String> visited = new HashSet<>();
        Set<String> inStack = new HashSet<>();
        return dfs(startId, outgoing, visited, inStack);
    }

    private boolean dfs(String nodeId, Map<String, List<FlowGraph.FlowEdge>> outgoing,
                        Set<String> visited, Set<String> inStack) {
        if (inStack.contains(nodeId)) return true;
        if (visited.contains(nodeId)) return false;
        visited.add(nodeId);
        inStack.add(nodeId);
        for (FlowGraph.FlowEdge e : outgoing.getOrDefault(nodeId, List.of())) {
            if (dfs(e.target(), outgoing, visited, inStack)) return true;
        }
        inStack.remove(nodeId);
        return false;
    }
}
