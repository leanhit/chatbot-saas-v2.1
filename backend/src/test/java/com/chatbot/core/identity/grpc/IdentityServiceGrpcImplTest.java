package com.chatbot.core.identity.grpc;

import com.chatbot.core.identity.grpc.IdentityServiceOuterClass.GetUserRequest;
import com.chatbot.core.identity.grpc.IdentityServiceOuterClass.GetUserResponse;
import com.chatbot.core.identity.grpc.IdentityServiceOuterClass.GetUserRoleRequest;
import com.chatbot.core.identity.grpc.IdentityServiceOuterClass.GetUserRoleResponse;
import com.chatbot.core.identity.grpc.IdentityServiceOuterClass.IsUserActiveRequest;
import com.chatbot.core.identity.grpc.IdentityServiceOuterClass.IsUserActiveResponse;
import com.chatbot.core.identity.grpc.IdentityServiceOuterClass.ValidateUserRequest;
import com.chatbot.core.identity.grpc.IdentityServiceOuterClass.ValidateUserResponse;
import com.chatbot.core.identity.service.JwtService;
import com.chatbot.core.user.repository.AuthRepository;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class IdentityServiceGrpcImplTest {

    @Mock
    private AuthRepository authRepository;
    @Mock
    private JwtService jwtService;

    private IdentityServiceGrpcImpl service;

    @BeforeEach
    void setUp() {
        service = new IdentityServiceGrpcImpl(authRepository, jwtService);
    }

    @Test
    void getUserProfileRejectsInvalidUserId() {
        StreamObserver<GetUserResponse> observer = mockObserver();

        service.getUserProfile(GetUserRequest.newBuilder().setUserId("invalid").build(), observer);

        assertInvalidArgument(observer);
        verifyNoInteractions(authRepository);
    }

    @Test
    void validateUserRejectsInvalidUserId() {
        StreamObserver<ValidateUserResponse> observer = mockObserver();

        service.validateUser(ValidateUserRequest.newBuilder().setUserId("invalid").build(), observer);

        assertInvalidArgument(observer);
        verifyNoInteractions(authRepository);
    }

    @Test
    void getUserRoleRejectsInvalidUserId() {
        StreamObserver<GetUserRoleResponse> observer = mockObserver();

        service.getUserRole(GetUserRoleRequest.newBuilder().setUserId("invalid").build(), observer);

        assertInvalidArgument(observer);
        verifyNoInteractions(authRepository);
    }

    @Test
    void isUserActiveRejectsInvalidUserId() {
        StreamObserver<IsUserActiveResponse> observer = mockObserver();

        service.isUserActive(IsUserActiveRequest.newBuilder().setUserId("invalid").build(), observer);

        assertInvalidArgument(observer);
        verifyNoInteractions(authRepository);
    }

    @SuppressWarnings("unchecked")
    private static <T> StreamObserver<T> mockObserver() {
        return org.mockito.Mockito.mock(StreamObserver.class);
    }

    private static void assertInvalidArgument(StreamObserver<?> observer) {
        ArgumentCaptor<Throwable> errorCaptor = ArgumentCaptor.forClass(Throwable.class);
        verify(observer).onError(errorCaptor.capture());
        verify(observer, never()).onNext(any());
        verify(observer, never()).onCompleted();
        assertEquals(Status.INVALID_ARGUMENT.getCode(), Status.fromThrowable(errorCaptor.getValue()).getCode());
        assertEquals("Invalid user ID format",
                Status.fromThrowable(errorCaptor.getValue()).getDescription());
    }
}
