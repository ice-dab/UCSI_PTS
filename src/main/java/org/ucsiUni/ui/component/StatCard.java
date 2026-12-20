package org.ucsiUni.ui.component;

import org.ucsiUni.ui.theme.Theme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;

/** Dashboard statistic card (design stat()): muted label, 28px value, optional delta pill bottom-right. */
public class StatCard extends CardPanel {

    private final JLabel valueLabel;
    private final JLabel subLabel;
    private final JPanel deltaSlot = new JPanel(new BorderLayout());

    /** iconName is accepted for source compatibility; the design stat card has no icon. */
    public StatCard(String captionLabel, String iconName) {
        super(Theme.current().surface);
        setLayout(new BorderLayout(Theme.SP_12, Theme.SP_4));
        setBorder(BorderFactory.createEmptyBorder(Theme.SP_16, Theme.SP_20, Theme.SP_16, Theme.SP_20));
        setMinimumSize(new Dimension(180, 100));

        Theme theme = Theme.current();
        JLabel caption = new JLabel(captionLabel == null ? "" : captionLabel);
        caption.setFont(Theme.UiFonts.of(java.awt.Font.PLAIN, 13));
        caption.setForeground(theme.textSecondary);

        valueLabel = new FitLabel("-", Theme.UiFonts.statValue());
        valueLabel.setForeground(theme.text);

        subLabel = new JLabel("");
        subLabel.setFont(Theme.UiFonts.caption());
        subLabel.setForeground(theme.textFaint);

        deltaSlot.setOpaque(false);

        JPanel texts = new JPanel();
        texts.setLayout(new BoxLayout(texts, BoxLayout.Y_AXIS));
        texts.setOpaque(false);
        texts.add(caption);
        texts.add(Box.createVerticalStrut(Theme.SP_8));
        texts.add(valueLabel);
        texts.add(subLabel);
        for (int i = 0; i < texts.getComponentCount(); i++) {
            ((javax.swing.JComponent) texts.getComponent(i)).setAlignmentX(Component.LEFT_ALIGNMENT);
        }

        add(texts, BorderLayout.CENTER);
        add(deltaSlot, BorderLayout.EAST);
        getAccessibleContext().setAccessibleName(captionLabel);
    }

    public void setValue(String value) {
        valueLabel.setText(value == null ? "-" : value);
    }

    public void setSubLabel(String text) {
        subLabel.setText(text == null ? "" : text);
    }

    /** Delta pill (e.g. "+8.2%", "1 charging") at the bottom right of the card. */
    public void setDelta(String text, Theme.Tone tone) {
        deltaSlot.removeAll();
        if (text != null && !text.isBlank()) {
            JLabel pill = Pills.label(text, tone, 11);
            JPanel bottom = new JPanel(new BorderLayout());
            bottom.setOpaque(false);
            bottom.add(pill, BorderLayout.SOUTH);
            deltaSlot.add(bottom, BorderLayout.CENTER);
        }
        deltaSlot.revalidate();
        deltaSlot.repaint();
    }
}
