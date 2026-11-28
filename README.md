# LibraCore — Library Management System (BTech OOT Project)

A desktop **Library Management System** built for macOS using **Java 21**, **Java Swing**, **SQLite**, **JDBC**, **JUnit 5**, and **Maven Wrapper (`./mvnw`)**.

---

## Features

1. **Dashboard**: Live library metrics (total titles, available copies, registered members, active loans, overdue loans, total fines collected), recent transactions, quick navigation, and a clearly labeled **Load Demo Data** button.
2. **Books Catalog**: Add, edit, delete, and search books by title, author, ISBN, or category. Prevents reducing total copies below currently issued copies.
3. **Members Management**: Register, edit, delete, and search `STUDENT` and `FACULTY` members with live active/max borrow tracking.
4. **Issue Book**: Searchable book and member selectors with live eligibility, borrow-limit, duplicate-loan, and due-date validation inside atomic SQLite transactions.
5. **Return Book**: Active loan list with live overdue-day and polymorphic fine calculation before confirming return.
6. **Transaction History**: Full issue/return audit log with status filtering (`ALL`, `ISSUED`, `OVERDUE`, `RETURNED`) and keyword search.

---

## Project Architecture & Packages

```text
src/main/java/com/library/
├── Main.java                     # macOS L&F setup, DB initialization, Swing EDT launch
├── database/DatabaseManager.java # SQLite JDBC connection & automatic schema.sql setup
├── model/                        # BaseEntity, Borrowable, Book, Member, Loan, MembershipType, LoanStatus, DashboardStats
├── dao/                          # BookDao, MemberDao, LoanDao interfaces + Sqlite*Dao JDBC implementations
├── service/LibraryService.java   # Business rules, atomic JDBC transactions, fine calculation
├── ui/                           # Theme, BaseLibraryPanel, MainFrame, and 6 Swing panels
└── util/                         # LibraryException, ValidationUtil, DateUtil, FinePolicy & implementations
```

### OOP Concepts Demonstrated

- **Encapsulation**: Private validated fields and controlled mutators in `Book`, `Member`, and `Loan`.
- **Abstraction**: `BaseEntity` abstract class, `BaseLibraryPanel` abstract Swing view, `FinePolicy`, `Borrowable`, and DAO interfaces (`BookDao`, `MemberDao`, `LoanDao`).
- **Inheritance**: `Book`, `Member`, and `Loan` extend `BaseEntity`; all GUI screens extend `BaseLibraryPanel`.
- **Polymorphism**: `LibraryService` operates against DAO interfaces; `MembershipType` applies `StandardFinePolicy` (`STUDENT`: max 3 books, 14 days, ₹5/day) vs `GracePeriodFinePolicy` (`FACULTY`: max 6 books, 30 days, 2-day grace + ₹2/day); `MainFrame` refreshes panels polymorphically via `BaseLibraryPanel.refreshData()`.
- **Exception Handling**: Custom `LibraryException` across validation, business rules, and JDBC operations.

---

## Prerequisites & Running on macOS

Global Maven installation is **not required** — this project includes the **Maven Wrapper (`./mvnw`)**.

### 1. Run Unit Tests (JUnit 5 + SQLite)

```zsh
JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-21.jdk/Contents/Home ./mvnw clean test
```

*(If Java 21 is already your default `JAVA_HOME`, simply run `./mvnw clean test`.)*

### 2. Launch the Desktop GUI Application

```zsh
JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-21.jdk/Contents/Home ./mvnw compile exec:java
```

Data is persisted automatically to `library.db` in the project directory so your books, members, and transactions remain saved across restarts.
