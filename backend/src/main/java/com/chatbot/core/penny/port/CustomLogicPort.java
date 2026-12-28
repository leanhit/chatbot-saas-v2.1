package com.chatbot.core.penny.port;

import com.chatbot.core.penny.context.ConversationContext;
import com.chatbot.core.penny.dto.request.MiddlewareRequest;
import com.chatbot.core.penny.dto.response.MiddlewareResponse;
import com.chatbot.core.penny.routing.dto.IntentAnalysisResult;

public interface CustomLogicPort {
    MiddlewareResponse processWithCustomLogic(
            MiddlewareRequest request,
            ConversationContext context,
            IntentAnalysisResult intentAnalysis);
}
