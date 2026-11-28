package com.library.model;

import com.library.util.LibraryException;
import com.library.util.ValidationUtil;

/**
 * Represents a book in the library catalog.
 * Demonstrates encapsulation, inheritance (BaseEntity), and interface implementation (Borrowable).
 */
public class Book extends BaseEntity implements Borrowable {

    private String isbn;
    private String title;
    private String author;
    private String category;
    private int totalCopies;
    private int availableCopies;

    public Book(String isbn, String title, String author, String category, int totalCopies) {
        this(0L, isbn, title, author, category, totalCopies, totalCopies, null);
    }

    public Book(long id,
                String isbn,
                String title,
                String author,
                String category,
                int totalCopies,
                int availableCopies,
                String createdAt) {
        super(id, createdAt);
        setIsbn(isbn);
        setTitle(title);
        setAuthor(author);
        setCategory(category);
        setCopies(totalCopies, availableCopies);
    }

    public String getIsbn() {
        return isbn;
    }

    public void setIsbn(String isbn) {
        this.isbn = ValidationUtil.requireValidIsbn(isbn);
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = ValidationUtil.requireNonBlank(title, "Book title");
    }

    public String getAuthor() {
        return author;
    }

    public void setAuthor(String author) {
        this.author = ValidationUtil.requireNonBlank(author, "Author");
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = ValidationUtil.requireNonBlank(category, "Category");
    }

    public int getTotalCopies() {
        return totalCopies;
    }

    public int getAvailableCopies() {
        return availableCopies;
    }

    public void setCopies(int totalCopies, int availableCopies) {
        ValidationUtil.requireNonNegative(totalCopies, "Total copies");
        ValidationUtil.requireNonNegative(availableCopies, "Available copies");
        if (availableCopies > totalCopies) {
            throw new LibraryException("Available copies cannot exceed total copies.");
        }
        this.totalCopies = totalCopies;
        this.availableCopies = availableCopies;
    }

    @Override
    public boolean isAvailableForLoan() {
        return availableCopies > 0;
    }

    @Override
    public void borrowOneCopy() {
        if (!isAvailableForLoan()) {
            throw new LibraryException("No copies currently available for '" + title + "'.");
        }
        this.availableCopies--;
    }

    @Override
    public void returnOneCopy() {
        if (availableCopies >= totalCopies) {
            throw new LibraryException("All copies of '" + title + "' are already in the library.");
        }
        this.availableCopies++;
    }

    @Override
    public String getDisplaySummary() {
        return title + " by " + author + " [" + availableCopies + "/" + totalCopies + " available]";
    }

    @Override
    public String toString() {
        return title + " (" + isbn + ") — " + availableCopies + " avail";
    }
}
