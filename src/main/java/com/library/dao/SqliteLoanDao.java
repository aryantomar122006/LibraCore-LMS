package com.library.dao;

import com.library.database.DatabaseManager;
import com.library.model.DashboardStats;
import com.library.model.Loan;
import com.library.model.LoanStatus;
import com.library.model.MembershipType;
import com.library.util.DateUtil;
import com.library.util.LibraryException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * SQLite JDBC implementation of {@link LoanDao}.
 */
public class SqliteLoanDao implements LoanDao {

    private static final String BASE_JOIN_SELECT = """
            SELECT l.id, l.book_id, l.member_id,
                   b.title AS book_title, b.isbn AS book_isbn,
                   m.full_name AS member_name, m.member_code AS member_code, m.membership_type AS membership_type,
                   l.issue_date, l.due_date, l.return_date, l.status, l.fine_amount, l.created_at
            FROM loans l
            JOIN books b ON l.book_id = b.id
            JOIN members m ON l.member_id = m.id
            """;

    private final DatabaseManager databaseManager;

    public SqliteLoanDao(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    @Override
    public Loan save(Connection conn, Loan loan) {
        String sql = """
                INSERT INTO loans (book_id, member_id, issue_date, due_date, return_date, status, fine_amount, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement stmt = databaseManager.prepareInsert(conn, sql)) {
            stmt.setLong(1, loan.getBookId());
            stmt.setLong(2, loan.getMemberId());
            stmt.setString(3, DateUtil.formatDate(loan.getIssueDate()));
            stmt.setString(4, DateUtil.formatDate(loan.getDueDate()));
            stmt.setString(5, DateUtil.formatDate(loan.getReturnDate()));
            stmt.setString(6, loan.getStatus().name());
            stmt.setDouble(7, loan.getFineAmount());
            stmt.setString(8, loan.getCreatedAt());
            stmt.executeUpdate();

            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    loan.setId(keys.getLong(1));
                }
            }
            return loan;
        } catch (SQLException ex) {
            throw new LibraryException("Failed to create loan record: " + ex.getMessage(), ex);
        }
    }

    @Override
    public void markReturned(Connection conn, long loanId, LocalDate returnDate, double fineAmount) {
        String sql = """
                UPDATE loans
                SET return_date = ?, status = 'RETURNED', fine_amount = ?
                WHERE id = ? AND status = 'ISSUED'
                """;
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, DateUtil.formatDate(returnDate));
            stmt.setDouble(2, fineAmount);
            stmt.setLong(3, loanId);
            int rows = stmt.executeUpdate();
            if (rows == 0) {
                throw new LibraryException("Loan record #" + loanId + " is not active or does not exist.");
            }
        } catch (SQLException ex) {
            throw new LibraryException("Failed to mark loan as returned: " + ex.getMessage(), ex);
        }
    }

    @Override
    public Optional<Loan> findById(Connection conn, long id) {
        String sql = BASE_JOIN_SELECT + " WHERE l.id = ?";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException ex) {
            throw new LibraryException("Failed to load loan #" + id + ": " + ex.getMessage(), ex);
        }
    }

    @Override
    public List<Loan> findAllWithDetails() {
        String sql = BASE_JOIN_SELECT + " ORDER BY l.id DESC";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            List<Loan> loans = new ArrayList<>();
            while (rs.next()) {
                loans.add(mapRow(rs));
            }
            return loans;
        } catch (SQLException ex) {
            throw new LibraryException("Failed to load loan history: " + ex.getMessage(), ex);
        }
    }

    @Override
    public List<Loan> findActiveWithDetails() {
        String sql = BASE_JOIN_SELECT + " WHERE l.status = 'ISSUED' ORDER BY l.due_date ASC, l.id DESC";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            List<Loan> loans = new ArrayList<>();
            while (rs.next()) {
                loans.add(mapRow(rs));
            }
            return loans;
        } catch (SQLException ex) {
            throw new LibraryException("Failed to load active loans: " + ex.getMessage(), ex);
        }
    }

    @Override
    public int countActiveLoansByMember(long memberId) {
        try (Connection conn = databaseManager.getConnection()) {
            return countActiveLoansByMember(conn, memberId);
        } catch (SQLException ex) {
            throw new LibraryException("Failed to count active loans: " + ex.getMessage(), ex);
        }
    }

    @Override
    public int countActiveLoansByMember(Connection conn, long memberId) {
        String sql = "SELECT COUNT(*) FROM loans WHERE member_id = ? AND status = 'ISSUED'";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, memberId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException ex) {
            throw new LibraryException("Failed to count active loans for member: " + ex.getMessage(), ex);
        }
    }

    @Override
    public boolean hasActiveLoanForBookAndMember(Connection conn, long bookId, long memberId) {
        String sql = "SELECT 1 FROM loans WHERE book_id = ? AND member_id = ? AND status = 'ISSUED' LIMIT 1";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, bookId);
            stmt.setLong(2, memberId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException ex) {
            throw new LibraryException("Failed to check duplicate active loan: " + ex.getMessage(), ex);
        }
    }

    @Override
    public boolean hasAnyLoanForBook(long bookId) {
        String sql = "SELECT 1 FROM loans WHERE book_id = ? LIMIT 1";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, bookId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException ex) {
            throw new LibraryException("Failed to check loan records for book: " + ex.getMessage(), ex);
        }
    }

    @Override
    public boolean hasAnyLoanForMember(long memberId) {
        String sql = "SELECT 1 FROM loans WHERE member_id = ? LIMIT 1";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, memberId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException ex) {
            throw new LibraryException("Failed to check loan records for member: " + ex.getMessage(), ex);
        }
    }

    @Override
    public DashboardStats fetchDashboardStats(LocalDate today) {
        String todayStr = DateUtil.formatDate(today != null ? today : LocalDate.now());
        String booksSql = "SELECT COUNT(*), COALESCE(SUM(total_copies), 0), COALESCE(SUM(available_copies), 0) FROM books";
        String membersSql = "SELECT COUNT(*) FROM members";
        String loansSql = """
                SELECT
                    COALESCE(SUM(CASE WHEN status = 'ISSUED' THEN 1 ELSE 0 END), 0),
                    COALESCE(SUM(CASE WHEN status = 'ISSUED' AND due_date < ? THEN 1 ELSE 0 END), 0),
                    COALESCE(SUM(fine_amount), 0.0)
                FROM loans
                """;
        try (Connection conn = databaseManager.getConnection()) {
            int totalTitles = 0;
            int totalCopies = 0;
            int availableCopies = 0;
            int totalMembers = 0;
            int activeLoans = 0;
            int overdueLoans = 0;
            double totalFines = 0.0;

            try (PreparedStatement stmt = conn.prepareStatement(booksSql);
                 ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    totalTitles = rs.getInt(1);
                    totalCopies = rs.getInt(2);
                    availableCopies = rs.getInt(3);
                }
            }
            try (PreparedStatement stmt = conn.prepareStatement(membersSql);
                 ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    totalMembers = rs.getInt(1);
                }
            }
            try (PreparedStatement stmt = conn.prepareStatement(loansSql)) {
                stmt.setString(1, todayStr);
                try (ResultSet rs = stmt.executeQuery()) {
                    if (rs.next()) {
                        activeLoans = rs.getInt(1);
                        overdueLoans = rs.getInt(2);
                        totalFines = rs.getDouble(3);
                    }
                }
            }
            return new DashboardStats(
                    totalTitles,
                    totalCopies,
                    availableCopies,
                    totalMembers,
                    activeLoans,
                    overdueLoans,
                    totalFines
            );
        } catch (SQLException ex) {
            throw new LibraryException("Failed to compute dashboard statistics: " + ex.getMessage(), ex);
        }
    }

    private Loan mapRow(ResultSet rs) throws SQLException {
        return new Loan(
                rs.getLong("id"),
                rs.getLong("book_id"),
                rs.getLong("member_id"),
                rs.getString("book_title"),
                rs.getString("book_isbn"),
                rs.getString("member_name"),
                rs.getString("member_code"),
                MembershipType.valueOf(rs.getString("membership_type")),
                DateUtil.parseDate(rs.getString("issue_date")),
                DateUtil.parseDate(rs.getString("due_date")),
                DateUtil.parseDate(rs.getString("return_date")),
                LoanStatus.valueOf(rs.getString("status")),
                rs.getDouble("fine_amount"),
                rs.getString("created_at")
        );
    }
}
