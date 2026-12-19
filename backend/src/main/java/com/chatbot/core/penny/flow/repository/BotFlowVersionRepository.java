package com.chatbot.core.penny.flow.repository;

import com.chatbot.core.penny.flow.model.BotFlowVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface BotFlowVersionRepository extends JpaRepository<BotFlowVersion, UUID> {

    List<BotFlowVersion> findByFlowIdOrderByVersionDesc(UUID flowId);

    Optional<BotFlowVersion> findByFlowIdAndVersion(UUID flowId, int version);
}
