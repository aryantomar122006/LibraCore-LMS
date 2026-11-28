package com.library.web.controller;

import com.library.model.Book;
import com.library.service.LibraryService;
import com.library.util.LibraryException;
import com.library.web.dto.ApiDtos.BookRequest;
import com.library.web.dto.ApiDtos.BookResponse;
import com.library.web.dto.ApiDtos.MessageResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST endpoints for library book CRUD and search operations.
 */
@RestController
@RequestMapping("/api/books")
public class BookController {

    private final LibraryService libraryService;

    public BookController(LibraryService libraryService) {
        this.libraryService = libraryService;
    }

    @GetMapping
    public List<BookResponse> listBooks(@RequestParam(name = "q", required = false) String query) {
        List<Book> books = (query == null || query.isBlank())
                ? libraryService.getAllBooks()
                : libraryService.searchBooks(query);
        return books.stream().map(BookResponse::from).toList();
    }

    @PostMapping
    public ResponseEntity<BookResponse> createBook(@RequestBody BookRequest request) {
        if (request == null || request.totalCopies() == null) {
            throw new LibraryException("Total copies must be provided.");
        }
        Book created = libraryService.addBook(
                request.isbn(),
                request.title(),
                request.author(),
                request.category(),
                request.totalCopies()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(BookResponse.from(created));
    }

    @PutMapping("/{id}")
    public BookResponse updateBook(@PathVariable("id") long id, @RequestBody BookRequest request) {
        if (request == null || request.totalCopies() == null) {
            throw new LibraryException("Total copies must be provided.");
        }
        Book updated = libraryService.updateBook(
                id,
                request.isbn(),
                request.title(),
                request.author(),
                request.category(),
                request.totalCopies()
        );
        return BookResponse.from(updated);
    }

    @DeleteMapping("/{id}")
    public MessageResponse deleteBook(@PathVariable("id") long id) {
        libraryService.deleteBook(id);
        return new MessageResponse("Book #" + id + " deleted successfully.");
    }
}
