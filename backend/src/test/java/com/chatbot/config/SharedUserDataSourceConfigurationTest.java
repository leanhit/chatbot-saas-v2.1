package com.chatbot.config;

import org.junit.jupiter.api.Test;

import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;

class SharedUserDataSourceConfigurationTest {

    @Test
    void hubAndSpokeAliasesReuseTheSingleUserDataSource() {
        DataSource userDataSource = mock(DataSource.class);

        assertSame(userDataSource, new HubDatabaseConfig().sharedDataSource(userDataSource));
        assertSame(userDataSource, new SpokesDatabaseConfig().spokesDataSource(userDataSource));
        assertSame(userDataSource, new FacebookDatabaseConfig(null).facebookDataSource(userDataSource));
        assertSame(userDataSource, new MinioDatabaseConfig().minioDataSource(userDataSource));
    }
}
