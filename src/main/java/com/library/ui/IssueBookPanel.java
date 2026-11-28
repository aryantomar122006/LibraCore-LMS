package com.library.ui;

import com.library.model.Book;
import com.library.model.Loan;
import com.library.model.Member;
import com.library.service.LibraryService;
import com.library.util.DateUtil;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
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
 * Screen for issuing books with live availability, borrow-limit, and due-date preview.
 */
public class IssueBookPanel extends BaseLibraryPanel {

    private final JTextField bookSearchField = new JTextField(16);
    private final JTextField memberSearchField = new JTextField(16);
    private final JTextField issueDateField = new JTextField(DateUtil.formatDate(LocalDate.now()), 12);

    private final DefaultTableModel bookTableModel;
    private final DefaultTableModel memberTableModel;
    private final JTable bookTable;
    private final JTable memberTable;

    private final JLabel selectedBookLabel = new JLabel("None selected");
    private final JLabel selectedMemberLabel = new JLabel("None selected");
    private final JLabel eligibilityLabel = new JLabel("Select a book and member to preview loan rules.");
    private final JLabel dueDateLabel = new JLabel("-");

    private List<Book> booksList = new ArrayList<>();
    private List<Member> membersList = new ArrayList<>();

    public IssueBookPanel(LibraryService libraryService, MainFrame mainFrame) {
        super(libraryService, mainFrame);
        setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));

        JPanel selectionGrid = new JPanel(new GridLayout(1, 2, 16, 16));
        selectionGrid.setOpaque(false);

        // Left: Books selector
        JPanel booksCard = Theme.createCardPanel(12);
        booksCard.setLayout(new BorderLayout(8, 8));
        JPanel bookHeader = new JPanel(new BorderLayout(8, 8));
        bookHeader.setOpaque(false);
        JLabel bookTitle = new JLabel("1. Select Book");
        bookTitle.setFont(Theme.FONT_SECTION);
        JPanel bookFilterRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        bookFilterRow.setOpaque(false);
        bookSearchField.addActionListener(e -> loadBooks());
        JButton bookFilterBtn = Theme.createSecondaryButton("Find");
        bookFilterBtn.addActionListener(e -> loadBooks());
        bookFilterRow.add(bookSearchField);
        bookFilterRow.add(bookFilterBtn);
        bookHeader.add(bookTitle, BorderLayout.WEST);
        bookHeader.add(bookFilterRow, BorderLayout.EAST);

        bookTableModel = new DefaultTableModel(
                new String[]{"ID", "Title", "Author", "Avail / Total"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        bookTable = new JTable(bookTableModel);
        Theme.styleTable(bookTable);
        bookTable.getColumnModel().getColumn(0).setMaxWidth(50);
        bookTable.getColumnModel().getColumn(3).setMaxWidth(95);
        bookTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updatePreview();
            }
        });
        booksCard.add(bookHeader, BorderLayout.NORTH);
        booksCard.add(new JScrollPane(bookTable), BorderLayout.CENTER);

        // Right: Members selector
        JPanel membersCard = Theme.createCardPanel(12);
        membersCard.setLayout(new BorderLayout(8, 8));
        JPanel memberHeader = new JPanel(new BorderLayout(8, 8));
        memberHeader.setOpaque(false);
        JLabel memberTitle = new JLabel("2. Select Member");
        memberTitle.setFont(Theme.FONT_SECTION);
        JPanel memberFilterRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        memberFilterRow.setOpaque(false);
        memberSearchField.addActionListener(e -> loadMembers());
        JButton memberFilterBtn = Theme.createSecondaryButton("Find");
        memberFilterBtn.addActionListener(e -> loadMembers());
        memberFilterRow.add(memberSearchField);
        memberFilterRow.add(memberFilterBtn);
        memberHeader.add(memberTitle, BorderLayout.WEST);
        memberHeader.add(memberFilterRow, BorderLayout.EAST);

        memberTableModel = new DefaultTableModel(
                new String[]{"ID", "Code", "Name", "Type", "Active / Max"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        memberTable = new JTable(memberTableModel);
        Theme.styleTable(memberTable);
        memberTable.getColumnModel().getColumn(0).setMaxWidth(50);
        memberTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updatePreview();
            }
        });
        membersCard.add(memberHeader, BorderLayout.NORTH);
        membersCard.add(new JScrollPane(memberTable), BorderLayout.CENTER);

        selectionGrid.add(booksCard);
        selectionGrid.add(membersCard);
        add(selectionGrid, BorderLayout.CENTER);

        // Bottom: Confirmation / Preview Card
        JPanel summaryCard = Theme.createCardPanel(14);
        summaryCard.setLayout(new BorderLayout(12, 10));

        JPanel detailsBox = new JPanel();
        detailsBox.setLayout(new BoxLayout(detailsBox, BoxLayout.Y_AXIS));
        detailsBox.setOpaque(false);

        JLabel summaryTitle = new JLabel("3. Loan Summary & Confirmation");
        summaryTitle.setFont(Theme.FONT_SECTION);
        detailsBox.add(summaryTitle);
        detailsBox.add(Box.createVerticalStrut(8));

        JPanel infoGrid = new JPanel(new GridLayout(2, 2, 16, 6));
        infoGrid.setOpaque(false);
        infoGrid.add(createPair("Selected Book:", selectedBookLabel));
        infoGrid.add(createPair("Selected Member:", selectedMemberLabel));
        infoGrid.add(createPair("Borrowing Status:", eligibilityLabel));
        infoGrid.add(createPair("Calculated Due Date:", dueDateLabel));
        detailsBox.add(infoGrid);

        JPanel actionBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 8));
        actionBox.setOpaque(false);
        issueDateField.setFont(Theme.FONT_BODY);
        issueDateField.addActionListener(e -> updatePreview());

        JButton previewDateBtn = Theme.createSecondaryButton("Update Preview");
        previewDateBtn.addActionListener(e -> updatePreview());

        JButton issueBtn = Theme.createPrimaryButton("Issue Book");
        issueBtn.addActionListener(e -> onIssueBook());

        actionBox.add(Theme.createFieldLabel("Issue Date (YYYY-MM-DD):"));
        actionBox.add(issueDateField);
        actionBox.add(previewDateBtn);
        actionBox.add(issueBtn);

        summaryCard.add(detailsBox, BorderLayout.CENTER);
        summaryCard.add(actionBox, BorderLayout.SOUTH);
        add(summaryCard, BorderLayout.SOUTH);
    }

    private JPanel createPair(String key, JLabel value) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        row.setOpaque(false);
        row.add(Theme.createFieldLabel(key));
        value.setFont(Theme.FONT_BODY);
        value.setForeground(Theme.TEXT_PRIMARY);
        row.add(value);
        return row;
    }

    @Override
    public void refreshData() {
        loadBooks();
        loadMembers();
        updatePreview();
    }

    private void loadBooks() {
        try {
            booksList = libraryService.searchBooks(bookSearchField.getText());
            bookTableModel.setRowCount(0);
            for (Book b : booksList) {
                bookTableModel.addRow(new Object[]{
                        b.getId(),
                        b.getTitle(),
                        b.getAuthor(),
                        b.getAvailableCopies() + " / " + b.getTotalCopies()
                });
            }
        } catch (Exception ex) {
            handleError(ex);
        }
    }

    private void loadMembers() {
        try {
            membersList = libraryService.searchMembers(memberSearchField.getText());
            memberTableModel.setRowCount(0);
            for (Member m : membersList) {
                int active = libraryService.getActiveLoanCountForMember(m.getId());
                memberTableModel.addRow(new Object[]{
                        m.getId(),
                        m.getMemberCode(),
                        m.getFullName(),
                        m.getMembershipType().getDisplayName(),
                        active + " / " + m.getMaxBorrowLimit()
                });
            }
        } catch (Exception ex) {
            handleError(ex);
        }
    }

    private Book getSelectedBook() {
        int row = bookTable.getSelectedRow();
        return (row >= 0 && row < booksList.size()) ? booksList.get(row) : null;
    }

    private Member getSelectedMember() {
        int row = memberTable.getSelectedRow();
        return (row >= 0 && row < membersList.size()) ? membersList.get(row) : null;
    }

    private void updatePreview() {
        Book book = getSelectedBook();
        Member member = getSelectedMember();

        if (book == null) {
            selectedBookLabel.setText("None selected");
        } else {
            selectedBookLabel.setText(book.getTitle() + " (" + book.getAvailableCopies() + " available)");
        }

        if (member == null) {
            selectedMemberLabel.setText("None selected");
            eligibilityLabel.setText("Select a book and member to preview loan rules.");
            dueDateLabel.setText("-");
            return;
        }

        selectedMemberLabel.setText(member.getFullName() + " [" + member.getMembershipType().getDisplayName() + "]");
        int active = libraryService.getActiveLoanCountForMember(member.getId());
        if (book != null && !book.isAvailableForLoan()) {
            eligibilityLabel.setText("Blocked: 0 copies available");
            eligibilityLabel.setForeground(Theme.DANGER);
        } else if (active >= member.getMaxBorrowLimit()) {
            eligibilityLabel.setText("Limit reached (" + active + "/" + member.getMaxBorrowLimit() + ")");
            eligibilityLabel.setForeground(Theme.DANGER);
        } else {
            eligibilityLabel.setText("Eligible (" + active + "/" + member.getMaxBorrowLimit()
                    + " active, " + member.getLoanDurationDays() + " days)");
            eligibilityLabel.setForeground(Theme.SUCCESS);
        }

        try {
            LocalDate issueDate = DateUtil.parseDate(issueDateField.getText());
            if (issueDate != null) {
                dueDateLabel.setText(DateUtil.formatDate(issueDate.plusDays(member.getLoanDurationDays())));
            }
        } catch (Exception ex) {
            dueDateLabel.setText("Invalid issue date");
        }
    }

    private void onIssueBook() {
        Book book = getSelectedBook();
        Member member = getSelectedMember();
        if (book == null || member == null) {
            Theme.showError(this, "Please select both a Book and a Member.");
            return;
        }
        try {
            LocalDate issueDate = DateUtil.parseDate(issueDateField.getText());
            if (issueDate == null) {
                Theme.showError(this, "Please enter an issue date in YYYY-MM-DD format.");
                return;
            }
            Loan loan = libraryService.issueBook(book.getId(), member.getId(), issueDate);
            refreshData();
            String msg = "Loan #" + loan.getId() + " issued '" + loan.getBookTitle()
                    + "' to " + loan.getMemberName() + ". Due on " + loan.getDueDate() + ".";
            Theme.showInfo(this, msg);
            notifyStatus(msg);
        } catch (Exception ex) {
            handleError(ex);
        }
    }
}
