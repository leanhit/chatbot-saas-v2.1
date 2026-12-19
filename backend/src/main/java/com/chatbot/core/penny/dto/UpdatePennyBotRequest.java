package com.chatbot.core.penny.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonSetter;

import java.util.LinkedHashMap;
import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public class UpdatePennyBotRequest {
    private String botName;
    private boolean botNamePresent;
    private String botType;
    private boolean botTypePresent;
    private String description;
    private boolean descriptionPresent;
    private Boolean isActive;
    private boolean activePresent;
    private Boolean isEnabled;
    private boolean enabledPresent;

    public String getBotName() {
        return botName;
    }

    @JsonSetter("botName")
    public void setBotName(String botName) {
        this.botName = botName;
        this.botNamePresent = true;
    }

    @JsonIgnore
    public boolean isBotNamePresent() {
        return botNamePresent;
    }

    public String getBotType() {
        return botType;
    }

    @JsonSetter("botType")
    public void setBotType(String botType) {
        this.botType = botType;
        this.botTypePresent = true;
    }

    @JsonIgnore
    public boolean isBotTypePresent() {
        return botTypePresent;
    }

    public String getDescription() {
        return description;
    }

    @JsonSetter("description")
    public void setDescription(String description) {
        this.description = description;
        this.descriptionPresent = true;
    }

    @JsonIgnore
    public boolean isDescriptionPresent() {
        return descriptionPresent;
    }

    public Boolean getIsActive() {
        return isActive;
    }

    @JsonSetter("isActive")
    public void setIsActive(Boolean isActive) {
        this.isActive = isActive;
        this.activePresent = true;
    }

    @JsonIgnore
    public boolean isActivePresent() {
        return activePresent;
    }

    public Boolean getIsEnabled() {
        return isEnabled;
    }

    @JsonSetter("isEnabled")
    public void setIsEnabled(Boolean isEnabled) {
        this.isEnabled = isEnabled;
        this.enabledPresent = true;
    }

    @JsonIgnore
    public boolean isEnabledPresent() {
        return enabledPresent;
    }

    public Map<String, Object> toUpdateMap() {
        Map<String, Object> updates = new LinkedHashMap<>();
        if (botNamePresent) {
            updates.put("botName", botName);
        }
        if (botTypePresent) {
            updates.put("botType", botType);
        }
        if (descriptionPresent) {
            updates.put("description", description);
        }
        if (activePresent) {
            updates.put("isActive", isActive);
        }
        if (enabledPresent) {
            updates.put("isEnabled", isEnabled);
        }
        return updates;
    }
}
