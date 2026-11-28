package com.library.ui;

import com.library.model.Book;
import com.library.service.LibraryService;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;

/**
 * Book catalog screen supporting add, edit, delete, and live keyword search.
 */
public class BooksPanel extends BaseLibraryPanel {

    private final JTextField searchField = new JTextField(24);
    private final DefaultTableModel tableModel;
    private final JTable booksTable;
    private List<Book> currentBooks = new ArrayList<>();

    public BooksPanel(LibraryService libraryService, MainFrame mainFrame) {
        super(libraryService, mainFrame);
        setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));

        JPanel toolbar = Theme.createCardPanel(12);
        toolbar.setLayout(new BorderLayout(10, 10));

        JPanel searchPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        searchPanel.setOpaque(false);
        searchField.setFont(Theme.FONT_BODY);
        searchField.setToolTipText("Search by title, author, ISBN, or category");
        searchField.addActionListener(e -> performSearch());

        JButton searchBtn = Theme.createSecondaryButton("Search");
        searchBtn.addActionListener(e -> performSearch());

        JButton clearBtn = Theme.createSecondaryButton("Clear");
        clearBtn.addActionListener(e -> {
            searchField.setText("");
            refreshData();
        });

        searchPanel.add(Theme.createFieldLabel("Search:"));
        searchPanel.add(searchField);
        searchPanel.add(searchBtn);
        searchPanel.add(clearBtn);

        JPanel actionPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actionPanel.setOpaque(false);
        JButton addBtn = Theme.createPrimaryButton("+ Add Book");
        addBtn.addActionListener(e -> onAddBook());

        JButton editBtn = Theme.createSecondaryButton("Edit Selected");
        editBtn.addActionListener(e -> onEditSelectedBook());

        JButton deleteBtn = Theme.createDangerButton("Delete Selected");
        deleteBtn.addActionListener(e -> onDeleteSelectedBook());

        actionPanel.add(addBtn);
        actionPanel.add(editBtn);
        actionPanel.add(deleteBtn);

        toolbar.add(searchPanel, BorderLayout.WEST);
        toolbar.add(actionPanel, BorderLayout.EAST);
        add(toolbar, BorderLayout.NORTH);

        JPanel tableCard = Theme.createCardPanel(12);
        tableCard.setLayout(new BorderLayout());
        tableModel = new DefaultTableModel(
                new String[]{"ID", "ISBN", "Title", "Author", "Category", "Total Copies", "Available"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        booksTable = new JTable(tableModel);
        Theme.styleTable(booksTable);
        booksTable.getColumnModel().getColumn(0).setMaxWidth(60);
        booksTable.getColumnModel().getColumn(5).setMaxWidth(110);
        booksTable.getColumnModel().getColumn(6).setMaxWidth(100);
        tableCard.add(new JScrollPane(booksTable), BorderLayout.CENTER);

        add(tableCard, BorderLayout.CENTER);
    }

    @Override
    public void refreshData() {
        performSearch();
    }

    private void performSearch() {
        try {
            currentBooks = libraryService.searchBooks(searchField.getText());
            tableModel.setRowCount(0);
            for (Book book : currentBooks) {
                tableModel.addRow(new Object[]{
                        book.getId(),
                        book.getIsbn(),
                        book.getTitle(),
                        book.getAuthor(),
                        book.getCategory(),
                        book.getTotalCopies(),
                        book.getAvailableCopies()
                });
            }
        } catch (Exception ex) {
            handleError(ex);
        }
    }

    private Book getSelectedBook() {
        int row = booksTable.getSelectedRow();
        if (row < 0 || row >= currentBooks.size()) {
            Theme.showError(this, "Please select a book from the table first.");
            return null;
        }
        return currentBooks.get(row);
    }

    private void onAddBook() {
        BookFormDialog dialog = new BookFormDialog(mainFrame, null);
        dialog.setVisible(true);
        if (dialog.isConfirmed()) {
            try {
                Book saved = libraryService.addBook(
                        dialog.getIsbn(),
                        dialog.getBookTitle(),
                        dialog.getAuthor(),
                        dialog.getCategory(),
                        dialog.getTotalCopies()
                );
                refreshData();
                notifyStatus("Added book: " + saved.getTitle());
            } catch (Exception ex) {
                handleError(ex);
            }
        }
    }

    private void onEditSelectedBook() {
        Book selected = getSelectedBook();
        if (selected == null) {
            return;
        }
        BookFormDialog dialog = new BookFormDialog(mainFrame, selected);
        dialog.setVisible(true);
        if (dialog.isConfirmed()) {
            try {
                Book updated = libraryService.updateBook(
                        selected.getId(),
                        dialog.getIsbn(),
                        dialog.getBookTitle(),
                        dialog.getAuthor(),
                        dialog.getCategory(),
                        dialog.getTotalCopies()
                );
                refreshData();
                notifyStatus("Updated book: " + updated.getTitle());
            } catch (Exception ex) {
                handleError(ex);
            }
        }
    }

    private void onDeleteSelectedBook() {
        Book selected = getSelectedBook();
        if (selected == null) {
            return;
        }
        boolean ok = Theme.confirm(this,
                "Delete book '" + selected.getTitle() + "' (ISBN: " + selected.getIsbn() + ")?");
        if (!ok) {
            return;
        }
        try {
            libraryService.deleteBook(selected.getId());
            refreshData();
            notifyStatus("Deleted book: " + selected.getTitle());
        } catch (Exception ex) {
            handleError(ex);
        }
    }

    /**
     * Modal dialog used for both creating and editing a Book.
     */
    private static class BookFormDialog extends JDialog {
        private final JTextField isbnField = new JTextField(22);
        private final JTextField titleField = new JTextField(22);
        private final JTextField authorField = new JTextField(22);
        private final JTextField categoryField = new JTextField(22);
        private final JSpinner copiesSpinner = new JSpinner(new SpinnerNumberModel(1, 0, 1000, 1));
        private boolean confirmed = false;

        BookFormDialog(Frame owner, Book existing) {
            super(owner, existing == null ? "Add New Book" : "Edit Book", true);
            setLayout(new BorderLayout(12, 12));

            JPanel form = new JPanel(new GridBagLayout());
            form.setBorder(BorderFactory.createEmptyBorder(16, 18, 8, 18));
            GridBagConstraints gbc = new GridBagConstraints();
            gbc.insets = new Insets(6, 6, 6, 6);
            gbc.anchor = GridBagConstraints.WEST;
            gbc.fill = GridBagConstraints.HORIZONTAL;

            addRow(form, gbc, 0, "ISBN:", isbnField);
            addRow(form, gbc, 1, "Title:", titleField);
            addRow(form, gbc, 2, "Author:", authorField);
            addRow(form, gbc, 3, "Category:", categoryField);
            addRow(form, gbc, 4, "Total Copies:", copiesSpinner);

            if (existing != null) {
                isbnField.setText(existing.getIsbn());
                titleField.setText(existing.getTitle());
                authorField.setText(existing.getAuthor());
                categoryField.setText(existing.getCategory());
                copiesSpinner.setValue(existing.getTotalCopies());
            }

            JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
            JButton cancelBtn = Theme.createSecondaryButton("Cancel");
            cancelBtn.addActionListener(e -> dispose());

            JButton saveBtn = Theme.createPrimaryButton(existing == null ? "Save Book" : "Update Book");
            saveBtn.addActionListener(e -> {
                if (isbnField.getText().isBlank() || titleField.getText().isBlank()
                        || authorField.getText().isBlank() || categoryField.getText().isBlank()) {
                    Theme.showError(this, "All fields are required.");
                    return;
                }
                confirmed = true;
                dispose();
            });

            buttons.add(cancelBtn);
            buttons.add(saveBtn);

            add(form, BorderLayout.CENTER);
            add(buttons, BorderLayout.SOUTH);
            pack();
            setLocationRelativeTo(owner);
        }

        private void addRow(JPanel panel, GridBagConstraints gbc, int row, String label, java.awt.Component comp) {
            gbc.gridx = 0;
            gbc.gridy = row;
            gbc.weightx = 0.0;
            panel.add(new JLabel(label), gbc);
            gbc.gridx = 1;
            gbc.weightx = 1.0;
            panel.add(comp, gbc);
        }

        boolean isConfirmed() {
            return confirmed;
        }

        String getIsbn() {
            return isbnField.getText().trim();
        }

        String getBookTitle() {
            return titleField.getText().trim();
        }

        String getAuthor() {
            return authorField.getText().trim();
        }

        String getCategory() {
            return categoryField.getText().trim();
        }

        int getTotalCopies() {
            return (Integer) copiesSpinner.getValue();
        }
    }
}
