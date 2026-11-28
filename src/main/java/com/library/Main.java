package com.library;

import com.library.dao.BookDao;
import com.library.dao.LoanDao;
import com.library.dao.MemberDao;
import com.library.dao.SqliteBookDao;
import com.library.dao.SqliteLoanDao;
import com.library.dao.SqliteMemberDao;
import com.library.database.DatabaseManager;
import com.library.service.LibraryService;
import com.library.ui.MainFrame;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Application entry point for the macOS Library Management System desktop GUI.
 */
public class Main {

    public static void main(String[] args) {
        configureMacOsAppearance();

        DatabaseManager databaseManager = new DatabaseManager();
        databaseManager.initializeDatabase();

        BookDao bookDao = new SqliteBookDao(databaseManager);
        MemberDao memberDao = new SqliteMemberDao(databaseManager);
        LoanDao loanDao = new SqliteLoanDao(databaseManager);
        LibraryService libraryService = new LibraryService(databaseManager, bookDao, memberDao, loanDao);

        SwingUtilities.invokeLater(() -> {
            try {
                MainFrame frame = new MainFrame(libraryService, databaseManager.getDatabasePath());
                frame.setVisible(true);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(
                        null,
                        "Unable to start Library Management System: " + ex.getMessage(),
                        "Startup Error",
                        JOptionPane.ERROR_MESSAGE
                );
            }
        });
    }

    private static void configureMacOsAppearance() {
        System.setProperty("apple.laf.useScreenMenuBar", "true");
        System.setProperty("apple.awt.application.name", "LibraCore LMS");
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // Fall back to default Swing LookAndFeel if native L&F is unavailable.
        }
    }
}
