package com.chatbot.core.ai.controller;

import com.chatbot.core.ai.dto.GenerateSuggestionRequest;
import com.chatbot.core.ai.mapper.AiMapper;
import com.chatbot.core.ai.service.AiSuggestionService;
import com.chatbot.core.ai.service.SentimentService;
import com.chatbot.core.identity.model.SystemRole;
import com.chatbot.core.identity.security.CustomUserDetails;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import com.chatbot.core.user.model.User;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class AiControllerSecurityTest {

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    private CustomUserDetails userDetails(Long id, String email, SystemRole role) {
        User u = new User();
        u.setId(id);
        u.setEmail(email);
        u.setSystemRole(role);
        return new CustomUserDetails(u);
    }

    @Test
    void suggestionAndSentimentControllersEnforceTenantMembershipIndependentlyOfSystemRole() {
        TenantContext.setTenantId(1L);
        TenantPermissionValidator permissionValidator = mock(TenantPermissionValidator.class);
        AiSuggestionService suggestionService = mock(AiSuggestionService.class);
        SentimentService sentimentService = mock(SentimentService.class);
        AiSuggestionController suggestionController = new AiSuggestionController(
                suggestionService, mock(AiMapper.class), permissionValidator);
        SentimentController sentimentController = new SentimentController(
                sentimentService, mock(AiMapper.class), permissionValidator);

        when(permissionValidator.getCurrentUserEmail()).thenReturn("foreign-admin@platform.test");
        when(permissionValidator.isActiveMember(1L, "foreign-admin@platform.test")).thenReturn(false);

        assertThrows(InsufficientPermissionException.class, () -> suggestionController.getPendingSuggestions());
        assertThrows(InsufficientPermissionException.class, () -> suggestionController.getSuggestionsForConversation(10L));
        assertThrows(InsufficientPermissionException.class, () -> suggestionController.acceptSuggestion(10L));
        assertThrows(InsufficientPermissionException.class, () -> suggestionController.rejectSuggestion(10L, null));
        assertThrows(InsufficientPermissionException.class, () -> sentimentController.scoreConversation(10L));
        assertThrows(InsufficientPermissionException.class, () -> sentimentController.getLatestSentiment(10L));
        assertThrows(InsufficientPermissionException.class, () -> suggestionController.generateSuggestion(
                new GenerateSuggestionRequest(10L, 99L, null, null),
                userDetails(1L, "foreign-admin@platform.test", SystemRole.ADMIN)));

        verifyNoInteractions(suggestionService, sentimentService);
    }

    @Test
    void tenantOwnerWithSystemRoleUserCanGenerateForAnotherAgentWhileMemberCannot() {
        TenantContext.setTenantId(1L);
        TenantPermissionValidator permissionValidator = mock(TenantPermissionValidator.class);
        AiSuggestionService suggestionService = mock(AiSuggestionService.class);
        AiSuggestionController controller = new AiSuggestionController(
                suggestionService, mock(AiMapper.class), permissionValidator);

        CustomUserDetails member = userDetails(2L, "member@tenant1.test", SystemRole.USER);
        when(permissionValidator.isActiveMember(1L, "member@tenant1.test")).thenReturn(true);
        when(permissionValidator.isOwnerOrEditor(1L, "member@tenant1.test")).thenReturn(false);
        assertThrows(InsufficientPermissionException.class, () -> controller.generateSuggestion(
                new GenerateSuggestionRequest(10L, 99L, null, null), member));
        verifyNoInteractions(suggestionService);

        CustomUserDetails owner = userDetails(3L, "owner@tenant1.test", SystemRole.USER);
        when(permissionValidator.isActiveMember(1L, "owner@tenant1.test")).thenReturn(true);
        when(permissionValidator.isOwnerOrEditor(1L, "owner@tenant1.test")).thenReturn(true);
        when(suggestionService.generateSuggestion(10L, 99L, null, null)).thenReturn(Optional.empty());

        var res = controller.generateSuggestion(new GenerateSuggestionRequest(10L, 99L, null, null), owner);
        assertEquals(200, res.getStatusCode().value());
        verify(suggestionService).generateSuggestion(10L, 99L, null, null);
    }
}
