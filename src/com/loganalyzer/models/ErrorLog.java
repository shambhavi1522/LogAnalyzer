package com.loganalyzer.models;

/** ERROR entries are critical alerts. */
public class ErrorLog extends LogEntry {
    private static final long serialVersionUID = 1L;

    public ErrorLog(int lineNumber, String timestamp, String message) {
        super(lineNumber, timestamp, message);
    }

    @Override public String getSeverity() { return "ERROR"; }
    @Override public boolean shouldAlert() { return true; }
}