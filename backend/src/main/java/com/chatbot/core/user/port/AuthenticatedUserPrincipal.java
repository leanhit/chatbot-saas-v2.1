package com.chatbot.core.user.port;

import com.chatbot.core.user.model.User;

public interface AuthenticatedUserPrincipal {

    User getUser();

    String getUsername();
}
