package com.library.service;

import com.library.dao.BookDao;
import com.library.dao.LoanDao;
import com.library.dao.MemberDao;
import com.library.database.DatabaseManager;
import com.library.model.Book;
import com.library.model.DashboardStats;
import com.library.model.Loan;
import com.library.model.LoanStatus;
import com.library.model.Member;
import com.library.model.MembershipType;
import com.library.util.LibraryException;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Core business service coordinating books, members, loans, fine rules,
 * and atomic SQLite transactions.
 */
public class LibraryService {

    private final DatabaseManager databaseManager;
    private final BookDao bookDao;
    private final MemberDao memberDao;
    private final LoanDao loanDao;

    public LibraryService(DatabaseManager databaseManager,
                          BookDao bookDao,
                          MemberDao memberDao,
                          LoanDao loanDao) {
        this.databaseManager = databaseManager;
        this.bookDao = bookDao;
        this.memberDao = memberDao;
        this.loanDao = loanDao;
    }

    // ==================== BOOK OPERATIONS ====================

    public Book addBook(String isbn, String title, String author, String category, int totalCopies) {
        Book book = new Book(isbn, title, author, category, totalCopies);
        Optional<Book> existing = bookDao.findByIsbn(book.getIsbn());
        if (existing.isPresent()) {
            throw new LibraryException("A book with ISBN " + book.getIsbn() + " already exists.");
        }
        return bookDao.save(book);
    }

    public Book updateBook(long bookId, String isbn, String title, String author, String category, int newTotalCopies) {
        Book existing = bookDao.findById(bookId)
                .orElseThrow(() -> new LibraryException("Book not found (ID " + bookId + ")."));

        Book candidate = new Book(isbn, title, author, category, newTotalCopies);
        Optional<Book> duplicate = bookDao.findByIsbn(candidate.getIsbn());
        if (duplicate.isPresent() && duplicate.get().getId() != bookId) {
            throw new LibraryException("Another book already uses ISBN " + candidate.getIsbn() + ".");
        }

        int currentlyIssued = existing.getTotalCopies() - existing.getAvailableCopies();
        if (newTotalCopies < currentlyIssued) {
            throw new LibraryException(
                    "Total copies (" + newTotalCopies + ") cannot be less than currently issued copies (" + currentlyIssued + ")."
            );
        }

        existing.setIsbn(candidate.getIsbn());
        existing.setTitle(candidate.getTitle());
        existing.setAuthor(candidate.getAuthor());
        existing.setCategory(candidate.getCategory());
        existing.setCopies(newTotalCopies, newTotalCopies - currentlyIssued);
        bookDao.update(existing);
        return existing;
    }

    public void deleteBook(long bookId) {
        bookDao.findById(bookId)
                .orElseThrow(() -> new LibraryException("Book not found (ID " + bookId + ")."));
        if (loanDao.hasAnyLoanForBook(bookId)) {
            throw new LibraryException("Cannot delete this book because it has issue/return records in history.");
        }
        bookDao.deleteById(bookId);
    }

    public List<Book> getAllBooks() {
        return bookDao.findAll();
    }

    public List<Book> searchBooks(String keyword) {
        return bookDao.search(keyword);
    }

    // ==================== MEMBER OPERATIONS ====================

    public Member registerMember(String memberCode,
                                 String fullName,
                                 String email,
                                 String phone,
                                 MembershipType membershipType) {
        Member member = new Member(memberCode, fullName, email, phone, membershipType);
        if (memberDao.findByMemberCode(member.getMemberCode()).isPresent()) {
            throw new LibraryException("Member code " + member.getMemberCode() + " is already registered.");
        }
        if (memberDao.findByEmail(member.getEmail()).isPresent()) {
            throw new LibraryException("Email " + member.getEmail() + " is already registered.");
        }
        return memberDao.save(member);
    }

    public Member updateMember(long memberId,
                               String memberCode,
                               String fullName,
                               String email,
                               String phone,
                               MembershipType membershipType) {
        Member existing = memberDao.findById(memberId)
                .orElseThrow(() -> new LibraryException("Member not found (ID " + memberId + ")."));

        Member candidate = new Member(memberCode, fullName, email, phone, membershipType);
        Optional<Member> codeMatch = memberDao.findByMemberCode(candidate.getMemberCode());
        if (codeMatch.isPresent() && codeMatch.get().getId() != memberId) {
            throw new LibraryException("Member code " + candidate.getMemberCode() + " belongs to another member.");
        }
        Optional<Member> emailMatch = memberDao.findByEmail(candidate.getEmail());
        if (emailMatch.isPresent() && emailMatch.get().getId() != memberId) {
            throw new LibraryException("Email " + candidate.getEmail() + " belongs to another member.");
        }

        existing.setMemberCode(candidate.getMemberCode());
        existing.setFullName(candidate.getFullName());
        existing.setEmail(candidate.getEmail());
        existing.setPhone(candidate.getPhone());
        existing.setMembershipType(candidate.getMembershipType());
        memberDao.update(existing);
        return existing;
    }

    public void deleteMember(long memberId) {
        memberDao.findById(memberId)
                .orElseThrow(() -> new LibraryException("Member not found (ID " + memberId + ")."));
        if (loanDao.hasAnyLoanForMember(memberId)) {
            throw new LibraryException("Cannot delete this member because they have issue/return records in history.");
        }
        memberDao.deleteById(memberId);
    }

    public List<Member> getAllMembers() {
        return memberDao.findAll();
    }

    public List<Member> searchMembers(String keyword) {
        return memberDao.search(keyword);
    }

    public int getActiveLoanCountForMember(long memberId) {
        return loanDao.countActiveLoansByMember(memberId);
    }

    // ==================== CIRCULATION (ISSUE / RETURN) ====================

    public Loan issueBook(long bookId, long memberId, LocalDate issueDate) {
        LocalDate effectiveIssueDate = issueDate != null ? issueDate : LocalDate.now();

        try (Connection conn = databaseManager.getConnection()) {
            conn.setAutoCommit(false);
            try {
                Book book = bookDao.findById(conn, bookId)
                        .orElseThrow(() -> new LibraryException("Selected book does not exist."));
                Member member = memberDao.findById(conn, memberId)
                        .orElseThrow(() -> new LibraryException("Selected member does not exist."));

                if (!book.isAvailableForLoan()) {
                    throw new LibraryException("No copies available for '" + book.getTitle() + "'.");
                }
                if (loanDao.hasActiveLoanForBookAndMember(conn, bookId, memberId)) {
                    throw new LibraryException(member.getFullName() + " already has an active loan for '" + book.getTitle() + "'.");
                }

                int activeCount = loanDao.countActiveLoansByMember(conn, memberId);
                if (activeCount >= member.getMaxBorrowLimit()) {
                    throw new LibraryException(
                            member.getFullName() + " has reached the borrowing limit ("
                                    + activeCount + "/" + member.getMaxBorrowLimit() + " books)."
                    );
                }

                book.borrowOneCopy();
                bookDao.updateAvailableCopies(conn, bookId, book.getAvailableCopies());

                LocalDate dueDate = effectiveIssueDate.plusDays(member.getLoanDurationDays());
                Loan newLoan = new Loan(bookId, memberId, effectiveIssueDate, dueDate);
                Loan saved = loanDao.save(conn, newLoan);

                conn.commit();
                return loanDao.findById(conn, saved.getId()).orElse(saved);
            } catch (RuntimeException ex) {
                conn.rollback();
                throw ex;
            }
        } catch (SQLException ex) {
            throw new LibraryException("Database error while issuing book: " + ex.getMessage(), ex);
        }
    }

    public Loan returnBook(long loanId, LocalDate returnDate) {
        LocalDate effectiveReturnDate = returnDate != null ? returnDate : LocalDate.now();

        try (Connection conn = databaseManager.getConnection()) {
            conn.setAutoCommit(false);
            try {
                Loan loan = loanDao.findById(conn, loanId)
                        .orElseThrow(() -> new LibraryException("Loan record #" + loanId + " not found."));

                if (loan.getStatus() == LoanStatus.RETURNED) {
                    throw new LibraryException("This book has already been returned.");
                }
                if (effectiveReturnDate.isBefore(loan.getIssueDate())) {
                    throw new LibraryException("Return date cannot be earlier than the issue date (" + loan.getIssueDate() + ").");
                }

                Book book = bookDao.findById(conn, loan.getBookId())
                        .orElseThrow(() -> new LibraryException("Associated book not found."));

                double fine = calculateFineForLoan(loan, effectiveReturnDate);

                book.returnOneCopy();
                bookDao.updateAvailableCopies(conn, book.getId(), book.getAvailableCopies());
                loanDao.markReturned(conn, loanId, effectiveReturnDate, fine);

                conn.commit();
                return loanDao.findById(conn, loanId).orElse(loan);
            } catch (RuntimeException ex) {
                conn.rollback();
                throw ex;
            }
        } catch (SQLException ex) {
            throw new LibraryException("Database error while returning book: " + ex.getMessage(), ex);
        }
    }

    public double calculateFineForLoan(Loan loan, LocalDate asOfDate) {
        long overdueDays = loan.getOverdueDays(asOfDate);
        if (overdueDays <= 0 || loan.getMembershipType() == null) {
            return 0.0;
        }
        return loan.getMembershipType().calculateFine(overdueDays);
    }

    public List<Loan> getAllLoans() {
        return loanDao.findAllWithDetails();
    }

    public List<Loan> getActiveLoans() {
        return loanDao.findActiveWithDetails();
    }

    public List<Loan> filterLoans(String keyword, String statusFilter, LocalDate today) {
        String normalizedKeyword = keyword == null ? "" : keyword.trim().toLowerCase();
        String filter = statusFilter == null ? "ALL" : statusFilter.trim().toUpperCase();
        LocalDate refDate = today != null ? today : LocalDate.now();

        return loanDao.findAllWithDetails().stream()
                .filter(loan -> {
                    if ("ALL".equals(filter)) {
                        return true;
                    }
                    return loan.getEffectiveStatus(refDate).name().equals(filter);
                })
                .filter(loan -> {
                    if (normalizedKeyword.isEmpty()) {
                        return true;
                    }
                    return loan.getBookTitle().toLowerCase().contains(normalizedKeyword)
                            || loan.getBookIsbn().toLowerCase().contains(normalizedKeyword)
                            || loan.getMemberName().toLowerCase().contains(normalizedKeyword)
                            || loan.getMemberCode().toLowerCase().contains(normalizedKeyword);
                })
                .toList();
    }

    // ==================== DASHBOARD & DEMO DATA ====================

    public DashboardStats getDashboardStats() {
        return loanDao.fetchDashboardStats(LocalDate.now());
    }

    /**
     * Inserts clearly marked demo books and members if they are not already in the database.
     *
     * @return number of newly added demo records
     */
    public int loadDemoData() {
        int added = 0;

        List<Book> demoBooks = List.of(
                new Book("978-0134685991", "Effective Java [Demo]", "Joshua Bloch", "Programming", 4),
                new Book("978-0132350884", "Clean Code [Demo]", "Robert C. Martin", "Software Engineering", 3),
                new Book("978-0596009205", "Head First Java [Demo]", "Kathy Sierra", "Java", 5),
                new Book("978-0262046305", "Introduction to Algorithms [Demo]", "Thomas H. Cormen", "Algorithms", 2),
                new Book("978-0135166307", "Core Java Volume I [Demo]", "Cay S. Horstmann", "Java", 4)
        );
        for (Book b : demoBooks) {
            if (bookDao.findByIsbn(b.getIsbn()).isEmpty()) {
                bookDao.save(b);
                added++;
            }
        }

        List<Member> demoMembers = List.of(
                new Member("DEMO-STU-01", "Aarav Sharma (Demo)", "aarav.demo@university.edu", "+91-9811100001", MembershipType.STUDENT),
                new Member("DEMO-STU-02", "Priya Verma (Demo)", "priya.demo@university.edu", "+91-9811100002", MembershipType.STUDENT),
                new Member("DEMO-FAC-01", "Dr. Rajesh Nair (Demo)", "rajesh.demo@university.edu", "+91-9811100003", MembershipType.FACULTY)
        );
        for (Member m : demoMembers) {
            if (memberDao.findByMemberCode(m.getMemberCode()).isEmpty()
                    && memberDao.findByEmail(m.getEmail()).isEmpty()) {
                memberDao.save(m);
                added++;
            }
        }
        return added;
    }
}
