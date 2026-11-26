package com.loganalyzer.models;

import java.io.Serializable;

/**
 * Abstract base class (cannot be instantiated directly).
 * Implements Serializable  -> objects can be written with ObjectOutputStream.
 * Implements LogFilterable -> subclasses must provide shouldAlert().
 */
public abstract class LogEntry implements Serializable, LogFilterable {

    // Version id used during deserialization to verify class compatibility.
    private static final long serialVersionUID = 1L;

    // protected: visible to this class, same package, and SUBCLASSES (InfoLog, WarnLog, ErrorLog).
    protected int lineNumber;
    protected String timestamp;
    protected String message;

    // transient: this field is SKIPPED during serialization (will be 0 after loading from .ser).
    protected transient long receivedAtMillis;

    /** Main constructor. 'super()' explicitly calls the Object class constructor. */
    public LogEntry(int lineNumber, String timestamp, String message) {
        super();
        this.lineNumber = lineNumber;
        this.timestamp = timestamp;
        this.message = message;
        this.receivedAtMillis = System.currentTimeMillis();
    }

    /** Overloaded constructor: 'this(...)' calls the constructor above (constructor chaining). */
    public LogEntry(int lineNumber, String message) {
        this(lineNumber, "N/A", message);
    }

    /** Abstract method: no body here, every concrete subclass must implement it. */
    public abstract String getSeverity();

    public int getLineNumber()   { return lineNumber; }
    public String getTimestamp() { return timestamp; }
    public String getMessage()   { return message; }

    @Override
    public String toString() {
        return String.format("[%s] line %d @ %s : %s", getSeverity(), lineNumber, timestamp, message);
    }

    /**
     * STATIC NESTED CLASS: belongs to LogEntry itself, so no LogEntry object is needed
     * to create it:  new LogEntry.LogStats().
     * Uses WRAPPER classes (Integer, Double) with autoboxing/unboxing.
     * NOTE: this class is not thread-safe by itself. The threads wrap calls in
     * synchronized (stats) { ... } blocks.
     */
    public static class LogStats {
        private Integer totalLines     = 0;   // autoboxing: int -> Integer
        private Integer infoCount      = 0;
        private Integer warnCount      = 0;
        private Integer errorCount     = 0;
        private Integer malformedCount = 0;

        public void addScanned()   { totalLines++; }      // unbox, add 1, box again
        public void addInfo()      { infoCount++; }
        public void addWarn()      { warnCount++; }
        public void addError()     { errorCount++; }
        public void addMalformed() { malformedCount++; }

        public Integer getTotalLines()     { return totalLines; }
        public Integer getInfoCount()      { return infoCount; }
        public Integer getWarnCount()      { return warnCount; }
        public Integer getErrorCount()     { return errorCount; }
        public Integer getMalformedCount() { return malformedCount; }

        /** Percentage of scanned lines that were WARN or ERROR, returned as a Double wrapper. */
        public Double getAlertPercentage() {
            if (totalLines == 0) {
                return Double.valueOf(0.0);
            }
            return Double.valueOf((warnCount + errorCount) * 100.0 / totalLines);
        }

        public void reset() {
            totalLines = 0; infoCount = 0; warnCount = 0; errorCount = 0; malformedCount = 0;
        }
    }
}