package com.chatbot.core.routing.controller;

import com.chatbot.core.routing.dto.CreateSupervisorSessionRequest;
import com.chatbot.core.routing.dto.EndSupervisorSessionRequest;
import com.chatbot.core.routing.dto.SendSupervisorWhisperRequest;
import com.chatbot.core.routing.dto.SupervisorSessionResponse;
import com.chatbot.core.routing.dto.SupervisorTakeoverRequest;
import com.chatbot.core.routing.dto.SupervisorTakeoverResult;
import com.chatbot.core.routing.model.SupervisorSession;
import com.chatbot.core.routing.service.IntelligentSupervisorService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import com.chatbot.shared.dto.ApiResponse;

@RestController
@RequestMapping("/api/routing/supervisor-sessions")
@RequiredArgsConstructor
@Slf4j
public class IntelligentSupervisorController {

    private final IntelligentSupervisorService supervisorService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR')")
    public ResponseEntity<ApiResponse<List<SupervisorSessionResponse>>> getAllSessions(@RequestParam(required = false) Map<String, String> params) {
        List<SupervisorSessionResponse> sessions = supervisorService.getAllSupervisorSessions(params);
        return ResponseEntity.ok(ApiResponse.success(sessions));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR')")
    public ResponseEntity<ApiResponse<SupervisorSessionResponse>> startSession(@Valid @RequestBody CreateSupervisorSessionRequest request) {
        SupervisorSessionResponse session = supervisorService.startSupervisorSession(request);
        return ResponseEntity.ok(ApiResponse.success(session));
    }

    @PutMapping("/{id}/end")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR')")
    public ResponseEntity<ApiResponse<SupervisorSessionResponse>> endSession(
            @PathVariable Long id,
            @RequestBody EndSupervisorSessionRequest request) {
        String notes = request.getNotes();
        Integer rating = request.isRatingPresent() ? ((Number) request.getRating()).intValue() : null;
        SupervisorSessionResponse session = supervisorService.endSupervisorSession(id, notes, rating);
        return ResponseEntity.ok(ApiResponse.success(session));
    }

    @PutMapping("/{id}/intervention")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR')")
    public ResponseEntity<ApiResponse<SupervisorSessionResponse>> recordIntervention(@PathVariable Long id) {
        SupervisorSessionResponse session = supervisorService.recordIntervention(id);
        return ResponseEntity.ok(ApiResponse.success(session));
    }

    @PostMapping("/{id}/whisper")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR')")
    public ResponseEntity<Void> sendWhisper(
            @PathVariable Long id,
            @RequestBody SendSupervisorWhisperRequest request) {
        supervisorService.sendWhisper(id, request.content());
        return ResponseEntity.ok().build();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR')")
    public ResponseEntity<ApiResponse<SupervisorSessionResponse>> getSession(@PathVariable Long id) {
        SupervisorSessionResponse session = supervisorService.getSupervisorSessionById(id);
        return ResponseEntity.ok(ApiResponse.success(session));
    }

    @GetMapping("/supervisor/{supervisorId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR')")
    public ResponseEntity<ApiResponse<List<SupervisorSessionResponse>>> getSessionsBySupervisor(@PathVariable Long supervisorId) {
        List<SupervisorSessionResponse> sessions = supervisorService.getSupervisorSessionsBySupervisor(supervisorId);
        return ResponseEntity.ok(ApiResponse.success(sessions));
    }

    @GetMapping("/conversation/{conversationId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR')")
    public ResponseEntity<ApiResponse<List<SupervisorSessionResponse>>> getSessionsByConversation(@PathVariable Long conversationId) {
        List<SupervisorSessionResponse> sessions = supervisorService.getSupervisorSessionsByConversation(conversationId);
        return ResponseEntity.ok(ApiResponse.success(sessions));
    }

    @GetMapping("/active")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR')")
    public ResponseEntity<ApiResponse<List<SupervisorSessionResponse>>> getActiveSessions() {
        List<SupervisorSessionResponse> sessions = supervisorService.getActiveSupervisorSessions();
        return ResponseEntity.ok(ApiResponse.success(sessions));
    }

    @GetMapping("/active/supervisor/{supervisorId}/conversation/{conversationId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR')")
    public ResponseEntity<ApiResponse<SupervisorSessionResponse>> getActiveSession(
            @PathVariable Long supervisorId,
            @PathVariable Long conversationId) {
        SupervisorSessionResponse session = supervisorService.getActiveSessionForSupervisorAndConversation(supervisorId, conversationId);
        return ResponseEntity.ok(ApiResponse.success(session));
    }

    @GetMapping("/active/count/{supervisorId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR')")
    public ResponseEntity<ApiResponse<Long>> getActiveSessionCount(@PathVariable Long supervisorId) {
        long count = supervisorService.getActiveSessionCount(supervisorId);
        return ResponseEntity.ok(ApiResponse.success(count));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<Void> deleteSession(@PathVariable Long id) {
        supervisorService.deleteSupervisorSession(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/takeover")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR')")
    public ResponseEntity<ApiResponse<SupervisorTakeoverResult>> takeoverConversation(
            @RequestBody SupervisorTakeoverRequest request) {
        Long supervisorId = request.getSupervisorId();
        Long conversationId = request.getConversationId();
        SupervisorSession.SessionType sessionType =
                SupervisorSession.SessionType.valueOf(request.getSessionType());
        
        SupervisorTakeoverResult result = supervisorService.takeoverConversation(supervisorId, conversationId, sessionType);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping("/release/{sessionId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR')")
    public ResponseEntity<ApiResponse<SupervisorTakeoverResult>> releaseConversation(@PathVariable Long sessionId) {
        SupervisorTakeoverResult result = supervisorService.releaseConversation(sessionId);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/taken-over/{conversationId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR', 'AGENT')")
    public ResponseEntity<ApiResponse<Boolean>> isConversationTakenOver(@PathVariable Long conversationId) {
        boolean takenOver = supervisorService.isConversationTakenOver(conversationId);
        return ResponseEntity.ok(ApiResponse.success(takenOver));
    }

    @GetMapping("/active/conversation/{conversationId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR', 'AGENT')")
    public ResponseEntity<ApiResponse<List<SupervisorSessionResponse>>> getActiveSessionsForConversation(@PathVariable Long conversationId) {
        List<SupervisorSessionResponse> sessions = supervisorService.getActiveSessionsForConversation(conversationId);
        return ResponseEntity.ok(ApiResponse.success(sessions));
    }
}
