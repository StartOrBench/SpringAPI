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

    @Test
    void load_thirdPartyImportSql_allFilesExist() {
        for (String path : new String[]{
                "/thirdparty/import/insertLeague.sql", "/thirdparty/import/findLeagueId.sql",
                "/thirdparty/import/unlinkUser.sql", "/thirdparty/import/upsertTeam.sql",
                "/thirdparty/resolveSleeperIds.sql", "/thirdparty/resolveEspnIds.sql", "/thirdparty/findDefenses.sql",
                "/users/findProviderAccount.sql", "/users/updateSleeperUsername.sql", "/users/updateEspnCredentials.sql"}) {
            assertThat(sqlLoader.load(path)).as(path).isNotBlank();
        }
    }
}
