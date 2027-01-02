package com.chatbot.core.tenantgrpc.port;

import java.util.Optional;

public interface GrpcUserAuthenticator {

    Optional<GrpcAuthenticatedPrincipal> authenticate(String token);
}
