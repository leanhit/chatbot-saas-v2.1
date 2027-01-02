package com.chatbot.core.tenantgrpc.port;

import com.chatbot.core.user.port.AuthenticatedUserPrincipal;
import org.springframework.security.core.userdetails.UserDetails;

public interface GrpcAuthenticatedPrincipal extends AuthenticatedUserPrincipal, UserDetails {
}
