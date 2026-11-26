package com.loganalyzer.models;

/** WARN entries are critical alerts (polymorphism: used through the LogEntry type). */
public class WarnLog extends LogEntry {
    private static final long serialVersionUID = 1L;

    public WarnLog(int lineNumber, String timestamp, String message) {
        super(lineNumber, timestamp, message);
    }

    @Override public String getSeverity() { return "WARN"; }
    @Override public boolean shouldAlert() { return true; }
}
