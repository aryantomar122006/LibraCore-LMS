package com.library.database;

import com.library.util.LibraryException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;

/**
 * Safely copies records from an existing local SQLite library.db into a target
 * DatabaseManager (PostgreSQL or fresh SQLite) without modifying the source file
 * and without creating duplicates.
 */
public class SqliteToPostgresMigrator {

    public record MigrationResult(int booksMigrated, int membersMigrated, int loansMigrated) {
    }

    public MigrationResult migrate(Path sourceSqliteFile, DatabaseManager targetManager) {
        if (sourceSqliteFile == null || !Files.exists(sourceSqliteFile)) {
            throw new LibraryException("Source SQLite file does not exist: " + sourceSqliteFile);
        }
        DatabaseManager sourceManager = new DatabaseManager(sourceSqliteFile.toAbsolutePath().toString());

        int booksMigrated = 0;
        int membersMigrated = 0;
        int loansMigrated = 0;

        try (Connection srcConn = sourceManager.getConnection();
             Connection dstConn = targetManager.getConnection()) {
            dstConn.setAutoCommit(false);
            try {
                Map<Long, Long> bookIdMap = new HashMap<>();
                Map<Long, Long> memberIdMap = new HashMap<>();

                // 1. Migrate books (match existing by ISBN case-insensitively)
                String srcBooksSql = "SELECT id, isbn, title, author, category, total_copies, available_copies, created_at FROM books ORDER BY id";
                try (Statement stmt = srcConn.createStatement();
                     ResultSet rs = stmt.executeQuery(srcBooksSql)) {
                    while (rs.next()) {
                        long oldId = rs.getLong("id");
                        String isbn = rs.getString("isbn");
                        Long existingId = findIdByText(dstConn, "SELECT id FROM books WHERE LOWER(isbn) = LOWER(?)", isbn);
                        if (existingId != null) {
                            bookIdMap.put(oldId, existingId);
                        } else {
                            String insertBook = """
                                    INSERT INTO books (isbn, title, author, category, total_copies, available_copies, created_at)
                                    VALUES (?, ?, ?, ?, ?, ?, ?)
                                    """;
                            try (PreparedStatement ins = targetManager.prepareInsert(dstConn, insertBook)) {
                                ins.setString(1, isbn);
                                ins.setString(2, rs.getString("title"));
                                ins.setString(3, rs.getString("author"));
                                ins.setString(4, rs.getString("category"));
                                ins.setInt(5, rs.getInt("total_copies"));
                                ins.setInt(6, rs.getInt("available_copies"));
                                ins.setString(7, rs.getString("created_at"));
                                ins.executeUpdate();
                                try (ResultSet keys = ins.getGeneratedKeys()) {
                                    if (keys.next()) {
                                        bookIdMap.put(oldId, keys.getLong(1));
                                    }
                                }
                            }
                            booksMigrated++;
                        }
                    }
                }

                // 2. Migrate members (match existing by member_code or email)
                String srcMembersSql = "SELECT id, member_code, full_name, email, phone, membership_type, created_at FROM members ORDER BY id";
                try (Statement stmt = srcConn.createStatement();
                     ResultSet rs = stmt.executeQuery(srcMembersSql)) {
                    while (rs.next()) {
                        long oldId = rs.getLong("id");
                        String code = rs.getString("member_code");
                        String email = rs.getString("email");
                        Long existingId = findIdByText(dstConn, "SELECT id FROM members WHERE LOWER(member_code) = LOWER(?)", code);
                        if (existingId == null) {
                            existingId = findIdByText(dstConn, "SELECT id FROM members WHERE LOWER(email) = LOWER(?)", email);
                        }
                        if (existingId != null) {
                            memberIdMap.put(oldId, existingId);
                        } else {
                            String insertMember = """
                                    INSERT INTO members (member_code, full_name, email, phone, membership_type, created_at)
                                    VALUES (?, ?, ?, ?, ?, ?)
                                    """;
                            try (PreparedStatement ins = targetManager.prepareInsert(dstConn, insertMember)) {
                                ins.setString(1, code);
                                ins.setString(2, rs.getString("full_name"));
                                ins.setString(3, email);
                                ins.setString(4, rs.getString("phone"));
                                ins.setString(5, rs.getString("membership_type"));
                                ins.setString(6, rs.getString("created_at"));
                                ins.executeUpdate();
                                try (ResultSet keys = ins.getGeneratedKeys()) {
                                    if (keys.next()) {
                                        memberIdMap.put(oldId, keys.getLong(1));
                                    }
                                }
                            }
                            membersMigrated++;
                        }
                    }
                }

                // 3. Migrate loans using mapped IDs (skip if matching loan already exists)
                String srcLoansSql = "SELECT book_id, member_id, issue_date, due_date, return_date, status, fine_amount, created_at FROM loans ORDER BY id";
                try (Statement stmt = srcConn.createStatement();
                     ResultSet rs = stmt.executeQuery(srcLoansSql)) {
                    while (rs.next()) {
                        Long newBookId = bookIdMap.get(rs.getLong("book_id"));
                        Long newMemberId = memberIdMap.get(rs.getLong("member_id"));
                        if (newBookId == null || newMemberId == null) {
                            continue;
                        }
                        String issueDate = rs.getString("issue_date");
                        String createdAt = rs.getString("created_at");
                        if (loanExists(dstConn, newBookId, newMemberId, issueDate, createdAt)) {
                            continue;
                        }
                        String insertLoan = """
                                INSERT INTO loans (book_id, member_id, issue_date, due_date, return_date, status, fine_amount, created_at)
                                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                                """;
                        try (PreparedStatement ins = targetManager.prepareInsert(dstConn, insertLoan)) {
                            ins.setLong(1, newBookId);
                            ins.setLong(2, newMemberId);
                            ins.setString(3, issueDate);
                            ins.setString(4, rs.getString("due_date"));
                            ins.setString(5, rs.getString("return_date"));
                            ins.setString(6, rs.getString("status"));
                            ins.setDouble(7, rs.getDouble("fine_amount"));
                            ins.setString(8, createdAt);
                            ins.executeUpdate();
                        }
                        loansMigrated++;
                    }
                }

                if (targetManager.isPostgres()) {
                    syncPostgresSequences(dstConn);
                }

                dstConn.commit();
                return new MigrationResult(booksMigrated, membersMigrated, loansMigrated);
            } catch (RuntimeException | SQLException ex) {
                dstConn.rollback();
                throw ex;
            }
        } catch (SQLException ex) {
            throw new LibraryException("Migration from SQLite failed: " + ex.getMessage(), ex);
        }
    }

    private Long findIdByText(Connection conn, String sql, String param) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, param);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getLong(1) : null;
            }
        }
    }

    private boolean loanExists(Connection conn, long bookId, long memberId, String issueDate, String createdAt)
            throws SQLException {
        String sql = "SELECT 1 FROM loans WHERE book_id = ? AND member_id = ? AND issue_date = ? AND created_at = ? LIMIT 1";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, bookId);
            stmt.setLong(2, memberId);
            stmt.setString(3, issueDate);
            stmt.setString(4, createdAt);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    private void syncPostgresSequences(Connection conn) throws SQLException {
        String[] tables = {"books", "members", "loans"};
        try (Statement stmt = conn.createStatement()) {
            for (String table : tables) {
                stmt.execute("SELECT setval(pg_get_serial_sequence('" + table + "', 'id'), COALESCE((SELECT MAX(id) FROM " + table + "), 1), (SELECT COUNT(*) > 0 FROM " + table + "))");
            }
        }
    }
}
