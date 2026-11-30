package com.fw.finora.billing;

import org.hibernate.cfg.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import java.sql.DriverManager;
import static org.assertj.core.api.Assertions.*;

@Testcontainers
class BillingMigrationTest {
    @Container static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");
    @Test void migrationMatchesEntityMappingsAndCanBeReappliedWithoutDuplicatingPermissions() throws Exception {
        try (var connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
             var sql = connection.createStatement()) {
            sql.execute("CREATE TABLE company (id BIGINT PRIMARY KEY)");
            sql.execute("CREATE TABLE service (id BIGINT PRIMARY KEY)");
            sql.execute("CREATE TABLE service_category (id BIGINT PRIMARY KEY)");
            sql.execute("CREATE SEQUENCE permission_sequence; CREATE SEQUENCE permission_category_sequence");
            sql.execute("CREATE TABLE permission_category(id BIGINT PRIMARY KEY,name VARCHAR(255) UNIQUE,created_at TIMESTAMP)");
            sql.execute("CREATE TABLE permission(id BIGINT PRIMARY KEY,name VARCHAR(255) UNIQUE,code VARCHAR(255) UNIQUE,permission_type VARCHAR(255),permission_category BIGINT,created_at TIMESTAMP)");
            var migration = new ClassPathResource("migration/V5__company_billing.sql");
            ScriptUtils.executeSqlScript(connection, migration);
            ScriptUtils.executeSqlScript(connection, migration);
            try (var result = sql.executeQuery("SELECT count(*) FROM permission")) {
                result.next(); assertThat(result.getInt(1)).isEqualTo(4);
            }
        }
        var config = new Configuration().addAnnotatedClass(CompanyBill.class).addAnnotatedClass(BillLine.class)
                .addAnnotatedClass(BillPayment.class).addAnnotatedClass(CompanyDiscount.class);
        config.setProperty("hibernate.connection.url", postgres.getJdbcUrl());
        config.setProperty("hibernate.connection.username", postgres.getUsername());
        config.setProperty("hibernate.connection.password", postgres.getPassword());
        config.setProperty("hibernate.physical_naming_strategy", "org.hibernate.boot.model.naming.PhysicalNamingStrategySnakeCaseImpl");
        config.setProperty("hibernate.hbm2ddl.auto", "validate");
        try (var factory = config.buildSessionFactory()) { assertThat(factory.isOpen()).isTrue(); }
    }
}
