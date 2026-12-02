package fishpond.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;

/** Portrait (phone-shaped) layout pieces shared by every screen, so screenshots fit a printed page. */
final class Forms {

    /** Window and screenshot size: phone proportions, about 12 cm wide on A4. */
    static final Dimension PORTRAIT = new Dimension(600, 1040);

    /** The weather file covers 2024 only. */
    static final LocalDate FIRST_DAY = LocalDate.of(2024, 1, 1);
    static final LocalDate LAST_DAY = LocalDate.of(2024, 12, 31);

    private Forms() {
    }

    /**
     * The day typed in {@code field} if it lies in [first, last], else null after
     * a dialog that says which days are allowed (an out-of-range day would
     * otherwise throw deep inside the model and leave the screen frozen).
     */
    static LocalDate day(Component owner, JTextField field, LocalDate first, LocalDate last) {
        LocalDate d;
        try {
            d = LocalDate.parse(field.getText().trim());
        } catch (DateTimeParseException e) {
            d = null;
        }
        if (d == null || d.isBefore(first) || d.isAfter(last)) {
            JOptionPane.showMessageDialog(owner, "Enter a day from " + first + " to " + last
                    + " as yyyy-mm-dd (the weather data covers 2024 only).");
            return null;
        }
        return d;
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
