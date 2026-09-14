package com.example.StartOrBenchAPI.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SqlLoaderTest {

    private final SqlLoader sqlLoader = new SqlLoader();

    @Test
    void load_leadingSlashPath_loadsSqlFromClasspath() {
        String sql = sqlLoader.load("/users/findByGoogleSubject.sql");

        assertThat(sql).contains("SELECT * FROM users WHERE google_subject = ?");
    }

    @Test
    void load_pathWithoutLeadingSlash_loadsSqlFromClasspath() {
        String sql = sqlLoader.load("users/createGoogleUser.sql");

        assertThat(sql).contains("INSERT INTO users");
    }
}
