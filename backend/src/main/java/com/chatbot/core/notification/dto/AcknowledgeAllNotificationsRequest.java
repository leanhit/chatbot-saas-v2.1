package com.chatbot.core.notification.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AcknowledgeAllNotificationsRequest(List<String> notificationIds) {}
