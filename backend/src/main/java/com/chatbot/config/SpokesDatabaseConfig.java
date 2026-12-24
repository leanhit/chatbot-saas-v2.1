package com.chatbot.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Qualifier;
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
        "com.chatbot.spokes.odoo.repository",
        "com.chatbot.spokes.marketplace.repository",
        "com.chatbot.spokes.social.repository",
        "com.chatbot.spokes.facebook.webhook.repository",
        "com.chatbot.spokes.facebook.outbound.repository"
    },
    entityManagerFactoryRef = "spokesEntityManagerFactory",
    transactionManagerRef = "spokesTransactionManager"
)
public class SpokesDatabaseConfig {

    @Value("${app.hibernate.ddl-auto:none}")
    private String ddlAuto;

    @Bean
    public DataSource spokesDataSource(@Qualifier("userDataSource") DataSource userDataSource) {
        return userDataSource;
    }

    @Bean
    @DependsOn({"userFlyway", "sharedFlyway", "spokesFlyway"})
    public LocalContainerEntityManagerFactoryBean spokesEntityManagerFactory(
            @Qualifier("spokesDataSource") DataSource spokesDataSource) {
        LocalContainerEntityManagerFactoryBean em = new LocalContainerEntityManagerFactoryBean();
        em.setDataSource(spokesDataSource);
        em.setPackagesToScan(
            "com.chatbot.spokes.odoo.model",
            "com.chatbot.spokes.marketplace.model",
            "com.chatbot.spokes.social.model",
            "com.chatbot.spokes.facebook.webhook.model",
            "com.chatbot.spokes.facebook.outbound.model"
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
    public PlatformTransactionManager spokesTransactionManager(
            @org.springframework.beans.factory.annotation.Qualifier("spokesEntityManagerFactory")
            LocalContainerEntityManagerFactoryBean spokesEntityManagerFactory) {
        JpaTransactionManager transactionManager = new JpaTransactionManager();
        transactionManager.setEntityManagerFactory(spokesEntityManagerFactory.getObject());
        return transactionManager;
    }
}
