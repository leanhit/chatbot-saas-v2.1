package com.chatbot.core.customer.dto;

import java.util.List;

public record ImportResultResponse(
        boolean dryRun,
        int totalRows,
        int validRows,
        int imported,
        int skipped,
        int failed,
        List<ImportRowError> errors
) {}
