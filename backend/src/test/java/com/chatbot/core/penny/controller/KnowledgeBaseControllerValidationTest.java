package com.chatbot.core.penny.controller;

import com.chatbot.core.penny.kb.EmbeddingService;
import com.chatbot.core.penny.kb.KnowledgeArticleRepository;
import com.chatbot.core.penny.kb.KnowledgeBaseSearchService;
import com.chatbot.core.penny.kb.mapper.KnowledgeArticleMapper;
import com.chatbot.core.penny.repository.PennyBotRepository;
import com.chatbot.core.tenant.service.TenantPermissionValidator;
import com.chatbot.core.kernel.security.SecurityUtils;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class KnowledgeBaseControllerValidationTest {

    @Test
    void importArticlesRejectsInvalidItemsBeforePersistence() throws Exception {
        KnowledgeArticleRepository articleRepository = mock(KnowledgeArticleRepository.class);
        KnowledgeBaseController controller = new KnowledgeBaseController(
                articleRepository,
                mock(PennyBotRepository.class),
                mock(EmbeddingService.class),
                mock(KnowledgeBaseSearchService.class),
                mock(KnowledgeArticleMapper.class),
                mock(TenantPermissionValidator.class));
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setValidator(validator)
                .build();

        try (MockedStatic<SecurityUtils> securityUtils = mockStatic(SecurityUtils.class)) {
            securityUtils.when(SecurityUtils::getCurrentTenantId).thenReturn(Optional.of(7L));

            mockMvc.perform(post("/api/penny/bots/{botId}/kb/import", UUID.randomUUID())
                            .contentType("application/json")
                            .content("[{\"title\":\" \",\"content\":\"\"}]"))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(articleRepository);
        } finally {
            validator.close();
        }
    }
}
