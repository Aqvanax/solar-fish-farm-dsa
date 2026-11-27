package fishpond.bench;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** A result table written as CSV (for charts) and as a Markdown section (for the report). */
final class Table {

    private final String title;
    private final String note;
    private final List<String> header;
    private final List<List<String>> rows = new ArrayList<>();

    Table(String title, String note, String... header) {
        this.title = title;
        this.note = note;
        this.header = List.of(header);
    }

    void row(Object... cells) {
        if (cells.length != header.size()) {
            throw new IllegalArgumentException("row has " + cells.length + " cells, header " + header.size());
        }
        List<String> r = new ArrayList<>();
        for (Object c : cells) {
            r.add(format(c));
        }
        rows.add(r);
    }

    void writeCsv(Path file) throws IOException {
        StringBuilder sb = new StringBuilder(String.join(",", header)).append('\n');
        for (List<String> r : rows) {
            sb.append(String.join(",", r.stream().map(Table::csvCell).toList())).append('\n');
        }
        Files.writeString(file, sb);
    }

    String markdown() {
        StringBuilder sb = new StringBuilder("## ").append(title).append("\n\n");
        if (!note.isEmpty()) {
            sb.append(note).append("\n\n");
        }
        sb.append("| ").append(String.join(" | ", header)).append(" |\n|");
        sb.append("---|".repeat(header.size())).append('\n');
        for (List<String> r : rows) {
            sb.append("| ").append(String.join(" | ", r)).append(" |\n");
        }
        return sb.append('\n').toString();
    }

    /** RFC 4180: a cell holding a comma, quote or newline is quoted, so it cannot shift the columns. */
    private static String csvCell(String cell) {
        if (cell.contains(",") || cell.contains("\"") || cell.contains("\n")) {
            return "\"" + cell.replace("\"", "\"\"") + "\"";
        }
        return cell;
    }

    private static String format(Object c) {
        if (c instanceof Double d) {
            return Math.abs(d) >= 100 ? String.format(Locale.ROOT, "%.0f", d)
                    : String.format(Locale.ROOT, "%.3f", d);
        }
        return String.valueOf(c);
    }
}
