package com.loganalyzer.threads;

import com.loganalyzer.models.LogEntry;

/** Callback interface. The GUI implements it; worker threads call it via SwingUtilities.invokeLater(). */
public interface PipelineListener {
    void onAlert(LogEntry entry);      // a WARN/ERROR came out of the pipe
    void onMalformed(String info);     // a corrupt line was skipped
    void onFinished();                 // consumer reached end-of-pipe
}