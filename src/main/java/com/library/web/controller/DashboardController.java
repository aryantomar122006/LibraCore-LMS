package com.library.web.controller;

import com.library.database.DatabaseManager;
import com.library.model.DashboardStats;
import com.library.model.Loan;
import com.library.service.LibraryService;
import com.library.web.dto.ApiDtos.DashboardResponse;
import com.library.web.dto.ApiDtos.DemoLoadResponse;
import com.library.web.dto.ApiDtos.LoanResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * REST endpoints for live dashboard KPIs, recent transactions, and demo data seeding.
 */
@RestController
@RequestMapping("/api")
public class DashboardController {

    private final LibraryService libraryService;
    private final DatabaseManager databaseManager;

    public DashboardController(LibraryService libraryService, DatabaseManager databaseManager) {
        this.libraryService = libraryService;
        this.databaseManager = databaseManager;
    }

    @GetMapping("/dashboard")
    public DashboardResponse dashboard() {
        LocalDate today = LocalDate.now();
        DashboardStats stats = libraryService.getDashboardStats();
        List<Loan> allLoans = libraryService.getAllLoans();
        List<LoanResponse> recent = allLoans.stream()
                .limit(8)
                .map(loan -> LoanResponse.from(
                        loan,
                        today,
                        libraryService.calculateFineForLoan(loan, today)))
                .toList();
        return new DashboardResponse(stats, databaseManager.getEngine().getLabel(), recent);
    }

    @PostMapping("/demo/load")
    public DemoLoadResponse loadDemoData() {
        int added = libraryService.loadDemoData();
        String message = added > 0
                ? added + " clearly tagged [Demo] books and members were added."
                : "Demo books and members are already present in the database.";
        return new DemoLoadResponse(added, message);
    }
}
