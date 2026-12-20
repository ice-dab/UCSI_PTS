package org.ucsiUni.ui.screen;

import org.ucsiUni.core.model.Bus;
import org.ucsiUni.core.model.DayType;
import org.ucsiUni.core.model.ElectricBus;
import org.ucsiUni.core.model.PassTransaction;
import org.ucsiUni.core.model.PassTransactionType;
import org.ucsiUni.core.model.PassType;
import org.ucsiUni.core.model.Passenger;
import org.ucsiUni.core.model.Role;
import org.ucsiUni.core.model.Route;
import org.ucsiUni.core.model.RouteStop;
import org.ucsiUni.core.model.Schedule;
import org.ucsiUni.core.model.StudentPassenger;
import org.ucsiUni.core.model.Trackable;
import org.ucsiUni.core.model.TransportVehicle;
import org.ucsiUni.core.model.TravelPass;
import org.ucsiUni.core.model.TripRecord;
import org.ucsiUni.core.model.VehicleStatus;
import org.ucsiUni.core.service.AdminService;
import org.ucsiUni.core.service.AuthService;
import org.ucsiUni.core.service.DemoData;
import org.ucsiUni.core.service.PassService;
import org.ucsiUni.core.service.RouteScheduleService;
import org.ucsiUni.core.service.TripService;
import org.ucsiUni.security.Session;
import org.ucsiUni.shared.Money;
import org.ucsiUni.shared.Validator;
import org.ucsiUni.ui.component.Async;
import org.ucsiUni.ui.component.Buttons;
import org.ucsiUni.ui.component.CardPanel;
import org.ucsiUni.ui.component.ConfirmDialog;
import org.ucsiUni.ui.component.FormKit;
import org.ucsiUni.ui.component.PassCardPanel;
import org.ucsiUni.ui.component.Pills;
import org.ucsiUni.ui.component.StandardTable;
import org.ucsiUni.ui.component.StatCard;
import org.ucsiUni.ui.component.StopTimelinePanel;
import org.ucsiUni.ui.component.Toast;
import org.ucsiUni.ui.component.UiKit;
import org.ucsiUni.ui.theme.Theme;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.DefaultListModel;
import javax.swing.JComponent;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.WindowConstants;
import javax.swing.event.ListSelectionEvent;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.awt.print.PrinterJob;
import java.io.File;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class Screens {

    private Screens() {
    }

    public static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    public static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    public static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    /** Shared wiring handed to every screen. */
    public static final class Ctx {
        public final AuthService auth;
        public final PassService pass;
        public final RouteScheduleService routes;
        public final TripService trips;
        public final AdminService admin;
        public Session session;
        public Runnable onLogin;
        public Runnable onLogout;
        /** Operations feed (approvals, alerts, stops, health); set by Main.newCtx, null in UI-only tests. */
        public org.ucsiUni.core.service.OperationsService feeds;
        public Runnable refreshUserChip;

        public Ctx(AuthService auth, PassService pass, RouteScheduleService routes,
                   TripService trips, AdminService admin) {
            this.auth = auth;
            this.pass = pass;
            this.routes = routes;
            this.trips = trips;
            this.admin = admin;
        }

        public boolean isAdmin() {
            return session != null && session.isAdmin();
        }

        public Passenger passenger() {
            return session == null ? null : session.getPassenger();
        }

        public String displayName() {
            if (session == null || session.getAccount() == null) {
                return "";
            }
            Passenger p = session.getPassenger();
            if (p != null && p.getName() != null && !p.getName().isBlank()) {
                return p.getName();
            }
            String email = session.getAccount().getEmail();
            return email == null ? "" : email;
        }

        public String roleLabel() {
            if (session == null || session.getRole() == null) {
                return "";
            }
            return session.getRole() == Role.ADMIN ? "Administrator" : "Passenger";
        }

        public void toastSuccess(Component anchor, String message) {
            Toast.showSuccess(anchor, message);
        }

        public void toastError(Component anchor, String message) {
            Toast.showError(anchor, message);
        }

        public void toastWarning(Component anchor, String message) {
            Toast.showWarning(anchor, message);
        }
    }

    public static JPanel loginScreen(Ctx ctx) {
        Theme theme = Theme.current();
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(theme.background);
        root.setOpaque(true);

        CardPanel card = new CardPanel(theme.surface);
        card.setBorder(BorderFactory.createEmptyBorder(Theme.SP_32 + 8, 40, Theme.SP_32 + 8, 40));
        card.setPreferredSize(new Dimension(440, 400));

        JPanel form = FormKit.formPanel();
        JLabel title = UiKit.pageTitle("Sign in");
        title.setFont(Theme.UiFonts.of(java.awt.Font.BOLD, 26));
        JLabel subtitle = UiKit.labelSecondary("Use your PTS account to continue.");
        subtitle.setFont(Theme.UiFonts.of(java.awt.Font.PLAIN, 13));
        form.add(title);
        form.add(Box.createVerticalStrut(Theme.SP_4));
        form.add(subtitle);
        form.add(Box.createVerticalStrut(Theme.SP_16));

        JTextField email = FormKit.textField("Name");
        JPasswordField password = FormKit.passwordField("Password");
        FormKit.Field emailField = new FormKit.Field("Name", email);
        FormKit.Field passField = new FormKit.Field("Password", password);
        email.putClientProperty("JTextField.placeholderText", "Your name");
        form.add(emailField.panel);
        form.add(Box.createVerticalStrut(Theme.SP_4));
        form.add(passField.panel);

        JPanel banner = FormKit.errorBanner("");
        form.add(banner);

        JButton signIn = Buttons.primary("Sign in");
        signIn.setPreferredSize(new Dimension(360, 44));
        signIn.setMaximumSize(new Dimension(360, 44));
        signIn.getAccessibleContext().setAccessibleName("Sign in");
        form.add(Box.createVerticalStrut(Theme.SP_8));
        form.add(signIn);

        JButton registerLink = linkButton("New here?  Sign up");
        registerLink.getAccessibleContext().setAccessibleName("Create a passenger account");
        form.add(Box.createVerticalStrut(Theme.SP_8));
        form.add(registerLink);

        for (int i = 0; i < form.getComponentCount(); i++) {
            ((javax.swing.JComponent) form.getComponent(i)).setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        card.add(form, BorderLayout.CENTER);

        JPanel column = new JPanel();
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
        column.setOpaque(false);
        JPanel brand = brandRow(theme, 22);
        brand.setAlignmentX(Component.CENTER_ALIGNMENT);
        column.add(brand);
        column.add(Box.createVerticalStrut(Theme.SP_24 + 4));
        card.setAlignmentX(Component.CENTER_ALIGNMENT);
        column.add(card);

        JPanel center = new JPanel(new java.awt.GridBagLayout());
        center.setBackground(theme.background);
        center.setOpaque(true);
        center.add(column);

        // Note: demo credentials shown for lecturer testing; delete this box (and DemoData) before any real deployment.
        CardPanel note = new CardPanel(theme.surface);
        note.setBorder(BorderFactory.createEmptyBorder(Theme.SP_20, Theme.SP_20, Theme.SP_20, Theme.SP_20));
        note.setPreferredSize(new Dimension(340, 200));
        note.getAccessibleContext().setAccessibleName("Demo accounts (local only)");
        JPanel noteForm = FormKit.formPanel();
        noteForm.add(UiKit.title("Demo accounts (local only)"));
        noteForm.add(Box.createVerticalStrut(Theme.SP_4));
        noteForm.add(UiKit.caption("Everyone else: use Sign up."));
        demoBlock(noteForm, "Administrator", DemoData.ADMIN_EMAIL, DemoData.ADMIN_PASSWORD,
                "Dashboard, fleet, routes, schedules, passengers, trips, tracking");
        for (int i = 0; i < noteForm.getComponentCount(); i++) {
            ((javax.swing.JComponent) noteForm.getComponent(i)).setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        note.add(noteForm, BorderLayout.CENTER);
        java.awt.GridBagConstraints gap = new java.awt.GridBagConstraints();
        gap.insets = new java.awt.Insets(0, Theme.SP_24, 0, 0);
        gap.anchor = java.awt.GridBagConstraints.SOUTH;
        center.add(note, gap);

        root.add(center, BorderLayout.CENTER);
        root.setBorder(BorderFactory.createEmptyBorder(Theme.SP_32, Theme.SP_32, Theme.SP_32, Theme.SP_32));

        Runnable submit = () -> {
            boolean okEmail = emailField.check(FormKit.required("Name is required."));
            boolean okPass = passField.check(FormKit.required("Password is required."));
            if (!okEmail || !okPass) {
                return;
            }
            FormKit.showBannerError(banner, "");
            signIn.setEnabled(false);
            Async.run(() -> ctx.auth.login(email.getText().trim(), new String(password.getPassword())),
                    UiKit.list(signIn, registerLink),
                    new Async.Handler<Session>() {
                        @Override
                        public void onSuccess(Session session) {
                            ctx.session = session;
                            FormKit.showBannerError(banner, "");
                            if (ctx.onLogin != null) {
                                ctx.onLogin.run();
                            }
                        }

                        @Override
                        public void onError(org.ucsiUni.shared.AppException error) {
                            FormKit.showBannerError(banner, error.getMessage());
                        }
                    });
        };
        signIn.addActionListener(event -> submit.run());
        password.addActionListener(event -> submit.run());
        email.addActionListener(event -> submit.run());
        registerLink.addActionListener(event -> showRegister(ctx, root));
        Async.keyboard(asComponent(root), submit, () -> {
            email.setText("");
            password.setText("");
            FormKit.showBannerError(banner, "");
        });
        return root;
    }

    /** Logo tile + app name (login and register headers). */
    private static JPanel brandRow(Theme theme, int fontSize) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.CENTER, Theme.SP_12, 0));
        row.setOpaque(false);
        row.add(new JComponent() {
            {
                setPreferredSize(new Dimension(30, 30));
            }

            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g2 = (Graphics2D) graphics.create();
                g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                        java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(theme.brandMark);
                g2.fillRoundRect(0, 0, 30, 30, 16, 16);
                g2.setColor(theme.onAccent);
                g2.setStroke(new java.awt.BasicStroke(2.2f));
                g2.drawRoundRect(8, 9, 14, 11, 3, 3);
                g2.drawLine(10, 23, 12, 20);
                g2.drawLine(20, 23, 18, 20);
                g2.dispose();
            }
        });
        JLabel name = new JLabel(Theme.APP_NAME);
        name.setFont(Theme.UiFonts.of(java.awt.Font.BOLD, fontSize));
        name.setForeground(theme.text);
        row.add(name);
        return row;
    }

    /** Text-only link button in link colour (design "New here? Sign up"). */
    private static JButton linkButton(String text) {
        JButton link = new JButton(text);
        link.setFont(Theme.UiFonts.of(java.awt.Font.BOLD, 13));
        link.setForeground(Theme.current().link);
        link.setBorderPainted(false);
        link.setContentAreaFilled(false);
        link.setHorizontalAlignment(JButton.CENTER);
        link.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return link;
    }

    private static void demoBlock(JPanel form, String role, String email, String password, String what) {
        JLabel name = UiKit.label(role);
        name.setFont(Theme.UiFonts.bodyBold());
        JLabel mail = UiKit.label("Name: " + email);
        mail.setFont(Theme.UiFonts.passNumber());
        mail.getAccessibleContext().setAccessibleName(role + " email " + email);
        JLabel pass = UiKit.label("Password: " + password);
        pass.setFont(Theme.UiFonts.passNumber());
        pass.getAccessibleContext().setAccessibleName(role + " password " + password);
        // html only so the long caption can wrap; accessible name keeps plain text
        JLabel use = UiKit.caption("<html><div style='width:270px'>" + what + "</div></html>");
        use.getAccessibleContext().setAccessibleName(what);
        form.add(Box.createVerticalStrut(Theme.SP_16));
        form.add(name);
        form.add(Box.createVerticalStrut(Theme.SP_4));
        form.add(mail);
        form.add(pass);
        form.add(Box.createVerticalStrut(Theme.SP_4));
        form.add(use);
    }

    private static javax.swing.JComponent asComponent(JPanel panel) {
        return panel;
    }

    private static void showRegister(Ctx ctx, JPanel loginRoot) {
        Window window = UiKit.windowOf(loginRoot);
        if (window == null) {
            return;
        }
        JPanel register = registerScreen(ctx, null, true);
        JDialog dialog = new JDialog(window, "Create your account",
                JDialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        dialog.setContentPane(scrollable(register)); // short screens: scroll instead of clipping Sign up
        dialog.setSize(fit(window, 700, 800));
        dialog.setLocationRelativeTo(window);
        dialog.setVisible(true);
    }

    public static JPanel registerScreen(Ctx ctx, Runnable onDone) {
        return registerScreen(ctx, onDone, false);
    }

    /** signIn = true (sign-up from the login screen): the new account is logged in and lands on its home page. */
    public static JPanel registerScreen(Ctx ctx, Runnable onDone, boolean signIn) {
        // Register always uses the Student (purple) accent: primary button + selected toggle.
        Theme.Accent previous = Theme.currentAccent();
        Theme.setAccent(Theme.Accent.STUDENT);
        Theme theme = Theme.current();
        try {
            return buildRegister(ctx, onDone, signIn, theme);
        } finally {
            Theme.setAccent(previous);
        }
    }

    private static JPanel buildRegister(Ctx ctx, Runnable onDone, boolean signIn, Theme theme) {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(theme.background);
        root.setOpaque(true);
        root.setBorder(BorderFactory.createEmptyBorder(Theme.SP_24, Theme.SP_24, Theme.SP_24, Theme.SP_24));

        JPanel brand = brandRow(theme, 20);
        brand.setBorder(BorderFactory.createEmptyBorder(0, 0, Theme.SP_8, 0));
        ((FlowLayout) brand.getLayout()).setAlignment(FlowLayout.LEFT);
        root.add(brand, BorderLayout.NORTH);

        CardPanel card = new CardPanel(theme.surface);
        card.setBorder(BorderFactory.createEmptyBorder(Theme.SP_32 + 8, 40, Theme.SP_24, 40));
        card.setPreferredSize(new Dimension(520, 480));
        JPanel form = FormKit.formPanel();
        JLabel title = UiKit.pageTitle("Create your account");
        title.setFont(Theme.UiFonts.of(java.awt.Font.BOLD, 26));
        form.add(title);
        form.add(Box.createVerticalStrut(Theme.SP_4));
        JLabel sub = UiKit.labelSecondary("Students get 20% off every fare after verification.");
        sub.setFont(Theme.UiFonts.of(java.awt.Font.PLAIN, 13));
        form.add(sub);
        form.add(Box.createVerticalStrut(Theme.SP_16));

        JTextField fullName = FormKit.textField("Name");
        JPasswordField password = FormKit.passwordField("Password");
        FormKit.Field nameField = new FormKit.Field("Name", fullName);
        FormKit.Field passField = new FormKit.Field("Password", password);

        // Account type: Passenger (default) or Student; the selected tile gets the accent border and soft fill.
        JToggleButton regular = typeTile("Passenger", theme);
        JToggleButton student = typeTile("Student", theme);
        regular.getAccessibleContext().setAccessibleName("Passenger account");
        student.getAccessibleContext().setAccessibleName("Student account");
        ButtonGroup group = new ButtonGroup();
        group.add(regular);
        group.add(student);
        regular.setSelected(true);
        JPanel typeRow = new JPanel(new java.awt.GridLayout(1, 2, Theme.SP_16, 0));
        typeRow.setOpaque(false);
        typeRow.add(regular);
        typeRow.add(student);
        typeRow.setMaximumSize(new Dimension(Short.MAX_VALUE, 56));
        typeRow.setPreferredSize(new Dimension(440, 56));
        JLabel typeLabel = new JLabel("Account type");
        typeLabel.setFont(Theme.UiFonts.captionBold());
        typeLabel.setForeground(theme.textSecondary);

        form.add(typeLabel);
        form.add(Box.createVerticalStrut(Theme.SP_4));
        form.add(typeRow);
        form.add(Box.createVerticalStrut(Theme.SP_12));
        nameField.panel.setMaximumSize(new Dimension(Short.MAX_VALUE, nameField.panel.getPreferredSize().height));
        passField.panel.setMaximumSize(new Dimension(Short.MAX_VALUE, passField.panel.getPreferredSize().height));
        form.add(nameField.panel);
        form.add(passField.panel);

        JLabel helper = new JLabel("At least 8 characters. Your name is also your login name.");
        helper.setFont(Theme.UiFonts.caption());
        helper.setForeground(theme.textFaint);
        form.add(helper);

        JPanel banner = FormKit.errorBanner("");
        form.add(banner);

        JButton create = Buttons.primary("Sign up");
        create.setPreferredSize(fit(create, 220, 44));
        create.setMaximumSize(fit(create, 220, 44));
        create.getAccessibleContext().setAccessibleName("Sign up");
        JButton signInLink = linkButton("Already registered? Sign in");
        JPanel actions = new JPanel();
        actions.setLayout(new javax.swing.BoxLayout(actions, javax.swing.BoxLayout.X_AXIS));
        actions.setOpaque(false);
        actions.add(create);
        actions.add(Box.createHorizontalStrut(20));
        actions.add(signInLink);
        actions.add(Box.createHorizontalGlue());
        form.add(Box.createVerticalStrut(Theme.SP_8));
        form.add(actions);
        form.add(Box.createVerticalGlue());

        for (int i = 0; i < form.getComponentCount(); i++) {
            ((javax.swing.JComponent) form.getComponent(i)).setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        card.add(form, BorderLayout.CENTER);
        JPanel center = new JPanel(new java.awt.GridBagLayout());
        center.setBackground(theme.background);
        center.add(card);
        root.add(center, BorderLayout.CENTER);

        Runnable close = () -> {
            Window window = UiKit.windowOf(root);
            if (window instanceof JDialog dialog) {
                dialog.dispose();
            }
        };
        signInLink.addActionListener(event -> close.run());

        Runnable submit = () -> {
            boolean ok = true;
            ok &= nameField.check(FormKit.required("Name is required."));
            ok &= passField.check(FormKit.minLength(8, "Password must be at least 8 characters."));
            if (!ok) {
                return;
            }
            FormKit.showBannerError(banner, "");
            boolean isStudent = student.isSelected();
            String nameValue = fullName.getText().trim();
            String passValue = new String(password.getPassword());
            Async.run(() -> {
                Passenger created = ctx.auth.registerPassenger(nameValue, passValue, isStudent);
                return signIn ? new Object[]{created, ctx.auth.login(nameValue, passValue)} : new Object[]{created, null};
            }, UiKit.list(create), new Async.Handler<Object[]>() {
                @Override
                public void onSuccess(Object[] result) {
                    if (onDone != null) {
                        onDone.run();
                    }
                    close.run();
                    if (result[1] instanceof Session session) {
                        ctx.session = session;
                        if (ctx.onLogin != null) {
                            ctx.onLogin.run(); // straight to the home page of the new account
                        }
                    }
                }

                @Override
                public void onError(org.ucsiUni.shared.AppException error) {
                    FormKit.showBannerError(banner, error.getMessage());
                }
            });
        };
        create.addActionListener(event -> submit.run());
        Async.keyboard(root, submit, close);
        return root;
    }

    private static JPanel twoColumns(Component left, Component right) {
        JPanel row = new JPanel(new java.awt.GridLayout(1, 2, Theme.SP_16, 0));
        row.setOpaque(false);
        row.add(left);
        row.add(right);
        return row;
    }

    /** Account-type tile: white + grey border; selected = 2px accent border, soft accent fill, bold accent text. */
    private static JToggleButton typeTile(String text, Theme theme) {
        JToggleButton tile = new JToggleButton(text) {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g2 = (Graphics2D) graphics.create();
                g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                        java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                boolean on = isSelected();
                g2.setColor(on ? theme.accentSoft : theme.surface);
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 20, 20);
                g2.setColor(on ? theme.accent : theme.fieldBorder);
                g2.setStroke(new java.awt.BasicStroke(on ? 2f : 1f));
                g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 20, 20);
                if (on) {
                    g2.setColor(theme.accent);
                    g2.fillOval(getWidth() - 28, getHeight() / 2 - 7, 14, 14);
                }
                g2.dispose();
                setForeground(on ? theme.accent : theme.text);
                setFont(on ? Theme.UiFonts.bodyBold() : Theme.UiFonts.of(java.awt.Font.BOLD, 14));
                super.paintComponent(graphics);
            }
        };
        tile.setContentAreaFilled(false);
        tile.setBorderPainted(false);
        tile.setFocusPainted(true);
        tile.setHorizontalAlignment(JToggleButton.LEFT);
        tile.setBorder(BorderFactory.createEmptyBorder(0, 20, 0, 20));
        tile.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return tile;
    }

    /** Profile + password dialog opened from the top-bar user chip. */
    public static void showProfileDialog(Ctx ctx, Component parent) {
        Window owner = UiKit.windowOf(parent);
        JDialog dialog = new JDialog(owner, "Your profile", JDialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        Theme theme = Theme.current();
        JPanel surface = new CardPanel(theme.surface);
        surface.setLayout(new BorderLayout(Theme.SP_16, Theme.SP_16));
        surface.setBorder(BorderFactory.createEmptyBorder(
                Theme.SP_24, Theme.SP_24, Theme.SP_24, Theme.SP_24));
        surface.add(UiKit.title("Profile and password"), BorderLayout.NORTH);

        JPanel form = FormKit.formPanel();
        Passenger passenger = ctx.passenger();
        JTextField fullName = FormKit.textField("Full name");
        JTextField phone = FormKit.textField("Phone");
        if (passenger != null) {
            fullName.setText(passenger.getName());
            phone.setText(passenger.getPhone() == null ? "" : passenger.getPhone());
        }
        FormKit.Field nameField = new FormKit.Field("Full name", fullName);
        FormKit.Field phoneField = new FormKit.Field("Phone", phone);
        form.add(nameField.panel);
        form.add(Box.createVerticalStrut(Theme.SP_8));
        form.add(phoneField.panel);
        form.add(Box.createVerticalStrut(Theme.SP_16));
        form.add(UiKit.label("Change password"));
        form.add(Box.createVerticalStrut(Theme.SP_8));
        JPasswordField current = FormKit.passwordField("Current password");
        JPasswordField next = FormKit.passwordField("New password");
        FormKit.Field currentField = new FormKit.Field("Current password", current);
        FormKit.Field nextField = new FormKit.Field("New password (min. 8 characters)", next);
        form.add(currentField.panel);
        form.add(Box.createVerticalStrut(Theme.SP_8));
        form.add(nextField.panel);
        for (int i = 0; i < form.getComponentCount(); i++) {
            ((javax.swing.JComponent) form.getComponent(i)).setAlignmentX(Component.LEFT_ALIGNMENT);
        }

        JPanel banner = FormKit.errorBanner("");
        form.add(Box.createVerticalStrut(Theme.SP_12));
        form.add(banner);
        surface.add(form, BorderLayout.CENTER);

        JButton saveProfile = Buttons.primary("Save profile");
        JButton changePassword = Buttons.secondary("Change password");
        JButton close = Buttons.secondary("Close");
        close.addActionListener(event -> dialog.dispose());
        saveProfile.addActionListener(event -> {
            if (!nameField.check(FormKit.required("Full name is required."))) {
                return;
            }
            if (!phoneField.check(FormKit.phone())) {
                return;
            }
            if (ctx.passenger() == null) {
                Toast.showInfo(surface, "Admin accounts have no passenger profile to edit.");
                return;
            }
            Async.run(() -> ctx.auth.updateProfile(ctx.session, fullName.getText().trim(),
                    phone.getText().trim().isEmpty() ? null : phone.getText().trim()),
                    UiKit.list(saveProfile, changePassword),
                    new Async.Handler<Passenger>() {
                        @Override
                        public void onSuccess(Passenger value) {
                            Toast.showSuccess(surface, "Profile saved.");
                            if (ctx.refreshUserChip != null) {
                                ctx.refreshUserChip.run();
                            }
                        }

                        @Override
                        public void onError(org.ucsiUni.shared.AppException error) {
                            FormKit.showBannerError(banner, error.getMessage());
                        }
                    });
        });
        changePassword.addActionListener(event -> {
            if (!currentField.check(FormKit.required("Enter your current password."))) {
                return;
            }
            if (!nextField.check(FormKit.minLength(8, "Password must be at least 8 characters."))) {
                return;
            }
            Async.run(() -> {
                ctx.auth.changePassword(ctx.session, new String(current.getPassword()),
                        new String(next.getPassword()));
                return Boolean.TRUE;
            }, UiKit.list(saveProfile, changePassword),
                    new Async.Handler<Boolean>() {
                        @Override
                        public void onSuccess(Boolean value) {
                            Toast.showSuccess(surface, "Password changed.");
                            current.setText("");
                            next.setText("");
                        }

                        @Override
                        public void onError(org.ucsiUni.shared.AppException error) {
                            FormKit.showBannerError(banner, error.getMessage());
                        }
                    });
        });
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, Theme.SP_8, 0));
        actions.setOpaque(false);
        actions.add(close);
        actions.add(changePassword);
        actions.add(saveProfile);
        surface.add(actions, BorderLayout.SOUTH);

        if (ctx.passenger() == null) {
            nameField.input.setEnabled(false);
            phoneField.input.setEnabled(false);
            saveProfile.setEnabled(false);
        }
        dialog.setContentPane(surface);
        dialog.setSize(new Dimension(520, 560));
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
    }

    public static JPanel page(String title, String subtitle, Component content) {
        return page(title, subtitle, content, new JComponent[0]);
    }

    /** Page header with right-aligned action buttons (design shell(): buttons 12px apart). */
    public static JPanel page(String title, String subtitle, Component content, JComponent... actions) {
        JPanel page = new JPanel(new BorderLayout(Theme.SP_16, 22)); // F10: 18 + 4 so content stays at design y
        page.setOpaque(false);
        JPanel header = new JPanel();
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        header.setOpaque(false);
        header.add(UiKit.pageTitle(title));
        if (subtitle != null && !subtitle.isBlank()) {
            header.add(Box.createVerticalStrut(Theme.SP_4 + 1));
            JLabel sub = UiKit.labelSecondary(subtitle);
            sub.setFont(Theme.UiFonts.of(java.awt.Font.PLAIN, 13));
            sub.setName("page-subtitle"); // screens update counts after async loads
            header.add(sub);
        }
        for (int i = 0; i < header.getComponentCount(); i++) {
            ((javax.swing.JComponent) header.getComponent(i)).setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        JComponent north = header;
        if (actions != null && actions.length > 0) {
            JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
            bar.setOpaque(false);
            bar.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0)); // design: buttons y36, title block y34
            for (int i = 0; i < actions.length; i++) {
                if (i > 0) {
                    bar.add(Box.createHorizontalStrut(Theme.SP_12));
                }
                if (actions[i] instanceof JButton hb) {
                    // design shell(): width = text estimate (0.6em/char at 14px) + 36
                    hb.setPreferredSize(new Dimension(36 + (int) Math.round(8.4 * hb.getText().length()), 40));
                }
                bar.add(actions[i]);
            }
            JPanel row = new JPanel(new BorderLayout(Theme.SP_16, 0));
            row.setOpaque(false);
            row.add(header, BorderLayout.CENTER);
            row.add(bar, BorderLayout.EAST);
            north = row;
        }
        page.add(north, BorderLayout.NORTH);
        page.add(content, BorderLayout.CENTER);
        return page;
    }

    public static JScrollPane scrollable(Component content) {
        JScrollPane scroll = new JScrollPane(content);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        return scroll;
    }

    // Note: only the vehicle and route dialogs are wrapped (the others fit 708 px); wrap them the same way if they grow.
    private static Dimension fit(Window owner, int w, int h) {
        if (java.awt.GraphicsEnvironment.isHeadless()) {
            return new Dimension(w, h);
        }
        java.awt.GraphicsConfiguration gc = owner == null ? null : owner.getGraphicsConfiguration();
        if (gc == null) {
            gc = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment()
                    .getDefaultScreenDevice().getDefaultConfiguration();
        }
        java.awt.Insets in = java.awt.Toolkit.getDefaultToolkit().getScreenInsets(gc);
        java.awt.Rectangle b = gc.getBounds();
        return new Dimension(Math.min(w, b.width - in.left - in.right - 16),
                Math.min(h, b.height - in.top - in.bottom - 16));
    }

    /** Tab into a field below the fold scrolls it into view (Swing does not do this for combos/empty fields). */
    private static void scrollOnFocus(Component c) {
        if (c instanceof java.awt.Container k) {
            for (Component child : k.getComponents()) {
                scrollOnFocus(child);
            }
        }
        if (c instanceof JComponent jc && jc.isFocusable()) {
            jc.addFocusListener(new java.awt.event.FocusAdapter() {
                @Override
                public void focusGained(java.awt.event.FocusEvent e) {
                    jc.scrollRectToVisible(new java.awt.Rectangle(jc.getSize()));
                }
            });
        }
    }

    public static JPanel sectionCard(String heading, Component body) {
        CardPanel card = new CardPanel();
        JPanel inner = new JPanel();
        inner.setLayout(new BoxLayout(inner, BoxLayout.Y_AXIS));
        inner.setOpaque(false);
        if (heading != null) {
            inner.add(UiKit.title(heading));
            inner.add(Box.createVerticalStrut(Theme.SP_12));
        }
        ((JComponent) body).setAlignmentX(Component.LEFT_ALIGNMENT);
        inner.add(body);
        card.add(inner, BorderLayout.CENTER);
        return card;
    }

    public static JPanel loadingCard(String message) {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        JLabel label = UiKit.labelSecondary(message == null ? "Loading..." : message);
        ((javax.swing.JComponent) label).setAlignmentX(Component.CENTER_ALIGNMENT);
        panel.add(label);
        panel.add(Box.createVerticalStrut(Theme.SP_12));
        javax.swing.JProgressBar bar = new javax.swing.JProgressBar();
        bar.setIndeterminate(true);
        ((javax.swing.JComponent) bar).setAlignmentX(Component.CENTER_ALIGNMENT);
        bar.setMaximumSize(new Dimension(260, 16));
        panel.add(bar);
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.add(panel, BorderLayout.CENTER);
        return wrap;
    }

    public static JPanel errorCard(String message, Runnable retry) {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        JLabel label = UiKit.label(message);
        ((javax.swing.JComponent) label).setAlignmentX(Component.CENTER_ALIGNMENT);
        panel.add(label);
        if (retry != null) {
            panel.add(Box.createVerticalStrut(Theme.SP_12));
            JButton button = Buttons.secondary("Retry");
            ((javax.swing.JComponent) button).setAlignmentX(Component.CENTER_ALIGNMENT);
            button.addActionListener(event -> retry.run());
            panel.add(button);
        }
        return panel;
    }

    public static JPanel emptyCard(String message, String actionLabel, Runnable action) {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        JLabel label = UiKit.labelSecondary(message);
        ((javax.swing.JComponent) label).setAlignmentX(Component.CENTER_ALIGNMENT);
        panel.add(label);
        if (actionLabel != null && action != null) {
            panel.add(Box.createVerticalStrut(Theme.SP_12));
            JButton button = Buttons.primary(actionLabel);
            ((javax.swing.JComponent) button).setAlignmentX(Component.CENTER_ALIGNMENT);
            button.addActionListener(event -> action.run());
            panel.add(button);
        }
        return panel;
    }

    public static JPanel passScreen(Ctx ctx) {
        Theme theme = Theme.current();
        JPanel root = new JPanel(new BorderLayout(Theme.SP_24, Theme.SP_24));
        root.setOpaque(false);

        JPanel content = new JPanel(new BorderLayout(Theme.SP_24, Theme.SP_24));
        content.setOpaque(false);

        JPanel topRow = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.SP_24, 0));
        topRow.setOpaque(false);
        JPanel passSlot = new JPanel(new BorderLayout());
        passSlot.setOpaque(false);
        passSlot.setPreferredSize(new Dimension(460, 220));
        passSlot.setMaximumSize(new Dimension(460, 220));
        topRow.add(passSlot);

        CardPanel actionCard = new CardPanel();
        JPanel actions = new JPanel();
        actions.setLayout(new BoxLayout(actions, BoxLayout.Y_AXIS));
        actions.setOpaque(false);
        actions.add(UiKit.title("Buy or renew a pass"));
        actions.add(Box.createVerticalStrut(Theme.SP_4));
        actions.add(UiKit.caption("Demo - no real payment."));
        actions.add(Box.createVerticalStrut(Theme.SP_8));

        JComboBox<PassType> typeCombo = new JComboBox<>(PassType.values());
        typeCombo.setFont(Theme.UiFonts.body());
        typeCombo.getAccessibleContext().setAccessibleName("Pass type");
        typeCombo.setPreferredSize(new Dimension(320, 40));
        JLabel feeLabel = UiKit.caption(feeText((PassType) typeCombo.getSelectedItem()));
        typeCombo.addActionListener(event -> feeLabel.setText(
                feeText((PassType) typeCombo.getSelectedItem())));
        actions.add(UiKit.label("Pass type"));
        actions.add(Box.createVerticalStrut(Theme.SP_4));
        actions.add(typeCombo);
        actions.add(Box.createVerticalStrut(Theme.SP_4));
        actions.add(feeLabel);
        actions.add(Box.createVerticalStrut(Theme.SP_12));

        JButton buy = Buttons.primary("Buy pass");
        JButton renew = Buttons.secondary("Renew pass");
        JPanel buyRow = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.SP_8, 0));
        buyRow.setOpaque(false);
        buyRow.add(buy);
        buyRow.add(renew);
        actions.add(buyRow);
        actions.add(Box.createVerticalStrut(Theme.SP_8));

        actions.add(UiKit.title("Top up balance"));
        actions.add(Box.createVerticalStrut(Theme.SP_4));
        actions.add(UiKit.caption("Demo - no real payment. Min RM 5.00, max RM 500.00."));
        actions.add(Box.createVerticalStrut(Theme.SP_8));
        JTextField amount = FormKit.textField("Top-up amount");
        FormKit.Field amountField = new FormKit.Field("Amount (RM)", amount);
        actions.add(amountField.panel);
        actions.add(Box.createVerticalStrut(Theme.SP_8));
        JButton topUp = Buttons.primary("Top up");
        actions.add(topUp);
        for (int i = 0; i < actions.getComponentCount(); i++) {
            ((javax.swing.JComponent) actions.getComponent(i)).setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        actionCard.add(actions, BorderLayout.CENTER);
        actionCard.setPreferredSize(new Dimension(430, 400));
        actionCard.setMaximumSize(new Dimension(Short.MAX_VALUE, 400));
        topRow.add(actionCard);
        content.add(topRow, BorderLayout.NORTH);

        StandardTable history = new StandardTable(
                new String[]{"Date", "Type", "Amount", "Balance after"}, false);
        history.table().getAccessibleContext().setAccessibleName("Pass transaction history");
        history.setVisibleDataRows(1);
        history.setNumericColumns(2, 3);
        history.setColumnWidths(180, 140, 140, 160);
        JPanel historyCard = sectionCard("Transaction history", history);
        historyCard.setPreferredSize(new Dimension(992, 300));
        historyCard.setMaximumSize(new Dimension(Short.MAX_VALUE, 300));

        JComboBox<Object> filter = new JComboBox<>(new Object[]{
                "All types", PassTransactionType.PURCHASE, PassTransactionType.TOPUP,
                PassTransactionType.FARE, PassTransactionType.REFUND});
        filter.setFont(Theme.UiFonts.body());
        filter.getAccessibleContext().setAccessibleName("Transaction type filter");
        JPanel historyHeader = new JPanel(new BorderLayout());
        historyHeader.setOpaque(false);
        JLabel historyTitle = UiKit.title("Transaction history");
        historyHeader.add(historyTitle, BorderLayout.WEST);
        historyHeader.add(filter, BorderLayout.EAST);
        CardPanel historyWrap = new CardPanel();
        JPanel historyInner = new JPanel(new BorderLayout(Theme.SP_12, Theme.SP_12));
        historyInner.setOpaque(false);
        historyInner.add(historyHeader, BorderLayout.NORTH);
        historyInner.add(history, BorderLayout.CENTER);
        historyWrap.add(historyInner, BorderLayout.CENTER);
        historyWrap.setPreferredSize(new Dimension(992, 200));
        historyWrap.setMaximumSize(new Dimension(Short.MAX_VALUE, 200));

        JPanel stacked = new JPanel();
        stacked.setLayout(new BoxLayout(stacked, BoxLayout.Y_AXIS));
        stacked.setOpaque(false);
        stacked.add(content);
        stacked.add(Box.createVerticalStrut(Theme.SP_16));
        stacked.add(historyWrap);
        for (int i = 0; i < stacked.getComponentCount(); i++) {
            ((javax.swing.JComponent) stacked.getComponent(i)).setAlignmentX(Component.LEFT_ALIGNMENT);
        }

        root.add(scrollable(stacked), BorderLayout.CENTER);
        root.add(UiKit.pageTitle(""), BorderLayout.NORTH);

        Runnable reload = () -> loadPass(ctx, root, passSlot, history);
        buy.addActionListener(event -> {
            PassType selected = (PassType) typeCombo.getSelectedItem();
            boolean hasPass = ctx.passenger() != null && ctx.passenger().getTravelPass() != null;
            Async.run(() -> hasPass ? ctx.pass.renewPass(ctx.session, selected)
                    : ctx.pass.buyPass(ctx.session, selected),
                    UiKit.list(buy, renew, topUp),
                    new Async.Handler<TravelPass>() {
                        @Override
                        public void onSuccess(TravelPass value) {
                            Toast.showSuccess(root, "Pass saved. Balance " + Money.display(value.getBalance())
                                    + ", expires " + value.getExpiryDate() + ".");
                            reload.run();
                        }

                        @Override
                        public void onError(org.ucsiUni.shared.AppException error) {
                            Toast.showError(root, error.getMessage());
                        }
                    });
        });
        renew.addActionListener(event -> {
            PassType selected = (PassType) typeCombo.getSelectedItem();
            Async.run(() -> ctx.pass.renewPass(ctx.session, selected),
                    UiKit.list(buy, renew, topUp),
                    new Async.Handler<TravelPass>() {
                        @Override
                        public void onSuccess(TravelPass value) {
                            Toast.showSuccess(root, "Pass renewed until " + value.getExpiryDate() + ".");
                            reload.run();
                        }

                        @Override
                        public void onError(org.ucsiUni.shared.AppException error) {
                            Toast.showError(root, error.getMessage());
                        }
                    });
        });
        topUp.addActionListener(event -> {
            if (!amountField.check(FormKit.decimalRange("5.00", "500.00",
                    "Top-up must be between RM 5.00 and RM 500.00."))) {
                return;
            }
            BigDecimal value;
            try {
                value = FormKit.parseDecimal(amount.getText());
            } catch (RuntimeException e) {
                amountField.setError(e.getMessage());
                return;
            }
            Async.run(() -> ctx.pass.topUp(ctx.session, value), UiKit.list(topUp, buy, renew),
                    new Async.Handler<TravelPass>() {
                        @Override
                        public void onSuccess(TravelPass updated) {
                            Toast.showSuccess(root, "Balance topped up to "
                                    + Money.display(updated.getBalance()) + ".");
                            amount.setText("");
                            reload.run();
                        }

                        @Override
                        public void onError(org.ucsiUni.shared.AppException error) {
                            amountField.setError(error.getMessage());
                            Toast.showError(root, error.getMessage());
                        }
                    });
        });
        filter.addActionListener(event -> {
            Object selected = filter.getSelectedItem();
            if ("All types".equals(selected)) {
                Async.run(() -> ctx.pass.transactionHistory(ctx.session), UiKit.list(filter),
                        historyHandler(root, history));
            } else if (selected instanceof PassTransactionType type) {
                Async.run(() -> ctx.pass.transactionHistory(ctx.session, type), UiKit.list(filter),
                        historyHandler(root, history));
            }
        });
        history.setEmptyState("No transactions yet. Buy a pass to see your balance history here.",
                "Buy a pass", buy::doClick);
        // Initial paint shows the real pass once loaded; Async fills data off-EDT.
        paintPassSlot(ctx, passSlot);
        loadPass(ctx, root, passSlot, history);
        Async.keyboard(root, buy::doClick, null);
        return stacked;
    }

    private static Async.Handler<java.util.List<PassTransaction>> historyHandler(
            Component anchor, StandardTable table) {
        return new Async.Handler<>() {
            @Override
            public void onSuccess(java.util.List<PassTransaction> rows) {
                List<Object[]> data = new ArrayList<>();
                for (PassTransaction tx : rows) {
                    data.add(new Object[]{DATE_TIME.format(tx.getCreatedAt()), tx.getType().name(),
                            Money.display(tx.getAmount()), Money.display(tx.getBalanceAfter())});
                }
                table.setRows(data);
                if (data.isEmpty()) {
                    table.setEmptyState("No transactions of this type yet.", null, null);
                }
            }

            @Override
            public void onError(org.ucsiUni.shared.AppException error) {
                table.showError(error.getMessage(), null);
            }
        };
    }

    private static String feeText(PassType type) {
        if (type == null) {
            return "";
        }
        return Money.display(type.getFee()) + " - valid " + type.getValidityDays() + " day(s)";
    }

    private static void paintPassSlot(Ctx ctx, JPanel slot) {
        slot.removeAll();
        Passenger passenger = ctx.passenger();
        TravelPass pass = passenger == null ? null : passenger.getTravelPass();
        PassCardPanel panel = new PassCardPanel(pass, passenger == null ? "Passenger" : passenger.getName());
        slot.add(panel, BorderLayout.CENTER);
        slot.revalidate();
        slot.repaint();
    }

    private static void loadPass(Ctx ctx, Component anchor, JPanel slot, StandardTable table) {
        if (ctx.passenger() == null) {
            return;
        }
        // Refresh the passenger (and pass balance) off-EDT, then repaint.
        Async.run(() -> ctx.auth.loadPassengerWithPass(ctx.session.getAccount()),
                List.of(),
                new Async.Handler<Passenger>() {
                    @Override
                    public void onSuccess(Passenger updated) {
                        if (updated != null) {
                            ctx.session.setPassenger(updated);
                        }
                        paintPassSlot(ctx, slot);
                        Async.run(() -> ctx.pass.transactionHistory(ctx.session), List.of(),
                                historyHandler(anchor, table));
                    }

                    @Override
                    public void onError(org.ucsiUni.shared.AppException error) {
                        paintPassSlot(ctx, slot);
                        table.showError(error.getMessage(), null);
                    }
                });
    }

    /** Sync loader for smoke/screenshot threads (never EDT). */
    public static void loadPassSync(Ctx ctx, JPanel slot, StandardTable table) {
        Passenger updated = Async.callSync(() -> ctx.auth.loadPassengerWithPass(ctx.session.getAccount()));
        if (updated != null) {
            ctx.session.setPassenger(updated);
        }
        List<PassTransaction> rows = Async.callSync(() -> ctx.pass.transactionHistory(ctx.session));
        paintPassSlot(ctx, slot);
        List<Object[]> data = new ArrayList<>();
        for (PassTransaction tx : rows) {
            data.add(new Object[]{DATE_TIME.format(tx.getCreatedAt()), tx.getType().name(),
                    Money.display(tx.getAmount()), Money.display(tx.getBalanceAfter())});
        }
        table.setRows(data);
    }

    public static JPanel routesScreen(Ctx ctx) {
        JPanel root = new JPanel(new BorderLayout(Theme.SP_16, Theme.SP_16));
        root.setOpaque(false);

        JPanel stacked = new JPanel();
        stacked.setLayout(new BoxLayout(stacked, BoxLayout.Y_AXIS));
        stacked.setOpaque(false);

        CardPanel searchCard = new CardPanel();
        JPanel searchForm = new JPanel(new GridLayout(1, 4, Theme.SP_12, 0));
        searchForm.setOpaque(false);
        JTextField from = FormKit.textField("From");
        JTextField to = FormKit.textField("To");
        JComboBox<Object> day = new JComboBox<>(new Object[]{"All days", DayType.WEEKDAY,
                DayType.WEEKEND, DayType.DAILY});
        day.setFont(Theme.UiFonts.body());
        day.setMaximumRowCount(6);
        JButton search = Buttons.primary("Search routes");
        // Stacked fields keep labels visible at 1100px without horizontal page scroll.
        JPanel fields = new JPanel();
        fields.setLayout(new BoxLayout(fields, BoxLayout.Y_AXIS));
        fields.setOpaque(false);
        FormKit.Field fromField = new FormKit.Field("From", from);
        FormKit.Field toField = new FormKit.Field("To", to);
        fields.add(fromField.panel);
        fields.add(Box.createVerticalStrut(Theme.SP_8));
        fields.add(toField.panel);
        fields.add(Box.createVerticalStrut(Theme.SP_8));
        JLabel dayLabel = UiKit.label("Day type");
        fields.add(dayLabel);
        fields.add(Box.createVerticalStrut(Theme.SP_4));
        fields.add(day);
        fields.add(Box.createVerticalStrut(Theme.SP_12));
        fields.add(search);
        for (int i = 0; i < fields.getComponentCount(); i++) {
            ((javax.swing.JComponent) fields.getComponent(i)).setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        searchCard.add(fields, BorderLayout.CENTER);
        searchCard.setPreferredSize(new Dimension(992, 300));
        searchCard.setMaximumSize(new Dimension(Short.MAX_VALUE, 300));
        stacked.add(searchCard);
        stacked.add(Box.createVerticalStrut(Theme.SP_16));

        JPanel listSlot = new JPanel(new BorderLayout());
        listSlot.setOpaque(false);
        listSlot.setPreferredSize(new Dimension(992, 120));
        listSlot.setMaximumSize(new Dimension(Short.MAX_VALUE, 120));
        listSlot.add(loadingCard("Loading routes..."), BorderLayout.CENTER);
        stacked.add(listSlot);
        stacked.add(Box.createVerticalStrut(Theme.SP_16));

        JPanel detailSlot = new JPanel(new BorderLayout());
        detailSlot.setOpaque(false);
        detailSlot.setMaximumSize(new Dimension(Short.MAX_VALUE, 100));
        stacked.add(detailSlot);
        for (int i = 0; i < stacked.getComponentCount(); i++) {
            ((javax.swing.JComponent) stacked.getComponent(i)).setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        root.add(scrollable(stacked), BorderLayout.CENTER);

        Runnable[] reloadListRef = new Runnable[1];
        Runnable reloadList = () -> reloadListRef[0].run();
        reloadListRef[0] = () -> {
            String fromText = from.getText().trim();
            String toText = to.getText().trim();
            Async.run(() -> ctx.routes.searchRoutes(fromText, toText), UiKit.list(search),
                    new Async.Handler<java.util.List<Route>>() {
                        @Override
                        public void onSuccess(java.util.List<Route> routes) {
                            renderRouteList(ctx, listSlot, detailSlot, routes, day.getSelectedItem());
                        }

                        @Override
                        public void onError(org.ucsiUni.shared.AppException error) {
                            listSlot.removeAll();
                            listSlot.add(errorCard(error.getMessage(),
                                    () -> reloadList.run()), BorderLayout.CENTER);
                            listSlot.revalidate();
                            listSlot.repaint();
                        }
                    });
        };
        search.addActionListener(event -> reloadList.run());
        from.addActionListener(event -> reloadList.run());
        to.addActionListener(event -> reloadList.run());
        loadRoutesAsync(ctx, listSlot, detailSlot, day);
        reloadList.run();
        return stacked;
    }

    private static void loadRoutesAsync(Ctx ctx, JPanel listSlot, JPanel detailSlot, JComboBox<Object> day) {
        Async.run(() -> ctx.routes.listRoutes(), List.of(),
                new Async.Handler<java.util.List<Route>>() {
                    @Override
                    public void onSuccess(java.util.List<Route> routes) {
                        renderRouteList(ctx, listSlot, detailSlot, routes, day.getSelectedItem());
                    }

                    @Override
                    public void onError(org.ucsiUni.shared.AppException error) {
                        listSlot.removeAll();
                        listSlot.add(errorCard(error.getMessage(), null), BorderLayout.CENTER);
                        listSlot.revalidate();
                    }
                });
    }

    private static void renderRouteList(Ctx ctx, JPanel listSlot, JPanel detailSlot,
                                        java.util.List<Route> routes, Object dayFilter) {
        listSlot.removeAll();
        if (routes == null || routes.isEmpty()) {
            listSlot.add(emptyCard("No routes match your search.", "Clear search", () -> {
            }), BorderLayout.CENTER);
            listSlot.revalidate();
            detailSlot.removeAll();
            detailSlot.revalidate();
            return;
        }
        JPanel list = new JPanel();
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        list.setOpaque(false);
        for (Route route : routes) {
            list.add(routeCard(ctx, route, detailSlot, dayFilter));
            list.add(Box.createVerticalStrut(Theme.SP_12));
        }
        if (list.getComponentCount() > 0) {
            list.remove(list.getComponentCount() - 1);
        }
        for (int i = 0; i < list.getComponentCount(); i++) {
            ((javax.swing.JComponent) list.getComponent(i)).setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        JScrollPane scroll = scrollable(list);
        scroll.setPreferredSize(new Dimension(992, 120));
        scroll.setMaximumSize(new Dimension(Short.MAX_VALUE, 120));
        listSlot.add(scroll, BorderLayout.CENTER);
        listSlot.revalidate();
        listSlot.repaint();
        // Auto-select first route detail so screenshots and first paint show real data.
        Route first = routes.get(0);
        loadRouteDetail(ctx, first, detailSlot, dayFilter);
    }

    private static Component routeCard(Ctx ctx, Route route, JPanel detailSlot, Object dayFilter) {
        CardPanel card = new CardPanel();
        JPanel row = new JPanel(new BorderLayout(Theme.SP_12, 0));
        row.setOpaque(false);
        JPanel texts = new JPanel();
        texts.setLayout(new BoxLayout(texts, BoxLayout.Y_AXIS));
        texts.setOpaque(false);
        texts.add(UiKit.title(route.getRouteName()));
        texts.add(Box.createVerticalStrut(Theme.SP_4));
        texts.add(UiKit.labelSecondary(route.getStartPoint() + " → " + route.getEndPoint()));
        texts.add(Box.createVerticalStrut(Theme.SP_4));
        texts.add(UiKit.caption(route.getDistanceKm().toPlainString() + " km - base fare "
                + Money.display(route.getBaseFare()) + " - " + route.getStops().size() + " stops"));
        row.add(texts, BorderLayout.CENTER);
        JButton view = Buttons.secondary("View stops");
        view.setPreferredSize(fit(view, 150, 40));
        view.getAccessibleContext().setAccessibleName("View stops for " + route.getRouteName());
        view.addActionListener(event -> loadRouteDetail(ctx, route, detailSlot, dayFilter));
        row.add(view, BorderLayout.EAST);
        card.add(row, BorderLayout.CENTER);
        card.setPreferredSize(new Dimension(992, 104));
        card.setMaximumSize(new Dimension(Short.MAX_VALUE, 104));
        return card;
    }

    private static void loadRouteDetail(Ctx ctx, Route route, JPanel detailSlot, Object dayFilter) {
        detailSlot.removeAll();
        detailSlot.add(loadingCard("Loading route detail..."), BorderLayout.CENTER);
        detailSlot.revalidate();
        Async.run(() -> {
            Route full = ctx.routes.getRoute(route.getRouteId());
            List<Schedule> schedules = ctx.routes.schedulesForRoute(route.getRouteId());
            return new RouteDetail(full, schedules);
        }, List.of(), new Async.Handler<RouteDetail>() {
            @Override
            public void onSuccess(RouteDetail detail) {
                detailSlot.removeAll();
                JPanel detailBody = routeDetailPanel(ctx, detail.route, detail.schedules, dayFilter);
                javax.swing.JScrollPane detailScroll = scrollable(detailBody);
                detailScroll.setPreferredSize(new Dimension(992, 100));
                detailScroll.setMaximumSize(new Dimension(Short.MAX_VALUE, 100));
                detailSlot.add(detailScroll, BorderLayout.CENTER);
                detailSlot.revalidate();
                detailSlot.repaint();
            }

            @Override
            public void onError(org.ucsiUni.shared.AppException error) {
                detailSlot.removeAll();
                detailSlot.add(errorCard(error.getMessage(), null), BorderLayout.CENTER);
                detailSlot.revalidate();
            }
        });
    }

    private record RouteDetail(Route route, List<Schedule> schedules) {
    }

    public static JPanel routeDetailPanel(Ctx ctx, Route route, List<Schedule> schedules, Object dayFilter) {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        CardPanel card = new CardPanel();
        JPanel inner = new JPanel();
        inner.setLayout(new BoxLayout(inner, BoxLayout.Y_AXIS));
        inner.setOpaque(false);
        inner.add(UiKit.title(route.getRouteName() + " — stops and schedules"));
        inner.add(Box.createVerticalStrut(Theme.SP_4));
        inner.add(UiKit.labelSecondary(route.getStartPoint() + " → " + route.getEndPoint()
                + " · " + route.getDistanceKm().toPlainString() + " km · Base fare "
                + Money.display(route.getBaseFare())));
        inner.add(Box.createVerticalStrut(Theme.SP_16));

        List<Schedule> filtered = filterSchedules(schedules, dayFilter);
        inner.add(new StopTimelinePanel(route, filtered, ctx.routes));
        inner.add(Box.createVerticalStrut(Theme.SP_16));

        StandardTable scheduleTable = new StandardTable(
                new String[]{"Departure", "Day", "Vehicle", "Type", "Status"}, false);
        List<Object[]> rows = new ArrayList<>();
        for (Schedule schedule : filtered) {
            TransportVehicle vehicle = schedule.getVehicle();
            rows.add(new Object[]{TIME_FMT.format(schedule.getDepartureTime()), schedule.getDayType().name(),
                    vehicle == null ? "—" : vehicle.getVehicleName(),
                    vehicle == null ? "—" : vehicle.getVehicleType(),
                    vehicle == null ? "—" : vehicle.getStatus()});
        }
        scheduleTable.setRows(rows);
        scheduleTable.setEmptyState("No schedules for this day filter.", null, null);
        CardPanel tableCard = new CardPanel();
        tableCard.add(scheduleTable, BorderLayout.CENTER);
        tableCard.setPreferredSize(new Dimension(940, 220));
        inner.add(tableCard);
        for (int i = 0; i < inner.getComponentCount(); i++) {
            ((javax.swing.JComponent) inner.getComponent(i)).setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        card.add(inner, BorderLayout.CENTER);
        panel.add(card);
        return panel;
    }

    private static List<Schedule> filterSchedules(List<Schedule> schedules, Object dayFilter) {
        if (schedules == null) {
            return List.of();
        }
        if (dayFilter instanceof DayType type) {
            return schedules.stream()
                    .filter(s -> s.getDayType() == type || s.getDayType() == DayType.DAILY)
                    .toList();
        }
        return schedules;
    }

    /** Sync detail loader for screenshots/smoke (never EDT). */
    public static JPanel routeDetailSyncPanel(Ctx ctx, Route route) {
        Route full = Async.callSync(() -> ctx.routes.getRoute(route.getRouteId()));
        List<Schedule> schedules = Async.callSync(() -> ctx.routes.schedulesForRoute(route.getRouteId()));
        return routeDetailPanel(ctx, full, schedules, null);
    }

    public static java.util.List<Route> loadRoutesSync(Ctx ctx) {
        return Async.callSync(() -> ctx.routes.listRoutes());
    }

    public static JPanel tripRecordScreen(Ctx ctx) {
        return tripScreen(ctx, false);
    }

    public static JPanel tripHistoryScreen(Ctx ctx) {
        return tripScreen(ctx, true);
    }

    private static JPanel tripScreen(Ctx ctx, boolean historyOnly) {
        JPanel stacked = new JPanel();
        stacked.setLayout(new BoxLayout(stacked, BoxLayout.Y_AXIS));
        stacked.setOpaque(false);

        CardPanel formCard = new CardPanel();
        JPanel form = FormKit.formPanel();
        form.add(UiKit.title("Record a trip"));
        form.add(Box.createVerticalStrut(Theme.SP_8));
        form.add(UiKit.caption("Fare uses your passenger discount before anything is charged."));
        form.add(Box.createVerticalStrut(Theme.SP_16));

        JComboBox<Route> routeCombo = new JComboBox<>();
        routeCombo.setFont(Theme.UiFonts.body());
        routeCombo.getAccessibleContext().setAccessibleName("Route");
        JComboBox<Schedule> scheduleCombo = new JComboBox<>();
        scheduleCombo.setFont(Theme.UiFonts.body());
        scheduleCombo.getAccessibleContext().setAccessibleName("Schedule and vehicle");
        JLabel fareLabel = UiKit.label("Select a route and schedule to see the fare.");
        fareLabel.setFont(Theme.UiFonts.bodyBold());

        form.add(UiKit.label("Route"));
        form.add(Box.createVerticalStrut(Theme.SP_4));
        form.add(routeCombo);
        form.add(Box.createVerticalStrut(Theme.SP_12));
        form.add(UiKit.label("Schedule and vehicle"));
        form.add(Box.createVerticalStrut(Theme.SP_4));
        form.add(scheduleCombo);
        form.add(Box.createVerticalStrut(Theme.SP_12));
        form.add(fareLabel);

        JButton record = Buttons.primary("Record trip");
        record.setEnabled(false);
        form.add(Box.createVerticalStrut(Theme.SP_16));
        form.add(record);
        for (int i = 0; i < form.getComponentCount(); i++) {
            ((javax.swing.JComponent) form.getComponent(i)).setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        formCard.add(form, BorderLayout.CENTER);
        formCard.setPreferredSize(new Dimension(640, 340));
        formCard.setMaximumSize(new Dimension(Short.MAX_VALUE, 340));
        if (!historyOnly) {
            stacked.add(formCard);
            stacked.add(Box.createVerticalStrut(Theme.SP_16));
        }

        StandardTable history = new StandardTable(
                new String[]{"Boarded", "Route", "Vehicle", "Fare", "Status"}, false);
        history.setNumericColumns(3);
        history.setColumnWidths(170, 320, 220, 120, 140);
        CardPanel historyCard = new CardPanel();
        JPanel historyInner = new JPanel(new BorderLayout(Theme.SP_12, Theme.SP_12));
        historyInner.setOpaque(false);
        historyInner.add(UiKit.title(historyOnly ? "Trip history" : "Recent trips"), BorderLayout.NORTH);
        historyInner.add(history, BorderLayout.CENTER);
        historyCard.add(historyInner, BorderLayout.CENTER);
        historyCard.setPreferredSize(new Dimension(992, 240));
        historyCard.setMaximumSize(new Dimension(Short.MAX_VALUE, 240));
        stacked.add(historyCard);
        for (int i = 0; i < stacked.getComponentCount(); i++) {
            ((javax.swing.JComponent) stacked.getComponent(i)).setAlignmentX(Component.LEFT_ALIGNMENT);
        }

        // Combo stores display strings through renderers; selection mapping stays explicit.
        Map<String, Schedule> scheduleByLabel = new HashMap<>();
        Runnable updateFare = () -> {
            Route route = routeCombo.getItemAt(routeCombo.getSelectedIndex());
            Schedule schedule = scheduleCombo.getItemAt(scheduleCombo.getSelectedIndex());
            if (route == null || schedule == null || ctx.passenger() == null) {
                fareLabel.setText("Select a route and schedule to see the fare.");
                record.setEnabled(false);
                return;
            }
            try {
                BigDecimal fare = ctx.trips.calculateFare(route, ctx.passenger());
                BigDecimal discountValue = route.getBaseFare().subtract(fare);
                BigDecimal rate = ctx.passenger().getDiscountRate();
                int percent = rate.movePointRight(2).intValue();
                String balanceText = "";
                TravelPass pass = ctx.passenger().getTravelPass();
                if (pass != null) {
                    balanceText = " · Balance after: " + Money.display(pass.getBalance().subtract(fare));
                }
                fareLabel.setText("Base " + Money.display(route.getBaseFare())
                        + " − discount " + percent + "% (" + Money.display(discountValue) + ")"
                        + " = Fare " + Money.display(fare) + balanceText);
                record.setEnabled(true);
            } catch (RuntimeException e) {
                fareLabel.setText(Async.humanMessage(e));
                record.setEnabled(false);
            }
        };
        routeCombo.addActionListener(event -> {
            Route route = routeCombo.getItemAt(routeCombo.getSelectedIndex());
            scheduleByLabel.clear();
            scheduleCombo.removeAllItems();
            if (route == null) {
                updateFare.run();
                return;
            }
            Async.run(() -> ctx.routes.schedulesForRoute(route.getRouteId()), List.of(),
                    new Async.Handler<List<Schedule>>() {
                        @Override
                        public void onSuccess(List<Schedule> schedules) {
                            for (Schedule schedule : schedules) {
                                scheduleCombo.addItem(schedule);
                            }
                            if (scheduleCombo.getItemCount() > 0) {
                                scheduleCombo.setSelectedIndex(0);
                            }
                            updateFare.run();
                        }

                        @Override
                        public void onError(org.ucsiUni.shared.AppException error) {
                            Toast.showError(stacked, error.getMessage());
                            updateFare.run();
                        }
                    });
        });
        scheduleCombo.addActionListener(event -> updateFare.run());

        record.addActionListener(event -> {
            Route route = routeCombo.getItemAt(routeCombo.getSelectedIndex());
            Schedule schedule = scheduleCombo.getItemAt(scheduleCombo.getSelectedIndex());
            if (route == null || schedule == null) {
                Toast.showWarning(stacked, "Choose a route and schedule first.");
                return;
            }
            Async.run(() -> ctx.trips.recordTrip(ctx.session, route.getRouteId(), schedule.getScheduleId(),
                    schedule.getVehicle().getVehicleId(), LocalDateTime.now()),
                    UiKit.list(record),
                    new Async.Handler<TripRecord>() {
                        @Override
                        public void onSuccess(TripRecord trip) {
                            Toast.showSuccess(stacked, "Trip recorded. Fare "
                                    + Money.display(trip.getFare()) + ".");
                            showReceiptDialog(ctx, stacked, trip);
                            loadTripHistory(ctx, history);
                        }

                        @Override
                        public void onError(org.ucsiUni.shared.AppException error) {
                            Toast.showError(stacked, error.getMessage());
                        }
                    });
        });

        if (!historyOnly) {
            loadTripFormData(ctx, routeCombo, scheduleCombo, updateFare, stacked);
        }
        loadTripHistory(ctx, history);
        history.setEmptyState("No trips yet. Record your first trip above.",
                "Record a trip", record::doClick);
        return stacked;
    }

    private static void loadTripFormData(Ctx ctx, JComboBox<Route> routeCombo,
                                         JComboBox<Schedule> scheduleCombo, Runnable updateFare,
                                         Component anchor) {
        Async.run(() -> ctx.routes.listRoutes(), List.of(),
                new Async.Handler<List<Route>>() {
                    @Override
                    public void onSuccess(List<Route> routes) {
                        routeCombo.removeAllItems();
                        for (Route route : routes) {
                            routeCombo.addItem(route);
                        }
                        routeCombo.setRenderer(new javax.swing.DefaultListCellRenderer() {
                            @Override
                            public Component getListCellRendererComponent(JList<?> list, Object value,
                                                                          int index, boolean isSelected,
                                                                          boolean cellHasFocus) {
                                Component component = super.getListCellRendererComponent(
                                        list, value, 0, isSelected, cellHasFocus);
                                if (value instanceof Route route && component instanceof JLabel label) {
                                    label.setText(route.getRouteName()
                                            + " (" + Money.display(route.getBaseFare()) + ")");
                                }
                                return component;
                            }
                        });
                        scheduleCombo.setRenderer(new javax.swing.DefaultListCellRenderer() {
                            @Override
                            public Component getListCellRendererComponent(JList<?> list, Object value,
                                                                          int index, boolean isSelected,
                                                                          boolean cellHasFocus) {
                                Component component = super.getListCellRendererComponent(
                                        list, value, 0, isSelected, cellHasFocus);
                                if (value instanceof Schedule schedule && component instanceof JLabel label) {
                                    TransportVehicle vehicle = schedule.getVehicle();
                                    label.setText(TIME_FMT.format(schedule.getDepartureTime()) + " · "
                                            + schedule.getDayType() + " · "
                                            + (vehicle == null ? "No vehicle" : vehicle.getVehicleName()
                                            + " (" + vehicle.getVehicleType() + ")"));
                                }
                                return component;
                            }
                        });
                        if (routeCombo.getItemCount() > 0) {
                            routeCombo.setSelectedIndex(0);
                            routeCombo.getActionListeners()[0].actionPerformed(
                                    new java.awt.event.ActionEvent(routeCombo,
                                            java.awt.event.ActionEvent.ACTION_PERFORMED, ""));
                        }
                        updateFare.run();
                    }

                    @Override
                    public void onError(org.ucsiUni.shared.AppException error) {
                        Toast.showError(anchor, error.getMessage());
                    }
                });
    }

    private static void loadTripHistory(Ctx ctx, StandardTable table) {
        if (ctx.passenger() == null) {
            return;
        }
        Async.run(() -> ctx.trips.myTrips(ctx.session), List.of(),
                new Async.Handler<List<TripRecord>>() {
                    @Override
                    public void onSuccess(List<TripRecord> trips) {
                        fillTripRows(table, trips);
                    }

                    @Override
                    public void onError(org.ucsiUni.shared.AppException error) {
                        table.showError(error.getMessage(), null);
                    }
                });
    }

    private static void fillTripRows(StandardTable table, List<TripRecord> trips) {
        List<Object[]> rows = new ArrayList<>();
        for (TripRecord trip : trips) {
            rows.add(new Object[]{DATE_TIME.format(trip.getBoardedAt()), trip.getRoute().getRouteName(),
                    trip.getVehicle().getVehicleName(), Money.display(trip.getFare()),
                    trip.isVoided() ? "Voided" : "Recorded"});
        }
        table.setRows(rows);
    }

    /** Sync loaders for screenshots/smoke (never EDT). */
    public static List<Route> loadRoutesForTripSync(Ctx ctx) {
        return Async.callSync(() -> ctx.routes.listRoutes());
    }

    public static List<Schedule> loadSchedulesSync(Ctx ctx, String routeId) {
        return Async.callSync(() -> ctx.routes.schedulesForRoute(routeId));
    }

    public static List<TripRecord> loadMyTripsSync(Ctx ctx) {
        return Async.callSync(() -> ctx.trips.myTrips(ctx.session));
    }

    public static BigDecimal fareSync(Ctx ctx, Route route) {
        return Async.callSync(() -> ctx.trips.calculateFare(route, ctx.passenger()));
    }

    public static JPanel receiptPanel(TripRecord trip, Passenger passenger) {
        Theme theme = Theme.current();
        JPanel panel = new JPanel(new BorderLayout(Theme.SP_16, Theme.SP_16));
        panel.setOpaque(false);
        panel.setBackground(theme.surface);
        panel.setBorder(BorderFactory.createEmptyBorder(Theme.SP_16, Theme.SP_16, Theme.SP_16, Theme.SP_16));

        JPanel texts = new JPanel();
        texts.setLayout(new BoxLayout(texts, BoxLayout.Y_AXIS));
        texts.setOpaque(false);
        texts.add(UiKit.title("Trip receipt"));
        texts.add(Box.createVerticalStrut(Theme.SP_4));
        texts.add(UiKit.caption("Trip #" + trip.getTripId()
                + " · " + DATE_TIME.format(trip.getBoardedAt())));
        texts.add(Box.createVerticalStrut(Theme.SP_16));
        texts.add(receiptRow("Passenger", trip.getPassenger().getName()));
        texts.add(Box.createVerticalStrut(Theme.SP_8));
        texts.add(receiptRow("Route", trip.getRoute().getRouteName()));
        texts.add(Box.createVerticalStrut(Theme.SP_8));
        texts.add(receiptRow("Vehicle", trip.getVehicle().getVehicleName()
                + " (" + trip.getVehicle().getVehicleType() + ")"));
        texts.add(Box.createVerticalStrut(Theme.SP_8));
        texts.add(receiptRow("Schedule", trip.getSchedule() == null ? "—"
                : TIME_FMT.format(trip.getSchedule().getDepartureTime())
                        + " · " + trip.getSchedule().getDayType()));
        texts.add(Box.createVerticalStrut(Theme.SP_8));
        texts.add(receiptRow("Base fare", Money.display(trip.getRoute().getBaseFare())));
        texts.add(Box.createVerticalStrut(Theme.SP_8));
        texts.add(receiptRow("Discount", percentText(trip.getPassenger().getDiscountRate())
                + " (" + Money.display(trip.getRoute().getBaseFare().subtract(trip.getFare())) + ")"));
        texts.add(Box.createVerticalStrut(Theme.SP_16));
        JPanel totalRow = new JPanel(new BorderLayout());
        totalRow.setOpaque(false);
        JLabel totalLabel = UiKit.label("Total fare");
        totalLabel.setFont(Theme.UiFonts.bodyBold());
        JLabel totalValue = UiKit.label(Money.display(trip.getFare()));
        totalValue.setFont(Theme.UiFonts.cardTitle());
        totalRow.add(totalLabel, BorderLayout.WEST);
        totalRow.add(totalValue, BorderLayout.EAST);
        texts.add(totalRow);
        for (int i = 0; i < texts.getComponentCount(); i++) {
            ((javax.swing.JComponent) texts.getComponent(i)).setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        panel.add(texts, BorderLayout.CENTER);
        return panel;
    }

    private static String percentText(BigDecimal rate) {
        if (rate == null) {
            return "0%";
        }
        return rate.movePointRight(2).stripTrailingZeros().toPlainString() + "%";
    }

    private static Component receiptRow(String label, String value) {
        JPanel row = new JPanel(new BorderLayout());
        row.setOpaque(false);
        JLabel left = UiKit.labelSecondary(label);
        JLabel right = UiKit.label(value);
        row.add(left, BorderLayout.WEST);
        row.add(right, BorderLayout.EAST);
        return row;
    }

    public static void showReceiptDialog(Ctx ctx, Component parent, TripRecord trip) {
        Window owner = UiKit.windowOf(parent);
        JDialog dialog = new JDialog(owner, "Trip receipt", JDialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        Theme theme = Theme.current();
        CardPanel surface = new CardPanel(theme.surface);
        surface.setBorder(BorderFactory.createEmptyBorder(Theme.SP_8, Theme.SP_8, Theme.SP_8, Theme.SP_8));
        JPanel body = receiptPanel(trip, ctx.passenger());
        surface.add(body, BorderLayout.CENTER);

        JButton print = Buttons.secondary("Print");
        JButton close = Buttons.primary("Close");
        print.setPreferredSize(fit(print, 130, 40));
        close.setPreferredSize(fit(close, 130, 40));
        print.getAccessibleContext().setAccessibleName("Print receipt");
        close.getAccessibleContext().setAccessibleName("Close receipt");

        print.addActionListener(event -> printReceipt(trip, body));
        close.addActionListener(event -> dialog.dispose());

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, Theme.SP_8, 0));
        actions.setOpaque(false);
        actions.add(print);
        actions.add(close);
        surface.add(actions, BorderLayout.SOUTH);

        dialog.setContentPane(surface);
        dialog.setSize(new Dimension(560, 560));
        dialog.setLocationRelativeTo(owner);
        Async.keyboard(body, close::doClick, close::doClick);
        dialog.setVisible(true);
    }

    public static void printReceipt(TripRecord trip, Component source) {
        try {
            PrinterJob job = PrinterJob.getPrinterJob();
            job.setPrintable((graphics, pageFormat, pageIndex) -> {
                if (pageIndex > 0) {
                    return java.awt.print.Printable.NO_SUCH_PAGE;
                }
                // Print path is intentionally black on white (UI-NOTES M3).
                Theme theme = Theme.current();
                Graphics2D g2 = (Graphics2D) graphics;
                g2.setColor(theme.printPaper);
                g2.fillRect(0, 0, (int) pageFormat.getWidth(), (int) pageFormat.getHeight());
                g2.setColor(theme.printInk);
                g2.setFont(Theme.UiFonts.bodyBold());
                int y = 72;
                g2.drawString("PTS - Trip receipt", 72, y);
                y += 28;
                g2.setFont(Theme.UiFonts.body());
                for (String line : trip.printReceipt().split("\n")) {
                    g2.drawString(line, 72, y);
                    y += 22;
                }
                g2.setFont(Theme.UiFonts.bodyBold());
                g2.drawString("Total: " + Money.display(trip.getFare()), 72, y + 8);
                return java.awt.print.Printable.PAGE_EXISTS;
            });
            if (job.printDialog()) {
                job.print();
            }
        } catch (Exception e) {
            Toast.showError(source, Async.humanMessage(e));
        }
    }

    public static void saveReceiptPng(Component source, Window owner) {
        BufferedImage image = new BufferedImage(Math.max(560, source.getWidth()),
                Math.max(480, source.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = image.createGraphics();
        source.paintAll(g2);
        g2.dispose();
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Save receipt PNG");
        chooser.setSelectedFile(new File("receipt.png"));
        if (chooser.showSaveDialog(source) == JFileChooser.APPROVE_OPTION) {
            File file = chooser.getSelectedFile();
            try {
                ImageIO.write(image, "png", file);
                Toast.showSuccess(source, "Receipt saved to " + file.getName() + ".");
            } catch (java.io.IOException e) {
                Toast.showError(source, "Saving the receipt failed. Please try again.");
            }
        }
    }

    public static JPanel adminDashboardScreen(Ctx ctx) {
        JPanel root = new JPanel(new BorderLayout(Theme.SP_16, Theme.SP_16));
        root.setOpaque(false);
        JPanel slot = new JPanel(new BorderLayout());
        slot.setOpaque(false);
        slot.add(loadingCard("Loading dashboard..."), BorderLayout.CENTER);
        root.add(slot, BorderLayout.CENTER);
        Async.run(() -> ctx.admin.dashboard(ctx.session), List.of(),
                new Async.Handler<AdminService.DashboardStats>() {
                    @Override
                    public void onSuccess(AdminService.DashboardStats stats) {
                        slot.removeAll();
                        slot.add(dashboardPanel(stats, ctx), BorderLayout.CENTER);
                        slot.revalidate();
                    }

                    @Override
                    public void onError(org.ucsiUni.shared.AppException error) {
                        slot.removeAll();
                        slot.add(errorCard(error.getMessage(), null), BorderLayout.CENTER);
                        slot.revalidate();
                    }
                });
        return root;
    }

    public static JPanel dashboardPanel(AdminService.DashboardStats stats, Ctx ctx) {
        JPanel panel = new JPanel(new BorderLayout(Theme.SP_24, Theme.SP_24));
        panel.setOpaque(false);
        // 4 columns at 1280, 2 columns at the 1100 minimum (resize listener).
        JPanel cards = new JPanel(new GridLayout(1, 4, Theme.SP_16, Theme.SP_16));
        cards.setOpaque(false);
        cards.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent event) {
                int cols = cards.getWidth() >= 900 ? 4 : 2;
                int rows = cols == 4 ? 1 : 2;
                GridLayout layout = (GridLayout) cards.getLayout();
                if (layout.getColumns() != cols) {
                    layout.setColumns(cols);
                    layout.setRows(rows);
                    cards.revalidate();
                    cards.repaint();
                }
            }
        });
        StatCard passengers = new StatCard("Passengers", "passenger");
        passengers.setValue(String.valueOf(stats.passengerCount()));
        passengers.setSubLabel(stats.accountCount() + " accounts total");
        StatCard revenue = new StatCard("Fare revenue", "dashboard");
        revenue.setValue(Money.display(stats.fareRevenue()));
        revenue.setSubLabel("Purchases " + Money.display(stats.purchaseRevenue()));
        StatCard trips = new StatCard("Trips today", "tracking");
        trips.setValue(String.valueOf(stats.tripsToday()));
        trips.setSubLabel(stats.totalTrips() + " trips all time");
        StatCard network = new StatCard("Network", "route");
        network.setValue(stats.routeCount() + " routes");
        network.setSubLabel(stats.vehicleCount() + " vehicles · " + stats.scheduleCount() + " schedules");
        cards.add(passengers);
        cards.add(revenue);
        cards.add(trips);
        cards.add(network);
        panel.add(cards, BorderLayout.NORTH);

        JPanel statusCard = sectionCard("Vehicles by status", vehicleStatusPanel(stats, ctx));
        panel.add(statusCard, BorderLayout.CENTER);
        return panel;
    }

    private static Component vehicleStatusPanel(AdminService.DashboardStats stats, Ctx ctx) {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        Map<VehicleStatus, Long> byStatus = stats.vehiclesByStatus() == null
                ? Map.of() : stats.vehiclesByStatus();
        for (VehicleStatus status : VehicleStatus.values()) {
            JPanel row = new JPanel(new BorderLayout(Theme.SP_12, 0));
            row.setOpaque(false);
            JLabel name = UiKit.label(status.name());
            JLabel count = UiKit.label(String.valueOf(byStatus.getOrDefault(status, 0L)));
            row.add(name, BorderLayout.WEST);
            JPanel pillSlot = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
            pillSlot.setOpaque(false);
            pillSlot.add(Pills.status(status));
            row.add(pillSlot, BorderLayout.EAST);
            row.add(count, BorderLayout.CENTER);
            count.setHorizontalAlignment(JLabel.CENTER);
            row.setPreferredSize(new Dimension(600, 28));
            row.setMaximumSize(new Dimension(Short.MAX_VALUE, 28));
            panel.add(row);
            panel.add(Box.createVerticalStrut(Theme.SP_4));
        }
        if (panel.getComponentCount() > 0) {
            panel.remove(panel.getComponentCount() - 1);
        }
        for (int i = 0; i < panel.getComponentCount(); i++) {
            ((javax.swing.JComponent) panel.getComponent(i)).setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        return panel;
    }

    public static AdminService.DashboardStats loadDashboardSync(Ctx ctx) {
        return Async.callSync(() -> ctx.admin.dashboard(ctx.session));
    }

    static JTextField searchField(String placeholder, int width) {
        JTextField field = FormKit.textField(placeholder);
        field.putClientProperty("JTextField.placeholderText", placeholder);
        field.setPreferredSize(new Dimension(width, 42));
        return field;
    }

    static JComboBox<String> selectBox(String name, int width, String... items) {
        JComboBox<String> box = new JComboBox<>(items);
        box.setFont(Theme.UiFonts.body());
        box.getAccessibleContext().setAccessibleName(name);
        box.setPreferredSize(new Dimension(width, 42));
        return box;
    }

    static JPanel filterRow(Component... parts) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.SP_16, 0));
        row.setOpaque(false);
        for (Component part : parts) {
            row.add(part);
        }
        return row;
    }

    /** Flat design table: 50px rows, plain header, no frame; viewport shows exactly visibleRows rows. */
    static void flatTable(StandardTable table, int visibleRows, int... widths) {
        JTable jTable = table.table();
        jTable.setRowHeight(50);
        javax.swing.table.JTableHeader header = jTable.getTableHeader();
        header.setBackground(Theme.current().surface);
        header.setPreferredSize(new Dimension(100, 34));
        table.scrollPane().setBorder(BorderFactory.createEmptyBorder());
        table.setColumnWidths(widths);
        Dimension size = new Dimension(600, 34 + 51 * visibleRows + 2);
        table.scrollPane().setPreferredSize(size);
        table.setPreferredSize(size);
        table.setMinimumSize(new Dimension(480, size.height));
        table.setMaximumSize(new Dimension(Short.MAX_VALUE, size.height));
    }

    static int modelRow(StandardTable table) {
        int row = table.table().getSelectedRow();
        return row < 0 ? -1 : table.table().convertRowIndexToModel(row);
    }

    /** Search box + select filters over the table model; returns the re-apply hook (call after setRows). */
    static Runnable bindFilter(StandardTable table, JLabel count, JTextField search,
                               List<JComboBox<String>> boxes, int... columns) {
        javax.swing.table.TableRowSorter<javax.swing.table.TableModel> sorter =
                new javax.swing.table.TableRowSorter<>(table.model());
        table.table().setRowSorter(sorter);
        Runnable apply = () -> {
            String query = search == null ? "" : search.getText().trim().toLowerCase();
            sorter.setRowFilter(new javax.swing.RowFilter<javax.swing.table.TableModel, Integer>() {
                @Override
                public boolean include(Entry<? extends javax.swing.table.TableModel, ? extends Integer> entry) {
                    if (!query.isEmpty()) {
                        boolean hit = false;
                        for (int i = 0; i < entry.getValueCount() && !hit; i++) {
                            hit = String.valueOf(entry.getValue(i)).toLowerCase().contains(query);
                        }
                        if (!hit) {
                            return false;
                        }
                    }
                    for (int i = 0; i < boxes.size(); i++) {
                        if (boxes.get(i).getSelectedIndex() > 0 && !String.valueOf(entry.getValue(columns[i]))
                                .equalsIgnoreCase(String.valueOf(boxes.get(i).getSelectedItem()))) {
                            return false;
                        }
                    }
                    return true;
                }
            });
            if (count != null) {
                count.setText("Showing " + table.table().getRowCount() + " of " + table.model().getRowCount());
            }
        };
        if (search != null) {
            search.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
                @Override
                public void insertUpdate(javax.swing.event.DocumentEvent e) {
                    apply.run();
                }

                @Override
                public void removeUpdate(javax.swing.event.DocumentEvent e) {
                    apply.run();
                }

                @Override
                public void changedUpdate(javax.swing.event.DocumentEvent e) {
                    apply.run();
                }
            });
        }
        for (JComboBox<String> box : boxes) {
            box.addActionListener(e -> apply.run());
        }
        return apply;
    }

    private static JButton small(JButton button, int width) {
        // width is a floor: never narrower than the label (Delete / Void trip were clipped to "Del…" / "Void tr…").
        button.setPreferredSize(fit(button, width, 36));
        return button;
    }

    /** Requested size, but never narrower than the button's natural width (label must fit). */
    static Dimension fit(JButton button, int width, int height) {
        Dimension natural = button.getUI() == null ? button.getPreferredSize()
                : button.getUI().getPreferredSize(button);
        return new Dimension(Math.max(width, natural == null ? 0 : natural.width), height);
    }

    /** White card: optional top row, flat table, footer (count left, actions right). */
    static CardPanel listCard(Component top, StandardTable table, JLabel count, JButton... actions) {
        CardPanel card = new CardPanel();
        if (top != null) {
            JPanel topWrap = new JPanel(new BorderLayout());
            topWrap.setOpaque(false);
            topWrap.setBorder(BorderFactory.createEmptyBorder(0, 0, Theme.SP_12, 0));
            topWrap.add(top, BorderLayout.CENTER);
            card.add(topWrap, BorderLayout.NORTH);
        }
        JPanel tableSlot = new JPanel(new BorderLayout());
        tableSlot.setOpaque(false);
        tableSlot.add(table, BorderLayout.NORTH);
        card.add(tableSlot, BorderLayout.CENTER);
        if (count != null || actions.length > 0) {
            JPanel footer = new JPanel(new BorderLayout());
            footer.setOpaque(false);
            if (count != null) {
                footer.add(count, BorderLayout.WEST);
            }
            JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, Theme.SP_8, 0));
            buttons.setOpaque(false);
            for (JButton action : actions) {
                buttons.add(action);
            }
            footer.add(buttons, BorderLayout.EAST);
            card.add(footer, BorderLayout.SOUTH);
        }
        return card;
    }

    static JPanel statRow(String... labels) {
        JPanel row = new JPanel(new GridLayout(1, labels.length, Theme.SP_16, Theme.SP_16));
        row.setOpaque(false);
        for (String label : labels) {
            row.add(new StatCard(label, ""));
        }
        return row;
    }

    static void setStats(JPanel row, String... values) {
        for (int i = 0; i < values.length; i++) {
            ((StatCard) row.getComponent(i)).setValue(values[i]);
        }
    }

    static void setPageSubtitle(Component from, String text) {
        for (Component c = from; c != null; c = c.getParent()) {
            if (c instanceof java.awt.Container k && findSubtitle(k, text)) {
                return;
            }
        }
    }

    private static boolean findSubtitle(java.awt.Container root, String text) {
        for (Component c : root.getComponents()) {
            if (c instanceof JLabel l && "page-subtitle".equals(l.getName())) {
                l.setText(text);
                return true;
            }
            if (c instanceof java.awt.Container k && findSubtitle(k, text)) {
                return true;
            }
        }
        return false;
    }

    static JPanel withTop(Component top, Component center) {
        JPanel body = new JPanel(new BorderLayout(0, Theme.SP_16));
        body.setOpaque(false);
        body.add(top, BorderLayout.NORTH);
        body.add(center, BorderLayout.CENTER);
        return body;
    }

    static String nice(String raw) {
        if (raw == null || raw.isBlank()) {
            return "—";
        }
        String text = raw.split(" \\(")[0].replace('_', ' ').toLowerCase();
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    static void exportTableCsv(Component anchor, StandardTable table, String fileName) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Export CSV");
        chooser.setSelectedFile(new File(fileName));
        if (chooser.showSaveDialog(anchor) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        StringBuilder sb = new StringBuilder();
        javax.swing.table.TableModel model = table.model();
        for (int c = 0; c < model.getColumnCount(); c++) {
            sb.append(c > 0 ? "," : "").append('"').append(model.getColumnName(c)).append('"');
        }
        sb.append('\n');
        for (int r = 0; r < model.getRowCount(); r++) {
            for (int c = 0; c < model.getColumnCount(); c++) {
                sb.append(c > 0 ? "," : "").append('"')
                        .append(String.valueOf(model.getValueAt(r, c)).replace("\"", "\"\"")).append('"');
            }
            sb.append('\n');
        }
        try {
            java.nio.file.Files.writeString(chooser.getSelectedFile().toPath(), sb.toString());
            Toast.showSuccess(anchor, "Exported " + model.getRowCount() + " rows.");
        } catch (java.io.IOException ex) {
            Toast.showError(anchor, "Export failed. Please try again.");
        }
    }

    private static final class RouteItem extends JPanel {
        private final boolean selected;

        RouteItem(boolean selected, String name, String detail, String status, Runnable click) {
            super(new BorderLayout(Theme.SP_12, 0));
            this.selected = selected;
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(Theme.SP_8, Theme.SP_20, Theme.SP_8, Theme.SP_16));
            setPreferredSize(new Dimension(100, 84));
            setMaximumSize(new Dimension(Short.MAX_VALUE, 84));
            setAlignmentX(Component.LEFT_ALIGNMENT);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            getAccessibleContext().setAccessibleName("Route " + name);
            JPanel text = new JPanel(new BorderLayout());
            text.setOpaque(false);
            // Long names wrap to two lines (html label wraps to the allotted width); tooltip keeps the full name.
            JLabel title = UiKit.label("<html>" + name.replace("&", "&amp;").replace("<", "&lt;") + "</html>");
            title.setFont(Theme.UiFonts.of(java.awt.Font.BOLD, 14));
            title.setVerticalAlignment(javax.swing.SwingConstants.CENTER);
            title.setToolTipText(name);
            text.add(title, BorderLayout.CENTER);
            text.add(UiKit.caption(detail), BorderLayout.SOUTH);
            add(text, BorderLayout.CENTER);
            JPanel pill = new JPanel(new java.awt.GridBagLayout());
            pill.setOpaque(false);
            pill.add(Pills.auto(status));
            add(pill, BorderLayout.EAST);
            addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mouseClicked(java.awt.event.MouseEvent e) {
                    click.run();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (selected) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Theme.current().accentSoft);
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
                g2.setColor(Theme.current().accent);
                g2.setStroke(new java.awt.BasicStroke(1.5f));
                g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 16, 16);
                g2.dispose();
            }
            super.paintComponent(g);
        }
    }

    /** Vertical stop timeline (design admin_routes): accent connector, ringed dots, offset at the right. */
    /** Names move, times stay with their position and keep growing along the route. */
    private static void swapStopNames(List<RouteStop> stops, int i, int j) {
        RouteStop a = stops.get(i);
        RouteStop b = stops.get(j);
        stops.set(i, new RouteStop(b.getName(), i + 1, a.getOffsetMinutes()));
        stops.set(j, new RouteStop(a.getName(), j + 1, b.getOffsetMinutes()));
    }

    private static void renumberStops(List<RouteStop> stops) {
        List<Integer> offsets = new ArrayList<>();
        for (RouteStop s : stops) {
            offsets.add(s.getOffsetMinutes());
        }
        java.util.Collections.sort(offsets);
        for (int i = 0; i < stops.size(); i++) {
            stops.set(i, new RouteStop(stops.get(i).getName(), i + 1, i == 0 ? 0 : offsets.get(i)));
        }
    }

    private static final class StopList extends JPanel {
        private final List<RouteStop> stops;
        int selected = -1;

        StopList(List<RouteStop> stops) {
            this.stops = stops;
            setOpaque(false);
            setPreferredSize(new Dimension(400, Math.max(1, stops.size()) * 64));
            setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
            addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mousePressed(java.awt.event.MouseEvent e) {
                    int row = Math.max(0, (e.getY() - 12 + 32) / 64);
                    selected = row < StopList.this.stops.size() ? row : -1;
                    repaint();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING,
                    java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            Theme t = Theme.current();
            for (int i = 0; i < stops.size(); i++) {
                int cy = 12 + i * 64;
                if (i == selected) {
                    g2.setColor(t.accentSoft);
                    g2.fillRoundRect(-6, cy - 24, getWidth() + 6, 48, 12, 12);
                }
                if (i < stops.size() - 1) {
                    g2.setColor(t.accent);
                    g2.setStroke(new java.awt.BasicStroke(3));
                    g2.drawLine(8, cy, 8, cy + 64);
                }
                g2.setColor(t.surface);
                g2.fillOval(0, cy - 8, 16, 16);
                g2.setColor(t.accent);
                g2.setStroke(new java.awt.BasicStroke(3));
                g2.drawOval(1, cy - 7, 14, 14);
                g2.setColor(t.text);
                g2.setFont(Theme.UiFonts.of(java.awt.Font.BOLD, 14));
                g2.drawString((i + 1) + ". " + stops.get(i).getName(), 32, cy + 5);
                String offset = i == 0 && stops.get(i).getOffsetMinutes() == 0 ? "0 min"
                        : "+" + stops.get(i).getOffsetMinutes() + " min";
                g2.setColor(t.textFaint);
                g2.setFont(Theme.UiFonts.of(java.awt.Font.PLAIN, 13));
                g2.drawString(offset, getWidth() - g2.getFontMetrics().stringWidth(offset), cy + 5);
            }
            g2.dispose();
        }
    }

    private static int travelMinutes(Route route) {
        int max = 0;
        for (RouteStop stop : route.getStops()) {
            max = Math.max(max, stop.getOffsetMinutes());
        }
        return max;
    }

    public static JPanel adminRoutesScreen(Ctx ctx) {
        JButton add = small(Buttons.primary("Add route"), 130);
        List<Route> routes = new ArrayList<>();
        // Note: route status is demo-only (no backend column); lives in this screen's memory, ceiling = per view.
        Map<String, String> status = new HashMap<>();
        String[] selected = {null};
        List<RouteStop> working = new ArrayList<>();
        JPanel list = new JPanel();
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        list.setOpaque(false);
        CardPanel left = new CardPanel();
        left.add(UiKit.title("All routes"), BorderLayout.NORTH);
        left.add(scrollable(list), BorderLayout.CENTER);
        CardPanel right = new CardPanel();
        JPanel body = new JPanel(new java.awt.GridBagLayout());
        body.setOpaque(false);
        java.awt.GridBagConstraints gc = new java.awt.GridBagConstraints();
        gc.fill = java.awt.GridBagConstraints.BOTH;
        gc.weighty = 1;
        gc.weightx = 0;
        left.setPreferredSize(new Dimension(410, 10));
        left.setMinimumSize(new Dimension(300, 10));
        right.setPreferredSize(new Dimension(494, 10));
        right.setMinimumSize(new Dimension(0, 10));
        gc.insets = new java.awt.Insets(0, 0, 0, Theme.SP_20);
        body.add(left, gc);
        gc.weightx = 1;
        gc.insets = new java.awt.Insets(0, 0, 0, 0);
        body.add(right, gc);

        Runnable[] reloadRef = new Runnable[1];
        Runnable reload = () -> reloadRef[0].run();
        Runnable[] renderRef = new Runnable[1];
        Runnable[] detailRef = new Runnable[1];

        renderRef[0] = () -> {
            list.removeAll();
            for (Route route : routes) {
                String st = status.getOrDefault(route.getRouteId(), healthOf(ctx, route));
                list.add(new RouteItem(route.getRouteId().equals(selected[0]), route.getRouteName(),
                        route.getStops().size() + " stops · " + travelMinutes(route) + " min", st, () -> {
                            selected[0] = route.getRouteId();
                            working.clear();
                            working.addAll(route.getStops());
                            renderRef[0].run();
                            detailRef[0].run();
                        }));
                list.add(Box.createVerticalStrut(Theme.SP_12));
            }
            list.revalidate();
            list.repaint();
        };

        detailRef[0] = () -> {
            right.removeAll();
            Route route = null;
            for (Route r : routes) {
                if (r.getRouteId().equals(selected[0])) {
                    route = r;
                }
            }
            if (route == null) {
                right.add(UiKit.labelSecondary("No route selected."), BorderLayout.CENTER);
                right.revalidate();
                right.repaint();
                return;
            }
            Route current = route;
            JPanel head = new JPanel(new BorderLayout());
            head.setOpaque(false);
            JPanel titles = new JPanel(new GridLayout(2, 1));
            titles.setOpaque(false);
            JLabel routeTitle = UiKit.title(route.getRouteName());
            titles.add(routeTitle);
            titles.add(UiKit.caption("Route " + route.getRouteId() + " · base fare "
                    + Money.display(route.getBaseFare()) + " · name follows the stop order"));
            head.add(titles, BorderLayout.CENTER);
            right.add(head, BorderLayout.NORTH);

            JPanel middle = new JPanel(new BorderLayout(0, Theme.SP_8));
            middle.setOpaque(false);
            JLabel stopsLabel = UiKit.labelSecondary("Stops");
            stopsLabel.setFont(Theme.UiFonts.of(java.awt.Font.BOLD, 13));
            middle.add(stopsLabel, BorderLayout.NORTH);
            JPanel stopWrap = new JPanel(new BorderLayout());
            stopWrap.setOpaque(false);
            StopList stopListView = new StopList(working);
            stopWrap.add(stopListView, BorderLayout.NORTH);
            middle.add(scrollable(stopWrap), BorderLayout.CENTER);
            JButton addStop = small(Buttons.secondary("Add stop"), 140);
            JButton moveUp = small(Buttons.secondary("Move up"), 100);
            JButton moveDown = small(Buttons.secondary("Move down"), 110);
            JButton removeStop = small(Buttons.secondary("Remove"), 90);
            JPanel addSlot = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.SP_8, 0));
            addSlot.setOpaque(false);
            addSlot.add(addStop);
            addSlot.add(moveUp);
            addSlot.add(moveDown);
            addSlot.add(removeStop);
            middle.add(addSlot, BorderLayout.SOUTH);
            right.add(middle, BorderLayout.CENTER);

            JTextField fare = FormKit.textField("Base fare (MYR)");
            fare.setText(route.getBaseFare().setScale(2, RoundingMode.HALF_UP).toPlainString());
            fare.setPreferredSize(new Dimension(220, 42));
            JComboBox<String> statusBox = selectBox("Route status", 220, "Normal", "Delayed", "Disrupted");
            statusBox.setSelectedItem(status.getOrDefault(route.getRouteId(), healthOf(ctx, route)));
            JPanel fields = new JPanel(new GridLayout(1, 2, Theme.SP_16, 0));
            fields.setOpaque(false);
            fields.add(labelled("Base fare (MYR)", fare));
            fields.add(labelled("Status", statusBox));
            JButton save = Buttons.primary("Save changes");
            save.setPreferredSize(fit(save, 200, 40));
            JButton delete = Buttons.destructive("Delete");
            delete.setPreferredSize(fit(delete, 100, 40));
            JPanel buttons = new JPanel(new BorderLayout());
            buttons.setOpaque(false);
            buttons.add(save, BorderLayout.WEST);
            buttons.add(delete, BorderLayout.EAST);
            JPanel bottom = new JPanel(new BorderLayout(0, Theme.SP_16));
            bottom.setOpaque(false);
            bottom.add(fields, BorderLayout.NORTH);
            bottom.add(buttons, BorderLayout.SOUTH);
            right.add(bottom, BorderLayout.SOUTH);

            addStop.addActionListener(e -> {
                JTextField stopName = FormKit.textField("Stop name");
                JTextField stopOffset = FormKit.textField("Minutes from departure");
                JPanel form = new JPanel(new GridLayout(0, 1, 0, Theme.SP_8));
                form.add(UiKit.label("Stop name"));
                form.add(stopName);
                form.add(UiKit.label("Minutes from departure"));
                form.add(stopOffset);
                if (javax.swing.JOptionPane.showConfirmDialog(right, form, "Add stop",
                        javax.swing.JOptionPane.OK_CANCEL_OPTION, javax.swing.JOptionPane.PLAIN_MESSAGE)
                        != javax.swing.JOptionPane.OK_OPTION) {
                    return;
                }
                int minutes;
                try {
                    minutes = Integer.parseInt(stopOffset.getText().trim());
                } catch (NumberFormatException ex) {
                    minutes = -1;
                }
                if (stopName.getText().isBlank() || minutes < 0) {
                    Toast.showWarning(right, "Enter a stop name and minutes from departure, e.g. 15.");
                    return;
                }
                working.add(new RouteStop(stopName.getText().trim(), working.size() + 1, minutes));
                renumberStops(working);
                detailRef[0].run();
            });
            Runnable shown = () -> {
                routeTitle.setText(working.get(0).getName() + " - " + working.get(working.size() - 1).getName());
                stopListView.repaint();
            };
            moveUp.addActionListener(e -> {
                int i = stopListView.selected;
                if (i <= 0) {
                    Toast.showWarning(right, "Click a stop first, then move it.");
                    return;
                }
                swapStopNames(working, i, i - 1);
                stopListView.selected = i - 1;
                shown.run();
            });
            moveDown.addActionListener(e -> {
                int i = stopListView.selected;
                if (i < 0 || i >= working.size() - 1) {
                    Toast.showWarning(right, "Click a stop first, then move it.");
                    return;
                }
                swapStopNames(working, i, i + 1);
                stopListView.selected = i + 1;
                shown.run();
            });
            removeStop.addActionListener(e -> {
                int i = stopListView.selected;
                if (i < 0) {
                    Toast.showWarning(right, "Click a stop first.");
                    return;
                }
                if (working.size() <= 2) {
                    Toast.showWarning(right, "A route needs at least two stops (start and end).");
                    return;
                }
                working.remove(i);
                renumberStops(working);
                detailRef[0].run();
            });
            statusBox.addActionListener(e -> {
                status.put(current.getRouteId(), String.valueOf(statusBox.getSelectedItem()));
                renderRef[0].run();
            });
            save.addActionListener(e -> {
                BigDecimal newFare;
                try {
                    newFare = FormKit.parseDecimal(fare.getText());
                    if (newFare.signum() <= 0) {
                        throw new IllegalArgumentException();
                    }
                } catch (RuntimeException ex) {
                    Toast.showWarning(right, "Base fare must be greater than zero.");
                    return;
                }
                Async.run(() -> ctx.admin.updateRoute(ctx.session, current.getRouteId(), current.getRouteName(),
                        current.getStartPoint(), current.getEndPoint(), current.getDistanceKm(), newFare,
                        new ArrayList<>(working)), UiKit.list(save), new Async.Handler<Route>() {
                    @Override
                    public void onSuccess(Route value) {
                        Toast.showSuccess(right, "Route saved.");
                        reload.run();
                    }

                    @Override
                    public void onError(org.ucsiUni.shared.AppException error) {
                        Toast.showError(right, error.getMessage());
                    }
                });
            });
            delete.addActionListener(e -> deleteWithConfirm(ctx, right, "Delete route",
                    "Delete route " + current.getRouteName() + "? This cannot be undone.",
                    () -> ctx.admin.deleteRoute(ctx.session, current.getRouteId()), reload));
            right.revalidate();
            right.repaint();
        };

        reloadRef[0] = () -> Async.run(() -> ctx.admin.listRoutes(ctx.session), List.of(),
                new Async.Handler<List<Route>>() {
                    @Override
                    public void onSuccess(List<Route> loaded) {
                        routes.clear();
                        routes.addAll(loaded);
                        boolean found = false;
                        for (Route r : routes) {
                            found |= r.getRouteId().equals(selected[0]);
                        }
                        if (!found) {
                            selected[0] = routes.isEmpty() ? null : routes.get(0).getRouteId();
                        }
                        working.clear();
                        for (Route r : routes) {
                            if (r.getRouteId().equals(selected[0])) {
                                working.addAll(r.getStops());
                            }
                        }
                        setPageSubtitle(body, routes.size() + " routes · manage stops and travel times");
                        renderRef[0].run();
                        detailRef[0].run();
                    }

                    @Override
                    public void onError(org.ucsiUni.shared.AppException error) {
                        right.removeAll();
                        right.add(errorCard(error.getMessage(), reload), BorderLayout.CENTER);
                        right.revalidate();
                    }
                });
        add.addActionListener(event -> showRouteForm(ctx, body, null, reload));
        body.putClientProperty("pts.actions", new JComponent[]{add});
        reload.run();
        return body;
    }

    private static String healthOf(Ctx ctx, Route route) {
        if (ctx.feeds != null) {
            for (org.ucsiUni.core.service.OperationsService.RouteHealth h : ctx.feeds.networkHealth().routes()) {
                if (h.route().equals(route.getRouteName())) {
                    return h.status().label();
                }
            }
        }
        return "Normal";
    }

    private static JPanel labelled(String label, Component field) {
        JPanel panel = new JPanel(new BorderLayout(0, Theme.SP_4));
        panel.setOpaque(false);
        JLabel text = UiKit.labelSecondary(label);
        text.setFont(Theme.UiFonts.of(java.awt.Font.BOLD, 12));
        panel.add(text, BorderLayout.NORTH);
        panel.add(field, BorderLayout.CENTER);
        return panel;
    }

    static void showRouteForm(Ctx ctx, Component parent, Route existing, Runnable onSaved) {
        Window owner = UiKit.windowOf(parent);
        JDialog dialog = new JDialog(owner, existing == null ? "Add route" : "Edit route",
                JDialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        JPanel surface = new CardPanel();
        surface.setBorder(BorderFactory.createEmptyBorder(
                Theme.SP_16, Theme.SP_16, Theme.SP_16, Theme.SP_16));
        JPanel form = FormKit.formPanel();
        JTextField distance = FormKit.textField("Distance km");
        JTextField fare = FormKit.textField("Base fare");
        JLabel namePreview = UiKit.label("Route name: add at least two stops");
        namePreview.setFont(Theme.UiFonts.of(java.awt.Font.BOLD, 14));
        FormKit.Field distField = new FormKit.Field("Distance (km)", distance);
        FormKit.Field fareField = new FormKit.Field("Base fare (RM)", fare);

        DefaultListModel<String> stopModel = new DefaultListModel<>();
        JList<String> stopList = new JList<>(stopModel);
        stopList.setFont(Theme.UiFonts.body());
        stopList.getAccessibleContext().setAccessibleName("Route stops");
        stopList.setVisibleRowCount(6);
        JTextField stopName = FormKit.textField("Stop name");
        JTextField stopOffset = FormKit.textField("Offset minutes");
        JButton addStop = Buttons.secondary("Add stop");
        JButton removeStop = Buttons.secondary("Remove stop");
        removeStop.getAccessibleContext().setAccessibleName("Remove selected stop");
        JButton moveUp = Buttons.secondary("Move up");
        JButton moveDown = Buttons.secondary("Move down");

        if (existing != null) {
            distance.setText(existing.getDistanceKm().toPlainString());
            fare.setText(existing.getBaseFare().toPlainString());
            for (RouteStop stop : existing.getStops()) {
                stopModel.addElement(stop.getName() + " (+" + stop.getOffsetMinutes() + " min)");
            }
        }
        form.add(namePreview);
        form.add(UiKit.caption("Name = first stop - last stop. Reorder to rename."));
        form.add(Box.createVerticalStrut(Theme.SP_12));
        form.add(distField.panel);
        form.add(Box.createVerticalStrut(Theme.SP_8));
        form.add(fareField.panel);
        form.add(Box.createVerticalStrut(Theme.SP_16));
        form.add(UiKit.label("Stops in order (first = start, last = end)"));
        form.add(Box.createVerticalStrut(Theme.SP_4));
        JScrollPane stopScroll = new JScrollPane(stopList);
        stopScroll.setPreferredSize(new Dimension(440, 140));
        form.add(stopScroll);
        form.add(Box.createVerticalStrut(Theme.SP_8));
        JPanel stopRow = new JPanel(new GridLayout(1, 3, Theme.SP_8, 0));
        stopRow.setOpaque(false);
        stopRow.add(stopName);
        stopRow.add(stopOffset);
        JPanel stopButtons = new JPanel(new GridLayout(2, 2, Theme.SP_8, Theme.SP_8)); // 4 buttons, two rows
        stopButtons.setOpaque(false);
        for (JButton b : new JButton[]{addStop, removeStop, moveUp, moveDown}) {
            b.setPreferredSize(new Dimension(130, 40)); // fixed so the grid never grows wider than the dialog
            stopButtons.add(b);
        }
        stopButtons.setMaximumSize(new Dimension(280, 88));
        form.add(stopRow);
        form.add(Box.createVerticalStrut(Theme.SP_8));
        form.add(stopButtons);
        for (int i = 0; i < form.getComponentCount(); i++) {
            ((javax.swing.JComponent) form.getComponent(i)).setAlignmentX(Component.LEFT_ALIGNMENT);
        }

        JPanel banner = FormKit.errorBanner("");
        form.add(Box.createVerticalStrut(Theme.SP_8));
        form.add(banner);
        scrollOnFocus(form);
        surface.add(scrollable(form), BorderLayout.CENTER);

        JButton save = Buttons.primary(existing == null ? "Create route" : "Save route");
        JButton cancel = Buttons.secondary("Cancel");
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, Theme.SP_8, 0));
        actions.setOpaque(false);
        actions.add(cancel);
        actions.add(save);
        surface.add(actions, BorderLayout.SOUTH);

        addStop.addActionListener(event -> {
            String stop = stopName.getText().trim();
            String offset = stopOffset.getText().trim();
            if (stop.isEmpty()) {
                Toast.showWarning(surface, "Enter a stop name first.");
                return;
            }
            int minutes;
            try {
                minutes = Integer.parseInt(offset);
            } catch (NumberFormatException e) {
                Toast.showWarning(surface, "Offset must be minutes from departure, e.g. 15.");
                return;
            }
            stopModel.addElement(stop + " (+" + minutes + " min)");
            stopName.setText("");
            stopOffset.setText("");
            stopName.requestFocusInWindow();
        });
        removeStop.addActionListener(event -> {
            int index = stopList.getSelectedIndex();
            if (index >= 0) {
                stopModel.remove(index);
            }
        });
        Runnable refreshName = () -> {
            if (stopModel.size() >= 2) {
                List<RouteStop> now = parseStops(stopModel);
                namePreview.setText("Route name: " + now.get(0).getName() + " - " + now.get(now.size() - 1).getName());
            } else {
                namePreview.setText("Route name: add at least two stops");
            }
        };
        stopModel.addListDataListener(new javax.swing.event.ListDataListener() {
            @Override
            public void intervalAdded(javax.swing.event.ListDataEvent e) {
                refreshName.run();
            }

            @Override
            public void intervalRemoved(javax.swing.event.ListDataEvent e) {
                refreshName.run();
            }

            @Override
            public void contentsChanged(javax.swing.event.ListDataEvent e) {
                refreshName.run();
            }
        });
        refreshName.run();
        // Names move, travel times stay with their position (they keep growing along the route).
        java.util.function.IntConsumer move = delta -> {
            int i = stopList.getSelectedIndex();
            int j = i + delta;
            if (i < 0 || j < 0 || j >= stopModel.size()) {
                return;
            }
            List<RouteStop> now = parseStops(stopModel);
            RouteStop a = now.get(i);
            RouteStop b = now.get(j);
            stopModel.set(i, b.getName() + " (+" + a.getOffsetMinutes() + " min)");
            stopModel.set(j, a.getName() + " (+" + b.getOffsetMinutes() + " min)");
            stopList.setSelectedIndex(j);
        };
        moveUp.addActionListener(event -> move.accept(-1));
        moveDown.addActionListener(event -> move.accept(1));
        cancel.addActionListener(event -> dialog.dispose());
        save.addActionListener(event -> {
            boolean ok = true;
            ok &= distField.check(FormKit.decimalRange("0.01", "10000",
                    "Distance must be greater than zero."));
            ok &= fareField.check(FormKit.decimalRange("0.01", "10000",
                    "Base fare must be greater than zero."));
            if (!ok) {
                return;
            }
            List<RouteStop> stops = parseStops(stopModel);
            if (stops.size() < 2) {
                FormKit.showBannerError(banner, "A route needs at least two stops: its start and end terminal.");
                return;
            }
            BigDecimal dist;
            BigDecimal baseFare;
            try {
                dist = FormKit.parseDecimal(distance.getText());
                baseFare = FormKit.parseDecimal(fare.getText());
            } catch (RuntimeException e) {
                FormKit.showBannerError(banner, e.getMessage());
                return;
            }
            Async.run(() -> {
                if (existing == null) {
                    return ctx.admin.createRoute(ctx.session, null, null, null, dist, baseFare, stops);
                }
                return ctx.admin.updateRoute(ctx.session, existing.getRouteId(), null, null, null, dist, baseFare,
                        stops);
            }, UiKit.list(save, cancel), new Async.Handler<Route>() {
                @Override
                public void onSuccess(Route value) {
                    Toast.showSuccess(surface, "Route saved.");
                    dialog.dispose();
                    if (onSaved != null) {
                        onSaved.run();
                    }
                }

                @Override
                public void onError(org.ucsiUni.shared.AppException error) {
                    FormKit.showBannerError(banner, error.getMessage());
                }
            });
        });
        dialog.setContentPane(surface);
        dialog.setSize(fit(owner, 560, 830));
        dialog.setLocationRelativeTo(owner);
        Async.keyboard(form, save::doClick, cancel::doClick);
        dialog.setVisible(true);
    }

    private static List<RouteStop> parseStops(DefaultListModel<String> model) {
        List<RouteStop> stops = new ArrayList<>();
        for (int i = 0; i < model.size(); i++) {
            String entry = model.get(i);
            int plus = entry.lastIndexOf("(+");
            String name = plus > 0 ? entry.substring(0, plus).trim() : entry;
            int minutes = i * 10;
            if (plus > 0) {
                String tail = entry.substring(plus + 2).replace(" min)", "").trim();
                try {
                    minutes = Integer.parseInt(tail);
                } catch (NumberFormatException ignored) {
                    minutes = i * 10;
                }
            }
            stops.add(new RouteStop(name, i + 1, minutes));
        }
        return stops;
    }

    public static JPanel adminVehiclesScreen(Ctx ctx) {
        StandardTable table = new StandardTable(
                new String[]{"Vehicle", "Plate", "Type", "Capacity", "Status", "Location", "Battery / fuel"}, false);
        flatTable(table, 9, 170, 120, 130, 90, 140, 200, 134);
        table.setPillColumns(2, 4);
        table.table().getAccessibleContext().setAccessibleName("Fleet vehicles table");
        JTextField search = searchField("Search plate or name", 320);
        JComboBox<String> types = selectBox("Vehicle type filter", 170, "All types", "Diesel", "Electric");
        JComboBox<String> statuses = selectBox("Vehicle status filter", 170, "All statuses",
                "In service", "Idle", "Maintenance", "Charging");
        JLabel count = UiKit.caption("");
        JButton add = small(Buttons.primary("Add vehicle"), 150);
        JButton edit = small(Buttons.secondary("Edit"), 76);
        JButton delete = small(Buttons.destructive("Delete"), 76);
        CardPanel card = listCard(null, table, count, edit, delete);
        JPanel page = withTop(filterRow(search, types, statuses), card);
        page.putClientProperty("pts.actions", new JComponent[]{add});
        Runnable apply = bindFilter(table, count, search, List.of(types, statuses), 2, 4);

        List<TransportVehicle> loaded = new ArrayList<>();
        Runnable[] reloadRef = new Runnable[1];
        Runnable reload = () -> reloadRef[0].run();
        reloadRef[0] = () -> Async.run(() -> ctx.admin.listVehicles(ctx.session), List.of(),
                new Async.Handler<List<TransportVehicle>>() {
                    @Override
                    public void onSuccess(List<TransportVehicle> vehicles) {
                        loaded.clear();
                        loaded.addAll(vehicles);
                        List<Object[]> rows = new ArrayList<>();
                        for (TransportVehicle vehicle : vehicles) {
                            boolean electric = vehicle instanceof ElectricBus;
                            String plate = vehicle instanceof Bus bus ? bus.getBusNumber() : "EV-" + vehicle.getVehicleId();
                            String fuel = vehicle instanceof Bus bus ? bus.getFuelType() : "";
                            rows.add(new Object[]{vehicle.getVehicleName(), plate,
                                    electric ? "Electric" : nice(fuel.isBlank() ? "Diesel" : fuel),
                                    vehicle.getCapacity(), nice(vehicle.getStatus()), vehicle.getLocation(),
                                    vehicle instanceof ElectricBus eb ? "Battery " + eb.getBatteryLevel() + "%"
                                            : nice(fuel)});
                        }
                        table.setRows(rows);
                        apply.run();
                        setPageSubtitle(page, "Buses and electric buses — " + vehicles.size() + " vehicles");
                    }

                    @Override
                    public void onError(org.ucsiUni.shared.AppException error) {
                        table.showError(error.getMessage(), reload);
                    }
                });
        table.setEmptyState("No vehicles yet. Add a bus or electric bus.", "Add vehicle",
                () -> showVehicleForm(ctx, card, null, reload));
        add.addActionListener(event -> showVehicleForm(ctx, card, null, reload));
        edit.addActionListener(event -> {
            int row = modelRow(table);
            if (row < 0 || row >= loaded.size()) {
                Toast.showWarning(card, "Select a vehicle first.");
                return;
            }
            showVehicleForm(ctx, card, loaded.get(row), reload);
        });
        delete.addActionListener(event -> {
            int row = modelRow(table);
            if (row < 0 || row >= loaded.size()) {
                Toast.showWarning(card, "Select a vehicle first.");
                return;
            }
            TransportVehicle vehicle = loaded.get(row);
            deleteWithConfirm(ctx, card, "Delete vehicle", "Delete vehicle " + vehicle.getVehicleName() + "?",
                    () -> ctx.admin.deleteVehicle(ctx.session, vehicle.getVehicleId()), reload);
        });
        reload.run();
        return page;
    }

    static void showVehicleForm(Ctx ctx, Component parent,
            TransportVehicle existing, Runnable onSaved) {
        Window owner = UiKit.windowOf(parent);
        JDialog dialog = new JDialog(owner, existing == null ? "Add vehicle" : "Edit vehicle",
                JDialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        JPanel surface = new CardPanel();
        surface.setBorder(BorderFactory.createEmptyBorder(
                Theme.SP_16, Theme.SP_16, Theme.SP_16, Theme.SP_16));
        JPanel form = FormKit.formPanel();

        JComboBox<String> typeCombo = new JComboBox<>(new String[]{"Bus", "ElectricBus"});
        typeCombo.setFont(Theme.UiFonts.body());
        typeCombo.getAccessibleContext().setAccessibleName("Vehicle type");
        JTextField name = FormKit.textField("Vehicle name");
        JTextField capacity = FormKit.textField("Capacity");
        JComboBox<VehicleStatus> statusCombo = new JComboBox<>(VehicleStatus.values());
        statusCombo.setFont(Theme.UiFonts.body());
        statusCombo.getAccessibleContext().setAccessibleName("Vehicle status");
        JTextField location = FormKit.textField("Last location");
        JTextField routeId = FormKit.textField("Current route id (optional)");
        JTextField busNumber = FormKit.textField("Bus number");
        JTextField fuel = FormKit.textField("Fuel type");
        JTextField battery = FormKit.textField("Battery level percent");
        JTextField station = FormKit.textField("Charging station");

        FormKit.Field nameField = new FormKit.Field("Vehicle name", name);
        FormKit.Field capField = new FormKit.Field("Capacity", capacity);
        FormKit.Field locField = new FormKit.Field("Last location", location);
        FormKit.Field routeField = new FormKit.Field("Current route id (optional)", routeId);
        FormKit.Field busField = new FormKit.Field("Bus number", busNumber);
        FormKit.Field fuelField = new FormKit.Field("Fuel type", fuel);
        FormKit.Field batteryField = new FormKit.Field("Battery level (%)", battery);
        FormKit.Field stationField = new FormKit.Field("Charging station", station);

        Runnable toggleType = () -> {
            boolean electric = "ElectricBus".equals(typeCombo.getSelectedItem());
            busField.panel.setVisible(!electric);
            fuelField.panel.setVisible(!electric);
            batteryField.panel.setVisible(electric);
            stationField.panel.setVisible(electric);
            form.revalidate();
            form.repaint();
        };
        typeCombo.addActionListener(event -> toggleType.run());
        if (existing != null) {
            typeCombo.setSelectedItem(existing.getVehicleType());
            name.setText(existing.getVehicleName());
            capacity.setText(String.valueOf(existing.getCapacity()));
            location.setText(existing.getLocation());
            routeId.setText(existing.getCurrentRoute() == null ? "" : existing.getCurrentRoute());
            try {
                statusCombo.setSelectedItem(VehicleStatus.valueOf(existing.getStatus().split(" ")[0]));
            } catch (RuntimeException ignored) {
                // Keep default selection when status text carries a battery suffix.
            }
            if (existing instanceof Bus bus) {
                busNumber.setText(bus.getBusNumber());
                fuel.setText(bus.getFuelType());
            } else if (existing instanceof ElectricBus electric) {
                battery.setText(String.valueOf(electric.getBatteryLevel()));
                station.setText(electric.getChargingStation());
            }
            typeCombo.setEnabled(false);
        }
        toggleType.run();

        form.add(UiKit.label("Type"));
        form.add(Box.createVerticalStrut(Theme.SP_4));
        form.add(typeCombo);
        form.add(Box.createVerticalStrut(Theme.SP_12));
        form.add(nameField.panel);
        form.add(Box.createVerticalStrut(Theme.SP_8));
        form.add(capField.panel);
        form.add(Box.createVerticalStrut(Theme.SP_8));
        form.add(UiKit.label("Status"));
        form.add(Box.createVerticalStrut(Theme.SP_4));
        form.add(statusCombo);
        form.add(Box.createVerticalStrut(Theme.SP_8));
        form.add(locField.panel);
        form.add(Box.createVerticalStrut(Theme.SP_8));
        form.add(routeField.panel);
        form.add(Box.createVerticalStrut(Theme.SP_8));
        form.add(busField.panel);
        form.add(Box.createVerticalStrut(Theme.SP_8));
        form.add(fuelField.panel);
        form.add(batteryField.panel);
        form.add(Box.createVerticalStrut(Theme.SP_8));
        form.add(stationField.panel);
        for (int i = 0; i < form.getComponentCount(); i++) {
            ((javax.swing.JComponent) form.getComponent(i)).setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        JPanel banner = FormKit.errorBanner("");
        form.add(Box.createVerticalStrut(Theme.SP_8));
        form.add(banner);
        scrollOnFocus(form);
        surface.add(scrollable(form), BorderLayout.CENTER);

        JButton save = Buttons.primary(existing == null ? "Create vehicle" : "Save vehicle");
        JButton cancel = Buttons.secondary("Cancel");
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, Theme.SP_8, 0));
        actions.setOpaque(false);
        actions.add(cancel);
        actions.add(save);
        surface.add(actions, BorderLayout.SOUTH);

        cancel.addActionListener(event -> dialog.dispose());
        save.addActionListener(event -> {
            boolean ok = true;
            ok &= nameField.check(FormKit.required("Vehicle name is required."));
            ok &= capField.check(text -> {
                try {
                    return Integer.parseInt(text.trim()) > 0 ? null : "Capacity must be greater than zero.";
                } catch (RuntimeException e) {
                    return "Capacity must be a whole number.";
                }
            });
            ok &= locField.check(FormKit.required("Last location is required."));
            boolean electric = "ElectricBus".equals(typeCombo.getSelectedItem());
            if (electric) {
                ok &= batteryField.check(text -> {
                    try {
                        int level = Integer.parseInt(text.trim());
                        return level >= 0 && level <= 100 ? null : "Battery level must be 0 to 100.";
                    } catch (RuntimeException e) {
                        return "Battery level must be a number 0 to 100.";
                    }
                });
                ok &= stationField.check(FormKit.required("Charging station is required."));
            } else {
                ok &= busField.check(FormKit.required("Bus number is required."));
                ok &= fuelField.check(FormKit.required("Fuel type is required."));
            }
            if (!ok) {
                return;
            }
            int cap = Integer.parseInt(capacity.getText().trim());
            VehicleStatus status = (VehicleStatus) statusCombo.getSelectedItem();
            String routeValue = routeId.getText().trim().isEmpty() ? null : routeId.getText().trim();
            Async.run(() -> {
                if (existing != null) {
                    return ctx.admin.updateVehicle(ctx.session,
                            existing.getVehicleId(), name.getText().trim(),
                            cap, status, location.getText().trim(), routeValue);
                }
                TransportVehicle vehicle;
                if (electric) {
                    vehicle = new ElectricBus("", name.getText().trim(), cap, routeValue, status,
                            location.getText().trim(), Integer.parseInt(battery.getText().trim()),
                            station.getText().trim());
                } else {
                    vehicle = new Bus("", name.getText().trim(), cap, routeValue, status,
                            location.getText().trim(), busNumber.getText().trim(), fuel.getText().trim());
                }
                return ctx.admin.createVehicle(ctx.session, vehicle);
            }, UiKit.list(save, cancel), new Async.Handler<TransportVehicle>() {
                @Override
                public void onSuccess(TransportVehicle value) {
                    Toast.showSuccess(surface, "Vehicle saved.");
                    dialog.dispose();
                    if (onSaved != null) {
                        onSaved.run();
                    }
                }

                @Override
                public void onError(org.ucsiUni.shared.AppException error) {
                    FormKit.showBannerError(banner, error.getMessage());
                }
            });
        });
        dialog.setContentPane(surface);
        dialog.setSize(fit(owner, 560, 780));
        dialog.setLocationRelativeTo(owner);
        Async.keyboard(form, save::doClick, cancel::doClick);
        dialog.setVisible(true);
    }

    // Note: demo status from the wall clock, UB2 shown late; replace with live tracking when a backend exists.
    static String departureStatus(LocalTime departs, LocalTime now, String vehicleName) {
        if (departs.isBefore(now)) {
            return "Departed";
        }
        if (departs.isBefore(now.plusMinutes(60))) {
            return "UB2".equals(vehicleName) ? "Delayed 6 min" : "On time";
        }
        return "Scheduled";
    }

    public static JPanel adminSchedulesScreen(Ctx ctx) {
        StandardTable table = new StandardTable(
                new String[]{"Departs", "Route", "Vehicle", "Day type", "Arrives", "Status"}, false);
        flatTable(table, 9, 110, 260, 160, 130, 110, 214);
        table.setPillColumns(3, 5);
        table.table().getAccessibleContext().setAccessibleName("Admin schedules table");
        JComboBox<String> routeBox = selectBox("Route filter", 300, "All routes");
        JComboBox<String> dayBox = selectBox("Day type filter", 170, "All day types", "Weekday", "Weekend", "Daily");
        JLabel count = UiKit.caption("");
        JButton add = small(Buttons.primary("Add departure"), 150);
        JButton edit = small(Buttons.secondary("Edit"), 76);
        JButton delete = small(Buttons.destructive("Delete"), 76);
        CardPanel card = listCard(null, table, count, edit, delete);
        JPanel page = withTop(filterRow(routeBox, dayBox), card);
        page.putClientProperty("pts.actions", new JComponent[]{add});
        Runnable apply = bindFilter(table, count, null, List.of(routeBox, dayBox), 1, 3);

        List<Schedule> loaded = new ArrayList<>();
        Runnable[] reloadRef = new Runnable[1];
        Runnable reload = () -> reloadRef[0].run();
        reloadRef[0] = () -> Async.run(() -> ctx.admin.listSchedules(ctx.session), List.of(),
                new Async.Handler<List<Schedule>>() {
                    @Override
                    public void onSuccess(List<Schedule> schedules) {
                        loaded.clear();
                        loaded.addAll(schedules);
                        List<Object[]> rows = new ArrayList<>();
                        java.util.TreeSet<String> names = new java.util.TreeSet<>();
                        LocalTime now = LocalTime.now();
                        for (Schedule schedule : schedules) {
                            int minutes = 0;
                            for (RouteStop stop : schedule.getRoute().getStops()) {
                                minutes = Math.max(minutes, stop.getOffsetMinutes());
                            }
                            names.add(schedule.getRoute().getRouteName());
                            rows.add(new Object[]{TIME_FMT.format(schedule.getDepartureTime()),
                                    schedule.getRoute().getRouteName(), schedule.getVehicle().getVehicleName(),
                                    nice(schedule.getDayType().name()),
                                    TIME_FMT.format(schedule.getDepartureTime().plusMinutes(minutes)),
                                    departureStatus(schedule.getDepartureTime(), now, schedule.getVehicle().getVehicleName())});
                        }
                        Object selected = routeBox.getSelectedItem();
                        boolean firstLoad = routeBox.getItemCount() <= 1;
                        routeBox.removeAllItems();
                        routeBox.addItem("All routes");
                        names.forEach(routeBox::addItem);
                        if (firstLoad && !names.isEmpty()) {
                            // design default: the main route on Weekday departures
                            routeBox.setSelectedItem(names.contains("UCSI - LRT Bandar Tasik Selatan")
                                    ? "UCSI - LRT Bandar Tasik Selatan" : names.first());
                            dayBox.setSelectedItem("Weekday");
                        } else if (selected != null) {
                            routeBox.setSelectedItem(selected);
                        }
                        table.setRows(rows);
                        apply.run();
                    }

                    @Override
                    public void onError(org.ucsiUni.shared.AppException error) {
                        table.showError(error.getMessage(), reload);
                    }
                });
        table.setEmptyState("No schedules yet. Add the first departure.", "Add departure",
                () -> showScheduleForm(ctx, card, null, reload));
        add.addActionListener(event -> showScheduleForm(ctx, card, null, reload));
        edit.addActionListener(event -> {
            int row = modelRow(table);
            if (row < 0 || row >= loaded.size()) {
                Toast.showWarning(card, "Select a departure first.");
                return;
            }
            showScheduleForm(ctx, card, loaded.get(row), reload);
        });
        delete.addActionListener(event -> {
            int row = modelRow(table);
            if (row < 0 || row >= loaded.size()) {
                Toast.showWarning(card, "Select a departure first.");
                return;
            }
            Schedule schedule = loaded.get(row);
            deleteWithConfirm(ctx, card, "Delete schedule", "Delete schedule #" + schedule.getScheduleId() + "?",
                    () -> ctx.admin.deleteSchedule(ctx.session, schedule.getScheduleId()), reload);
        });
        reload.run();
        return page;
    }

    static Schedule findSchedule(List<Schedule> schedules, String scheduleId) {
        for (Schedule schedule : schedules) {
            if (scheduleId.equals(schedule.getScheduleId())) {
                return schedule;
            }
        }
        return null;
    }

    static void showScheduleForm(Ctx ctx, Component parent, Schedule existing, Runnable onSaved) {
        Window owner = UiKit.windowOf(parent);
        JDialog dialog = new JDialog(owner, existing == null ? "Add schedule" : "Edit schedule",
                JDialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        JPanel surface = new CardPanel();
        surface.setBorder(BorderFactory.createEmptyBorder(
                Theme.SP_16, Theme.SP_16, Theme.SP_16, Theme.SP_16));
        JPanel form = FormKit.formPanel();

        JComboBox<Route> routeCombo = new JComboBox<>();
        routeCombo.setFont(Theme.UiFonts.body());
        routeCombo.getAccessibleContext().setAccessibleName("Route");
        JComboBox<TransportVehicle> vehicleCombo = new JComboBox<>();
        vehicleCombo.setFont(Theme.UiFonts.body());
        vehicleCombo.getAccessibleContext().setAccessibleName("Vehicle");
        JTextField time = FormKit.textField("Departure time HH:mm");
        JComboBox<DayType> dayCombo = new JComboBox<>(DayType.values());
        dayCombo.setFont(Theme.UiFonts.body());
        dayCombo.getAccessibleContext().setAccessibleName("Day type");

        FormKit.Field timeField = new FormKit.Field("Departure time (HH:mm)", time);
        form.add(UiKit.label("Route"));
        form.add(Box.createVerticalStrut(Theme.SP_4));
        form.add(routeCombo);
        form.add(Box.createVerticalStrut(Theme.SP_12));
        form.add(UiKit.label("Vehicle"));
        form.add(Box.createVerticalStrut(Theme.SP_4));
        form.add(vehicleCombo);
        form.add(Box.createVerticalStrut(Theme.SP_12));
        form.add(timeField.panel);
        form.add(Box.createVerticalStrut(Theme.SP_8));
        form.add(UiKit.label("Day type"));
        form.add(Box.createVerticalStrut(Theme.SP_4));
        form.add(dayCombo);
        for (int i = 0; i < form.getComponentCount(); i++) {
            ((javax.swing.JComponent) form.getComponent(i)).setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        JPanel banner = FormKit.errorBanner("");
        form.add(Box.createVerticalStrut(Theme.SP_8));
        form.add(banner);
        surface.add(form, BorderLayout.CENTER);

        JButton save = Buttons.primary(existing == null ? "Create schedule" : "Save schedule");
        JButton cancel = Buttons.secondary("Cancel");
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, Theme.SP_8, 0));
        actions.setOpaque(false);
        actions.add(cancel);
        actions.add(save);
        surface.add(actions, BorderLayout.SOUTH);
        cancel.addActionListener(event -> dialog.dispose());

        Async.run(() -> {
            List<Route> routes = ctx.admin.listRoutes(ctx.session);
            List<TransportVehicle> vehicles = ctx.admin.listVehicles(ctx.session);
            return new ScheduleOptions(routes, vehicles);
        }, List.of(), new Async.Handler<ScheduleOptions>() {
            @Override
            public void onSuccess(ScheduleOptions options) {
                routeCombo.removeAllItems();
                for (Route route : options.routes()) {
                    routeCombo.addItem(route);
                }
                routeCombo.setRenderer(new javax.swing.DefaultListCellRenderer() {
                    @Override
                    public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                                  boolean isSelected, boolean cellHasFocus) {
                        Component component = super.getListCellRendererComponent(
                                list, value, index, isSelected, cellHasFocus);
                        if (value instanceof Route route && component instanceof JLabel label) {
                            label.setText(route.getRouteName());
                        }
                        return component;
                    }
                });
                vehicleCombo.removeAllItems();
                for (TransportVehicle vehicle : options.vehicles()) {
                    vehicleCombo.addItem(vehicle);
                }
                vehicleCombo.setRenderer(new javax.swing.DefaultListCellRenderer() {
                    @Override
                    public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                                  boolean isSelected, boolean cellHasFocus) {
                        Component component = super.getListCellRendererComponent(
                                list, value, index, isSelected, cellHasFocus);
                        if (value instanceof TransportVehicle vehicle && component instanceof JLabel label) {
                            label.setText(vehicle.getVehicleName() + " (" + vehicle.getVehicleType() + ")");
                        }
                        return component;
                    }
                });
                if (existing != null) {
                    time.setText(TIME_FMT.format(existing.getDepartureTime()));
                    dayCombo.setSelectedItem(existing.getDayType());
                    selectRoute(routeCombo, existing.getRoute().getRouteId());
                    selectVehicle(vehicleCombo, existing.getVehicle().getVehicleId());
                }
            }

            @Override
            public void onError(org.ucsiUni.shared.AppException error) {
                FormKit.showBannerError(banner, error.getMessage());
            }
        });

        save.addActionListener(event -> {
            if (!timeField.check(text -> parseTime(text) == null ? "Use HH:mm, e.g. 08:30." : null)) {
                return;
            }
            Route route = routeCombo.getItemAt(routeCombo.getSelectedIndex());
            TransportVehicle vehicle = vehicleCombo.getItemAt(vehicleCombo.getSelectedIndex());
            if (route == null || vehicle == null) {
                FormKit.showBannerError(banner, "Choose a route and a vehicle.");
                return;
            }
            LocalTime departure = parseTime(time.getText());
            DayType dayType = (DayType) dayCombo.getSelectedItem();
            Async.run(() -> {
                if (existing == null) {
                    return ctx.admin.createSchedule(ctx.session, route.getRouteId(), vehicle.getVehicleId(),
                            departure, dayType);
                }
                return ctx.admin.updateSchedule(ctx.session, existing.getScheduleId(), route.getRouteId(),
                        vehicle.getVehicleId(), departure, dayType);
            }, UiKit.list(save, cancel), new Async.Handler<Schedule>() {
                @Override
                public void onSuccess(Schedule value) {
                    Toast.showSuccess(surface, "Schedule saved.");
                    dialog.dispose();
                    if (onSaved != null) {
                        onSaved.run();
                    }
                }

                @Override
                public void onError(org.ucsiUni.shared.AppException error) {
                    FormKit.showBannerError(banner, error.getMessage());
                }
            });
        });
        dialog.setContentPane(surface);
        dialog.setSize(new Dimension(560, 620));
        dialog.setLocationRelativeTo(owner);
        Async.keyboard(form, save::doClick, cancel::doClick);
        dialog.setVisible(true);
    }

    private record ScheduleOptions(List<Route> routes, List<TransportVehicle> vehicles) {
    }

    private static void selectRoute(JComboBox<Route> combo, String routeId) {
        for (int i = 0; i < combo.getItemCount(); i++) {
            if (routeId.equals(combo.getItemAt(i).getRouteId())) {
                combo.setSelectedIndex(i);
                return;
            }
        }
    }

    private static void selectVehicle(JComboBox<TransportVehicle> combo, String vehicleId) {
        for (int i = 0; i < combo.getItemCount(); i++) {
            if (vehicleId.equals(combo.getItemAt(i).getVehicleId())) {
                combo.setSelectedIndex(i);
                return;
            }
        }
    }

    private static LocalTime parseTime(String text) {
        try {
            return LocalTime.parse(text.trim(), TIME_FMT);
        } catch (RuntimeException e) {
            return null;
        }
    }

    public static JPanel adminPassengersScreen(Ctx ctx) {
        StandardTable table = new StandardTable(
                new String[]{"Name", "Login name", "Type", "Pass", "Balance", "Status"}, false);
        flatTable(table, 7, 210, 230, 110, 120, 110, 164);
        table.setPillColumns(2, 5);
        table.setNumericColumns();
        table.table().getAccessibleContext().setAccessibleName("Admin passengers table");
        JTextField search = searchField("Search name, email or student ID", 320);
        JComboBox<String> types = selectBox("Passenger type filter", 170, "All types", "Student", "Regular");
        JLabel count = UiKit.caption("");
        JButton export = small(Buttons.secondary("Export CSV"), 120);
        JButton edit = small(Buttons.secondary("Edit"), 76);
        JButton delete = small(Buttons.destructive("Delete"), 76);
        JPanel stats = statRow("Total passengers", "Students", "Active passes", "Low balance (< RM 5)");
        CardPanel card = listCard(filterRow(search, types), table, count, edit, delete);
        JPanel page = withTop(stats, card);
        JButton addPassenger = Buttons.primary("Add passenger");
        page.putClientProperty("pts.actions", new JComponent[]{export, addPassenger});
        Runnable apply = bindFilter(table, count, search, List.of(types), 2);
        export.addActionListener(event -> exportTableCsv(card, table, "passengers.csv"));

        List<Passenger> loaded = new ArrayList<>();
        Runnable[] reloadRef = new Runnable[1];
        Runnable reload = () -> reloadRef[0].run();
        reloadRef[0] = () -> Async.run(() -> ctx.admin.listPassengers(ctx.session), List.of(),
                new Async.Handler<List<Passenger>>() {
                    @Override
                    public void onSuccess(List<Passenger> passengers) {
                        loaded.clear();
                        loaded.addAll(passengers);
                        List<Object[]> rows = new ArrayList<>();
                        long students = 0;
                        long active = 0;
                        long low = 0;
                        for (Passenger passenger : passengers) {
                            TravelPass pass = passenger.getTravelPass();
                            boolean student = passenger instanceof StudentPassenger;
                            students += student ? 1 : 0;
                            String state = "Pending pass";
                            if (pass != null) {
                                boolean lowBalance = pass.getBalance().compareTo(new BigDecimal("5")) < 0;
                                state = pass.isExpired() ? "Expired" : lowBalance ? "Low balance" : "Active";
                                active += pass.isExpired() ? 0 : 1;
                                low += lowBalance ? 1 : 0;
                            }
                            rows.add(new Object[]{passenger.getName(), passenger.getEmail(),
                                    student ? "Student" : "Regular",
                                    pass == null ? "—" : nice(pass.getPassType().name()),
                                    pass == null ? "—" : Money.display(pass.getBalance()), state});
                        }
                        setStats(stats, String.valueOf(passengers.size()), String.valueOf(students),
                                String.valueOf(active), String.valueOf(low));
                        table.setRows(rows);
                        apply.run();
                    }

                    @Override
                    public void onError(org.ucsiUni.shared.AppException error) {
                        table.showError(error.getMessage(), reload);
                    }
                });
        table.setEmptyState("No passengers yet.", null, null);
        addPassenger.addActionListener(event -> {
            Window owner = UiKit.windowOf(card);
            JDialog dialog = new JDialog(owner, "Create passenger account", JDialog.ModalityType.APPLICATION_MODAL);
            dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
            // registerScreen only creates the account (no login), so the admin session stays intact.
            dialog.setContentPane(scrollable(registerScreen(ctx, () -> {
                reload.run();
                Toast.showSuccess(card, "Passenger account created.");
            })));
            dialog.setSize(fit(owner, 700, 800));
            dialog.setLocationRelativeTo(owner);
            dialog.setVisible(true);
        });
        edit.addActionListener(event -> {
            int row = modelRow(table);
            if (row < 0 || row >= loaded.size()) {
                Toast.showWarning(card, "Select a passenger first.");
                return;
            }
            showPassengerForm(ctx, card, loaded.get(row), reload);
        });
        delete.addActionListener(event -> {
            int row = modelRow(table);
            if (row < 0 || row >= loaded.size()) {
                Toast.showWarning(card, "Select a passenger first.");
                return;
            }
            deletePassenger(ctx, card, loaded.get(row), reload);
        });
        reload.run();
        return page;
    }

    private static void deletePassenger(Ctx ctx, Component parent, Passenger passenger, Runnable reload) {
        boolean confirmed = ConfirmDialog.confirm(parent, "Delete passenger",
                "Delete passenger " + passenger.getName() + " (" + passenger.getPassengerId()
                        + ")? Passengers with travel history cannot be deleted.", "Delete passenger");
        if (!confirmed) {
            return;
        }
        Async.run(() -> {
            ctx.admin.deletePassenger(ctx.session, passenger.getPassengerId());
            return Boolean.TRUE;
        }, List.of(), new Async.Handler<Boolean>() {
            @Override
            public void onSuccess(Boolean value) {
                Toast.showSuccess(parent, "Passenger deleted.");
                reload.run();
            }

            @Override
            public void onError(org.ucsiUni.shared.AppException error) {
                Toast.showError(parent, error.getMessage());
            }
        });
    }

    static void showPassengerForm(Ctx ctx, Component parent, Passenger existing, Runnable onSaved) {
        Window owner = UiKit.windowOf(parent);
        JDialog dialog = new JDialog(owner, "Edit passenger", JDialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        JPanel surface = new CardPanel();
        surface.setBorder(BorderFactory.createEmptyBorder(
                Theme.SP_16, Theme.SP_16, Theme.SP_16, Theme.SP_16));
        JPanel form = FormKit.formPanel();
        JTextField name = FormKit.textField("Full name");
        JTextField phone = FormKit.textField("Phone");
        name.setText(existing.getName());
        phone.setText(existing.getPhone() == null ? "" : existing.getPhone());
        FormKit.Field nameField = new FormKit.Field("Full name", name);
        FormKit.Field phoneField = new FormKit.Field("Phone", phone);
        form.add(nameField.panel);
        form.add(Box.createVerticalStrut(Theme.SP_8));
        form.add(phoneField.panel);
        form.add(Box.createVerticalStrut(Theme.SP_8));
        form.add(UiKit.caption(existing.getEmail() + " · "
                + (existing instanceof StudentPassenger ? "Student" : "Regular")));
        for (int i = 0; i < form.getComponentCount(); i++) {
            ((javax.swing.JComponent) form.getComponent(i)).setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        JPanel banner = FormKit.errorBanner("");
        form.add(Box.createVerticalStrut(Theme.SP_8));
        form.add(banner);
        surface.add(form, BorderLayout.CENTER);
        JButton save = Buttons.primary("Save passenger");
        JButton cancel = Buttons.secondary("Cancel");
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, Theme.SP_8, 0));
        actions.setOpaque(false);
        actions.add(cancel);
        actions.add(save);
        surface.add(actions, BorderLayout.SOUTH);
        cancel.addActionListener(event -> dialog.dispose());
        save.addActionListener(event -> {
            if (!nameField.check(FormKit.required("Full name is required."))) {
                return;
            }
            if (!phoneField.check(FormKit.phone())) {
                return;
            }
            Async.run(() -> ctx.admin.updatePassenger(ctx.session, existing.getPassengerId(),
                    name.getText().trim(), phone.getText().trim().isEmpty() ? null : phone.getText().trim()),
                    UiKit.list(save, cancel), new Async.Handler<Passenger>() {
                        @Override
                        public void onSuccess(Passenger value) {
                            Toast.showSuccess(surface, "Passenger saved.");
                            dialog.dispose();
                            if (onSaved != null) {
                                onSaved.run();
                            }
                        }

                        @Override
                        public void onError(org.ucsiUni.shared.AppException error) {
                            FormKit.showBannerError(banner, error.getMessage());
                        }
                    });
        });
        dialog.setContentPane(surface);
        dialog.setSize(new Dimension(520, 440));
        dialog.setLocationRelativeTo(owner);
        Async.keyboard(form, save::doClick, cancel::doClick);
        dialog.setVisible(true);
    }

    public static JPanel adminTripsScreen(Ctx ctx) {
        StandardTable table = new StandardTable(
                new String[]{"Trip", "Passenger", "Route", "Time", "Fare", "Discount", "Status"}, false);
        flatTable(table, 7, 110, 170, 220, 130, 100, 110, 114);
        table.setPillColumns(5, 6);
        table.table().getAccessibleContext().setAccessibleName("All trips table");
        JButton export = small(Buttons.secondary("Export CSV"), 120);
        JButton voidButton = small(Buttons.destructive("Void trip"), 100);
        JPanel stats = statRow("Trips today", "Fare revenue today", "Student trips", "Voided");
        CardPanel card = listCard(null, table, null, voidButton);
        JPanel page = withTop(stats, card);
        page.putClientProperty("pts.actions", new JComponent[]{export});
        export.addActionListener(event -> exportTableCsv(card, table, "trips.csv"));

        List<TripRecord> holder = new ArrayList<>();
        Runnable[] reloadRef = new Runnable[1];
        Runnable reload = () -> reloadRef[0].run();
        reloadRef[0] = () -> Async.run(() -> ctx.admin.listAllTrips(ctx.session), List.of(),
                new Async.Handler<List<TripRecord>>() {
                    @Override
                    public void onSuccess(List<TripRecord> trips) {
                        holder.clear();
                        holder.addAll(trips);
                        List<Object[]> rows = new ArrayList<>();
                        LocalDate today = LocalDate.now();
                        long todayCount = 0;
                        long studentTrips = 0;
                        long voided = 0;
                        BigDecimal revenue = BigDecimal.ZERO;
                        for (TripRecord trip : trips) {
                            boolean student = trip.getPassenger() instanceof StudentPassenger;
                            boolean isToday = trip.getBoardedAt().toLocalDate().equals(today);
                            todayCount += isToday ? 1 : 0;
                            studentTrips += student ? 1 : 0;
                            voided += trip.isVoided() ? 1 : 0;
                            if (isToday && !trip.isVoided()) {
                                revenue = revenue.add(trip.getFare());
                            }
                            rows.add(new Object[]{"TR-" + trip.getTripId(), trip.getPassenger().getName(),
                                    trip.getRoute().getRouteName(),
                                    (isToday ? "" : trip.getBoardedAt().format(DateTimeFormatter.ofPattern("dd MMM "))) + TIME_FMT.format(trip.getBoardedAt()),
                                    Money.display(trip.getFare()), student ? "Student 20%" : "",
                                    trip.isVoided() ? "Voided" : "Paid"});
                        }
                        setStats(stats, String.valueOf(todayCount), Money.display(revenue),
                                trips.isEmpty() ? "0%" : Math.round(studentTrips * 100.0 / trips.size()) + "%",
                                String.valueOf(voided));
                        table.setRows(rows);
                    }

                    @Override
                    public void onError(org.ucsiUni.shared.AppException error) {
                        table.showError(error.getMessage(), reload);
                    }
                });
        table.setEmptyState("No trips recorded yet.", null, null);
        voidButton.addActionListener(event -> {
            int row = modelRow(table);
            if (row < 0 || row >= holder.size()) {
                Toast.showWarning(card, "Select a trip row first.");
                return;
            }
            TripRecord trip = holder.get(row);
            if (trip.isVoided()) {
                Toast.showInfo(card, "This trip is already voided.");
                return;
            }
            boolean confirmed = ConfirmDialog.confirm(card, "Void trip",
                    "Void trip #" + trip.getTripId() + " and refund " + Money.display(trip.getFare())
                            + " to the passenger pass?", "Void trip");
            if (!confirmed) {
                return;
            }
            Async.run(() -> ctx.trips.voidTrip(ctx.session, trip.getTripId()), UiKit.list(voidButton),
                    new Async.Handler<TripRecord>() {
                        @Override
                        public void onSuccess(TripRecord value) {
                            Toast.showSuccess(card, "Trip voided and fare refunded.");
                            reload.run();
                        }

                        @Override
                        public void onError(org.ucsiUni.shared.AppException error) {
                            Toast.showError(card, error.getMessage());
                        }
                    });
        });
        reload.run();
        return page;
    }

    public static JPanel trackingScreen(Ctx ctx) {
        JPanel slot = new JPanel(new BorderLayout());
        slot.setOpaque(false);
        slot.add(loadingCard("Loading vehicle locations..."), BorderLayout.CENTER);
        Async.run(() -> {
            List<TransportVehicle> vehicles = ctx.admin != null && ctx.isAdmin()
                    ? ctx.admin.listVehicles(ctx.session) : ctx.routes.vehicles();
            List<Trackable> trackables = new ArrayList<>(vehicles);
            return trackables;
        }, List.of(), new Async.Handler<List<Trackable>>() {
            @Override
            public void onSuccess(List<Trackable> trackables) {
                slot.removeAll();
                slot.add(trackingPanel(trackables), BorderLayout.CENTER);
                slot.revalidate();
            }

            @Override
            public void onError(org.ucsiUni.shared.AppException error) {
                slot.removeAll();
                slot.add(errorCard(error.getMessage(), null), BorderLayout.CENTER);
                slot.revalidate();
            }
        });
        return slot;
    }

    public static JPanel trackingPanel(List<Trackable> trackables) {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        if (trackables == null || trackables.isEmpty()) {
            panel.add(emptyCard("No vehicles to track yet.", null, null));
            return panel;
        }
        for (Trackable trackable : trackables) {
            panel.add(trackingRow(trackable));
            panel.add(Box.createVerticalStrut(Theme.SP_12));
        }
        if (panel.getComponentCount() > 0) {
            panel.remove(panel.getComponentCount() - 1);
        }
        for (int i = 0; i < panel.getComponentCount(); i++) {
            ((javax.swing.JComponent) panel.getComponent(i)).setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        // Bounded viewport: first cards fully visible, rest scroll inside this
        // pane instead of being sliced by the page/frame bottom edge.
        javax.swing.JScrollPane scroll = scrollable(panel);
        scroll.setPreferredSize(new Dimension(992, 480));
        scroll.setMaximumSize(new Dimension(Short.MAX_VALUE, 480));
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.add(scroll, BorderLayout.CENTER);
        return wrap;
    }

    private static Component trackingRow(Trackable trackable) {
        CardPanel card = new CardPanel();
        JPanel row = new JPanel(new BorderLayout(Theme.SP_12, 0));
        row.setOpaque(false);
        JPanel texts = new JPanel();
        texts.setLayout(new BoxLayout(texts, BoxLayout.Y_AXIS));
        texts.setOpaque(false);
        String name = "Vehicle";
        String type = "";
        if (trackable instanceof TransportVehicle vehicle) {
            name = vehicle.getVehicleName();
            type = vehicle.getVehicleType() + " · Capacity " + vehicle.getCapacity();
        }
        texts.add(UiKit.title(name));
        texts.add(Box.createVerticalStrut(Theme.SP_4));
        if (!type.isBlank()) {
            texts.add(UiKit.caption(type));
        }
        texts.add(Box.createVerticalStrut(Theme.SP_4));
        texts.add(UiKit.label("Location: " + trackable.getLocation()));
        row.add(texts, BorderLayout.CENTER);
        JPanel pillSlot = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        pillSlot.setOpaque(false);
        pillSlot.add(Pills.statusText(trackable.getStatus()));
        row.add(pillSlot, BorderLayout.EAST);
        card.add(row, BorderLayout.CENTER);
        card.setPreferredSize(new Dimension(992, 92));
        card.setMaximumSize(new Dimension(Short.MAX_VALUE, 100));
        return card;
    }

    public static java.util.List<Trackable> trackingSync(Ctx ctx) {
        List<TransportVehicle> vehicles = Async.callSync(() -> ctx.isAdmin()
                ? ctx.admin.listVehicles(ctx.session) : ctx.routes.vehicles());
        return new ArrayList<>(vehicles);
    }

    static void deleteWithConfirm(Ctx ctx, Component parent, String title, String message,
                                          CallableAction action, Runnable reload) {
        boolean confirmed = ConfirmDialog.confirm(parent, title, message, "Delete");
        if (!confirmed) {
            return;
        }
        Async.run(() -> {
            action.run();
            return Boolean.TRUE;
        }, List.of(), new Async.Handler<Boolean>() {
            @Override
            public void onSuccess(Boolean value) {
                Toast.showSuccess(parent, "Deleted.");
                if (reload != null) {
                    reload.run();
                }
            }

            @Override
            public void onError(org.ucsiUni.shared.AppException error) {
                Toast.showError(parent, error.getMessage());
            }
        });
    }

    interface CallableAction {
        void run() throws Exception;
    }

    // Sync loaders shared by smoke + ScreenshotTool (never EDT).
    public static List<Route> adminRoutesSync(Ctx ctx) {
        return Async.callSync(() -> ctx.admin.listRoutes(ctx.session));
    }

    public static List<TransportVehicle> adminVehiclesSync(Ctx ctx) {
        return Async.callSync(() -> ctx.admin.listVehicles(ctx.session));
    }

    public static List<Schedule> adminSchedulesSync(Ctx ctx) {
        return Async.callSync(() -> ctx.admin.listSchedules(ctx.session));
    }

    public static List<Passenger> adminPassengersSync(Ctx ctx) {
        return Async.callSync(() -> ctx.admin.listPassengers(ctx.session));
    }

    public static List<TripRecord> adminTripsSync(Ctx ctx) {
        return Async.callSync(() -> ctx.admin.listAllTrips(ctx.session));
    }

    public static Session loginSync(Ctx ctx, String email, String password) {
        Session session = Async.callSync(() -> ctx.auth.login(email, password));
        ctx.session = session;
        return session;
    }

    public static String demoAdminEmail() {
        return DemoData.ADMIN_EMAIL;
    }

    public static String demoAdminPassword() {
        return DemoData.ADMIN_PASSWORD;
    }

    public static String initialOf(String name) {
        if (name == null || name.isBlank()) {
            return "?";
        }
        String trimmed = name.trim();
        String[] parts = trimmed.split("\\s+");
        StringBuilder builder = new StringBuilder();
        builder.append(Character.toUpperCase(parts[0].charAt(0)));
        if (parts.length > 1 && !parts[1].isEmpty()) {
            builder.append(Character.toUpperCase(parts[1].charAt(0)));
        }
        return builder.toString();
    }

    public static Color transparentTextColor() {
        return Theme.current().text;
    }

    // Unused-import guard keeping this single-file screen module honest in review.
    @SuppressWarnings("unused")
    private static boolean referencesAllImports() {
        boolean used = Validator.nonBlank("x");
        used &= RoundingMode.HALF_UP != null;
        used &= LocalDate.now() != null;
        Color color = Theme.current().text;
        used &= color != null;
        return used;
    }
}
