package org.ucsiUni.ui.component;

import org.ucsiUni.ui.theme.Theme;

import javax.swing.JLabel;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;

/**
 * Stat value label: font steps down from its set size to {@code minSize} until the text fits the
 * label width, then clips with an ellipsis; the full text goes to the tooltip when clipped/shrunk.
 */
public class FitLabel extends JLabel {

    private int minSize = 16;
    private final int maxSize;
    private final int style;

    public FitLabel(String text, Font base) {
        super(text);
        super.setFont(base);
        this.maxSize = base.getSize();
        this.style = base.getStyle();
    }

    public FitLabel minSize(int size) {
        this.minSize = Math.min(size, maxSize);
        return this;
    }

    /** Largest size in [min,max] whose width fits; the minimum when none fits. Pure (testable). */
    public static int fitSize(int min, int max, int avail, java.util.function.IntUnaryOperator widthAtSize) {
        for (int size = max; size > min; size--) {
            if (widthAtSize.applyAsInt(size) <= avail) {
                return size;
            }
        }
        return min;
    }

    /** Text cut to {@code avail} px with a trailing ellipsis (unchanged when it fits). */
    public static String clip(String text, int avail, FontMetrics fm) {
        if (text == null || fm.stringWidth(text) <= avail) {
            return text;
        }
        String ell = "\u2026";
        int n = text.length();
        while (n > 0 && fm.stringWidth(text.substring(0, n).stripTrailing() + ell) > avail) {
            n--;
        }
        return text.substring(0, n).stripTrailing() + ell;
    }

    @Override
    public Dimension getMinimumSize() {
        return new Dimension(0, super.getMinimumSize().height);
    }

    @Override
    protected void paintComponent(Graphics g) {
        String full = getText();
        int avail = getWidth() - getInsets().left - getInsets().right;
        if (full == null || full.isEmpty() || avail <= 0) {
            return;
        }
        int size = fitSize(minSize, maxSize, avail,
                s -> getFontMetrics(Theme.UiFonts.of(style, s)).stringWidth(full));
        Font font = Theme.UiFonts.of(style, size);
        FontMetrics fm = getFontMetrics(font);
        String shown = clip(full, avail, fm);
        setToolTipText(size < maxSize || !shown.equals(full) ? full : null);
        java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
        g2.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING,
                java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setFont(font);
        g2.setColor(getForeground());
        g2.drawString(shown, getInsets().left, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
        g2.dispose();
    }
}
