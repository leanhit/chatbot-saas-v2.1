package com.chatbot.core.tenant.dto;

import lombok.Builder;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

@Builder
public record TenantSearchRequest(
        String keyword,
        int page,
        int size,
        String sortBy,
        String sortDirection
) {
    public TenantSearchRequest {
        if (size <= 0) {
            size = 10;
        }
        if (sortBy == null) {
            sortBy = "name";
        }
        if (sortDirection == null) {
            sortDirection = "asc";
        }
    }

    public Pageable toPageable() {
        Sort.Direction direction = Sort.Direction.fromString(sortDirection);
        return PageRequest.of(page, size, Sort.by(direction, sortBy));
    }
}
