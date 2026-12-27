package com.chatbot.spokes.facebook.webhook.service;

import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.spokes.facebook.webhook.repository.FacebookInboundDedupRepository;
import com.chatbot.shared.utils.DateUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class FacebookDedupReplayService {

    private final FacebookInboundDedupRepository repository;

    @Transactional(transactionManager = "spokesTransactionManager")
    public boolean resetForReplay(String pageId, String mid) {
        Long tenantId = requireTenantId();
        if (pageId == null || pageId.isBlank() || mid == null || mid.isBlank()) {
            throw new IllegalArgumentException("Page ID and MID are required");
        }
        return repository.resetForReplay(
                tenantId,
                pageId.trim(),
                mid.trim(),
                DateUtils.nowUtcLocalDateTime()) == 1;
    }

    private Long requireTenantId() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new IllegalArgumentException("Tenant context not found");
        }
        return tenantId;
    }
}
