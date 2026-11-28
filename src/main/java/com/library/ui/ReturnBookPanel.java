package com.library.ui;

import com.library.model.Loan;
import com.library.model.LoanStatus;
import com.library.service.LibraryService;
import com.library.util.DateUtil;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Screen for returning borrowed books and calculating overdue fines automatically.
 */
public class ReturnBookPanel extends BaseLibraryPanel {

    private final JTextField searchField = new JTextField(22);
    private final JTextField returnDateField = new JTextField(DateUtil.formatDate(LocalDate.now()), 12);

    private final DefaultTableModel tableModel;
    private final JTable activeLoansTable;
    private List<Loan> activeLoans = new ArrayList<>();

    private final JLabel loanInfoLabel = new JLabel("Select an active loan above.");
    private final JLabel overdueDaysLabel = new JLabel("0 days");
    private final JLabel finePreviewLabel = new JLabel("₹0.00");
    private final JLabel policyNoteLabel = new JLabel("-");

    public ReturnBookPanel(LibraryService libraryService, MainFrame mainFrame) {
        super(libraryService, mainFrame);
        setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));

        JPanel toolbar = Theme.createCardPanel(12);
        toolbar.setLayout(new BorderLayout(10, 10));

        JPanel searchRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        searchRow.setOpaque(false);
        searchField.setFont(Theme.FONT_BODY);
        searchField.addActionListener(e -> loadActiveLoans());
        JButton searchBtn = Theme.createSecondaryButton("Search");
        searchBtn.addActionListener(e -> loadActiveLoans());
        JButton clearBtn = Theme.createSecondaryButton("Clear");
        clearBtn.addActionListener(e -> {
            searchField.setText("");
            loadActiveLoans();
        });
        searchRow.add(Theme.createFieldLabel("Filter Active Loans:"));
        searchRow.add(searchField);
        searchRow.add(searchBtn);
        searchRow.add(clearBtn);

        JButton refreshBtn = Theme.createSecondaryButton("Refresh");
        refreshBtn.addActionListener(e -> refreshData());

        toolbar.add(searchRow, BorderLayout.WEST);
        toolbar.add(refreshBtn, BorderLayout.EAST);
        add(toolbar, BorderLayout.NORTH);

        JPanel tableCard = Theme.createCardPanel(12);
        tableCard.setLayout(new BorderLayout());
        tableModel = new DefaultTableModel(
                new String[]{"Loan #", "Book Title", "Member", "Type", "Issue Date", "Due Date", "Status"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        activeLoansTable = new JTable(tableModel);
        Theme.styleTable(activeLoansTable);
        activeLoansTable.getColumnModel().getColumn(0).setMaxWidth(70);
        activeLoansTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateFinePreview();
            }
        });
        tableCard.add(new JScrollPane(activeLoansTable), BorderLayout.CENTER);
        add(tableCard, BorderLayout.CENTER);

        JPanel returnCard = Theme.createCardPanel(14);
        returnCard.setLayout(new BorderLayout(12, 10));

        JPanel detailsGrid = new JPanel(new GridLayout(2, 2, 16, 6));
        detailsGrid.setOpaque(false);
        detailsGrid.add(createPair("Selected Loan:", loanInfoLabel));
        detailsGrid.add(createPair("Fine Policy:", policyNoteLabel));
        detailsGrid.add(createPair("Overdue Days:", overdueDaysLabel));
        detailsGrid.add(createPair("Calculated Fine:", finePreviewLabel));
        returnCard.add(detailsGrid, BorderLayout.CENTER);

        JPanel actionRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 4));
        actionRow.setOpaque(false);
        returnDateField.setFont(Theme.FONT_BODY);
        returnDateField.addActionListener(e -> updateFinePreview());

        JButton calcBtn = Theme.createSecondaryButton("Recalculate Fine");
        calcBtn.addActionListener(e -> updateFinePreview());

        JButton returnBtn = Theme.createSuccessButton("Confirm Return Book");
        returnBtn.addActionListener(e -> onConfirmReturn());

        actionRow.add(Theme.createFieldLabel("Return Date (YYYY-MM-DD):"));
        actionRow.add(returnDateField);
        actionRow.add(calcBtn);
        actionRow.add(returnBtn);
        returnCard.add(actionRow, BorderLayout.SOUTH);

        add(returnCard, BorderLayout.SOUTH);
    }

    private JPanel createPair(String key, JLabel value) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        p.setOpaque(false);
        p.add(Theme.createFieldLabel(key));
        value.setFont(Theme.FONT_BODY);
        value.setForeground(Theme.TEXT_PRIMARY);
        p.add(value);
        return p;
    }

    @Override
    public void refreshData() {
        loadActiveLoans();
        updateFinePreview();
    }

    private void loadActiveLoans() {
        try {
            String query = searchField.getText().trim().toLowerCase();
            List<Loan> allActive = libraryService.getActiveLoans();
            activeLoans = allActive.stream()
                    .filter(l -> query.isEmpty()
                            || l.getBookTitle().toLowerCase().contains(query)
                            || l.getMemberName().toLowerCase().contains(query)
                            || l.getMemberCode().toLowerCase().contains(query))
                    .toList();

            tableModel.setRowCount(0);
            LocalDate today = LocalDate.now();
            for (Loan loan : activeLoans) {
                LoanStatus effective = loan.getEffectiveStatus(today);
                tableModel.addRow(new Object[]{
                        loan.getId(),
                        loan.getBookTitle(),
                        loan.getMemberName() + " (" + loan.getMemberCode() + ")",
                        loan.getMembershipType() != null ? loan.getMembershipType().getDisplayName() : "",
                        loan.getIssueDate(),
                        loan.getDueDate(),
                        effective.getDisplayLabel()
                });
            }
        } catch (Exception ex) {
            handleError(ex);
        }
    }

    private Loan getSelectedLoan() {
        int row = activeLoansTable.getSelectedRow();
        if (row < 0 || row >= activeLoans.size()) {
            return null;
        }
        return activeLoans.get(row);
    }

    private void updateFinePreview() {
        Loan selected = getSelectedLoan();
        if (selected == null) {
            loanInfoLabel.setText("Select an active loan above.");
            policyNoteLabel.setText("-");
            overdueDaysLabel.setText("0 days");
            finePreviewLabel.setText("₹0.00");
            finePreviewLabel.setForeground(Theme.TEXT_PRIMARY);
            return;
        }

        loanInfoLabel.setText("#" + selected.getId() + " — " + selected.getBookTitle()
                + " (Due " + selected.getDueDate() + ")");
        if (selected.getMembershipType() != null) {
            policyNoteLabel.setText(selected.getMembershipType().getDisplayName()
                    + " @ ₹" + String.format("%.2f", selected.getMembershipType().getDailyFineRate())
                    + "/day (" + selected.getMembershipType().getFinePolicy().getDescription() + ")");
        }

        try {
            LocalDate returnDate = DateUtil.parseDate(returnDateField.getText());
            if (returnDate == null) {
                return;
            }
            long overdueDays = selected.getOverdueDays(returnDate);
            double fine = libraryService.calculateFineForLoan(selected, returnDate);
            overdueDaysLabel.setText(overdueDays + " day(s)");
            finePreviewLabel.setText(String.format("₹%.2f", fine));
            finePreviewLabel.setForeground(fine > 0 ? Theme.DANGER : Theme.SUCCESS);
        } catch (Exception ex) {
            overdueDaysLabel.setText("Invalid date");
            finePreviewLabel.setText("-");
        }
    }

    private void onConfirmReturn() {
        Loan selected = getSelectedLoan();
        if (selected == null) {
            Theme.showError(this, "Please select an active loan to return.");
            return;
        }
        try {
            LocalDate returnDate = DateUtil.parseDate(returnDateField.getText());
            if (returnDate == null) {
                Theme.showError(this, "Please enter a valid return date (YYYY-MM-DD).");
                return;
            }
            Loan returned = libraryService.returnBook(selected.getId(), returnDate);
            refreshData();
            String msg = "Returned '" + returned.getBookTitle() + "' for " + returned.getMemberName()
                    + ". Fine charged: ₹" + String.format("%.2f", returned.getFineAmount()) + ".";
            Theme.showInfo(this, msg);
            notifyStatus(msg);
        } catch (Exception ex) {
            handleError(ex);
        }
    }
}
