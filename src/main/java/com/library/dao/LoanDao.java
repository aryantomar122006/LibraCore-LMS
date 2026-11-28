package com.library.dao;

import com.library.model.DashboardStats;
import com.library.model.Loan;

import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Data Access Object contract for Loan transaction persistence.
 */
public interface LoanDao {

    Loan save(Connection conn, Loan loan);

    void markReturned(Connection conn, long loanId, LocalDate returnDate, double fineAmount);

    Optional<Loan> findById(Connection conn, long id);

    List<Loan> findAllWithDetails();

    List<Loan> findActiveWithDetails();

    int countActiveLoansByMember(long memberId);

    int countActiveLoansByMember(Connection conn, long memberId);

    boolean hasActiveLoanForBookAndMember(Connection conn, long bookId, long memberId);

    boolean hasAnyLoanForBook(long bookId);

    boolean hasAnyLoanForMember(long memberId);

    DashboardStats fetchDashboardStats(LocalDate today);
}
