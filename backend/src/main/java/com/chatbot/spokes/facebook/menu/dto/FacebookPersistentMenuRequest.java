package com.chatbot.spokes.facebook.menu.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record FacebookPersistentMenuRequest(
        @NotEmpty @Size(max = 5) List<@Valid LocaleMenu> menus
) {
    public record LocaleMenu(
            @NotBlank String locale,
            boolean composerInputDisabled,
            @NotEmpty @Size(max = 3) List<@Valid CallToAction> callToActions
    ) {}

    public record CallToAction(
            @NotBlank String type,
            @NotBlank @Size(max = 30) String title,
            @Size(max = 1000) String payload,
            @Size(max = 2048) String url,
            String webviewHeightRatio
    ) {}
}
