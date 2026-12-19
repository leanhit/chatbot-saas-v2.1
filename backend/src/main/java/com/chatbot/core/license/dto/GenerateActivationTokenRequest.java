package com.chatbot.core.license.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;
import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public class GenerateActivationTokenRequest {
    private List<String> features = List.of("facebook", "zalo");
    private List<String> modules = List.of("reengage", "ai-reply");
    private Map<String, Integer> limits = Map.of("bots", 2, "storage", 1000);

    public List<String> getFeatures() {
        return features;
    }

    public void setFeatures(List<String> features) {
        this.features = features;
    }

    public List<String> getModules() {
        return modules;
    }

    public void setModules(List<String> modules) {
        this.modules = modules;
    }

    public Map<String, Integer> getLimits() {
        return limits;
    }

    public void setLimits(Map<String, Integer> limits) {
        this.limits = limits;
    }
}
