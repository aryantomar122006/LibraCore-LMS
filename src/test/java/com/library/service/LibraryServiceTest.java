package com.library.service;

import com.library.dao.SqliteBookDao;
import com.library.dao.SqliteLoanDao;
import com.library.dao.SqliteMemberDao;
import com.library.database.DatabaseManager;
import com.library.model.Book;
import com.library.model.DashboardStats;
import com.library.model.Loan;
import com.library.model.LoanStatus;
import com.library.model.Member;
import com.library.model.MembershipType;
import com.library.util.LibraryException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LibraryServiceTest {

    @TempDir
    Path tempDir;

    private Path dbFile;
    private LibraryService service;

    @BeforeEach
    void setUp() {
        dbFile = tempDir.resolve("test-library.db");
        service = createService(dbFile);
    }

    private LibraryService createService(Path databasePath) {
        DatabaseManager dbManager = new DatabaseManager(databasePath.toString());
        dbManager.initializeDatabase();
        return new LibraryService(
                dbManager,
                new SqliteBookDao(dbManager),
                new SqliteMemberDao(dbManager),
                new SqliteLoanDao(dbManager)
        );
    }

    @Test
    void addUpdateDeleteAndSearchBooks() {
        Book saved = service.addBook("978-0134685991", "Effective Java", "Joshua Bloch", "Java", 3);
        assertTrue(saved.getId() > 0);
        assertEquals(3, saved.getAvailableCopies());

        assertThrows(LibraryException.class, () ->
                service.addBook("978-0134685991", "Duplicate ISBN", "Other", "Java", 1));

        Book updated = service.updateBook(saved.getId(), "978-0134685991", "Effective Java 3rd Ed", "Joshua Bloch", "Programming", 5);
        assertEquals("Effective Java 3rd Ed", updated.getTitle());
        assertEquals(5, updated.getAvailableCopies());

        List<Book> found = service.searchBooks("bloch");
        assertEquals(1, found.size());
        assertEquals(saved.getId(), found.get(0).getId());

        service.deleteBook(saved.getId());
        assertTrue(service.getAllBooks().isEmpty());
    }

    @Test
    void registerUpdateDeleteAndSearchMembers() {
        Member student = service.registerMember("STU-101", "Ananya Rao", "ananya@univ.edu", "+91-9988776655", MembershipType.STUDENT);
        assertTrue(student.getId() > 0);

        assertThrows(LibraryException.class, () ->
                service.registerMember("STU-101", "Another", "other@univ.edu", "+91-9988776600", MembershipType.STUDENT));
        assertThrows(LibraryException.class, () ->
                service.registerMember("STU-102", "Another", "ananya@univ.edu", "+91-9988776600", MembershipType.STUDENT));

        Member updated = service.updateMember(student.getId(), "STU-101", "Ananya R.", "ananya.r@univ.edu", "+91-9988776655", MembershipType.FACULTY);
        assertEquals(MembershipType.FACULTY, updated.getMembershipType());
        assertEquals(1, service.searchMembers("Ananya").size());

        service.deleteMember(student.getId());
        assertTrue(service.getAllMembers().isEmpty());
    }

    @Test
    void issueAndReturnBookPersistsAcrossDatabaseReopen() {
        Book book = service.addBook("978-0132350884", "Clean Code", "Robert Martin", "Software", 2);
        Member member = service.registerMember("STU-201", "Rohan Mehta", "rohan@univ.edu", "+91-9876543210", MembershipType.STUDENT);

        LocalDate issueDate = LocalDate.of(2026, 11, 1);
        Loan loan = service.issueBook(book.getId(), member.getId(), issueDate);
        assertEquals(LocalDate.of(2026, 11, 15), loan.getDueDate());
        assertEquals(LoanStatus.ISSUED, loan.getStatus());

        // Simulate restarting the app by opening a fresh LibraryService on the same SQLite file
        LibraryService restartedService = createService(dbFile);
        Book reloadedBook = restartedService.searchBooks("Clean Code").get(0);
        assertEquals(1, reloadedBook.getAvailableCopies());

        // Cannot delete book or member with loan history
        assertThrows(LibraryException.class, () -> restartedService.deleteBook(book.getId()));
        assertThrows(LibraryException.class, () -> restartedService.deleteMember(member.getId()));

        Loan returned = restartedService.returnBook(loan.getId(), LocalDate.of(2026, 11, 10));
        assertEquals(LoanStatus.RETURNED, returned.getStatus());
        assertEquals(0.0, returned.getFineAmount());

        Book afterReturn = restartedService.searchBooks("Clean Code").get(0);
        assertEquals(2, afterReturn.getAvailableCopies());
    }

    @Test
    void enforcesBorrowLimitsDuplicateActiveLoanAndOutOfStock() {
        Book b1 = service.addBook("978-1111111111", "Book One", "Author A", "CS", 2);
        Book b2 = service.addBook("978-2222222222", "Book Two", "Author B", "CS", 1);
        Book b3 = service.addBook("978-3333333333", "Book Three", "Author C", "CS", 1);
        Book b4 = service.addBook("978-4444444444", "Book Four", "Author D", "CS", 1);

        Member student = service.registerMember("STU-301", "Kabir Sen", "kabir@univ.edu", "9876543210", MembershipType.STUDENT);
        Member otherStudent = service.registerMember("STU-302", "Meera Iyer", "meera@univ.edu", "9876543211", MembershipType.STUDENT);

        LocalDate today = LocalDate.of(2026, 11, 1);
        service.issueBook(b1.getId(), student.getId(), today);
        // Same member cannot borrow another copy of the same book while active
        assertThrows(LibraryException.class, () -> service.issueBook(b1.getId(), student.getId(), today));

        service.issueBook(b2.getId(), student.getId(), today);
        service.issueBook(b3.getId(), student.getId(), today);

        // Student limit is 3 books
        LibraryException limitEx = assertThrows(LibraryException.class,
                () -> service.issueBook(b4.getId(), student.getId(), today));
        assertTrue(limitEx.getMessage().contains("borrowing limit"));

        // b2 only had 1 copy and is now out of stock
        LibraryException stockEx = assertThrows(LibraryException.class,
                () -> service.issueBook(b2.getId(), otherStudent.getId(), today));
        assertTrue(stockEx.getMessage().contains("No copies available"));
    }

    @Test
    void calculatesPolymorphicOverdueFinesForStudentAndFaculty() {
        Book b1 = service.addBook("978-5555555555", "Algorithms", "Cormen", "CS", 3);
        Member student = service.registerMember("STU-401", "Dev Patel", "dev@univ.edu", "9811111111", MembershipType.STUDENT);
        Member faculty = service.registerMember("FAC-401", "Prof. Verma", "verma@univ.edu", "9822222222", MembershipType.FACULTY);

        LocalDate issueDate = LocalDate.of(2026, 10, 1);
        // Student due date: 2026-10-15 (14 days). Returned 5 days late on 2026-10-20 => 5 * ₹5 = ₹25
        Loan studentLoan = service.issueBook(b1.getId(), student.getId(), issueDate);
        Loan studentReturn = service.returnBook(studentLoan.getId(), LocalDate.of(2026, 10, 20));
        assertEquals(25.0, studentReturn.getFineAmount(), 0.001);

        // Faculty due date: 2026-10-31 (30 days). 2-day grace period + ₹2/day.
        // Returned 5 days late on 2026-11-05 => (5 - 2) * ₹2 = ₹6
        Loan facultyLoan = service.issueBook(b1.getId(), faculty.getId(), issueDate);
        assertThrows(LibraryException.class,
                () -> service.returnBook(facultyLoan.getId(), LocalDate.of(2026, 9, 30)));
        Loan facultyReturn = service.returnBook(facultyLoan.getId(), LocalDate.of(2026, 11, 5));
        assertEquals(6.0, facultyReturn.getFineAmount(), 0.001);

        DashboardStats stats = service.getDashboardStats();
        assertEquals(31.0, stats.totalFinesCollected(), 0.001);
        assertEquals(0, stats.activeLoans());
    }

    @Test
    void loadsDemoDataIdempotentlyAndUpdatesDashboardStats() {
        int firstLoad = service.loadDemoData();
        assertEquals(8, firstLoad);
        assertEquals(0, service.loadDemoData());

        DashboardStats stats = service.getDashboardStats();
        assertEquals(5, stats.totalBookTitles());
        assertEquals(3, stats.totalMembers());
        assertTrue(stats.totalBookCopies() > 0);
    }
}
