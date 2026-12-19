package com.chatbot.core.message.grpc;

import com.chatbot.core.message.store.model.Message;
import com.chatbot.core.message.store.service.ConversationService;
import com.chatbot.core.message.store.service.MessageService;
import com.chatbot.core.tenant.exception.TenantNotFoundException;
import com.chatbot.core.tenant.service.TenantService;
import com.chatbot.message.grpc.MessageServiceProto;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MessageServiceGrpcImplTest {

    @Mock
    private MessageService messageService;
    @Mock
    private ConversationService conversationService;
    @Mock
    private TenantService tenantService;

    private MessageServiceGrpcImpl service;

    @BeforeEach
    void setUp() {
        service = new MessageServiceGrpcImpl(messageService, conversationService, tenantService);
    }

    @Test
    void sendMessagePreservesInvalidTenantArgumentStatus() {
        StreamObserver<MessageServiceProto.SendMessageResponse> observer = mockObserver();
        MessageServiceProto.SendMessageRequest request = MessageServiceProto.SendMessageRequest.newBuilder()
                .setTenantId("invalid")
                .setMessage(MessageServiceProto.Message.newBuilder().setConversationId("1").build())
                .build();

        service.sendMessage(request, observer);

        assertStatus(observer, Status.INVALID_ARGUMENT);
        verifyNoInteractions(messageService, conversationService, tenantService);
    }

    @Test
    void sendMessagePreservesTenantNotFoundStatus() {
        StreamObserver<MessageServiceProto.SendMessageResponse> observer = mockObserver();
        doThrow(new TenantNotFoundException("Tenant not found"))
                .when(tenantService).getTenant(11L);
        MessageServiceProto.SendMessageRequest request = MessageServiceProto.SendMessageRequest.newBuilder()
                .setTenantId("11")
                .setMessage(MessageServiceProto.Message.newBuilder().setConversationId("1").build())
                .build();

        service.sendMessage(request, observer);

        assertStatus(observer, Status.NOT_FOUND);
        verifyNoInteractions(messageService, conversationService);
    }

    @Test
    void getMessageRejectsMalformedMessageId() {
        StreamObserver<MessageServiceProto.GetMessageResponse> observer = mockObserver();
        MessageServiceProto.GetMessageRequest request = MessageServiceProto.GetMessageRequest.newBuilder()
                .setTenantId("11")
                .setMessageId("invalid")
                .build();

        service.getMessage(request, observer);

        assertStatus(observer, Status.INVALID_ARGUMENT);
        verifyNoInteractions(messageService);
    }

    @Test
    void getConversationRejectsMalformedConversationId() {
        StreamObserver<MessageServiceProto.GetConversationResponse> observer = mockObserver();
        MessageServiceProto.GetConversationRequest request = MessageServiceProto.GetConversationRequest.newBuilder()
                .setTenantId("11")
                .setConversationId("invalid")
                .build();

        service.getConversation(request, observer);

        assertStatus(observer, Status.INVALID_ARGUMENT);
        verifyNoInteractions(conversationService);
    }

    @Test
    void updateMessageUsesRequestMessageIdForDomainEntity() {
        StreamObserver<MessageServiceProto.UpdateMessageResponse> observer = mockObserver();
        MessageServiceProto.UpdateMessageRequest request = MessageServiceProto.UpdateMessageRequest.newBuilder()
                .setTenantId("11")
                .setMessageId("321")
                .setMessage(MessageServiceProto.Message.newBuilder()
                        .setId("999")
                        .setConversationId("7")
                        .setContent("updated")
                        .build())
                .build();
        when(messageService.updateMessage(any(Message.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.updateMessage(request, observer);

        ArgumentCaptor<Message> messageCaptor = ArgumentCaptor.forClass(Message.class);
        verify(messageService).updateMessage(messageCaptor.capture());
        assertEquals(321L, messageCaptor.getValue().getId());
        ArgumentCaptor<MessageServiceProto.UpdateMessageResponse> responseCaptor =
                ArgumentCaptor.forClass(MessageServiceProto.UpdateMessageResponse.class);
        verify(observer).onNext(responseCaptor.capture());
        assertTrue(responseCaptor.getValue().getSuccess());
        assertEquals("321", responseCaptor.getValue().getMessage().getId());
        verify(observer).onCompleted();
    }

    @SuppressWarnings("unchecked")
    private static <T> StreamObserver<T> mockObserver() {
        return org.mockito.Mockito.mock(StreamObserver.class);
    }

    private static void assertStatus(StreamObserver<?> observer, Status expectedStatus) {
        ArgumentCaptor<Throwable> errorCaptor = ArgumentCaptor.forClass(Throwable.class);
        verify(observer).onError(errorCaptor.capture());
        verify(observer, never()).onNext(any());
        verify(observer, never()).onCompleted();
        assertEquals(expectedStatus.getCode(), Status.fromThrowable(errorCaptor.getValue()).getCode());
    }
}
