package com.loganalyzer.io;

import com.loganalyzer.exceptions.CorruptLogFormatException;
import com.loganalyzer.models.ErrorLog;
import com.loganalyzer.models.InfoLog;
import com.loganalyzer.models.LogEntry;
import com.loganalyzer.models.WarnLog;

/** Turns one raw text line into a LogEntry object. Expected format: "timestamp [LEVEL] message". */
public final class LogParser {

    private static final String[] TAGS = { "[INFO]", "[WARN]", "[ERROR]" };

    private LogParser() { }   // utility class: no objects needed

    /**
     * 'throws' in the signature DECLARES that this method may fail with a checked exception.
     * 'throw' inside the body actually CREATES and RAISES the exception.
     */
    public static LogEntry parse(int lineNumber, String rawLine) throws CorruptLogFormatException {
        if (rawLine == null) {
            throw new CorruptLogFormatException("Null line", lineNumber);
        }

        // Find the tag that appears earliest in the line.
        String bestTag = null;
        int bestIndex = -1;
        for (String tag : TAGS) {
            int idx = rawLine.indexOf(tag);
            if (idx >= 0 && (bestIndex < 0 || idx < bestIndex)) {
                bestIndex = idx;
                bestTag = tag;
            }
        }

        if (bestTag == null) {
            // Malformed line: raise our custom exception.
            throw new CorruptLogFormatException("Missing [INFO]/[WARN]/[ERROR] tag -> " + rawLine, lineNumber);
        }

        String timestamp = rawLine.substring(0, bestIndex).trim();
        String message = rawLine.substring(bestIndex + bestTag.length()).trim();
        if (timestamp.isEmpty()) {
            timestamp = "N/A";
        }

        if ("[INFO]".equals(bestTag)) {
            return new InfoLog(lineNumber, timestamp, message);
        } else if ("[WARN]".equals(bestTag)) {
            return new WarnLog(lineNumber, timestamp, message);
        } else {
            return new ErrorLog(lineNumber, timestamp, message);
        }
    }
}