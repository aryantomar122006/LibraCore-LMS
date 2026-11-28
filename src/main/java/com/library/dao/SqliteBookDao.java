package com.library.dao;

import com.library.database.DatabaseManager;
import com.library.model.Book;
import com.library.util.LibraryException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * SQLite JDBC implementation of {@link BookDao}.
 */
public class SqliteBookDao implements BookDao {

    private final DatabaseManager databaseManager;

    public SqliteBookDao(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    @Override
    public Book save(Book book) {
        String sql = """
                INSERT INTO books (isbn, title, author, category, total_copies, available_copies, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = databaseManager.prepareInsert(conn, sql)) {
            stmt.setString(1, book.getIsbn());
            stmt.setString(2, book.getTitle());
            stmt.setString(3, book.getAuthor());
            stmt.setString(4, book.getCategory());
            stmt.setInt(5, book.getTotalCopies());
            stmt.setInt(6, book.getAvailableCopies());
            stmt.setString(7, book.getCreatedAt());
            stmt.executeUpdate();

            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    book.setId(keys.getLong(1));
                }
            }
            return book;
        } catch (SQLException ex) {
            throw new LibraryException("Failed to save book: " + ex.getMessage(), ex);
        }
    }

    @Override
    public void update(Book book) {
        String sql = """
                UPDATE books
                SET isbn = ?, title = ?, author = ?, category = ?, total_copies = ?, available_copies = ?
                WHERE id = ?
                """;
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, book.getIsbn());
            stmt.setString(2, book.getTitle());
            stmt.setString(3, book.getAuthor());
            stmt.setString(4, book.getCategory());
            stmt.setInt(5, book.getTotalCopies());
            stmt.setInt(6, book.getAvailableCopies());
            stmt.setLong(7, book.getId());
            int rows = stmt.executeUpdate();
            if (rows == 0) {
                throw new LibraryException("Book not found for update (ID " + book.getId() + ").");
            }
        } catch (SQLException ex) {
            throw new LibraryException("Failed to update book: " + ex.getMessage(), ex);
        }
    }

    @Override
    public void deleteById(long id) {
        String sql = "DELETE FROM books WHERE id = ?";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, id);
            int rows = stmt.executeUpdate();
            if (rows == 0) {
                throw new LibraryException("Book not found for deletion (ID " + id + ").");
            }
        } catch (SQLException ex) {
            throw new LibraryException("Failed to delete book: " + ex.getMessage(), ex);
        }
    }

    @Override
    public Optional<Book> findById(long id) {
        try (Connection conn = databaseManager.getConnection()) {
            return findById(conn, id);
        } catch (SQLException ex) {
            throw new LibraryException("Failed to find book by ID: " + ex.getMessage(), ex);
        }
    }

    @Override
    public Optional<Book> findById(Connection conn, long id) {
        String sql = "SELECT id, isbn, title, author, category, total_copies, available_copies, created_at FROM books WHERE id = ?";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException ex) {
            throw new LibraryException("Failed to load book: " + ex.getMessage(), ex);
        }
    }

    @Override
    public Optional<Book> findByIsbn(String isbn) {
        String sql = "SELECT id, isbn, title, author, category, total_copies, available_copies, created_at FROM books WHERE LOWER(isbn) = LOWER(?)";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, isbn.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException ex) {
            throw new LibraryException("Failed to search book by ISBN: " + ex.getMessage(), ex);
        }
    }

    @Override
    public List<Book> findAll() {
        String sql = "SELECT id, isbn, title, author, category, total_copies, available_copies, created_at FROM books ORDER BY id DESC";
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            List<Book> books = new ArrayList<>();
            while (rs.next()) {
                books.add(mapRow(rs));
            }
            return books;
        } catch (SQLException ex) {
            throw new LibraryException("Failed to load books: " + ex.getMessage(), ex);
        }
    }

    @Override
    public List<Book> search(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return findAll();
        }
        String pattern = "%" + keyword.trim().toLowerCase() + "%";
        String sql = """
                SELECT id, isbn, title, author, category, total_copies, available_copies, created_at
                FROM books
                WHERE LOWER(title) LIKE ?
                   OR LOWER(author) LIKE ?
                   OR LOWER(isbn) LIKE ?
                   OR LOWER(category) LIKE ?
                ORDER BY id DESC
                """;
        try (Connection conn = databaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, pattern);
            stmt.setString(2, pattern);
            stmt.setString(3, pattern);
            stmt.setString(4, pattern);
            try (ResultSet rs = stmt.executeQuery()) {
                List<Book> books = new ArrayList<>();
                while (rs.next()) {
                    books.add(mapRow(rs));
                }
                return books;
            }
        } catch (SQLException ex) {
            throw new LibraryException("Failed to search books: " + ex.getMessage(), ex);
        }
    }

    @Override
    public void updateAvailableCopies(Connection conn, long bookId, int availableCopies) {
        String sql = "UPDATE books SET available_copies = ? WHERE id = ?";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, availableCopies);
            stmt.setLong(2, bookId);
            stmt.executeUpdate();
        } catch (SQLException ex) {
            throw new LibraryException("Failed to update book copy count: " + ex.getMessage(), ex);
        }
    }

    private Book mapRow(ResultSet rs) throws SQLException {
        return new Book(
                rs.getLong("id"),
                rs.getString("isbn"),
                rs.getString("title"),
                rs.getString("author"),
                rs.getString("category"),
                rs.getInt("total_copies"),
                rs.getInt("available_copies"),
                rs.getString("created_at")
        );
    }
}
