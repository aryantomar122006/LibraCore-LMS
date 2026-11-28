package com.library.ui;

import com.library.model.DashboardStats;
import com.library.model.Loan;
import com.library.service.LibraryService;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.util.List;

/**
 * Dashboard home view displaying live SQLite statistics, quick navigation,
 * demo data loader, and recent transactions.
 */
public class DashboardPanel extends BaseLibraryPanel {

    private final JLabel totalTitlesValue = createStatValueLabel(Theme.PRIMARY);
    private final JLabel availableCopiesValue = createStatValueLabel(Theme.SUCCESS);
    private final JLabel totalMembersValue = createStatValueLabel(Theme.PRIMARY);
    private final JLabel activeLoansValue = createStatValueLabel(new Color(2, 132, 199));
    private final JLabel overdueLoansValue = createStatValueLabel(Theme.DANGER);
    private final JLabel finesCollectedValue = createStatValueLabel(new Color(180, 83, 9));

    private final DefaultTableModel recentTableModel;

    public DashboardPanel(LibraryService libraryService, MainFrame mainFrame) {
        super(libraryService, mainFrame);
        setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));

        JPanel topSection = new JPanel();
        topSection.setLayout(new BoxLayout(topSection, BoxLayout.Y_AXIS));
        topSection.setOpaque(false);

        JPanel statsGrid = new JPanel(new GridLayout(2, 3, 14, 14));
        statsGrid.setOpaque(false);
        statsGrid.add(createStatCard("Total Book Titles", totalTitlesValue, "Distinct titles in catalog"));
        statsGrid.add(createStatCard("Available Copies", availableCopiesValue, "Ready to issue right now"));
        statsGrid.add(createStatCard("Registered Members", totalMembersValue, "Students & Faculty"));
        statsGrid.add(createStatCard("Active Loans", activeLoansValue, "Books currently borrowed"));
        statsGrid.add(createStatCard("Overdue Loans", overdueLoansValue, "Past due date as of today"));
        statsGrid.add(createStatCard("Total Fines Collected", finesCollectedValue, "Cumulative returned fines"));

        JPanel quickActionsCard = Theme.createCardPanel(14);
        quickActionsCard.setLayout(new BorderLayout(10, 10));

        JLabel actionsTitle = new JLabel("Quick Actions");
        actionsTitle.setFont(Theme.FONT_SECTION);
        actionsTitle.setForeground(Theme.TEXT_PRIMARY);
        quickActionsCard.add(actionsTitle, BorderLayout.WEST);

        JPanel buttonRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        buttonRow.setOpaque(false);

        JButton goBooksBtn = Theme.createSecondaryButton("Manage Books");
        goBooksBtn.addActionListener(e -> mainFrame.navigateTo(MainFrame.PAGE_BOOKS));

        JButton goMembersBtn = Theme.createSecondaryButton("Manage Members");
        goMembersBtn.addActionListener(e -> mainFrame.navigateTo(MainFrame.PAGE_MEMBERS));

        JButton issueBtn = Theme.createPrimaryButton("Issue Book");
        issueBtn.addActionListener(e -> mainFrame.navigateTo(MainFrame.PAGE_ISSUE));

        JButton returnBtn = Theme.createSuccessButton("Return Book");
        returnBtn.addActionListener(e -> mainFrame.navigateTo(MainFrame.PAGE_RETURN));

        JButton demoBtn = Theme.createSecondaryButton("Load Demo Data");
        demoBtn.setToolTipText("Inserts clearly tagged [Demo] sample books and members into SQLite");
        demoBtn.addActionListener(e -> onLoadDemoData());

        JButton refreshBtn = Theme.createSecondaryButton("Refresh");
        refreshBtn.addActionListener(e -> refreshData());

        buttonRow.add(demoBtn);
        buttonRow.add(goBooksBtn);
        buttonRow.add(goMembersBtn);
        buttonRow.add(issueBtn);
        buttonRow.add(returnBtn);
        buttonRow.add(refreshBtn);
        quickActionsCard.add(buttonRow, BorderLayout.EAST);

        topSection.add(statsGrid);
        topSection.add(Box.createVerticalStrut(14));
        topSection.add(quickActionsCard);
        add(topSection, BorderLayout.NORTH);

        JPanel recentCard = Theme.createCardPanel(14);
        recentCard.setLayout(new BorderLayout(10, 10));

        JPanel recentHeader = new JPanel(new BorderLayout());
        recentHeader.setOpaque(false);
        JLabel recentTitle = new JLabel("Recent Transactions");
        recentTitle.setFont(Theme.FONT_SECTION);
        recentTitle.setForeground(Theme.TEXT_PRIMARY);
        JButton viewAllBtn = Theme.createSecondaryButton("View Full History");
        viewAllBtn.addActionListener(e -> mainFrame.navigateTo(MainFrame.PAGE_TRANSACTIONS));
        recentHeader.add(recentTitle, BorderLayout.WEST);
        recentHeader.add(viewAllBtn, BorderLayout.EAST);
        recentCard.add(recentHeader, BorderLayout.NORTH);

        recentTableModel = new DefaultTableModel(
                new String[]{"Loan #", "Book Title", "Member", "Issue Date", "Due Date", "Status", "Fine (₹)"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable recentTable = new JTable(recentTableModel);
        Theme.styleTable(recentTable);
        recentCard.add(new JScrollPane(recentTable), BorderLayout.CENTER);

        add(recentCard, BorderLayout.CENTER);
    }

    private JLabel createStatValueLabel(Color color) {
        JLabel label = new JLabel("0");
        label.setFont(Theme.FONT_STAT_VALUE);
        label.setForeground(color);
        return label;
    }

    private JPanel createStatCard(String title, JLabel valueLabel, String subtitle) {
        JPanel card = Theme.createCardPanel(16);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));

        JLabel titleLabel = new JLabel(title);
        titleLabel.setFont(Theme.FONT_BOLD);
        titleLabel.setForeground(Theme.TEXT_SECONDARY);

        JLabel subLabel = new JLabel(subtitle);
        subLabel.setFont(new FontCompat().smallFont());
        subLabel.setForeground(Theme.TEXT_SECONDARY);

        card.add(titleLabel);
        card.add(Box.createVerticalStrut(6));
        card.add(valueLabel);
        card.add(Box.createVerticalStrut(4));
        card.add(subLabel);
        return card;
    }

    private void onLoadDemoData() {
        try {
            int added = libraryService.loadDemoData();
            refreshData();
            if (added > 0) {
                Theme.showInfo(this, added + " clearly tagged [Demo] books and members were added to SQLite.");
                notifyStatus("Loaded " + added + " demo records.");
            } else {
                Theme.showInfo(this, "Demo books and members are already present in the database.");
                notifyStatus("Demo data already loaded.");
            }
        } catch (Exception ex) {
            handleError(ex);
        }
    }

    @Override
    public void refreshData() {
        try {
            DashboardStats stats = libraryService.getDashboardStats();
            totalTitlesValue.setText(String.valueOf(stats.totalBookTitles()));
            availableCopiesValue.setText(stats.availableBookCopies() + " / " + stats.totalBookCopies());
            totalMembersValue.setText(String.valueOf(stats.totalMembers()));
            activeLoansValue.setText(String.valueOf(stats.activeLoans()));
            overdueLoansValue.setText(String.valueOf(stats.overdueLoans()));
            finesCollectedValue.setText(String.format("₹%.2f", stats.totalFinesCollected()));

            recentTableModel.setRowCount(0);
            List<Loan> loans = libraryService.getAllLoans();
            LocalDate today = LocalDate.now();
            int limit = Math.min(8, loans.size());
            for (int i = 0; i < limit; i++) {
                Loan loan = loans.get(i);
                recentTableModel.addRow(new Object[]{
                        loan.getId(),
                        loan.getBookTitle(),
                        loan.getMemberName() + " (" + loan.getMemberCode() + ")",
                        loan.getIssueDate(),
                        loan.getDueDate(),
                        loan.getEffectiveStatus(today).getDisplayLabel(),
                        String.format("₹%.2f", loan.getFineAmount())
                });
            }
        } catch (Exception ex) {
            handleError(ex);
        }
    }

    private static final class FontCompat {
        java.awt.Font smallFont() {
            return new java.awt.Font("SansSerif", java.awt.Font.PLAIN, 12);
        }
    }
}
