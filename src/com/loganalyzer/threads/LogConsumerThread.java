package com.loganalyzer.threads;

import com.loganalyzer.models.ErrorLog;
import com.loganalyzer.models.LogEntry;
import com.loganalyzer.models.WarnLog;

import javax.swing.SwingUtilities;
import java.io.BufferedInputStream;
import java.io.Closeable;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.PipedInputStream;
import java.util.ArrayList;

/**
 * CONSUMER: reads entries from the PipedInputStream (read end of the pipe), updates the shared
 * LogStats, and sends each alert to the GUI.
 *
 * Swing is NOT thread-safe: only the Event Dispatch Thread (EDT) may touch components.
 * So worker threads never update the GUI directly; they use SwingUtilities.invokeLater(),
 * which queues the Runnable to run on the EDT.
 */
public class LogConsumerThread implements Runnable {

    private final PipedInputStream pipeIn;
    private final LogEntry.LogStats stats;
    private final PipelineListener listener;
    private final ArrayList<LogEntry> alerts = new ArrayList<LogEntry>();
    private volatile String errorMessage;

    public LogConsumerThread(PipedInputStream pipeIn, LogEntry.LogStats stats, PipelineListener listener) {
        this.pipeIn = pipeIn;
        this.stats = stats;
        this.listener = listener;
    }

    public String getErrorMessage() { return errorMessage; }

    /** Thread-safe copy of the collected alerts (used later for serialization). */
    public ArrayList<LogEntry> getAlertsSnapshot() {
        synchronized (alerts) {
            return new ArrayList<LogEntry>(alerts);
        }
    }

    @Override
    public void run() {
        DataInputStream in = null;
        try {
            in = new DataInputStream(new BufferedInputStream(pipeIn));

            while (true) {
                int lineNo;
                try {
                    lineNo = in.readInt();      // BLOCKS here while the pipe is empty
                } catch (EOFException eof) {
                    break;                      // producer closed the pipe -> normal end of stream
                }
                String severity = in.readUTF();
                String timestamp = in.readUTF();
                String message = in.readUTF();

                // Rebuild the object on this side of the pipe (polymorphism: stored as LogEntry).
                final LogEntry entry;
                if ("ERROR".equals(severity)) {
                    entry = new ErrorLog(lineNo, timestamp, message);
                } else {
                    entry = new WarnLog(lineNo, timestamp, message);
                }

                // SYNCHRONIZED BLOCK on the shared stats object (the producer also updates it).
                synchronized (stats) {
                    if (entry instanceof ErrorLog) {
                        stats.addError();
                    } else {
                        stats.addWarn();
                    }
                }
                synchronized (alerts) {
                    alerts.add(entry);
                }

                // Hand the entry to the GUI on the Event Dispatch Thread.
                SwingUtilities.invokeLater(() -> listener.onAlert(entry));
            }
        } catch (IOException e) {
            errorMessage = "Consumer I/O error: " + e.getMessage();
        } finally {
            closeQuietly(in);   // closes the read end of the pipe
            SwingUtilities.invokeLater(() -> listener.onFinished());
        }
    }

    private static void closeQuietly(Closeable c) {
        if (c != null) {
            try {
                c.close();
            } catch (IOException ignored) {
                // ignore while cleaning up
            }
        }
    }
}