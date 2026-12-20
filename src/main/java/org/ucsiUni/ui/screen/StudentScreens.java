package org.ucsiUni.ui.screen;

import org.ucsiUni.core.model.Passenger;
import org.ucsiUni.core.model.TravelPass;
import org.ucsiUni.core.service.OperationsService;
import org.ucsiUni.core.service.OperationsService.NearStop;
import org.ucsiUni.core.service.OperationsService.PassExtras;
import org.ucsiUni.core.service.OperationsService.StepState;
import org.ucsiUni.core.service.OperationsService.VerifStep;
import org.ucsiUni.ui.component.Buttons;
import org.ucsiUni.ui.component.CardPanel;
import org.ucsiUni.ui.component.FormKit;
import org.ucsiUni.ui.component.PassCardPanel;
import org.ucsiUni.ui.component.Pills;
import org.ucsiUni.ui.component.UiKit;
import org.ucsiUni.ui.theme.Theme;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

final class StudentScreens {

    /** Design text "Home · Taman Connaught" is wider than the 204px field at 14px; 13px fits. */
    private static javax.swing.JTextField homeField() {
        javax.swing.JTextField f = new javax.swing.JTextField("Home · Taman Connaught");
        f.setFont(f.getFont().deriveFont(13f));
        f.setToolTipText(f.getText());
        return f;
    }


    static {
        // "pass" is registered by PassengerScreens, which delegates to studentPass for students.
        ScreenRegistry.register("verification", StudentScreens::verification);
    }

    private StudentScreens() {
    }

    /** Complete page. Pass/balance are real (ctx.passenger()); extras are demo (ctx.feeds). */
    static JComponent studentPass(Screens.Ctx ctx) {
        Theme t = Theme.current();
        Passenger p = ctx.passenger();
        org.ucsiUni.core.model.StudentPassenger sp0 = p instanceof org.ucsiUni.core.model.StudentPassenger s ? s : null;
        PassExtras x = ctx.feeds.studentPassExtras(ctx.displayName(), sp0 == null ? null : sp0.getUniversity(),
                sp0 == null ? null : sp0.getStudentId());
        TravelPass pass = p == null ? null : p.getTravelPass();
        String name = ctx.displayName().isBlank() ? x.holderName() : ctx.displayName();

        String balance = pass == null ? x.balance() : "RM " + pass.getBalance().setScale(2, java.math.RoundingMode.HALF_UP);
        String valid = pass == null ? x.validUntil() : validity(pass);
        JComponent passSlot = passCard(t, name, x.institution() + " · ID " + x.studentId(), balance, valid);

        JPanel grid = new JPanel(new GridBagLayout());
        grid.setOpaque(false);
        add(grid, passSlot, 0, 0, 1, 504, 196);
        add(grid, homeToCampus(ctx, x), 1, 0, 1, 460, 196);
        add(grid, fareCard(t, x), 0, 1, 1, 504, 200);
        add(grid, nearestCard(ctx), 1, 1, 2, 460, 396);
        add(grid, statusCard(t, x), 0, 2, 1, 504, 176);

        JPanel top = new JPanel(new BorderLayout()); // pins the grid to the top (no vertical centring)
        top.setOpaque(false);
        top.add(grid, BorderLayout.NORTH);
        top.setBorder(new EmptyBorder(2, 0, 0, 0)); // header block is 2px shorter than design
        // No purchase for students: once verified the pass is open, they only top up. Before that: go verify.
        JButton passBtn = Buttons.primary(pass == null ? "Get verified to activate" : "Top up");
        passBtn.getAccessibleContext().setAccessibleName(pass == null ? "Get verified" : "Top up pass");
        passBtn.addActionListener(e -> {
            if (pass == null) {
                reopen(passBtn, "Verification");
            } else {
                PassengerScreens.topUpPrompt(ctx, passBtn, () -> reopen(passBtn, "My student pass"));
            }
        });
        JPanel page = Screens.page("Student travel", "Concession fares on every route · 20% off", top, passBtn);
        addHeaderPill(page, Pills.tone(x.statusLabel(), Theme.Tone.OK));
        return page;
    }

    /** Re-opens a sidebar page so it reloads from the database. */
    static void reopen(Component from, String label) {
        java.awt.Window w = javax.swing.SwingUtilities.getWindowAncestor(from);
        java.util.Deque<Component> todo = new java.util.ArrayDeque<>();
        todo.add(w == null ? from : w);
        while (!todo.isEmpty()) {
            Component c = todo.poll();
            if (c instanceof javax.swing.AbstractButton b && label.equals(b.getText())) {
                b.doClick();
                return;
            }
            if (c instanceof java.awt.Container k) {
                todo.addAll(java.util.Arrays.asList(k.getComponents()));
            }
        }
    }

    private static String validity(TravelPass pass) {
        long days = ChronoUnit.DAYS.between(LocalDate.now(), pass.getExpiryDate());
        return "Valid until " + pass.getExpiryDate() + (days < 0 ? " · expired" : " · " + days + " days left");
    }

    /** Design pass_card: accent gradient, QR placeholder; real name/balance/expiry. */
    private static JComponent passCard(Theme t, String name, String line, String balance, String valid) {
        JPanel c = new JPanel(null) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setPaint(new java.awt.GradientPaint(0, 0, t.passGradStart, getWidth(), getHeight(), t.passGradEnd));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 28, 28);
                int q = 116;
                int qx = getWidth() - q - 24;
                g2.setColor(t.surface);
                g2.fillRoundRect(qx, 24, q, q, 20, 20);
                g2.setColor(t.text);
                java.util.Random r = new java.util.Random(7);
                for (int i = 0; i < 9; i++) {
                    for (int j = 0; j < 9; j++) {
                        if ((i < 3 && j < 3) || (i < 3 && j > 5) || (i > 5 && j < 3) || r.nextDouble() < 0.45) {
                            g2.fillRect(qx + 8 + Math.round(i * 11.1f), 32 + Math.round(j * 11.1f), 11, 11);
                        }
                    }
                }
                g2.dispose();
            }

            @Override
            public void doLayout() {
                int w = getWidth() - 48;
                for (int i = 0; i < getComponentCount(); i++) {
                    JComponent k = (JComponent) getComponent(i);
                    Dimension d = k.getPreferredSize();
                    int base = (int) k.getClientProperty("y");
                    k.setBounds(24, base - k.getBaseline(w, d.height), w, d.height);
                }
            }
        };
        c.setOpaque(false);
        c.getAccessibleContext().setAccessibleName("Student concession pass, " + name + ", balance " + balance);
        String[] txt = {"STUDENT CONCESSION PASS", name, line, balance, valid};
        int[] ys = {36, 70, 94, 144, 168}; // design baselines (y + n)
        int[] sz = {12, 22, 13, 30, 12};
        int[] st = {java.awt.Font.BOLD, java.awt.Font.BOLD, java.awt.Font.PLAIN, java.awt.Font.BOLD, java.awt.Font.PLAIN};
        for (int i = 0; i < txt.length; i++) {
            JLabel l = new JLabel(txt[i]);
            l.setFont(Theme.UiFonts.of(st[i], sz[i]));
            l.setForeground(i == 1 || i == 3 ? t.onPass : t.onPassMuted);
            l.putClientProperty("y", ys[i]);
            c.add(l);
        }
        return c;
    }

    private static void add(JPanel grid, Component c, int x, int y, int rows, int widthW, int height) {
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = x;
        g.gridy = y;
        g.gridheight = rows;
        g.weightx = widthW;
        g.weighty = 0;
        g.fill = GridBagConstraints.BOTH;
        g.anchor = GridBagConstraints.NORTH;
        g.insets = new Insets(0, x == 0 ? 0 : 10, Theme.SP_20, x == 0 ? 10 : 0);
        JComponent jc = (JComponent) c;
        jc.setMinimumSize(new Dimension(0, height)); // weights shrink the column instead of overflowing
        jc.setPreferredSize(new Dimension(widthW, height));
        grid.add(c, g);
    }

    private static void addHeaderPill(JPanel page, JComponent pill) {
        BorderLayout bl = (BorderLayout) page.getLayout();
        Component north = bl.getLayoutComponent(BorderLayout.NORTH);
        page.remove(north);
        JPanel row = new JPanel(new BorderLayout());
        row.setOpaque(false);
        row.add(north, BorderLayout.CENTER);
        JPanel east = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        east.setOpaque(false);
        east.setBorder(new EmptyBorder(12, 0, 0, 0));
        east.setPreferredSize(new Dimension(pill.getPreferredSize().width, 0)); // height 0: do not grow the header
        east.add(pill);
        row.add(east, BorderLayout.EAST);
        page.add(row, BorderLayout.NORTH);
    }

    private static CardPanel titled(String title) {
        CardPanel card = new CardPanel();
        card.setBorder(new EmptyBorder(18, Theme.SP_20, Theme.SP_20, Theme.SP_20)); // title baseline = y+34
        JLabel l = UiKit.title(title);
        card.add(l, BorderLayout.NORTH);
        return card;
    }

    private static JComponent homeToCampus(Screens.Ctx ctx, PassExtras x) {
        CardPanel card = new CardPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(new EmptyBorder(16, Theme.SP_20, Theme.SP_20, Theme.SP_20));
        JLabel title = UiKit.title("Home to campus");
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(title);
        card.add(Box.createVerticalStrut(7));
        FormKit.Field from = new FormKit.Field("From", homeField());
        from.input.setFont(from.input.getFont().deriveFont(13f)); // Field resets the font; 13px fits 204px
        FormKit.Field to = new FormKit.Field("To", new javax.swing.JTextField(x.institution()));
        JPanel fields = new JPanel(new GridLayout(1, 2, Theme.SP_12, 0));
        fields.setOpaque(false);
        fields.add(from.panel);
        fields.add(to.panel);
        JButton find = Buttons.primary("Find student routes");
        find.setPreferredSize(Screens.fit(find, 100, 44)); // design h=44
        find.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        find.setAlignmentX(Component.LEFT_ALIGNMENT);
        fields.setAlignmentX(Component.LEFT_ALIGNMENT);
        find.addActionListener(e -> {
            String f = from.text();
            String d = to.text();
            if (f.isEmpty() || d.isEmpty()) {
                from.check(FormKit.required("Enter From and To"));
                to.check(FormKit.required("Enter From and To"));
                return;
            }
            var found = ctx.feeds.plan(f, d, "Today", ctx.feeds.updatedAt());
            if (found.isEmpty()) {
                ctx.toastWarning(find, "No direct bus from " + f + " to " + d + " today.");
                return;
            }
            OperationsService.SuggestedRoute r = found.get(0);
            ctx.toastSuccess(find, r.times() + " · " + r.detail() + " · " + r.price());
        });
        card.add(fields);
        card.add(find);
        return card;
    }

    private static JComponent fareCard(Theme t, PassExtras x) {
        CardPanel card = titled("Fare comparison");
        JLabel std = UiKit.caption("Standard fare");
        JLabel stdVal = new JLabel(x.standardFare()) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                java.awt.FontMetrics fm = getFontMetrics(getFont());
                int w = fm.stringWidth(getText());
                int y = getInsets().top + fm.getAscent() - fm.getAscent() / 4;
                g.setColor(getForeground());
                g.fillRect(0, y, w, 2); // design line-through, 2px
            }
        };
        stdVal.setFont(Theme.UiFonts.of(java.awt.Font.BOLD, 24));
        stdVal.setForeground(t.textFaint);
        JLabel mine = UiKit.caption("Your student fare");
        JLabel mineVal = new JLabel(x.studentFare());
        mineVal.setFont(Theme.UiFonts.of(java.awt.Font.BOLD, 24));
        mineVal.setForeground(t.accent);
        JPanel boxes = new JPanel(new GridLayout(1, 2, Theme.SP_16, 0));
        boxes.setOpaque(false);
        boxes.add(fareBox(t.border, 1, std, stdVal));
        boxes.add(fareBox(t.accent, 2, mine, mineVal));
        JPanel body = new JPanel(new BorderLayout(0, 22));
        body.setOpaque(false);
        boxes.setPreferredSize(new Dimension(100, 84)); // design box h=84
        body.add(boxes, BorderLayout.NORTH);
        JPanel noteWrap = new JPanel(new BorderLayout());
        noteWrap.setOpaque(false);
        noteWrap.add(UiKit.caption(x.fareNote()), BorderLayout.NORTH);
        body.add(noteWrap, BorderLayout.CENTER);
        card.add(body, BorderLayout.CENTER);
        return card;
    }

    private static JPanel fareBox(Color border, int stroke, JLabel caption, JLabel value) {
        Theme t = Theme.current();
        JPanel box = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(t.surface);
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 20, 20);
                g2.setColor(border);
                g2.setStroke(new BasicStroke(stroke));
                g2.drawRoundRect(stroke / 2, stroke / 2, getWidth() - 1 - stroke, getHeight() - 1 - stroke, 20, 20);
                g2.dispose();
            }
        };
        box.setOpaque(false);
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        box.setBorder(new EmptyBorder(Theme.SP_12, Theme.SP_16, Theme.SP_12, Theme.SP_16));
        caption.setAlignmentX(Component.LEFT_ALIGNMENT);
        value.setAlignmentX(Component.LEFT_ALIGNMENT);
        box.add(caption);
        box.add(Box.createVerticalStrut(11));
        box.add(value);
        return box;
    }

    private static JComponent nearestCard(Screens.Ctx ctx) {
        Theme t = Theme.current();
        CardPanel card = new CardPanel();
        JPanel head = new JPanel(new BorderLayout(0, Theme.SP_4));
        head.setOpaque(false);
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(UiKit.title("Nearest stops"), BorderLayout.CENTER);
        top.add(pillBox(Theme.Tone.OK, "● GPS demo"), BorderLayout.EAST);
        head.add(top, BorderLayout.NORTH);
        head.add(UiKit.caption("Your location: " + ctx.feeds.userLocation() + " (demo)"), BorderLayout.CENTER);
        card.add(head, BorderLayout.NORTH);

        JPanel rows = new JPanel(new GridLayout(0, 1));
        rows.setOpaque(false);
        for (NearStop s : ctx.feeds.nearestStops()) {
            rows.add(stopRow(t, s));
        }
        card.add(rows, BorderLayout.CENTER);
        return card;
    }

    private static JComponent stopRow(Theme t, NearStop s) {
        JPanel row = new JPanel(new BorderLayout(Theme.SP_12, 0)) {
            @Override
            protected void paintComponent(Graphics g) {
                g.setColor(t.border);
                g.drawLine(0, getHeight() - 1, getWidth(), getHeight() - 1);
            }
        };
        row.setOpaque(false);
        JLabel num = new JLabel(String.valueOf(s.order()), SwingConstants.CENTER) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(t.accentSoft);
                g2.fillOval(0, 0, getWidth() - 1, getHeight() - 1);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        num.setFont(Theme.UiFonts.captionBold());
        num.setForeground(t.accent);
        num.setPreferredSize(new Dimension(32, 32));
        JPanel numWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        numWrap.setOpaque(false);
        numWrap.add(num);
        row.add(numWrap, BorderLayout.WEST);

        JPanel text = new JPanel(new GridLayout(2, 1));
        text.setOpaque(false);
        JLabel name = new JLabel(s.name());
        name.setFont(Theme.UiFonts.bodyBold());
        name.setForeground(t.text);
        text.add(name);
        text.add(UiKit.caption(s.distance() + " · " + s.walk() + " · " + s.summaryLine()));
        row.add(text, BorderLayout.CENTER);

        JPanel pills = new JPanel(new GridLayout(2, 1, 0, Theme.SP_4));
        pills.setOpaque(false);
        pills.add(pillBox(s.summaryEta().contains("Delay") ? Theme.Tone.WARN : Theme.Tone.INFO, s.summaryEta()));
        pills.add(pillBox(s.badge().contains("out") ? Theme.Tone.ERR : Theme.toneOf(s.badge()), s.badge()));
        row.add(pills, BorderLayout.EAST);
        row.setBorder(new EmptyBorder(Theme.SP_4, 0, Theme.SP_4, 0));
        return row;
    }

    private static JComponent pillBox(Theme.Tone tone, String text) {
        JLabel l = Pills.label(text, tone, 11);
        l.setBorder(new EmptyBorder(2, 10, 2, 10));
        JPanel wrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        wrap.setOpaque(false);
        wrap.add(l);
        return wrap;
    }

    private static JComponent statusCard(Theme t, PassExtras x) {
        CardPanel card = titled("Pass status");
        ((BorderLayout) card.getLayout()).setVgap(6);
        card.setBorder(new EmptyBorder(16, Theme.SP_20, Theme.SP_20, Theme.SP_20));
        JPanel rows = new JPanel(new GridLayout(0, 1));
        rows.setPreferredSize(new Dimension(100, 114)); // design row pitch 38
        rows.setOpaque(false);
        for (VerifStep s : x.steps()) {
            JPanel r = new JPanel(new BorderLayout());
            r.setOpaque(false);
            JLabel l = new JLabel(s.title());
            l.setFont(Theme.UiFonts.body());
            l.setForeground(t.text);
            r.add(l, BorderLayout.CENTER);
            r.add(pillBox(tone(s.state()), s.badge()), BorderLayout.EAST);
            rows.add(r);
        }
        JPanel rowsTop = new JPanel(new BorderLayout());
        rowsTop.setOpaque(false);
        rowsTop.add(rows, BorderLayout.NORTH);
        card.add(rowsTop, BorderLayout.CENTER);
        return card;
    }

    private static Theme.Tone tone(StepState s) {
        return s == StepState.DONE ? Theme.Tone.OK : Theme.Tone.WARN;
    }

    static JComponent verification(Screens.Ctx ctx) {
        Theme t = Theme.current();
        CardPanel steps = titled("Verification steps");
        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        org.ucsiUni.core.model.StudentPassenger me = ctx.passenger() instanceof org.ucsiUni.core.model.StudentPassenger sp1 ? sp1 : null;
        Runnable[] render = new Runnable[1];
        render[0] = () -> {
            body.removeAll();
            var list = ctx.feeds.verificationSteps(me == null ? null : me.getStudentId());
            int i = 0;
            for (VerifStep s : list) {
                body.add(stepRow(t, ++i, s, i < list.size()));
            }
            body.add(Box.createVerticalStrut(Theme.SP_16));
            String status = ctx.feeds.verificationStatus(me == null ? null : me.getStudentId());
            JButton verify = Buttons.primary("PENDING".equals(status) ? "Waiting for admin approval"
                    : "APPROVED".equals(status) ? "Verified" : "Verify");
            verify.getAccessibleContext().setAccessibleName("Verify student status");
            verify.setPreferredSize(new Dimension(240, verify.getPreferredSize().height));
            verify.setEnabled(me != null && !"PENDING".equals(status) && !"APPROVED".equals(status));
            verify.addActionListener(e -> {
                if (me != null && ctx.feeds.requestVerification(me.getName(), me.getStudentId(), me.getUniversity(), me.getEmail())) {
                    ctx.toastSuccess(verify, "Verification request sent to PTS admin.");
                }
                render[0].run();
            });
            JPanel verifyRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            verifyRow.setOpaque(false);
            verifyRow.add(verify);
            verifyRow.setAlignmentX(Component.LEFT_ALIGNMENT);
            body.add(verifyRow);
            if (me == null) {
                JLabel note = UiKit.caption("Only student accounts can be verified.");
                note.setAlignmentX(Component.LEFT_ALIGNMENT);
                body.add(Box.createVerticalStrut(Theme.SP_8));
                body.add(note);
            }
            body.add(Box.createVerticalGlue());
            body.revalidate();
            body.repaint();
        };
        render[0].run();
        steps.add(body, BorderLayout.CENTER);

        CardPanel details = titled("Student details");
        JPanel dl = new JPanel();
        dl.setLayout(new BoxLayout(dl, BoxLayout.Y_AXIS));
        dl.setOpaque(false);
        java.util.List<OperationsService.StudentDetail> rows = ctx.passenger() instanceof org.ucsiUni.core.model.StudentPassenger sp
                ? ctx.feeds.studentDetails(sp.getName(), sp.getStudentId(), sp.getUniversity(), sp.getEmail())
                : ctx.feeds.studentDetails(ctx.displayName(), null, null, null);
        for (OperationsService.StudentDetail d : rows) {
            JPanel c = new JPanel(new GridLayout(2, 1));
            c.setOpaque(false);
            c.setPreferredSize(new Dimension(100, 56));
            c.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
            c.setAlignmentX(Component.LEFT_ALIGNMENT);
            JLabel k = new JLabel(d.label());
            k.setFont(Theme.UiFonts.captionBold());
            k.setForeground(t.textFaint);
            JLabel v = new JLabel(d.value());
            v.setFont(Theme.UiFonts.body());
            v.setForeground(t.text);
            c.add(k);
            c.add(v);
            dl.add(c);
        }
        details.add(dl, BorderLayout.CENTER);

        JPanel grid = new JPanel(new GridBagLayout());
        grid.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.fill = GridBagConstraints.BOTH;
        g.weighty = 0;
        g.anchor = GridBagConstraints.NORTH;
        g.weightx = 600;
        steps.setMinimumSize(new Dimension(0, 612));
        steps.setPreferredSize(new Dimension(600, 612));
        details.setMinimumSize(new Dimension(0, 612));
        details.setPreferredSize(new Dimension(364, 612));
        g.insets = new Insets(0, 0, Theme.SP_16, Theme.SP_20);
        grid.add(steps, g);
        g.gridx = 1;
        g.weightx = 364;
        g.insets = new Insets(0, 0, Theme.SP_16, 0);
        grid.add(details, g);
        JPanel top = new JPanel(new BorderLayout()); // pins the grid to the top (no vertical centring)
        top.setOpaque(false);
        top.add(grid, BorderLayout.NORTH);
        return Screens.page("Verification", "Keep your student status active to keep the 20% discount", top);
    }

    private static JComponent stepRow(Theme t, int n, VerifStep s, boolean line) {
        Theme.Tone tone = tone(s.state());
        Color fg = t.toneFg(tone);
        Color bg = t.toneBg(tone);
        boolean done = s.state() == StepState.DONE;
        JComponent dot = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int cx = getWidth() / 2;
                if (line) {
                    g2.setColor(t.success);
                    g2.fillRect(cx - 1, 32, 3, getHeight() - 32);
                }
                g2.setColor(bg);
                g2.fillOval(cx - 16, 0, 32, 32);
                g2.setColor(fg);
                g2.setStroke(new BasicStroke(2));
                g2.drawOval(cx - 15, 1, 30, 30);
                g2.setFont(Theme.UiFonts.bodyBold());
                String txt = done ? "✓" : String.valueOf(n);
                java.awt.FontMetrics fm = g2.getFontMetrics();
                g2.drawString(txt, cx - fm.stringWidth(txt) / 2, 16 + fm.getAscent() / 2 - 1);
                g2.dispose();
            }
        };
        dot.setPreferredSize(new Dimension(36, 110));
        JPanel text = new JPanel(new GridLayout(2, 1));
        text.setOpaque(false);
        JLabel title = new JLabel(s.title());
        title.setFont(Theme.UiFonts.bodyBold());
        title.setForeground(t.text);
        text.add(title);
        text.add(UiKit.caption(s.detail()));
        JPanel textWrap = new JPanel(new BorderLayout());
        textWrap.setOpaque(false);
        textWrap.add(text, BorderLayout.NORTH);
        JPanel row = new JPanel(new BorderLayout(Theme.SP_12, 0));
        row.setOpaque(false);
        row.add(dot, BorderLayout.WEST);
        row.add(textWrap, BorderLayout.CENTER);
        JPanel east = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        east.setOpaque(false);
        east.add(Pills.label(s.badge(), tone, 11));
        row.add(east, BorderLayout.EAST);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 110));
        row.setPreferredSize(new Dimension(100, 110));
        return row;
    }

    private static JComponent dropZone(Theme t) {
        JPanel z = new JPanel(new GridLayout(2, 1)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setComposite(java.awt.AlphaComposite.SrcOver.derive(0.35f));
                g2.setColor(t.accentSoft);
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 20, 20);
                g2.setComposite(java.awt.AlphaComposite.SrcOver.derive(0.45f));
                g2.setColor(t.accent);
                g2.setStroke(new BasicStroke(1.5f));
                g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 20, 20);
                g2.dispose();
            }
        };
        z.setOpaque(false);
        z.setBorder(new EmptyBorder(Theme.SP_32, Theme.SP_16, Theme.SP_20, Theme.SP_16));
        JLabel a = new JLabel("Drop your semester slip here or browse", SwingConstants.CENTER);
        a.setFont(Theme.UiFonts.bodyBold());
        a.setForeground(t.accent);
        JLabel b = UiKit.caption("PDF, JPG or PNG · max 5 MB");
        b.setHorizontalAlignment(SwingConstants.CENTER);
        z.add(a);
        z.add(b);
        z.setPreferredSize(new Dimension(560, 110));
        z.setMaximumSize(new Dimension(Integer.MAX_VALUE, 110));
        z.getAccessibleContext().setAccessibleName("Upload document: drop your semester slip here or browse");
        return z;
    }
}
