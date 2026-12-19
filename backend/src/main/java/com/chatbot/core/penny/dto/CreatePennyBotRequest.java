package com.chatbot.core.penny.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public class CreatePennyBotRequest {
    private String botName;
    private String botType = "CUSTOMER_SERVICE";
    private String botDescription = "";

    public String getBotName() {
        return botName;
    }

    public void setBotName(String botName) {
        this.botName = botName;
    }

    public String getBotType() {
        return botType;
    }

    public void setBotType(String botType) {
        this.botType = botType;
    }

    public String getBotDescription() {
        return botDescription;
    }

    public void setBotDescription(String botDescription) {
        this.botDescription = botDescription;
    }
}
