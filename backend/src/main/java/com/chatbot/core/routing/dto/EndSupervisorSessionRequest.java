package com.chatbot.core.routing.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonSetter;

@JsonIgnoreProperties(ignoreUnknown = true)
public class EndSupervisorSessionRequest {
    private String notes;
    private Object rating;
    private boolean ratingPresent;

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public Object getRating() {
        return rating;
    }

    @JsonSetter("rating")
    public void setRating(Object rating) {
        this.rating = rating;
        this.ratingPresent = true;
    }

    public boolean isRatingPresent() {
        return ratingPresent;
    }
}
