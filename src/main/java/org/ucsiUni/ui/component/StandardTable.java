package org.ucsiUni.ui.component;

import org.ucsiUni.ui.theme.Theme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.util.HashSet;
import java.util.Set;

/** Standard table: 44px rows, firm header, no vertical grid, hover row, empty CTA. */
public class StandardTable extends JPanel {

    private final JTable table;
    private final DefaultTableModel model;
    private final JPanel emptyPanel;
    private final JScrollPane scrollPane;
    private final Set<Integer> numericColumns = new HashSet<>();
    private Runnable emptyAction;
    private Component emptyButton;

    public StandardTable(String[] columns) {
        this(columns, true);
    }

    public StandardTable(String[] columns, boolean editable) {
        Theme theme = Theme.current();
        model = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return editable;
            }
        };
        table = new JTable(model);
        table.setRowHeight(Theme.TABLE_ROW_HEIGHT);
        table.setShowGrid(false);
        table.setShowHorizontalLines(true);
        table.setGridColor(theme.border);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFont(Theme.UiFonts.body());
        table.setForeground(theme.text);
        table.setBackground(theme.surface);
        table.getAccessibleContext().setAccessibleName("Data table");
        table.setDefaultRenderer(Object.class, new RowRenderer());

        JTableHeader header = table.getTableHeader();
        header.setFont(Theme.UiFonts.captionBold());
        header.setForeground(theme.textSecondary);
        header.setBackground(theme.surfaceAlt);
        header.setPreferredSize(new Dimension(header.getWidth(), Theme.TABLE_ROW_HEIGHT));
        header.setReorderingAllowed(false);

        scrollPane = new JScrollPane(table);
        scrollPane.setBorder(BorderFactory.createLineBorder(theme.border, 1));
        Theme.current().background.hashCode(); // fields stay token-sourced even when unused
        scrollPane.setViewportView(table);
        scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        setVisibleDataRows(3);

        emptyPanel = new JPanel();
        emptyPanel.setLayout(new BoxLayout(emptyPanel, BoxLayout.Y_AXIS));
        emptyPanel.setOpaque(false);
        emptyPanel.setBorder(BorderFactory.createEmptyBorder(
                Theme.SP_24, Theme.SP_24, Theme.SP_24, Theme.SP_24));

        setLayout(new BorderLayout());
        setOpaque(false);
        add(scrollPane, BorderLayout.CENTER);
        model.addTableModelListener(event -> refreshEmptyState());
    }

    public JTable table() {
        return table;
    }

    public DefaultTableModel model() {
        return model;
    }

    public JScrollPane scrollPane() {
        return scrollPane;
    }

    /**
     * Bounded viewport: header + given rows visible, the rest scrolls inside
     * the table pane. Keeps the host screen inside the viewport fold with no
     * row half-cut by the frame edge (row height stays 44).
     */
    public void setVisibleDataRows(int rows) {
        int viewportHeight = Theme.TABLE_ROW_HEIGHT * (rows + 1) + 2;
        setMaximumRowHeight(viewportHeight);
    }

    /** Caps the viewport height so the pane never stretches past N rows. */
    private void setMaximumRowHeight(int height) {
        scrollPane.setPreferredSize(new Dimension(600, height));
        scrollPane.setMinimumSize(new Dimension(480, height));
        scrollPane.setMaximumSize(new Dimension(Short.MAX_VALUE, height));
        // The panel itself must report the same cap: BorderLayout.CENTER in
        // host cards otherwise stretches it (and the pane) to the card height,
        // slicing the last visible row mid-glyph.
        setPreferredSize(new Dimension(600, height));
        setMinimumSize(new Dimension(480, height));
        setMaximumSize(new Dimension(Short.MAX_VALUE, height));
    }

    public void setNumericColumns(int... columns) {
        numericColumns.clear();
        for (int column : columns) {
            numericColumns.add(column);
            if (column >= 0 && column < table.getColumnCount()) {
                TableColumn tableColumn = table.getColumnModel().getColumn(column);
                DefaultTableCellRenderer renderer = new DefaultTableCellRenderer();
                renderer.setHorizontalAlignment(JLabel.RIGHT);
                tableColumn.setCellRenderer(renderer);
            }
        }
    }

    public void setColumnWidths(int... widths) {
        for (int i = 0; i < widths.length && i < table.getColumnCount(); i++) {
            TableColumn column = table.getColumnModel().getColumn(i);
            column.setPreferredWidth(widths[i]);
            column.setMinWidth(Math.max(56, widths[i] / 2));
        }
    }

    public void setRows(java.util.List<Object[]> rows) {
        model.setRowCount(0);
        if (rows != null) {
            for (Object[] row : rows) {
                model.addRow(row);
            }
        }
        refreshEmptyState();
    }

    public void clear() {
        model.setRowCount(0);
        refreshEmptyState();
    }

    public void setEmptyState(String message, String actionLabel, Runnable action) {
        emptyPanel.removeAll();
        JLabel text = UiKit.caption(message);
        ((javax.swing.JComponent) text).setAlignmentX(Component.CENTER_ALIGNMENT);
        emptyPanel.add(text);
        if (actionLabel != null) {
            emptyPanel.add(Box.createVerticalStrut(Theme.SP_12));
            javax.swing.JButton button = Buttons.primary(actionLabel);
            ((javax.swing.JComponent) button).setAlignmentX(Component.CENTER_ALIGNMENT);
            button.setMaximumSize(new Dimension(220, 40));
            if (action != null) {
                button.addActionListener(event -> action.run());
            }
            emptyAction = action;
            emptyButton = button;
            emptyPanel.add(button);
        } else {
            emptyAction = null;
            emptyButton = null;
        }
        refreshEmptyState();
    }

    public void showLoading(String message) {
        emptyPanel.removeAll();
        JLabel label = UiKit.labelSecondary(message == null ? "Loading..." : message);
        ((javax.swing.JComponent) label).setAlignmentX(Component.CENTER_ALIGNMENT);
        emptyPanel.add(label);
        javax.swing.JProgressBar bar = new javax.swing.JProgressBar();
        bar.setIndeterminate(true);
        ((javax.swing.JComponent) bar).setAlignmentX(Component.CENTER_ALIGNMENT);
        bar.setMaximumSize(new Dimension(240, 16));
        emptyPanel.add(Box.createVerticalStrut(Theme.SP_12));
        emptyPanel.add(bar);
        remove(scrollPane);
        add(emptyPanel, BorderLayout.CENTER);
        revalidate();
        repaint();
    }

    public void showError(String message, Runnable retry) {
        emptyPanel.removeAll();
        JLabel label = UiKit.label(message);
        ((javax.swing.JComponent) label).setAlignmentX(Component.CENTER_ALIGNMENT);
        emptyPanel.add(label);
        if (retry != null) {
            emptyPanel.add(Box.createVerticalStrut(Theme.SP_12));
            javax.swing.JButton button = Buttons.secondary("Retry");
            ((javax.swing.JComponent) button).setAlignmentX(Component.CENTER_ALIGNMENT);
            button.setMaximumSize(new Dimension(160, 40));
            button.addActionListener(event -> retry.run());
            emptyPanel.add(button);
        }
        remove(scrollPane);
        add(emptyPanel, BorderLayout.CENTER);
        revalidate();
        repaint();
    }

    public void showData() {
        remove(emptyPanel);
        for (Component component : getComponents()) {
            if (component == scrollPane) {
                // already present
            }
        }
        boolean hasScroll = false;
        for (Component component : getComponents()) {
            if (component == scrollPane) {
                hasScroll = true;
            }
        }
        if (!hasScroll) {
            add(scrollPane, BorderLayout.CENTER);
        }
        refreshEmptyState();
        revalidate();
        repaint();
    }

    private void refreshEmptyState() {
        if (model.getRowCount() > 0) {
            showDataInternal();
        } else {
            boolean hasScroll = false;
            for (Component component : getComponents()) {
                if (component == scrollPane) {
                    hasScroll = true;
                }
            }
            if (hasScroll) {
                remove(scrollPane);
                add(emptyPanel, BorderLayout.CENTER);
            }
        }
    }

    private void showDataInternal() {
        boolean hasEmpty = false;
        for (Component component : getComponents()) {
            if (component == emptyPanel) {
                hasEmpty = true;
            }
        }
        if (hasEmpty) {
            remove(emptyPanel);
            add(scrollPane, BorderLayout.CENTER);
        }
    }

    public int selectedRow() {
        return table.getSelectedRow();
    }

    public Object valueAt(int row, int column) {
        if (row < 0 || row >= model.getRowCount()) {
            return null;
        }
        return model.getValueAt(row, column);
    }

    /** Row renderer with token hover (selection keeps accent contrast). */
    private final class RowRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            Component component = super.getTableCellRendererComponent(
                    table, value, isSelected, hasFocus, row, column);
            Theme theme = Theme.current();
            if (pillColumns.contains(column) && value != null && !value.toString().isBlank()) {
                // JLabel on purpose: JTable does not lay out JPanel renderers, the pill would not show.
                PillLabel pill = new PillLabel(value.toString(), isSelected ? theme.accentSoft : theme.surface);
                return pill;
            }
            if (component instanceof JLabel label) {
                label.setFont(Theme.UiFonts.body());
                if (isSelected) {
                    label.setBackground(theme.accentSoft);
                    label.setForeground(theme.text);
                } else {
                    // Hover state is approximated by FlatLaf rollover on the table itself.
                    label.setBackground(theme.surface);
                    label.setForeground(theme.text);
                }
                if (numericColumns.contains(column)) {
                    label.setHorizontalAlignment(JLabel.RIGHT);
                } else {
                    label.setHorizontalAlignment(JLabel.LEFT);
                }
                if (component.getFont() != null) {
                    Font font = component.getFont();
                    label.setFont(new Font(font.getFamily(), Font.PLAIN,
                            Math.max(Theme.BODY_SIZE, font.getSize())));
                }
                label.setBorder(BorderFactory.createEmptyBorder(0, Theme.SP_8, 0, Theme.SP_8));
                wrapIfLong(table, label, value, column);
            }
            return component;
        }

        /** Long names wrap onto two lines (row height is 50-52 px); full text stays in the tooltip. */
        private void wrapIfLong(JTable table, JLabel label, Object value, int column) {
            if (!(value instanceof String text) || text.isEmpty()) {
                return;
            }
            int avail = table.getColumnModel().getColumn(column).getWidth() - 2 * Theme.SP_8 - 6; // 6px safety: glyph rounding clipped the last letter
            if (label.getFontMetrics(label.getFont()).stringWidth(text) > avail) {
                label.setText("<html>" + text.replace("&", "&amp;").replace("<", "&lt;") + "</html>");
                label.setToolTipText(text);
            } else {
                label.setToolTipText(null);
            }
        }
    }

    /** Columns drawn as status pills (tone chosen by Theme.toneOf, like the design's status_kind). */
    private final java.util.Set<Integer> pillColumns = new java.util.HashSet<>();

    public void setPillColumns(int... columns) {
        pillColumns.clear();
        for (int column : columns) {
            pillColumns.add(column);
        }
        table.repaint();
    }

    /** Row-background label that paints a 22px rounded pill behind its text. */
    private static final class PillLabel extends JLabel {
        private final Color rowBackground;
        private final Color pillBackground;

        PillLabel(String text, Color rowBackground) {
            super(text);
            Theme theme = Theme.current();
            Theme.Tone tone = Theme.toneOf(text);
            this.rowBackground = rowBackground;
            this.pillBackground = theme.toneBg(tone);
            setForeground(theme.toneFg(tone));
            setFont(Theme.UiFonts.captionBold());
            setOpaque(false);
            // Text sits inside the pill: 9px pill padding after the 8px cell inset.
            setBorder(BorderFactory.createEmptyBorder(0, Theme.SP_8 + 9, 0, 0));
        }

        @Override
        protected void paintComponent(java.awt.Graphics graphics) {
            java.awt.Graphics2D g2 = (java.awt.Graphics2D) graphics.create();
            g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(rowBackground);
            g2.fillRect(0, 0, getWidth(), getHeight());
            int textWidth = getFontMetrics(getFont()).stringWidth(getText()) + 18;
            int h = 22;
            g2.setColor(pillBackground);
            g2.fillRoundRect(Theme.SP_8, (getHeight() - h) / 2, textWidth, h, h, h);
            g2.dispose();
            super.paintComponent(graphics);
        }
    }

    public TableCellRenderer cellRenderer() {
        return table.getDefaultRenderer(Object.class);
    }

    public static void styleHeader(JTable table) {
        JTableHeader header = table.getTableHeader();
        header.setFont(Theme.UiFonts.captionBold());
        header.setForeground(Theme.current().textSecondary);
        header.setBackground(Theme.current().surfaceAlt);
        header.setPreferredSize(new Dimension(header.getWidth(), Theme.TABLE_ROW_HEIGHT));
        header.setReorderingAllowed(false);
    }

    public static Color rowHoverColor() {
        return Theme.current().rowHover;
    }
}
