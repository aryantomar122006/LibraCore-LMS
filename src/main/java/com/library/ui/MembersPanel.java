package com.library.ui;

import com.library.model.Member;
import com.library.model.MembershipType;
import com.library.service.LibraryService;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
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
 * Member management screen supporting register, edit, delete, and search.
 */
public class MembersPanel extends BaseLibraryPanel {

    private final JTextField searchField = new JTextField(24);
    private final DefaultTableModel tableModel;
    private final JTable membersTable;
    private List<Member> currentMembers = new ArrayList<>();

    public MembersPanel(LibraryService libraryService, MainFrame mainFrame) {
        super(libraryService, mainFrame);
        setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));

        JPanel toolbar = Theme.createCardPanel(12);
        toolbar.setLayout(new BorderLayout(10, 10));

        JPanel searchPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        searchPanel.setOpaque(false);
        searchField.setFont(Theme.FONT_BODY);
        searchField.setToolTipText("Search by member code, name, email, or phone");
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
        JButton addBtn = Theme.createPrimaryButton("+ Register Member");
        addBtn.addActionListener(e -> onAddMember());

        JButton editBtn = Theme.createSecondaryButton("Edit Selected");
        editBtn.addActionListener(e -> onEditSelectedMember());

        JButton deleteBtn = Theme.createDangerButton("Delete Selected");
        deleteBtn.addActionListener(e -> onDeleteSelectedMember());

        actionPanel.add(addBtn);
        actionPanel.add(editBtn);
        actionPanel.add(deleteBtn);

        toolbar.add(searchPanel, BorderLayout.WEST);
        toolbar.add(actionPanel, BorderLayout.EAST);
        add(toolbar, BorderLayout.NORTH);

        JPanel tableCard = Theme.createCardPanel(12);
        tableCard.setLayout(new BorderLayout());
        tableModel = new DefaultTableModel(
                new String[]{"ID", "Member Code", "Full Name", "Email", "Phone", "Type", "Active / Max"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        membersTable = new JTable(tableModel);
        Theme.styleTable(membersTable);
        membersTable.getColumnModel().getColumn(0).setMaxWidth(55);
        membersTable.getColumnModel().getColumn(6).setMaxWidth(110);
        tableCard.add(new JScrollPane(membersTable), BorderLayout.CENTER);

        add(tableCard, BorderLayout.CENTER);
    }

    @Override
    public void refreshData() {
        performSearch();
    }

    private void performSearch() {
        try {
            currentMembers = libraryService.searchMembers(searchField.getText());
            tableModel.setRowCount(0);
            for (Member member : currentMembers) {
                int activeCount = libraryService.getActiveLoanCountForMember(member.getId());
                tableModel.addRow(new Object[]{
                        member.getId(),
                        member.getMemberCode(),
                        member.getFullName(),
                        member.getEmail(),
                        member.getPhone(),
                        member.getMembershipType().getDisplayName(),
                        activeCount + " / " + member.getMaxBorrowLimit()
                });
            }
        } catch (Exception ex) {
            handleError(ex);
        }
    }

    private Member getSelectedMember() {
        int row = membersTable.getSelectedRow();
        if (row < 0 || row >= currentMembers.size()) {
            Theme.showError(this, "Please select a member from the table first.");
            return null;
        }
        return currentMembers.get(row);
    }

    private void onAddMember() {
        MemberFormDialog dialog = new MemberFormDialog(mainFrame, null);
        dialog.setVisible(true);
        if (dialog.isConfirmed()) {
            try {
                Member saved = libraryService.registerMember(
                        dialog.getMemberCode(),
                        dialog.getFullName(),
                        dialog.getEmail(),
                        dialog.getPhone(),
                        dialog.getMembershipType()
                );
                refreshData();
                notifyStatus("Registered member: " + saved.getFullName());
            } catch (Exception ex) {
                handleError(ex);
            }
        }
    }

    private void onEditSelectedMember() {
        Member selected = getSelectedMember();
        if (selected == null) {
            return;
        }
        MemberFormDialog dialog = new MemberFormDialog(mainFrame, selected);
        dialog.setVisible(true);
        if (dialog.isConfirmed()) {
            try {
                Member updated = libraryService.updateMember(
                        selected.getId(),
                        dialog.getMemberCode(),
                        dialog.getFullName(),
                        dialog.getEmail(),
                        dialog.getPhone(),
                        dialog.getMembershipType()
                );
                refreshData();
                notifyStatus("Updated member: " + updated.getFullName());
            } catch (Exception ex) {
                handleError(ex);
            }
        }
    }

    private void onDeleteSelectedMember() {
        Member selected = getSelectedMember();
        if (selected == null) {
            return;
        }
        boolean ok = Theme.confirm(this,
                "Delete member '" + selected.getFullName() + "' (" + selected.getMemberCode() + ")?");
        if (!ok) {
            return;
        }
        try {
            libraryService.deleteMember(selected.getId());
            refreshData();
            notifyStatus("Deleted member: " + selected.getFullName());
        } catch (Exception ex) {
            handleError(ex);
        }
    }

    private static class MemberFormDialog extends JDialog {
        private final JTextField codeField = new JTextField(22);
        private final JTextField nameField = new JTextField(22);
        private final JTextField emailField = new JTextField(22);
        private final JTextField phoneField = new JTextField(22);
        private final JComboBox<MembershipType> typeCombo = new JComboBox<>(MembershipType.values());
        private boolean confirmed = false;

        MemberFormDialog(Frame owner, Member existing) {
            super(owner, existing == null ? "Register New Member" : "Edit Member", true);
            setLayout(new BorderLayout(12, 12));

            JPanel form = new JPanel(new GridBagLayout());
            form.setBorder(BorderFactory.createEmptyBorder(16, 18, 8, 18));
            GridBagConstraints gbc = new GridBagConstraints();
            gbc.insets = new Insets(6, 6, 6, 6);
            gbc.anchor = GridBagConstraints.WEST;
            gbc.fill = GridBagConstraints.HORIZONTAL;

            addRow(form, gbc, 0, "Member Code:", codeField);
            addRow(form, gbc, 1, "Full Name:", nameField);
            addRow(form, gbc, 2, "Email:", emailField);
            addRow(form, gbc, 3, "Phone:", phoneField);
            addRow(form, gbc, 4, "Membership Type:", typeCombo);

            if (existing != null) {
                codeField.setText(existing.getMemberCode());
                nameField.setText(existing.getFullName());
                emailField.setText(existing.getEmail());
                phoneField.setText(existing.getPhone());
                typeCombo.setSelectedItem(existing.getMembershipType());
            }

            JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
            JButton cancelBtn = Theme.createSecondaryButton("Cancel");
            cancelBtn.addActionListener(e -> dispose());

            JButton saveBtn = Theme.createPrimaryButton(existing == null ? "Register" : "Update");
            saveBtn.addActionListener(e -> {
                if (codeField.getText().isBlank() || nameField.getText().isBlank()
                        || emailField.getText().isBlank() || phoneField.getText().isBlank()) {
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

        String getMemberCode() {
            return codeField.getText().trim();
        }

        String getFullName() {
            return nameField.getText().trim();
        }

        String getEmail() {
            return emailField.getText().trim();
        }

        String getPhone() {
            return phoneField.getText().trim();
        }

        MembershipType getMembershipType() {
            return (MembershipType) typeCombo.getSelectedItem();
        }
    }
}
