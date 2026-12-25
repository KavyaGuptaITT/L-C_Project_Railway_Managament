package com.railway.ui;

import java.util.ArrayList;
import java.util.List;

/** Prints rows as a left-aligned text table with a header line. */
public class TablePrinter {

    private final ConsoleIO io;

    public TablePrinter(ConsoleIO io) {
        this.io = io;
    }

    public void print(List<String> headers, List<List<String>> rows) {
        if (rows.isEmpty()) {
            io.println("  (no records)");
            return;
        }
        int[] widths = columnWidths(headers, rows);
        io.println(formatRow(headers, widths));
        io.println(separator(widths));
        rows.forEach(row -> io.println(formatRow(row, widths)));
    }

    private int[] columnWidths(List<String> headers, List<List<String>> rows) {
        int[] widths = new int[headers.size()];
        List<List<String>> allRows = new ArrayList<>(rows);
        allRows.add(headers);
        for (List<String> row : allRows) {
            for (int column = 0; column < widths.length; column++) {
                widths[column] = Math.max(widths[column], row.get(column).length());
            }
        }
        return widths;
    }

    private String formatRow(List<String> cells, int[] widths) {
        StringBuilder line = new StringBuilder(" ");
        for (int column = 0; column < widths.length; column++) {
            line.append(' ').append(String.format("%-" + widths[column] + "s", cells.get(column))).append(" |");
        }
        return line.substring(0, line.length() - 2);
    }

    private String separator(int[] widths) {
        StringBuilder line = new StringBuilder(" ");
        for (int width : widths) {
            line.append('-').append("-".repeat(width)).append("-+");
        }
        return line.substring(0, line.length() - 1);
    }
}
