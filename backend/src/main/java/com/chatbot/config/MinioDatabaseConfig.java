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

/**
 * Separate database configuration for MinIO spoke
 * This allows MinIO spoke to have its own EntityManagerFactory and transaction management
 * enabling better decoupling from other spokes
 */
@Configuration
@EnableJpaRepositories(
    basePackages = {
        "com.chatbot.spokes.minio.repository",
        "com.chatbot.spokes.minio.image.fileMetadata.repository",
        "com.chatbot.spokes.minio.image.category.repository"
    },
    entityManagerFactoryRef = "minioEntityManagerFactory",
    transactionManagerRef = "minioTransactionManager"
)
public class MinioDatabaseConfig {

    @Value("${app.hibernate.ddl-auto:none}")
    private String ddlAuto;

    @Bean
    public DataSource minioDataSource(@Qualifier("userDataSource") DataSource userDataSource) {
        return userDataSource;
    }

    @Bean
    @DependsOn({"userFlyway", "sharedFlyway", "spokesFlyway"})
    public LocalContainerEntityManagerFactoryBean minioEntityManagerFactory(
            @Qualifier("minioDataSource") DataSource minioDataSource) {
        LocalContainerEntityManagerFactoryBean em = new LocalContainerEntityManagerFactoryBean();
        em.setDataSource(minioDataSource);
        em.setPackagesToScan(
            "com.chatbot.spokes.minio.model",
            "com.chatbot.spokes.minio.image.fileMetadata.model",
            "com.chatbot.spokes.minio.image.category.model"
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
    public PlatformTransactionManager minioTransactionManager(
            @org.springframework.beans.factory.annotation.Qualifier("minioEntityManagerFactory")
            LocalContainerEntityManagerFactoryBean minioEntityManagerFactory) {
        JpaTransactionManager transactionManager = new JpaTransactionManager();
        transactionManager.setEntityManagerFactory(minioEntityManagerFactory.getObject());
        return transactionManager;
    }
}
