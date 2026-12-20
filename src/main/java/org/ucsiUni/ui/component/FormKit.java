package org.ucsiUni.ui.component;

import org.ucsiUni.shared.ValidationException;
import org.ucsiUni.shared.Validator;
import org.ucsiUni.ui.theme.Theme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.border.Border;
import java.awt.BorderLayout;
import java.awt.Component;
import java.math.BigDecimal;

/** Forms: labelled field + persistent error slot (no dialog-only validation). */
public final class FormKit {

    private FormKit() {
    }

    public interface Rule {
        String validate(String text);
    }

    public static Rule required(String message) {
        return text -> Validator.nonBlank(text) ? null : message;
    }

    public static Rule email() {
        return text -> Validator.isValidEmail(text == null ? "" : text.trim())
                ? null : "Please enter a valid email address.";
    }

    public static Rule phone() {
        return text -> text == null || text.isBlank() || Validator.isValidPhone(text.trim())
                ? null : "Phone number format is not valid.";
    }

    public static Rule minLength(int min, String message) {
        return text -> text != null && text.length() >= min ? null : message;
    }

    public static Rule decimalRange(String minInclusive, String maxInclusive, String message) {
        return text -> {
            try {
                BigDecimal value = new BigDecimal(text == null ? "" : text.trim());
                BigDecimal min = new BigDecimal(minInclusive);
                BigDecimal max = new BigDecimal(maxInclusive);
                return value.compareTo(min) >= 0 && value.compareTo(max) <= 0 ? null : message;
            } catch (RuntimeException e) {
                return message;
            }
        };
    }

    public static final class Field {
        public final JPanel panel;
        public final JTextField input;
        public final JLabel errorLabel;

        public Field(String labelText, JTextField input) {
            Theme theme = Theme.current();
            this.input = input;
            input.setFont(Theme.UiFonts.body());
            input.setForeground(theme.text);
            input.setBackground(theme.surface);
            input.setPreferredSize(new java.awt.Dimension(280, 42));
            input.setMinimumSize(new java.awt.Dimension(180, 42));
            input.getAccessibleContext().setAccessibleName(labelText);
            applyStyle(false);

            JLabel label = new JLabel(labelText);
            label.setFont(Theme.UiFonts.captionBold());
            label.setForeground(theme.textSecondary);
            label.setLabelFor(input);

            errorLabel = new JLabel(" ");
            errorLabel.setFont(Theme.UiFonts.caption());
            errorLabel.setForeground(theme.error);
            errorLabel.setVisible(true);

            panel = new JPanel();
            panel.setLayout(new javax.swing.BoxLayout(panel, javax.swing.BoxLayout.Y_AXIS));
            panel.setOpaque(false);
            panel.add(label);
            panel.add(Box.createVerticalStrut(Theme.SP_4));
            panel.add(input);
            ((javax.swing.JComponent) input).setAlignmentX(Component.LEFT_ALIGNMENT);
            panel.add(Box.createVerticalStrut(Theme.SP_4));
            panel.add(errorLabel);
            for (int i = 0; i < panel.getComponentCount(); i++) {
                ((javax.swing.JComponent) panel.getComponent(i)).setAlignmentX(Component.LEFT_ALIGNMENT);
            }
        }

        public String text() {
            return input.getText() == null ? "" : input.getText().trim();
        }

        /** FlatLaf draws the 8px-radius field border; red 2px on error, accent on focus. */
        private void applyStyle(boolean error) {
            Theme theme = Theme.current();
            input.putClientProperty("FlatLaf.style", "arc: 16; margin: 6,12,6,12; focusWidth: 0; borderWidth: "
                    + (error ? "2" : "1") + "; borderColor: " + Theme.css(error ? theme.error : theme.fieldBorder)
                    + "; focusedBorderColor: " + Theme.css(error ? theme.error : theme.accent));
        }

        public void setError(String message) {
            boolean error = message != null && !message.isBlank();
            errorLabel.setText(error ? message : " ");
            input.getAccessibleContext().setAccessibleDescription(error ? message : null);
            applyStyle(error);
        }

        public boolean check(Rule... rules) {
            String value = input.getText() == null ? "" : input.getText();
            for (Rule rule : rules) {
                String error = rule.validate(value);
                if (error != null) {
                    setError(error);
                    return false;
                }
            }
            setError(null);
            return true;
        }

        public void clearError() {
            setError(null);
        }
    }

    public static JTextField textField(String accessibleName) {
        JTextField field = new JTextField(20);
        field.setFont(Theme.UiFonts.body());
        field.getAccessibleContext().setAccessibleName(accessibleName);
        return field;
    }

    public static javax.swing.JPasswordField passwordField(String accessibleName) {
        javax.swing.JPasswordField field = new javax.swing.JPasswordField(20);
        field.setFont(Theme.UiFonts.body());
        field.getAccessibleContext().setAccessibleName(accessibleName);
        return field;
    }

    public static JPanel errorBanner(String initial) {
        Theme theme = Theme.current();
        JPanel banner = new JPanel(new BorderLayout());
        banner.setOpaque(false);
        JLabel label = new JLabel(initial == null ? "" : initial);
        label.setFont(Theme.UiFonts.body());
        label.setForeground(theme.errorText);
        label.setBorder(BorderFactory.createEmptyBorder(Theme.SP_8, Theme.SP_12, Theme.SP_8, Theme.SP_12));
        banner.add(label, BorderLayout.CENTER);
        banner.setVisible(initial != null && !initial.isBlank());
        banner.putClientProperty("errorLabel", label);
        return banner;
    }

    public static void showBannerError(JPanel banner, String message) {
        Object label = banner.getClientProperty("errorLabel");
        if (label instanceof JLabel jLabel) {
            jLabel.setText(message == null ? "" : message);
        }
        banner.setVisible(message != null && !message.isBlank());
        banner.revalidate();
        banner.repaint();
    }

    public static JPanel formPanel() {
        JPanel panel = new JPanel();
        panel.setLayout(new javax.swing.BoxLayout(panel, javax.swing.BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        return panel;
    }

    public static void addField(JPanel form, Component... components) {
        for (Component component : components) {
            form.add(component);
            form.add(Box.createVerticalStrut(Theme.SP_12));
        }
        if (form.getComponentCount() > 0) {
            form.remove(form.getComponentCount() - 1);
        }
    }

    public static BigDecimal parseDecimal(String text) {
        try {
            return new BigDecimal(text == null ? "" : text.trim())
                    .setScale(2, java.math.RoundingMode.HALF_UP);
        } catch (RuntimeException e) {
            throw new ValidationException("Please enter a valid amount.");
        }
    }

    public static JComponent focusAfter(JComponent component) {
        return component;
    }
}