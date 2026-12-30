package com.chatbot.spokes.facebook.outbound.service;

import com.chatbot.spokes.facebook.outbound.repository.FacebookOutboundMessageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Atomic claim of a pending outbound message.
 * Isolated in its own bean so @Transactional("spokesTransactionManager")
 * applies (self-invocation would bypass the proxy).
 */
@Service
@RequiredArgsConstructor
public class FacebookOutboundClaimService {

    private final FacebookOutboundMessageRepository outboundRepository;

    @Transactional("spokesTransactionManager")
    public int claimPendingMessage(UUID id, LocalDateTime now) {
        return outboundRepository.claimPendingMessage(id, now);
    }
}
