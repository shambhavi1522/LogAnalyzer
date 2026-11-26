package com.loganalyzer.models;

/** Concrete subclass (INHERITANCE): INFO lines are NOT critical, so they never enter the pipe. */
public class InfoLog extends LogEntry {
    private static final long serialVersionUID = 1L;

    public InfoLog(int lineNumber, String timestamp, String message) {
        super(lineNumber, timestamp, message);   // super(...) calls the parent constructor
    }

    @Override public String getSeverity() { return "INFO"; }
    @Override public boolean shouldAlert() { return false; }
}