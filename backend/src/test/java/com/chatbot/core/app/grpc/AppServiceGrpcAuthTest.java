package com.chatbot.core.app.grpc;

import com.chatbot.core.app.guard.service.AppGuardService;
import com.chatbot.core.app.registry.service.AppRegistryService;
import com.chatbot.core.app.subscription.service.AppSubscriptionService;
import com.chatbot.core.identity.security.CustomUserDetails;
import com.chatbot.core.tenant.grpc.GrpcAuthInterceptor;
import com.chatbot.core.user.model.User;
import io.grpc.Context;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.Mockito.*;

class AppServiceGrpcAuthTest {

    @Test
    void unauthenticatedCallIsRejected() {
        AppRegistryService registryService = mock(AppRegistryService.class);
        AppServiceGrpcImpl service = new AppServiceGrpcImpl(
                registryService, mock(AppSubscriptionService.class), mock(AppGuardService.class));
        @SuppressWarnings("unchecked")
        StreamObserver<GetAppResponse> observer = mock(StreamObserver.class);

        service.getApp(GetAppRequest.newBuilder().setAppId(1L).build(), observer);

        ArgumentCaptor<Throwable> errorCaptor = ArgumentCaptor.forClass(Throwable.class);
        verify(observer).onError(errorCaptor.capture());
        StatusRuntimeException ex = assertInstanceOf(StatusRuntimeException.class, errorCaptor.getValue());
        assertEquals(Status.Code.UNAUTHENTICATED, ex.getStatus().getCode());
        verifyNoInteractions(registryService);
    }

    @Test
    void userJwtCannotSpoofAnotherUserIdOnRegisterApp() {
        AppRegistryService registryService = mock(AppRegistryService.class);
        AppServiceGrpcImpl service = new AppServiceGrpcImpl(
                registryService, mock(AppSubscriptionService.class), mock(AppGuardService.class));
        @SuppressWarnings("unchecked")
        StreamObserver<RegisterAppResponse> observer = mock(StreamObserver.class);

        User user = new User();
        user.setId(10L);
        CustomUserDetails details = mock(CustomUserDetails.class);
        when(details.getUser()).thenReturn(user);

        Context ctx = Context.current().withValue(GrpcAuthInterceptor.USER_DETAILS, details);
        ctx.run(() -> service.registerApp(
                RegisterAppRequest.newBuilder().setUserId(99L).setAppType("CHATBOT").build(),
                observer));

        ArgumentCaptor<Throwable> errorCaptor = ArgumentCaptor.forClass(Throwable.class);
        verify(observer).onError(errorCaptor.capture());
        StatusRuntimeException ex = assertInstanceOf(StatusRuntimeException.class, errorCaptor.getValue());
        assertEquals(Status.Code.PERMISSION_DENIED, ex.getStatus().getCode());
        verifyNoInteractions(registryService);
    }

    @Test
    void internalServiceContextIsAllowedAndHidesInternalErrorMessage() {
        AppRegistryService registryService = mock(AppRegistryService.class);
        when(registryService.getAppById(1L)).thenThrow(new RuntimeException("sensitive db detail"));
        AppServiceGrpcImpl service = new AppServiceGrpcImpl(
                registryService, mock(AppSubscriptionService.class), mock(AppGuardService.class));
        @SuppressWarnings("unchecked")
        StreamObserver<GetAppResponse> observer = mock(StreamObserver.class);

        Context ctx = Context.current().withValue(GrpcAuthInterceptor.INTERNAL_SERVICE, true);
        ctx.run(() -> service.getApp(GetAppRequest.newBuilder().setAppId(1L).build(), observer));

        ArgumentCaptor<Throwable> errorCaptor = ArgumentCaptor.forClass(Throwable.class);
        verify(observer).onError(errorCaptor.capture());
        StatusRuntimeException ex = assertInstanceOf(StatusRuntimeException.class, errorCaptor.getValue());
        assertEquals(Status.Code.INTERNAL, ex.getStatus().getCode());
        assertEquals("Internal server error", ex.getStatus().getDescription());
    }
}
