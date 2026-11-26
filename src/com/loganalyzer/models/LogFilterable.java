package com.loganalyzer.models;

/** Interface: a contract. Any class that implements it MUST define shouldAlert(). */
public interface LogFilterable {
    /** @return true if this log entry is critical (WARN/ERROR) and must travel through the pipe. */
    boolean shouldAlert();
}