package com.railway.ui;

import java.io.BufferedReader;
import java.io.Console;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.lang.reflect.Method;
import java.nio.charset.Charset;

/** The only class that touches standard input and output. */
public class ConsoleIO {

    private final BufferedReader reader;
    private final PrintStream out;

    public ConsoleIO(InputStream in, PrintStream out) {
        this.reader = new BufferedReader(new InputStreamReader(in, Charset.defaultCharset()));
        this.out = out;
    }

    public void println(String text) {
        out.println(text);
    }

    public void println() {
        out.println();
    }

    public void heading(String title) {
        String line = "=".repeat(Math.max(40, title.length() + 4));
        out.println();
        out.println(line);
        out.println("  " + title);
        out.println(line);
    }

    public String readLine(String prompt) {
        out.print(prompt);
        out.flush();
        try {
            String line = reader.readLine();
            if (line == null) {
                throw new InputClosedException();
            }
            return line.trim();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read from the console.", e);
        }
    }

    /** Reads a password without echo when running in a real terminal. */
    public char[] readSecret(String prompt) {
        Console console = System.console();
        if (console == null || !isInteractive(console)) {
            return readLine(prompt).toCharArray();
        }
        char[] secret = console.readPassword(prompt);
        if (secret == null) {
            throw new InputClosedException();
        }
        return secret;
    }

    /**
     * Since Java 22 System.console() can exist even when input is redirected; then
     * Console.isTerminal() tells the truth. It is called reflectively so the code
     * still compiles for Java 17, where every non-null console is interactive.
     */
    private boolean isInteractive(Console console) {
        try {
            Method isTerminal = Console.class.getMethod("isTerminal");
            return (Boolean) isTerminal.invoke(console);
        } catch (ReflectiveOperationException e) {
            return true;
        }
    }
}
