package com.loganalyzer.exceptions;

/**
 * CUSTOM CHECKED EXCEPTION: extends Exception (not RuntimeException), so the compiler
 * forces callers to either catch it or declare it with 'throws'.
 * Thrown for a line that has none of [INFO], [WARN], [ERROR].
 */
public class CorruptLogFormatException extends Exception {
    private static final long serialVersionUID = 1L;
    private final int lineNumber;

    public CorruptLogFormatException(String message, int lineNumber) {
        super(message);
        this.lineNumber = lineNumber;
    }

    public int getLineNumber() { return lineNumber; }
}