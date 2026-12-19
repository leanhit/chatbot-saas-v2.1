package com.chatbot.core.penny.rules.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonSetter;

import java.util.List;
import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public class ImportCustomLogicRequest {
    private Boolean dryRun;
    private String strategy;
    private boolean strategyPresent;
    private List<Map<String, Object>> rules;
    private boolean rulesPresent;
    private List<Map<String, Object>> templates;
    private boolean templatesPresent;

    public Boolean getDryRun() {
        return dryRun;
    }

    public void setDryRun(Boolean dryRun) {
        this.dryRun = dryRun;
    }

    public String getStrategy() {
        return strategy;
    }

    @JsonSetter("strategy")
    public void setStrategy(String strategy) {
        this.strategy = strategy;
        this.strategyPresent = true;
    }

    @JsonIgnore
    public boolean isStrategyPresent() {
        return strategyPresent;
    }

    public List<Map<String, Object>> getRules() {
        return rules;
    }

    @JsonSetter("rules")
    public void setRules(List<Map<String, Object>> rules) {
        this.rules = rules;
        this.rulesPresent = true;
    }

    @JsonIgnore
    public boolean isRulesPresent() {
        return rulesPresent;
    }

    public List<Map<String, Object>> getTemplates() {
        return templates;
    }

    @JsonSetter("templates")
    public void setTemplates(List<Map<String, Object>> templates) {
        this.templates = templates;
        this.templatesPresent = true;
    }

    @JsonIgnore
    public boolean isTemplatesPresent() {
        return templatesPresent;
    }
}
