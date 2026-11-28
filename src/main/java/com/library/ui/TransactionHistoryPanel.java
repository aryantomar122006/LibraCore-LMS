package com.library.ui;

import com.library.model.Loan;
import com.library.model.LoanStatus;
import com.library.service.LibraryService;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.time.LocalDate;
import java.util.List;

/**
 * Full transaction history screen with status filtering and keyword search.
 */
public class TransactionHistoryPanel extends BaseLibraryPanel {

    private final JTextField searchField = new JTextField(22);
    private final JComboBox<String> statusCombo = new JComboBox<>(new String[]{"ALL", "ISSUED", "OVERDUE", "RETURNED"});
    private final DefaultTableModel tableModel;

    public TransactionHistoryPanel(LibraryService libraryService, MainFrame mainFrame) {
        super(libraryService, mainFrame);
        setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));

        JPanel toolbar = Theme.createCardPanel(12);
        toolbar.setLayout(new BorderLayout(10, 10));

        JPanel filterRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        filterRow.setOpaque(false);
        searchField.setFont(Theme.FONT_BODY);
        searchField.addActionListener(e -> refreshData());
        statusCombo.addActionListener(e -> refreshData());

        JButton applyBtn = Theme.createPrimaryButton("Filter");
        applyBtn.addActionListener(e -> refreshData());

        JButton resetBtn = Theme.createSecondaryButton("Reset");
        resetBtn.addActionListener(e -> {
            searchField.setText("");
            statusCombo.setSelectedIndex(0);
            refreshData();
        });

        filterRow.add(Theme.createFieldLabel("Search:"));
        filterRow.add(searchField);
        filterRow.add(Theme.createFieldLabel("Status:"));
        filterRow.add(statusCombo);
        filterRow.add(applyBtn);
        filterRow.add(resetBtn);

        JButton refreshBtn = Theme.createSecondaryButton("Refresh");
        refreshBtn.addActionListener(e -> refreshData());

        toolbar.add(filterRow, BorderLayout.WEST);
        toolbar.add(refreshBtn, BorderLayout.EAST);
        add(toolbar, BorderLayout.NORTH);

        JPanel tableCard = Theme.createCardPanel(12);
        tableCard.setLayout(new BorderLayout());
        tableModel = new DefaultTableModel(
                new String[]{"Loan #", "Book Title", "ISBN", "Member", "Issue Date", "Due Date", "Return Date", "Status", "Fine (₹)"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable historyTable = new JTable(tableModel);
        Theme.styleTable(historyTable);
        historyTable.getColumnModel().getColumn(0).setMaxWidth(65);
        historyTable.getColumnModel().getColumn(7).setCellRenderer(new StatusCellRenderer());

        tableCard.add(new JScrollPane(historyTable), BorderLayout.CENTER);
        add(tableCard, BorderLayout.CENTER);
    }

    @Override
    public void refreshData() {
        try {
            String keyword = searchField.getText();
            String status = (String) statusCombo.getSelectedItem();
            LocalDate today = LocalDate.now();
            List<Loan> loans = libraryService.filterLoans(keyword, status, today);

            tableModel.setRowCount(0);
            for (Loan loan : loans) {
                LoanStatus effective = loan.getEffectiveStatus(today);
                tableModel.addRow(new Object[]{
                        loan.getId(),
                        loan.getBookTitle(),
                        loan.getBookIsbn(),
                        loan.getMemberName() + " (" + loan.getMemberCode() + ")",
                        loan.getIssueDate(),
                        loan.getDueDate(),
                        loan.getReturnDate() != null ? loan.getReturnDate().toString() : "-",
                        effective.getDisplayLabel(),
                        String.format("₹%.2f", loan.getFineAmount())
                });
            }
        } catch (Exception ex) {
            handleError(ex);
        }
    }

    private static class StatusCellRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            if (!isSelected && value != null) {
                c.setBackground(row % 2 == 0 ? Color.WHITE : Theme.TABLE_STRIPE);
                String text = value.toString();
                if ("Returned".equalsIgnoreCase(text)) {
                    c.setForeground(Theme.SUCCESS);
                } else if ("Overdue".equalsIgnoreCase(text)) {
                    c.setForeground(Theme.DANGER);
                } else {
                    c.setForeground(Theme.PRIMARY);
                }
            }
            if (c instanceof JComponent jc) {
                jc.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
            }
            return c;
        }
    }
}
