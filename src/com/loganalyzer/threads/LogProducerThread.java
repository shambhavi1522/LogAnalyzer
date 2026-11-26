package com.loganalyzer.threads;

import com.loganalyzer.exceptions.CorruptLogFormatException;
import com.loganalyzer.exceptions.EmptyLogFileException;
import com.loganalyzer.io.LogParser;
import com.loganalyzer.models.LogEntry;

import javax.swing.SwingUtilities;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.Closeable;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.PipedOutputStream;

/**
 * PRODUCER: reads the file, parses each line, and pushes only WARN/ERROR entries
 * into the PipedOutputStream.
 *
 * PIPE THEORY (viva):
 *  - PipedOutputStream (write end) + PipedInputStream (read end) form an in-memory channel
 *    for communication between TWO THREADS of the same JVM.
 *  - They hold a small circular buffer. If it is full, the writer BLOCKS until the reader
 *    consumes data. If it is empty, the reader BLOCKS until the writer sends data.
 *  - Closing the write end signals end-of-stream: the reader then gets EOF.
 *  - FILTER STREAMS: DataOutputStream/BufferedOutputStream wrap the raw pipe and add features
 *    (typed writes like writeInt/writeUTF, and buffering).
 */
public class LogProducerThread implements Runnable {

    private static final int DELAY_MS = 80;   // slows the demo so thread states are visible

    private final File inputFile;
    private final PipedOutputStream pipeOut;
    private final LogEntry.LogStats stats;
    private final PipelineListener listener;
    private volatile String errorMessage;     // volatile: written by this thread, read by the GUI thread

    public LogProducerThread(File inputFile, PipedOutputStream pipeOut,
                             LogEntry.LogStats stats, PipelineListener listener) {
        this.inputFile = inputFile;
        this.pipeOut = pipeOut;
        this.stats = stats;
        this.listener = listener;
    }

    public String getErrorMessage() { return errorMessage; }

    @Override
    public void run() {
        BufferedReader reader = null;
        DataOutputStream out = null;
        int nonBlankLines = 0;

        try {
            reader = new BufferedReader(new FileReader(inputFile));
            out = new DataOutputStream(new BufferedOutputStream(pipeOut));

            String line;
            int lineNo = 0;
            while ((line = reader.readLine()) != null) {
                lineNo++;
                if (line.trim().isEmpty()) {
                    continue;
                }
                nonBlankLines++;

                // SYNCHRONIZED BLOCK: only one thread at a time may hold the lock on 'stats'.
                // The consumer thread updates the same object, so we must protect it.
                synchronized (stats) {
                    stats.addScanned();
                }

                try {
                    LogEntry entry = LogParser.parse(lineNo, line);   // may throw CorruptLogFormatException
                    if (entry.shouldAlert()) {
                        writeEntry(out, entry);                       // goes through the pipe
                    } else {
                        synchronized (stats) {
                            stats.addInfo();
                        }
                    }
                } catch (CorruptLogFormatException e) {
                    // Handled INSIDE the loop: bad line is skipped, thread keeps running.
                    synchronized (stats) {
                        stats.addMalformed();
                    }
                    final String info = "line " + e.getLineNumber() + ": " + e.getMessage();
                    SwingUtilities.invokeLater(() -> listener.onMalformed(info));
                }

                Thread.sleep(DELAY_MS);   // thread goes TIMED_WAITING here
            }

            if (nonBlankLines == 0) {
                throw new EmptyLogFileException("The log file is empty: " + inputFile.getName());
            }

        } catch (EmptyLogFileException | IOException e) {
            errorMessage = e.getClass().getSimpleName() + ": " + e.getMessage();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            errorMessage = "Producer was interrupted.";
        } catch (RuntimeException e) {
            errorMessage = "Unexpected producer error: " + e;
        } finally {
            // ALWAYS close: closing the write end of the pipe tells the consumer "no more data".
            closeQuietly(reader);
            if (out != null) {
                closeQuietly(out);      // flushes and closes the pipe through the wrapper chain
            } else {
                closeQuietly(pipeOut);
            }
        }
    }

    /** Wire format: int line, UTF severity, UTF timestamp, UTF message. */
    private void writeEntry(DataOutputStream out, LogEntry e) throws IOException {
        out.writeInt(e.getLineNumber());
        out.writeUTF(e.getSeverity());
        out.writeUTF(e.getTimestamp());
        out.writeUTF(e.getMessage());
        out.flush();   // push bytes into the pipe immediately so the consumer sees them live
    }

    private static void closeQuietly(Closeable c) {
        if (c != null) {
            try {
                c.close();
            } catch (IOException ignored) {
                // nothing sensible to do while cleaning up
            }
        }
    }
}