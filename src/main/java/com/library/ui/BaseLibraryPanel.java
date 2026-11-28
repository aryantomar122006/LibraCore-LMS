package com.library.ui;

import com.library.service.LibraryService;

import javax.swing.JPanel;
import java.awt.BorderLayout;

/**
 * Abstract base panel shared by all dashboard screens.
 * Demonstrates inheritance and polymorphism across UI modules.
 */
public abstract class BaseLibraryPanel extends JPanel {

    protected final LibraryService libraryService;
    protected final MainFrame mainFrame;

    protected BaseLibraryPanel(LibraryService libraryService, MainFrame mainFrame) {
        this.libraryService = libraryService;
        this.mainFrame = mainFrame;
        setLayout(new BorderLayout(16, 16));
        setBackground(Theme.APP_BG);
    }

    /**
     * Reloads live data from SQLite whenever this screen becomes visible or data changes.
     */
    public abstract void refreshData();

    protected void notifyStatus(String message) {
        if (mainFrame != null) {
            mainFrame.setStatusMessage(message);
        }
    }

    protected void handleError(Exception ex) {
        Theme.showError(this, ex.getMessage());
        notifyStatus("Error: " + ex.getMessage());
    }
}
