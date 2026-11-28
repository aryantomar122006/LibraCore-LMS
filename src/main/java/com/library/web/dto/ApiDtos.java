package com.library.web.dto;

import com.library.model.Book;
import com.library.model.DashboardStats;
import com.library.model.Loan;
import com.library.model.Member;
import com.library.model.MembershipType;

import java.time.LocalDate;
import java.util.List;

/**
 * Strongly-typed Java 21 DTO records for REST API requests and responses.
 */
public final class ApiDtos {

    private ApiDtos() {
    }

    public record LoginRequest(String username, String password) {
    }

    public record AuthStatusResponse(boolean authenticated, String username, String databaseEngine) {
    }

    public record BookRequest(String isbn, String title, String author, String category, Integer totalCopies) {
    }

    public record BookResponse(
            long id,
            String isbn,
            String title,
            String author,
            String category,
            int totalCopies,
            int availableCopies,
            String createdAt
    ) {
        public static BookResponse from(Book b) {
            return new BookResponse(
                    b.getId(),
                    b.getIsbn(),
                    b.getTitle(),
                    b.getAuthor(),
                    b.getCategory(),
                    b.getTotalCopies(),
                    b.getAvailableCopies(),
                    b.getCreatedAt()
            );
        }
    }

    public record MemberRequest(
            String memberCode,
            String fullName,
            String email,
            String phone,
            String membershipType
    ) {
        public MembershipType parsedMembershipType() {
            if (membershipType == null || membershipType.isBlank()) {
                return null;
            }
            return MembershipType.valueOf(membershipType.trim().toUpperCase());
        }
    }

    public record MemberResponse(
            long id,
            String memberCode,
            String fullName,
            String email,
            String phone,
            String membershipType,
            String membershipLabel,
            int activeLoansCount,
            int maxBorrowLimit,
            int loanDurationDays,
            double dailyFineRate,
            String createdAt
    ) {
        public static MemberResponse from(Member m, int activeLoansCount) {
            MembershipType type = m.getMembershipType();
            return new MemberResponse(
                    m.getId(),
                    m.getMemberCode(),
                    m.getFullName(),
                    m.getEmail(),
                    m.getPhone(),
                    type.name(),
                    type.getDisplayName(),
                    activeLoansCount,
                    m.getMaxBorrowLimit(),
                    m.getLoanDurationDays(),
                    type.getDailyFineRate(),
                    m.getCreatedAt()
            );
        }
    }

    public record IssueLoanRequest(Long bookId, Long memberId, String issueDate) {
    }

    public record ReturnLoanRequest(String returnDate) {
    }

    public record LoanResponse(
            long id,
            long bookId,
            long memberId,
            String bookTitle,
            String bookIsbn,
            String memberName,
            String memberCode,
            String membershipType,
            String finePolicyDescription,
            double dailyFineRate,
            String issueDate,
            String dueDate,
            String returnDate,
            String status,
            String effectiveStatus,
            long overdueDays,
            double fineAmount,
            double estimatedFine
    ) {
        public static LoanResponse from(Loan loan, LocalDate referenceDate, double estimatedFine) {
            return new LoanResponse(
                    loan.getId(),
                    loan.getBookId(),
                    loan.getMemberId(),
                    loan.getBookTitle(),
                    loan.getBookIsbn(),
                    loan.getMemberName(),
                    loan.getMemberCode(),
                    loan.getMembershipType() != null ? loan.getMembershipType().getDisplayName() : "",
                    loan.getMembershipType() != null ? loan.getMembershipType().getFinePolicy().getDescription() : "",
                    loan.getMembershipType() != null ? loan.getMembershipType().getDailyFineRate() : 0.0,
                    loan.getIssueDate().toString(),
                    loan.getDueDate().toString(),
                    loan.getReturnDate() != null ? loan.getReturnDate().toString() : null,
                    loan.getStatus().name(),
                    loan.getEffectiveStatus(referenceDate).getDisplayLabel(),
                    loan.getOverdueDays(referenceDate),
                    loan.getFineAmount(),
                    estimatedFine
            );
        }
    }

    public record DashboardResponse(
            DashboardStats stats,
            String databaseEngine,
            List<LoanResponse> recentTransactions
    ) {
    }

    public record DemoLoadResponse(int added, String message) {
    }

    public record MessageResponse(String message) {
    }

    public record ErrorResponse(String error) {
    }
}
