package com.chatbot.core.penny.flow.repository;

import com.chatbot.core.penny.flow.model.BotFlow;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface BotFlowRepository extends JpaRepository<BotFlow, UUID> {

    List<BotFlow> findByBotIdAndTenantIdOrderByUpdatedAtDesc(UUID botId, Long tenantId);

    Optional<BotFlow> findByIdAndBotIdAndTenantId(UUID id, UUID botId, Long tenantId);

    Optional<BotFlow> findByBotIdAndTenantIdAndStatus(UUID botId, Long tenantId, BotFlow.Status status);
}
