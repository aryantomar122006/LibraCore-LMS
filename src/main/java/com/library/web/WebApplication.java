package com.library.web;

import com.library.dao.BookDao;
import com.library.dao.LoanDao;
import com.library.dao.MemberDao;
import com.library.dao.SqliteBookDao;
import com.library.dao.SqliteLoanDao;
import com.library.dao.SqliteMemberDao;
import com.library.database.DatabaseManager;
import com.library.database.SqliteToPostgresMigrator;
import com.library.service.LibraryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Spring Boot Web Application entry point for LibraCore LMS.
 * Preserves and reuses the core DAO and LibraryService layers.
 */
@SpringBootApplication
public class WebApplication {

    private static final Logger log = LoggerFactory.getLogger(WebApplication.class);

    public static void main(String[] args) {
        SpringApplication.run(WebApplication.class, args);
    }

    @Bean
    public DatabaseManager databaseManager(
            @Value("${app.database.url:}") String configuredUrl,
            @Value("${app.database.sqlite-path:library.db}") String sqliteFallbackPath,
            @Value("${app.database.username:}") String username,
            @Value("${app.database.password:}") String password) {
        DatabaseManager manager = DatabaseManager.fromConfig(
                configuredUrl, sqliteFallbackPath, username, password);
        manager.initializeDatabase();
        log.info("LibraCore database initialized using engine={} location={}",
                manager.getEngine().getLabel(), manager.getDatabasePath());
        return manager;
    }

    @Bean
    public BookDao bookDao(DatabaseManager databaseManager) {
        return new SqliteBookDao(databaseManager);
    }

    @Bean
    public MemberDao memberDao(DatabaseManager databaseManager) {
        return new SqliteMemberDao(databaseManager);
    }

    @Bean
    public LoanDao loanDao(DatabaseManager databaseManager) {
        return new SqliteLoanDao(databaseManager);
    }

    @Bean
    public LibraryService libraryService(DatabaseManager databaseManager,
                                         BookDao bookDao,
                                         MemberDao memberDao,
                                         LoanDao loanDao) {
        return new LibraryService(databaseManager, bookDao, memberDao, loanDao);
    }

    @Bean
    public ApplicationRunner optionalSqliteMigrationRunner(
            DatabaseManager databaseManager,
            @Value("${app.database.migrate-from-sqlite:}") String migrateSourcePath) {
        return args -> {
            if (migrateSourcePath == null || migrateSourcePath.isBlank()) {
                return;
            }
            Path source = Path.of(migrateSourcePath.trim()).toAbsolutePath();
            if (!Files.exists(source)) {
                log.warn("MIGRATE_SQLITE_PATH was set to {}, but file was not found. Skipping migration.", source);
                return;
            }
            if (!databaseManager.isPostgres()) {
                log.info("Active database is SQLite; skipping SQLite-to-PostgreSQL migration.");
                return;
            }
            SqliteToPostgresMigrator migrator = new SqliteToPostgresMigrator();
            SqliteToPostgresMigrator.MigrationResult result = migrator.migrate(source, databaseManager);
            log.info("Safe SQLite migration complete: books={}, members={}, loans={}",
                    result.booksMigrated(), result.membersMigrated(), result.loansMigrated());
        };
    }
}
