package com.library.dao;

import com.library.model.Book;

import java.sql.Connection;
import java.util.List;
import java.util.Optional;

/**
 * Data Access Object contract for Book persistence.
 */
public interface BookDao {

    Book save(Book book);

    void update(Book book);

    void deleteById(long id);

    Optional<Book> findById(long id);

    Optional<Book> findById(Connection conn, long id);

    Optional<Book> findByIsbn(String isbn);

    List<Book> findAll();

    List<Book> search(String keyword);

    void updateAvailableCopies(Connection conn, long bookId, int availableCopies);
}
