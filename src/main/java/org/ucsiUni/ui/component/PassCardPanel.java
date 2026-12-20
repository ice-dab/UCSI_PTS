package org.ucsiUni.ui.component;

import org.ucsiUni.core.model.TravelPass;
import org.ucsiUni.shared.Money;
import org.ucsiUni.ui.theme.Theme;

import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Random;

/** Pass visual: diagonal accent gradient (design pass_card), QR placeholder top right. */
public class PassCardPanel extends JPanel {

    private final TravelPass pass;
    private final String passengerName;

    public PassCardPanel(TravelPass pass, String passengerName) {
        this.pass = pass;
        this.passengerName = passengerName == null ? "Passenger" : passengerName;
        setOpaque(false);
        setPreferredSize(new Dimension(520, 196));
        setMinimumSize(new Dimension(360, 196));
        setMaximumSize(new Dimension(640, 196));
        setLayout(new BorderLayout());
        build();
    }

    private void build() {
        Theme theme = Theme.current();
        JPanel inner = new JPanel();
        inner.setOpaque(false);
        inner.setLayout(new java.awt.GridBagLayout());
        inner.setBorder(new javax.swing.border.EmptyBorder(
                Theme.SP_24, Theme.SP_24, Theme.SP_20, Theme.SP_24));

        java.awt.GridBagConstraints gbc = new java.awt.GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.anchor = java.awt.GridBagConstraints.WEST;
        gbc.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.insets = new java.awt.Insets(0, 0, Theme.SP_4, 0);

        JLabel typeLabel = new JLabel(pass == null ? "No pass yet" : pass.getPassType().name() + " PASS");
        typeLabel.setFont(Theme.UiFonts.captionBold());
        typeLabel.setForeground(theme.onPassMuted);
        JPanel topRow = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.SP_8, 0));
        topRow.setOpaque(false);
        topRow.add(typeLabel);
        inner.add(topRow, gbc);

        gbc.gridy = 1;
        JLabel nameLabel = new JLabel(passengerName);
        nameLabel.setFont(Theme.UiFonts.of(java.awt.Font.BOLD, 22));
        nameLabel.setForeground(theme.onPass);
        inner.add(nameLabel, gbc);

        gbc.gridy = 2;
        gbc.insets = new java.awt.Insets(0, 0, Theme.SP_12, 0);
        JLabel numberLabel = new JLabel(pass == null ? "-" : "Pass ID " + pass.getPassId());
        numberLabel.setFont(Theme.UiFonts.of(java.awt.Font.PLAIN, 13));
        numberLabel.setForeground(theme.onPassMuted);
        inner.add(numberLabel, gbc);

        gbc.gridy = 3;
        gbc.insets = new java.awt.Insets(0, 0, 0, 0);
        JLabel balanceLabel = new JLabel(pass == null ? Money.display(java.math.BigDecimal.ZERO)
                : Money.display(pass.getBalance()));
        balanceLabel.setFont(Theme.UiFonts.passBalance());
        balanceLabel.setForeground(theme.onPass);
        inner.add(balanceLabel, gbc);

        gbc.gridy = 4;
        gbc.weighty = 1.0;
        gbc.anchor = java.awt.GridBagConstraints.NORTHWEST;
        JLabel expiryLabel = new JLabel(expiryText());
        expiryLabel.setFont(Theme.UiFonts.caption());
        expiryLabel.setForeground(theme.onPassMuted);
        inner.add(expiryLabel, gbc);

        add(inner, BorderLayout.CENTER);
        getAccessibleContext().setAccessibleName("Travel pass card, "
                + (pass == null ? "no pass" : pass.getPassType().name()));
    }

    private String expiryText() {
        if (pass == null) {
            return "Buy a pass to start travelling";
        }
        long days = ChronoUnit.DAYS.between(LocalDate.now(), pass.getExpiryDate());
        String left = days < 0 ? "expired" : days + (days == 1 ? " day left" : " days left");
        return "Available balance - valid until " + pass.getExpiryDate() + " - " + left;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Theme theme = Theme.current();
        Graphics2D g2 = (Graphics2D) graphics.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int arc = 28;
        g2.setPaint(new GradientPaint(0, 0, theme.passGradStart, getWidth(), getHeight(), theme.passGradEnd));
        g2.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
        // Decorative QR: white tile with a fixed 9x9 module pattern (no data encoded).
        int size = 116;
        int qx = getWidth() - size - 24;
        int qy = 24;
        g2.setColor(theme.surface);
        g2.fillRoundRect(qx, qy, size, size, 20, 20);
        g2.setColor(theme.text);
        Random rnd = new Random(7);
        for (int i = 0; i < 9; i++) {
            for (int j = 0; j < 9; j++) {
                boolean corner = (i < 3 && j < 3) || (i < 3 && j > 5) || (i > 5 && j < 3);
                if (corner || rnd.nextDouble() < 0.45) {
                    g2.fillRect(qx + 8 + Math.round(i * 11.1f), qy + 8 + Math.round(j * 11.1f), 11, 11);
                }
            }
        }
        g2.dispose();
        super.paintComponent(graphics);
    }
}
