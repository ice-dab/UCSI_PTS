package org.ucsiUni.ui.component;

import org.ucsiUni.ui.theme.Theme;

import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.RenderingHints;

/** Design card: white, 1px border, 12px radius, no shadow. */
public class CardPanel extends JPanel {

    private final Color fill;
    private final Color borderColor;

    public CardPanel() {
        this(Theme.current().surface);
    }

    public CardPanel(Color fill) {
        this(fill, Theme.current().border);
    }

    public CardPanel(Color fill, Color borderColor) {
        this(fill, borderColor, new BorderLayout(Theme.SP_16, Theme.SP_16));
        setBorder(new javax.swing.border.EmptyBorder(Theme.SP_20, Theme.SP_20, Theme.SP_20, Theme.SP_20));
    }

    public CardPanel(Color fill, Color borderColor, LayoutManager layout) {
        super(layout);
        this.fill = fill;
        this.borderColor = borderColor;
        setOpaque(false);
    }

    public static CardPanel statCard() {
        CardPanel card = new CardPanel(Theme.current().surface);
        card.setBorder(new javax.swing.border.EmptyBorder(Theme.SP_16, Theme.SP_20, Theme.SP_16, Theme.SP_20));
        return card;
    }

    public void setContent(Component component) {
        add(component, BorderLayout.CENTER);
    }

    @Override
    public Insets getInsets() {
        Insets insets = super.getInsets();
        if (insets.top == 0 && insets.left == 0) {
            return new Insets(Theme.SP_20, Theme.SP_20, Theme.SP_20, Theme.SP_20);
        }
        return insets;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g2 = (Graphics2D) graphics.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int radius = Theme.CARD_RADIUS * 2;
        g2.setColor(fill);
        g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radius, radius);
        if (borderColor != null) {
            g2.setColor(borderColor);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radius, radius);
        }
        g2.dispose();
        super.paintComponent(graphics);
    }

    public static Dimension preferred(int width, int height) {
        return new Dimension(width, height);
    }
}
