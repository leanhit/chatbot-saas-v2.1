package com.chatbot.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.DependsOn;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

@Configuration
@EnableJpaRepositories(
    basePackages = {
        "com.chatbot.core.message.repository",
        "com.chatbot.core.message.store.repository",
        "com.chatbot.core.message.usage.repository",
        "com.chatbot.core.penny.repository",
        "com.chatbot.core.penny.kb",
        "com.chatbot.core.penny.escalation",
        "com.chatbot.core.penny.analytics",
        "com.chatbot.core.penny.rules",
        "com.chatbot.core.ai.repository",
        "com.chatbot.core.analytics.repository",
        "com.chatbot.core.webchat.repository",
        "com.chatbot.core.penny.flow.repository"
    },
    entityManagerFactoryRef = "messageEntityManagerFactory",
    transactionManagerRef = "messageTransactionManager"
)
public class MessageHubConfig {

    @Value("${app.hibernate.ddl-auto:none}")
    private String ddlAuto;

    @Bean
    @ConfigurationProperties(prefix = "app.datasource.message")
    public DataSource messageDataSource() {
        return DataSourceBuilder.create().build();
    }

    @Bean
    @DependsOn("messageFlyway")
    public LocalContainerEntityManagerFactoryBean messageEntityManagerFactory() {
        LocalContainerEntityManagerFactoryBean em = new LocalContainerEntityManagerFactoryBean();
        em.setDataSource(messageDataSource());
        em.setPackagesToScan(
            "com.chatbot.core.message.model",
            "com.chatbot.core.message.store.model",
            "com.chatbot.core.message.usage.model",
            "com.chatbot.core.penny.model",
            "com.chatbot.core.penny.kb",
            "com.chatbot.core.penny.escalation",
            "com.chatbot.core.penny.analytics",
            "com.chatbot.core.penny.rules",
            "com.chatbot.core.ai.model",
            "com.chatbot.core.analytics.model",
            "com.chatbot.core.webchat.model",
            "com.chatbot.core.penny.flow.model"
        );

        HibernateJpaVendorAdapter vendorAdapter = new HibernateJpaVendorAdapter();
        em.setJpaVendorAdapter(vendorAdapter);

        Map<String, Object> properties = new HashMap<>();
        properties.put("hibernate.hbm2ddl.auto", ddlAuto);
        properties.put("hibernate.dialect", "org.hibernate.dialect.PostgreSQLDialect");
        properties.put("hibernate.physical_naming_strategy", "org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy");
        properties.put("hibernate.jdbc.time_zone", "UTC");
        properties.put("hibernate.show_sql", "false");
        properties.put("hibernate.format_sql", "false");
        properties.put("hibernate.jdbc.lob.non_contextual_creation", "true");
        properties.put("hibernate.jdbc.time_out", "30");
        
        Properties jpaProperties = new Properties();
        jpaProperties.putAll(properties);
        em.setJpaProperties(jpaProperties);
        return em;
    }

    @Bean
    public PlatformTransactionManager messageTransactionManager() {
        JpaTransactionManager transactionManager = new JpaTransactionManager();
        transactionManager.setEntityManagerFactory(messageEntityManagerFactory().getObject());
        return transactionManager;
    }
}
