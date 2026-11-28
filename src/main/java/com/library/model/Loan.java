package com.library.model;

import com.library.util.LibraryException;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Represents a book borrowing and return transaction.
 */
public class Loan extends BaseEntity {

    private long bookId;
    private long memberId;
    private String bookTitle;
    private String bookIsbn;
    private String memberName;
    private String memberCode;
    private MembershipType membershipType;
    private LocalDate issueDate;
    private LocalDate dueDate;
    private LocalDate returnDate;
    private LoanStatus status;
    private double fineAmount;

    public Loan(long bookId, long memberId, LocalDate issueDate, LocalDate dueDate) {
        this(0L, bookId, memberId, "", "", "", "", null,
                issueDate, dueDate, null, LoanStatus.ISSUED, 0.0, null);
    }

    public Loan(long id,
                long bookId,
                long memberId,
                String bookTitle,
                String bookIsbn,
                String memberName,
                String memberCode,
                MembershipType membershipType,
                LocalDate issueDate,
                LocalDate dueDate,
                LocalDate returnDate,
                LoanStatus status,
                double fineAmount,
                String createdAt) {
        super(id, createdAt);
        if (bookId <= 0 || memberId <= 0) {
            throw new LibraryException("Valid book and member IDs are required for a loan.");
        }
        if (issueDate == null || dueDate == null) {
            throw new LibraryException("Issue date and due date are required.");
        }
        if (dueDate.isBefore(issueDate)) {
            throw new LibraryException("Due date cannot be before issue date.");
        }
        this.bookId = bookId;
        this.memberId = memberId;
        this.bookTitle = bookTitle == null ? "" : bookTitle;
        this.bookIsbn = bookIsbn == null ? "" : bookIsbn;
        this.memberName = memberName == null ? "" : memberName;
        this.memberCode = memberCode == null ? "" : memberCode;
        this.membershipType = membershipType;
        this.issueDate = issueDate;
        this.dueDate = dueDate;
        this.returnDate = returnDate;
        this.status = status == null ? LoanStatus.ISSUED : status;
        this.fineAmount = Math.max(0.0, fineAmount);
    }

    public long getBookId() {
        return bookId;
    }

    public long getMemberId() {
        return memberId;
    }

    public String getBookTitle() {
        return bookTitle;
    }

    public String getBookIsbn() {
        return bookIsbn;
    }

    public String getMemberName() {
        return memberName;
    }

    public String getMemberCode() {
        return memberCode;
    }

    public MembershipType getMembershipType() {
        return membershipType;
    }

    public LocalDate getIssueDate() {
        return issueDate;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public LocalDate getReturnDate() {
        return returnDate;
    }

    public LoanStatus getStatus() {
        return status;
    }

    public double getFineAmount() {
        return fineAmount;
    }

    public LoanStatus getEffectiveStatus(LocalDate asOfDate) {
        if (status == LoanStatus.RETURNED) {
            return LoanStatus.RETURNED;
        }
        LocalDate reference = asOfDate != null ? asOfDate : LocalDate.now();
        return reference.isAfter(dueDate) ? LoanStatus.OVERDUE : LoanStatus.ISSUED;
    }

    public long getOverdueDays(LocalDate asOfDate) {
        LocalDate reference = (status == LoanStatus.RETURNED && returnDate != null)
                ? returnDate
                : (asOfDate != null ? asOfDate : LocalDate.now());
        if (!reference.isAfter(dueDate)) {
            return 0L;
        }
        return ChronoUnit.DAYS.between(dueDate, reference);
    }

    @Override
    public String getDisplaySummary() {
        return "Loan #" + getId() + ": " + bookTitle + " -> " + memberName + " (" + status + ")";
    }
}
