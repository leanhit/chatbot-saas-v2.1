package com.chatbot.core.user.grpc;

import com.chatbot.core.user.grpc.UserServiceProto.GetUserBasicInfoRequest;
import com.chatbot.core.user.grpc.UserServiceProto.GetUserBasicInfoResponse;
import com.chatbot.core.user.grpc.UserServiceProto.GetUserProfileRequest;
import com.chatbot.core.user.grpc.UserServiceProto.GetUserProfileResponse;
import com.chatbot.core.user.grpc.UserServiceProto.IsUserActiveRequest;
import com.chatbot.core.user.grpc.UserServiceProto.IsUserActiveResponse;
import com.chatbot.core.user.grpc.UserServiceProto.ValidateUserRequest;
import com.chatbot.core.user.grpc.UserServiceProto.ValidateUserResponse;
import com.chatbot.core.user.repository.UserProfileRepository;
import com.chatbot.core.user.repository.UserRepository;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class UserServiceGrpcImplTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private UserProfileRepository userProfileRepository;

    private UserServiceGrpcImpl service;

    @BeforeEach
    void setUp() {
        service = new UserServiceGrpcImpl(userRepository, userProfileRepository);
    }

    @Test
    void getUserProfileRejectsInvalidUserId() {
        StreamObserver<GetUserProfileResponse> observer = mockObserver();

        service.getUserProfile(GetUserProfileRequest.newBuilder().setUserId("invalid").build(), observer);

        assertInvalidArgument(observer);
        verifyNoInteractions(userRepository, userProfileRepository);
    }

    @Test
    void getUserBasicInfoRejectsInvalidUserId() {
        StreamObserver<GetUserBasicInfoResponse> observer = mockObserver();

        service.getUserBasicInfo(GetUserBasicInfoRequest.newBuilder().setUserId("invalid").build(), observer);

        assertInvalidArgument(observer);
        verifyNoInteractions(userRepository, userProfileRepository);
    }

    @Test
    void isUserActiveRejectsInvalidUserId() {
        StreamObserver<IsUserActiveResponse> observer = mockObserver();

        service.isUserActive(IsUserActiveRequest.newBuilder().setUserId("invalid").build(), observer);

        assertInvalidArgument(observer);
        verifyNoInteractions(userRepository, userProfileRepository);
    }

    @Test
    void validateUserPreservesFalseResponseForInvalidUserId() {
        StreamObserver<ValidateUserResponse> observer = mockObserver();

        service.validateUser(ValidateUserRequest.newBuilder().setUserId("invalid").build(), observer);

        ArgumentCaptor<ValidateUserResponse> responseCaptor =
                ArgumentCaptor.forClass(ValidateUserResponse.class);
        verify(observer).onNext(responseCaptor.capture());
        verify(observer).onCompleted();
        assertFalse(responseCaptor.getValue().getValid());
        assertFalse(responseCaptor.getValue().getIsActive());
        assertEquals("Invalid user ID format", responseCaptor.getValue().getMessage());
        verifyNoInteractions(userRepository, userProfileRepository);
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
