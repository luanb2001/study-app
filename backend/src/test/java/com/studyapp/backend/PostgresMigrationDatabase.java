package com.studyapp.backend;

import org.flywaydb.core.Flyway;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import java.io.IOException;
import java.nio.file.Path;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

final class PostgresMigrationDatabase {
    final JdbcTemplate jdbcTemplate;
    final Flyway flyway;
    private final DriverManagerDataSource dataSource;

    // The T05 runner owns this temporary cluster and removes its databases on exit.
    PostgresMigrationDatabase(Flyway applicationFlyway) {
        String database = "t13_" + UUID.randomUUID().toString().replace("-", "");
        var admin = new JdbcTemplate(applicationFlyway.getConfiguration().getDataSource());
        admin.execute("CREATE DATABASE " + database + " TEMPLATE template0");
        String adminUrl = System.getenv("T05_DATABASE_URL");
        String url = adminUrl.substring(0, adminUrl.lastIndexOf('/') + 1) + database;
        this.dataSource = new DriverManagerDataSource(url, "studyapp_t05", System.getenv("T05_DATABASE_PASSWORD"));
        this.jdbcTemplate = new JdbcTemplate(this.dataSource);
        this.flyway = Flyway.configure().configuration(applicationFlyway.getConfiguration())
                .dataSource(this.dataSource).load();
    }

    void populate(String file) {
        new ResourceDatabasePopulator(new ClassPathResource("migration/" + file)).execute(this.dataSource);
    }

    void dump(Path file) throws IOException, InterruptedException {
        this.runClient("pg_dump", "--format=custom", "--file", file.toString());
    }

    void restore(Path file) throws IOException, InterruptedException {
        this.runClient("pg_restore", "--exit-on-error", "--single-transaction", file.toString());
    }

    private void runClient(String... command) throws IOException, InterruptedException {
        var builder = new ProcessBuilder(command).redirectErrorStream(true);
        builder.command().add(1, "--dbname=" + this.dataSource.getUrl().substring("jdbc:".length()));
        builder.environment().put("PGUSER", this.dataSource.getUsername());
        builder.environment().put("PGPASSWORD", this.dataSource.getPassword());

        var process = builder.start();
        String output = new String(process.getInputStream().readAllBytes());
        assertThat(process.waitFor()).as("%s: %s", command[0], output).isZero();
    }
}
