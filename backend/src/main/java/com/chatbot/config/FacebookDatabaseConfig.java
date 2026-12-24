package com.chatbot.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.DependsOn;
import org.springframework.context.annotation.Primary;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.orm.hibernate5.SpringBeanContainer;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.jdbc.core.JdbcTemplate;
import com.chatbot.spokes.facebook.token.security.FacebookCredentialEncryptionProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

import javax.sql.DataSource;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/**
 * Separate database configuration for Facebook spoke
 * This allows Facebook spoke to have its own EntityManagerFactory and transaction management
 * enabling better decoupling from other spokes
 */
@Configuration
@EnableConfigurationProperties(FacebookCredentialEncryptionProperties.class)
@EnableJpaRepositories(
    basePackages = {
        "com.chatbot.spokes.facebook.repository",
        "com.chatbot.spokes.facebook.connection.repository",
        "com.chatbot.spokes.facebook.user.repository"
    },
    entityManagerFactoryRef = "facebookEntityManagerFactory",
    transactionManagerRef = "facebookTransactionManager"
)
public class FacebookDatabaseConfig {

    private final ConfigurableListableBeanFactory beanFactory;

    public FacebookDatabaseConfig(ConfigurableListableBeanFactory beanFactory) {
        this.beanFactory = beanFactory;
    }

    @Value("${app.hibernate.ddl-auto:none}")
    private String ddlAuto;

    @Bean
    public DataSource facebookDataSource(@Qualifier("userDataSource") DataSource userDataSource) {
        return userDataSource;
    }

    @Bean
    public JdbcTemplate facebookJdbcTemplate(@Qualifier("facebookDataSource") DataSource facebookDataSource) {
        return new JdbcTemplate(facebookDataSource);
    }

    @Bean
    @DependsOn({"userFlyway", "sharedFlyway", "spokesFlyway"})
    public LocalContainerEntityManagerFactoryBean facebookEntityManagerFactory(
            @Qualifier("facebookDataSource") DataSource facebookDataSource) {
        LocalContainerEntityManagerFactoryBean em = new LocalContainerEntityManagerFactoryBean();
        em.setDataSource(facebookDataSource);
        em.setPackagesToScan(
            "com.chatbot.spokes.facebook.model",
            "com.chatbot.spokes.facebook.connection.model",
            "com.chatbot.spokes.facebook.user.model"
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
        properties.put("hibernate.resource.beans.container", new SpringBeanContainer(beanFactory));
        
        Properties jpaProperties = new Properties();
        jpaProperties.putAll(properties);
        em.setJpaProperties(jpaProperties);
        return em;
    }

    @Bean
    public PlatformTransactionManager facebookTransactionManager(
            @Qualifier("facebookEntityManagerFactory")
            LocalContainerEntityManagerFactoryBean facebookEntityManagerFactory) {
        JpaTransactionManager transactionManager = new JpaTransactionManager();
        transactionManager.setEntityManagerFactory(facebookEntityManagerFactory.getObject());
        return transactionManager;
    }
}
