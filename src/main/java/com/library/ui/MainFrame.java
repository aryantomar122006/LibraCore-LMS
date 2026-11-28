package com.library.ui;

import com.library.service.LibraryService;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Main macOS desktop window containing the sidebar navigation, header,
 * CardLayout module panels, and live status bar.
 */
public class MainFrame extends JFrame {

    public static final String PAGE_DASHBOARD = "DASHBOARD";
    public static final String PAGE_BOOKS = "BOOKS";
    public static final String PAGE_MEMBERS = "MEMBERS";
    public static final String PAGE_ISSUE = "ISSUE";
    public static final String PAGE_RETURN = "RETURN";
    public static final String PAGE_TRANSACTIONS = "TRANSACTIONS";

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel contentArea = new JPanel(cardLayout);
    private final Map<String, BaseLibraryPanel> panels = new LinkedHashMap<>();
    private final Map<String, JButton> navButtons = new LinkedHashMap<>();

    private final JLabel headerTitleLabel = new JLabel("Dashboard");
    private final JLabel headerSubtitleLabel = new JLabel("Live library overview and quick actions");
    private final JLabel statusBarLabel = new JLabel("Ready");
    private String activePage = PAGE_DASHBOARD;

    public MainFrame(LibraryService libraryService, String databasePath) {
        super("Library Management System — BTech OOT Project");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1200, 760);
        setMinimumSize(new Dimension(980, 640));
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        // 1. Sidebar
        JPanel sidebar = createSidebar();
        add(sidebar, BorderLayout.WEST);

        // 2. Main container (header + cards + status bar)
        JPanel mainContainer = new JPanel(new BorderLayout());
        mainContainer.setBackground(Theme.APP_BG);

        JPanel header = createHeader(databasePath);
        mainContainer.add(header, BorderLayout.NORTH);

        registerPanel(PAGE_DASHBOARD, new DashboardPanel(libraryService, this));
        registerPanel(PAGE_BOOKS, new BooksPanel(libraryService, this));
        registerPanel(PAGE_MEMBERS, new MembersPanel(libraryService, this));
        registerPanel(PAGE_ISSUE, new IssueBookPanel(libraryService, this));
        registerPanel(PAGE_RETURN, new ReturnBookPanel(libraryService, this));
        registerPanel(PAGE_TRANSACTIONS, new TransactionHistoryPanel(libraryService, this));

        mainContainer.add(contentArea, BorderLayout.CENTER);
        mainContainer.add(createStatusBar(), BorderLayout.SOUTH);

        add(mainContainer, BorderLayout.CENTER);
        navigateTo(PAGE_DASHBOARD);
    }

    private JPanel createSidebar() {
        JPanel sidebar = new JPanel();
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setBackground(Theme.SIDEBAR_BG);
        sidebar.setPreferredSize(new Dimension(230, 0));
        sidebar.setBorder(BorderFactory.createEmptyBorder(22, 14, 22, 14));

        JLabel appTitle = new JLabel("LibraCore LMS");
        appTitle.setFont(new Font("SansSerif", Font.BOLD, 20));
        appTitle.setForeground(Color.WHITE);
        appTitle.setAlignmentX(LEFT_ALIGNMENT);

        JLabel appSub = new JLabel("Java 21 • Swing • SQLite");
        appSub.setFont(new Font("SansSerif", Font.PLAIN, 12));
        appSub.setForeground(new Color(148, 163, 184));
        appSub.setAlignmentX(LEFT_ALIGNMENT);

        sidebar.add(appTitle);
        sidebar.add(Box.createVerticalStrut(4));
        sidebar.add(appSub);
        sidebar.add(Box.createVerticalStrut(28));

        addNavButton(sidebar, PAGE_DASHBOARD, "Dashboard");
        addNavButton(sidebar, PAGE_BOOKS, "Books Catalog");
        addNavButton(sidebar, PAGE_MEMBERS, "Members");
        addNavButton(sidebar, PAGE_ISSUE, "Issue Book");
        addNavButton(sidebar, PAGE_RETURN, "Return Book");
        addNavButton(sidebar, PAGE_TRANSACTIONS, "Transactions");

        sidebar.add(Box.createVerticalGlue());

        JLabel footerNote = new JLabel("<html><body style='color:#94A3B8;font-size:11px;'>"
                + "BTech OOT Project<br/>Persistent SQLite Storage</body></html>");
        footerNote.setAlignmentX(LEFT_ALIGNMENT);
        sidebar.add(footerNote);
        return sidebar;
    }

    private void addNavButton(JPanel sidebar, String pageKey, String label) {
        JButton btn = new JButton(label);
        btn.setHorizontalAlignment(SwingConstants.LEFT);
        btn.setAlignmentX(LEFT_ALIGNMENT);
        btn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        btn.setPreferredSize(new Dimension(200, 42));
        btn.setFont(new Font("SansSerif", Font.BOLD, 14));
        btn.setForeground(Color.WHITE);
        btn.setBackground(Theme.SIDEBAR_BG);
        btn.setOpaque(true);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));

        btn.addActionListener(e -> navigateTo(pageKey));
        btn.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                if (!pageKey.equals(activePage)) {
                    btn.setBackground(Theme.SIDEBAR_HOVER);
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (!pageKey.equals(activePage)) {
                    btn.setBackground(Theme.SIDEBAR_BG);
                }
            }
        });

        navButtons.put(pageKey, btn);
        sidebar.add(btn);
        sidebar.add(Box.createVerticalStrut(6));
    }

    private JPanel createHeader(String databasePath) {
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Color.WHITE);
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER_COLOR),
                BorderFactory.createEmptyBorder(14, 22, 14, 22)
        ));

        JPanel titles = new JPanel();
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        titles.setOpaque(false);
        headerTitleLabel.setFont(Theme.FONT_TITLE);
        headerTitleLabel.setForeground(Theme.TEXT_PRIMARY);
        headerSubtitleLabel.setFont(Theme.FONT_SUBTITLE);
        headerSubtitleLabel.setForeground(Theme.TEXT_SECONDARY);
        titles.add(headerTitleLabel);
        titles.add(Box.createVerticalStrut(2));
        titles.add(headerSubtitleLabel);

        JLabel dbBadge = new JLabel("SQLite Connected");
        dbBadge.setFont(Theme.FONT_BOLD);
        dbBadge.setForeground(Theme.SUCCESS);
        dbBadge.setToolTipText("Database file: " + databasePath);

        header.add(titles, BorderLayout.WEST);
        header.add(dbBadge, BorderLayout.EAST);
        return header;
    }

    private JPanel createStatusBar() {
        JPanel statusBar = new JPanel(new BorderLayout());
        statusBar.setBackground(Color.WHITE);
        statusBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER_COLOR),
                BorderFactory.createEmptyBorder(6, 20, 6, 20)
        ));
        statusBarLabel.setFont(new Font("SansSerif", Font.PLAIN, 12));
        statusBarLabel.setForeground(Theme.TEXT_SECONDARY);
        statusBar.add(statusBarLabel, BorderLayout.WEST);
        return statusBar;
    }

    private void registerPanel(String key, BaseLibraryPanel panel) {
        panels.put(key, panel);
        contentArea.add(panel, key);
    }

    public void navigateTo(String pageKey) {
        this.activePage = pageKey;
        cardLayout.show(contentArea, pageKey);

        for (Map.Entry<String, JButton> entry : navButtons.entrySet()) {
            boolean isSelected = entry.getKey().equals(pageKey);
            entry.getValue().setBackground(isSelected ? Theme.SIDEBAR_ACTIVE : Theme.SIDEBAR_BG);
        }

        switch (pageKey) {
            case PAGE_DASHBOARD -> {
                headerTitleLabel.setText("Dashboard");
                headerSubtitleLabel.setText("Live library statistics, quick actions, and recent activity");
            }
            case PAGE_BOOKS -> {
                headerTitleLabel.setText("Books Catalog");
                headerSubtitleLabel.setText("Add, edit, delete, and search library books");
            }
            case PAGE_MEMBERS -> {
                headerTitleLabel.setText("Members Management");
                headerSubtitleLabel.setText("Register and manage Student & Faculty library members");
            }
            case PAGE_ISSUE -> {
                headerTitleLabel.setText("Issue Book");
                headerSubtitleLabel.setText("Borrow books with availability and borrowing-limit validation");
            }
            case PAGE_RETURN -> {
                headerTitleLabel.setText("Return Book");
                headerSubtitleLabel.setText("Process returns and calculate overdue fines automatically");
            }
            case PAGE_TRANSACTIONS -> {
                headerTitleLabel.setText("Transaction History");
                headerSubtitleLabel.setText("Complete issue and return audit log stored in SQLite");
            }
            default -> {
            }
        }

        BaseLibraryPanel panel = panels.get(pageKey);
        if (panel != null) {
            panel.refreshData();
        }
    }

    public void setStatusMessage(String message) {
        statusBarLabel.setText(message);
    }
}
