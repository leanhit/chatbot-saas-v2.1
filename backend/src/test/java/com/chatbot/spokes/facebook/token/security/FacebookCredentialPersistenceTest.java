package com.chatbot.spokes.facebook.token.security;

import com.chatbot.core.kernel.tenant.TenantContext;
import com.chatbot.spokes.facebook.connection.model.FacebookConnection;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.orm.hibernate5.SpringBeanContainer;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import javax.sql.DataSource;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FacebookCredentialPersistenceTest {

    @AfterEach
    void clearTenantContext() {
        TenantContext.clear();
    }

    @Test
    void persistsCiphertextAndRestoresPlaintextUsingSpringManagedJpaComponents() {
        FacebookCredentialEncryptionProperties encryptionProperties =
                new FacebookCredentialEncryptionProperties();
        Map<String, String> keys = new HashMap<>();
        keys.put("v1", Base64.getEncoder().encodeToString(new byte[32]));
        encryptionProperties.setKeys(keys);
        AnnotationConfigApplicationContext springContext =
                new AnnotationConfigApplicationContext();
        springContext.registerBean(FacebookCredentialEncryptionProperties.class,
                () -> encryptionProperties);
        springContext.registerBean(FacebookCredentialEncryptionService.class,
                () -> new FacebookCredentialEncryptionService(encryptionProperties));
        springContext.registerBean(FacebookCredentialAttributeConverter.class);
        springContext.registerBean(FacebookConnectionEncryptionMetadataListener.class);
        springContext.refresh();

        DataSource dataSource = testDataSource();
        LocalContainerEntityManagerFactoryBean entityManagerFactoryBean =
                new LocalContainerEntityManagerFactoryBean();
        entityManagerFactoryBean.setDataSource(dataSource);
        entityManagerFactoryBean.setPackagesToScan(
                "com.chatbot.spokes.facebook.connection.model");
        entityManagerFactoryBean.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
        Properties jpaProperties = new Properties();
        jpaProperties.put("hibernate.hbm2ddl.auto", "create-drop");
        jpaProperties.put("hibernate.dialect", "org.hibernate.dialect.H2Dialect");
        jpaProperties.put("hibernate.resource.beans.container",
                new SpringBeanContainer(springContext.getDefaultListableBeanFactory()));
        entityManagerFactoryBean.setJpaProperties(jpaProperties);
        entityManagerFactoryBean.afterPropertiesSet();

        UUID id = UUID.randomUUID();
        TenantContext.setTenantId(10L);
        var entityManager = entityManagerFactoryBean.getObject().createEntityManager();
        try {
            FacebookConnection connection = new FacebookConnection();
            connection.setId(id);
            connection.setTenantId(10L);
            connection.setPageAccessToken("page-token-secret");
            connection.setUserAccessToken("user-token-secret");

            entityManager.getTransaction().begin();
            entityManager.persist(connection);
            entityManager.getTransaction().commit();

            String storedPageToken = (String) entityManager.createNativeQuery(
                            "SELECT page_access_token FROM facebook_connection WHERE id = :id")
                    .setParameter("id", id)
                    .getSingleResult();
            String storedUserToken = (String) entityManager.createNativeQuery(
                            "SELECT user_access_token FROM facebook_connection WHERE id = :id")
                    .setParameter("id", id)
                    .getSingleResult();
            assertTrue(storedPageToken.startsWith("fbenc:v1:"));
            assertTrue(storedUserToken.startsWith("fbenc:v1:"));
            assertTrue(!storedPageToken.contains("page-token-secret"));

            entityManager.clear();
            FacebookConnection restored = entityManager.find(FacebookConnection.class, id);
            assertEquals("page-token-secret", restored.getPageAccessToken());
            assertEquals("user-token-secret", restored.getUserAccessToken());
            assertEquals("v1", restored.getTokenKeyVersion());
            assertNotNull(restored.getTokenEncryptionRotatedAt());
        } finally {
            if (entityManager.getTransaction().isActive()) {
                entityManager.getTransaction().rollback();
            }
            entityManager.close();
            entityManagerFactoryBean.destroy();
            springContext.close();
        }
    }

    private DataSource testDataSource() {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:facebook-credential-persistence;DB_CLOSE_DELAY=-1");
        return dataSource;
    }
}
