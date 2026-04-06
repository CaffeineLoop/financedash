package com.finledger;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Entry point for the FinLedger Finance Data Processing Backend.
 *
 * <p>Architecture: Layered monolith (Controller → Service → Repository)
 * <p>Database:      PostgreSQL — schema managed exclusively by Flyway
 * <p>Access Control: Hierarchical RBAC (configured in {@code com.finledger.security})
 */
@SpringBootApplication
@ConfigurationPropertiesScan   // picks up any @ConfigurationProperties beans automatically
public class FinLedgerApplication {

    public static void main(String[] args) {
        SpringApplication.run(FinLedgerApplication.class, args);
    }
}
