package com.library.web.controller;

import com.library.model.Loan;
import com.library.service.LibraryService;
import com.library.util.DateUtil;
import com.library.util.LibraryException;
import com.library.web.dto.ApiDtos.IssueLoanRequest;
import com.library.web.dto.ApiDtos.LoanResponse;
import com.library.web.dto.ApiDtos.ReturnLoanRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * REST endpoints for issuing books, returning books with overdue fines, and transaction history.
 */
@RestController
@RequestMapping("/api/loans")
public class LoanController {

    private final LibraryService libraryService;

    public LoanController(LibraryService libraryService) {
        this.libraryService = libraryService;
    }

    @GetMapping
    public List<LoanResponse> listLoans(
            @RequestParam(name = "q", required = false) String query,
            @RequestParam(name = "status", defaultValue = "ALL") String status) {
        LocalDate today = LocalDate.now();
        return libraryService.filterLoans(query, status, today).stream()
                .map(loan -> LoanResponse.from(
                        loan,
                        today,
                        libraryService.calculateFineForLoan(loan, today)))
                .toList();
    }

    @GetMapping("/active")
    public List<LoanResponse> listActiveLoans(
            @RequestParam(name = "q", required = false) String query,
            @RequestParam(name = "returnDate", required = false) String returnDateText) {
        LocalDate referenceDate = (returnDateText == null || returnDateText.isBlank())
                ? LocalDate.now()
                : DateUtil.parseDate(returnDateText);
        String q = query == null ? "" : query.trim().toLowerCase();

        return libraryService.getActiveLoans().stream()
                .filter(l -> q.isEmpty()
                        || l.getBookTitle().toLowerCase().contains(q)
                        || l.getBookIsbn().toLowerCase().contains(q)
                        || l.getMemberName().toLowerCase().contains(q)
                        || l.getMemberCode().toLowerCase().contains(q))
                .map(loan -> LoanResponse.from(
                        loan,
                        referenceDate,
                        libraryService.calculateFineForLoan(loan, referenceDate)))
                .toList();
    }

    @PostMapping("/issue")
    public ResponseEntity<LoanResponse> issueBook(@RequestBody IssueLoanRequest request) {
        if (request == null || request.bookId() == null || request.memberId() == null) {
            throw new LibraryException("Both bookId and memberId are required.");
        }
        LocalDate issueDate = (request.issueDate() == null || request.issueDate().isBlank())
                ? LocalDate.now()
                : DateUtil.parseDate(request.issueDate());
        Loan issued = libraryService.issueBook(request.bookId(), request.memberId(), issueDate);
        LocalDate today = LocalDate.now();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(LoanResponse.from(issued, today, 0.0));
    }

    @PostMapping("/{id}/return")
    public LoanResponse returnBook(@PathVariable("id") long loanId,
                                   @RequestBody(required = false) ReturnLoanRequest request) {
        LocalDate returnDate = (request == null || request.returnDate() == null || request.returnDate().isBlank())
                ? LocalDate.now()
                : DateUtil.parseDate(request.returnDate());
        Loan returned = libraryService.returnBook(loanId, returnDate);
        return LoanResponse.from(returned, returnDate, returned.getFineAmount());
    }
}
