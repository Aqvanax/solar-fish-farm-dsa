package fishpond.gui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;

/** Portrait (phone-shaped) layout pieces shared by every screen, so screenshots fit a printed page. */
final class Forms {

    /** Window and screenshot size: phone proportions, about 12 cm wide on A4. */
    static final Dimension PORTRAIT = new Dimension(600, 1040);

    private Forms() {
    }

    /** One "label | input" row per pair, stacked top to bottom. */
    static JPanel form(Object... labelAndInput) {
        JPanel p = new JPanel(new GridLayout(0, 2, 8, 4));
        for (int i = 0; i < labelAndInput.length; i += 2) {
            p.add(new JLabel((String) labelAndInput[i]));
            p.add((JComponent) labelAndInput[i + 1]);
        }
        return p;
    }

    /** Buttons of equal width in one row. */
    static JPanel row(JComponent... items) {
        JPanel p = new JPanel(new GridLayout(1, 0, 8, 0));
        for (JComponent c : items) {
            p.add(c);
        }
        return p;
    }

    /** A form above a row of buttons, with a small margin. */
    static JPanel controls(JPanel form, JPanel buttons) {
        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.setBorder(BorderFactory.createEmptyBorder(6, 6, 0, 6));
        p.add(form, BorderLayout.CENTER);
        p.add(buttons, BorderLayout.SOUTH);
        return p;
    }

    /** Gives the name column room; the number columns share the rest. */
    static void widenFirstColumn(JTable table, int px) {
        table.getColumnModel().getColumn(0).setPreferredWidth(px);
        for (int c = 1; c < table.getColumnCount(); c++) {
            table.getColumnModel().getColumn(c).setPreferredWidth(80);
        }
    }

    /** Label text that wraps at {@code widthPx} instead of running off a narrow screen. */
    static String wrap(String text, int widthPx) {
        return "<html><div style='width:" + widthPx + "px'>" + text.replace("&", "&amp;").replace("<", "&lt;")
                + "</div></html>";
    }
}
