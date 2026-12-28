package com.chatbot.core.customer.controller;

import com.chatbot.core.customer.dto.CreateFeedbackRequest;
import com.chatbot.core.customer.dto.UpdateFeedbackRequest;
import com.chatbot.core.customer.mapper.CustomerNoteMapper;
import com.chatbot.core.customer.mapper.CustomerProfileMapper;
import com.chatbot.core.customer.service.*;
import com.chatbot.core.kernel.tenant.exception.InsufficientPermissionException;
import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.core.kernel.tenant.TenantPermissionValidator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class CustomerControllerSecurityTest {

    private TenantPermissionValidator permissionValidator;

    @BeforeEach
    void setUp() {
        permissionValidator = mock(TenantPermissionValidator.class);
        TenantContext.setTenantId(1L);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void customerControllerEnforcesMembershipAndValidatesPagingAndSort() {
        CustomerService customerService = mock(CustomerService.class);
        CustomerController controller = new CustomerController(customerService, permissionValidator);

        when(permissionValidator.getCurrentUserEmail()).thenReturn("outsider@test");
        when(permissionValidator.isActiveMember(1L, "outsider@test")).thenReturn(false);
        assertThrows(InsufficientPermissionException.class, () -> controller.getCustomers(0, 20, "updatedAt", "desc"));
        assertThrows(InsufficientPermissionException.class, () -> controller.getCustomerByPsid("psid-1"));
        verifyNoInteractions(customerService);

        when(permissionValidator.getCurrentUserEmail()).thenReturn("member@test");
        when(permissionValidator.isActiveMember(1L, "member@test")).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> controller.getCustomers(-1, 20, "updatedAt", "desc"));
        assertThrows(IllegalArgumentException.class, () -> controller.getCustomers(0, 101, "updatedAt", "desc"));

        when(customerService.getCustomers(any(Pageable.class))).thenReturn(Page.empty());
        controller.getCustomers(0, 20, "passwordHash", "asc");
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(customerService).getCustomers(captor.capture());
        assertEquals("updatedAt: ASC", captor.getValue().getSort().toString());
    }

    @Test
    void feedbackControllerEnforcesMembershipOnReadCreateAndOwnerOrEditorOnMutations() {
        FeedbackService feedbackService = mock(FeedbackService.class);
        FeedbackController controller = new FeedbackController(feedbackService, permissionValidator);

        when(permissionValidator.getCurrentUserEmail()).thenReturn("outsider@test");
        when(permissionValidator.isActiveMember(1L, "outsider@test")).thenReturn(false);
        assertThrows(InsufficientPermissionException.class, () -> controller.getAllFeedback());
        assertThrows(InsufficientPermissionException.class, () -> controller.createFeedback(mock(CreateFeedbackRequest.class)));
        verifyNoInteractions(feedbackService);

        when(permissionValidator.getCurrentUserEmail()).thenReturn("member@test");
        when(permissionValidator.isActiveMember(1L, "member@test")).thenReturn(true);
        when(permissionValidator.isOwnerOrEditor(1L, "member@test")).thenReturn(false);
        assertThrows(InsufficientPermissionException.class, () -> controller.updateFeedback(1L, mock(UpdateFeedbackRequest.class)));
        assertThrows(InsufficientPermissionException.class, () -> controller.deleteFeedback(1L));
        assertThrows(InsufficientPermissionException.class, () -> controller.updateCustomerSatisfaction(1L));
        verifyNoInteractions(feedbackService);
    }

    @Test
    void profileTagAndFollowUpControllersEnforceActiveMemberAndWriteRoles() {
        CustomerProfileService profileService = mock(CustomerProfileService.class);
        CustomerNoteService noteService = mock(CustomerNoteService.class);
        CustomerTimelineService timelineService = mock(CustomerTimelineService.class);
        CustomerSegmentationService segmentationService = mock(CustomerSegmentationService.class);
        CustomerProfileController profileController = new CustomerProfileController(
                profileService, noteService, timelineService, segmentationService,
                permissionValidator, mock(CustomerNoteMapper.class));

        CustomerTagService tagService = mock(CustomerTagService.class);
        CustomerTagController tagController = new CustomerTagController(
                tagService, mock(CustomerProfileMapper.class), permissionValidator);

        FollowUpService followUpService = mock(FollowUpService.class);
        FollowUpController followUpController = new FollowUpController(followUpService, permissionValidator);

        when(permissionValidator.getCurrentUserEmail()).thenReturn("outsider@test");
        when(permissionValidator.isActiveMember(1L, "outsider@test")).thenReturn(false);
        assertThrows(InsufficientPermissionException.class, () -> profileController.getAllCustomerProfiles());
        assertThrows(InsufficientPermissionException.class, () -> profileController.getCustomerTimeline(1L));
        assertThrows(InsufficientPermissionException.class, () -> tagController.list());
        assertThrows(InsufficientPermissionException.class, () -> followUpController.list(null, null));
        assertThrows(InsufficientPermissionException.class, () -> followUpController.get(1L));

        when(permissionValidator.getCurrentUserEmail()).thenReturn("member@test");
        when(permissionValidator.isActiveMember(1L, "member@test")).thenReturn(true);
        when(permissionValidator.isOwnerOrEditor(1L, "member@test")).thenReturn(false);
        assertThrows(InsufficientPermissionException.class, () -> profileController.deleteCustomerNote(1L));
        assertThrows(InsufficientPermissionException.class, () -> profileController.recalculateAllTiers(false));

        verifyNoInteractions(profileService, noteService, timelineService, segmentationService, tagService, followUpService);
    }
}
