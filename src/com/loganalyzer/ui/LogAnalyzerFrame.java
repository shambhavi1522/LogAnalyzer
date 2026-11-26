package com.loganalyzer.ui;

import com.loganalyzer.io.LogGenerator;
import com.loganalyzer.io.ReportSerializer;
import com.loganalyzer.models.LogEntry;
import com.loganalyzer.threads.LogConsumerThread;
import com.loganalyzer.threads.LogProducerThread;
import com.loganalyzer.threads.PipelineListener;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.io.IOException;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.util.ArrayList;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.Timer;
import javax.swing.table.DefaultTableModel;

/**
 * Main window. Implements PipelineListener, so its callback methods are executed on the
 * Event Dispatch Thread (the worker threads call them through SwingUtilities.invokeLater).
 */
public class LogAnalyzerFrame extends JFrame implements PipelineListener {

    private static final long serialVersionUID = 1L;
    private static final File SAMPLE_FILE = new File("server_logs.txt");
    private static final File REPORT_FILE = new File("alerts_report.ser");

    // ---- Swing components ----
    private final JButton selectBtn   = new JButton("Select Log File");
    private final JButton generateBtn = new JButton("Generate Sample Log");
    private final JButton startBtn    = new JButton("Start Pipe Processing");
    private final JButton saveBtn     = new JButton("Save Serialized Report");

    private final JTextArea alertArea = new JTextArea();

    // Anonymous inner class: a DefaultTableModel whose cells cannot be edited.
    private final DefaultTableModel tableModel =
        new DefaultTableModel(new Object[] { "Line #", "Severity", "Message" }, 0) {
            private static final long serialVersionUID = 1L;
            @Override public boolean isCellEditable(int row, int col) { return false; }
        };
    private final JTable alertTable = new JTable(tableModel);

    private final JLabel countsLabel  = new JLabel(" ");
    private final JLabel threadsLabel = new JLabel(" ");

    // ---- Application state ----
    private File selectedFile;
    private final LogEntry.LogStats stats = new LogEntry.LogStats();   // shared between threads
    private Thread producerThread;
    private Thread consumerThread;
    private LogProducerThread producerTask;
    private LogConsumerThread consumerTask;
    private ArrayList<LogEntry> lastReport;
    private boolean running = false;
    private final Timer statusTimer;   // javax.swing.Timer: fires on the EDT, refreshes thread states

    public LogAnalyzerFrame(File defaultFile) {
        super("Producer-Consumer Log Analyzer & Pipe Processor");
        this.selectedFile = defaultFile;

        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLayout(new BorderLayout(5, 5));   // BorderLayout: NORTH, CENTER, SOUTH regions

        buildTopPanel();
        buildCenterPanel();
        buildStatusBar();
        wireListeners();

        statusTimer = new Timer(150, ev -> {
            refreshStatusBar();
            if (!running && isTerminated(producerThread) && isTerminated(consumerThread)) {
                ((Timer) ev.getSource()).stop();   // both threads are finished -> stop polling
            }
        });

        setSize(1050, 600);
        setLocationRelativeTo(null);
        refreshStatusBar();
        updateTitle();
    }

    // ------------------------------------------------------------------ layout
    private void buildTopPanel() {
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        top.add(selectBtn);
        top.add(generateBtn);
        top.add(startBtn);
        top.add(saveBtn);
        add(top, BorderLayout.NORTH);
    }

    private void buildCenterPanel() {
        alertArea.setEditable(false);
        alertArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JScrollPane left = new JScrollPane(alertArea);
        left.setBorder(BorderFactory.createTitledBorder("Live alerts streamed through the pipe"));

        JScrollPane right = new JScrollPane(alertTable);
        right.setBorder(BorderFactory.createTitledBorder("Parsed alerts (table)"));

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right);
        split.setResizeWeight(0.5);
        split.setDividerLocation(500);
        add(split, BorderLayout.CENTER);
    }

    private void buildStatusBar() {
        JPanel status = new JPanel(new GridLayout(2, 1));
        status.setBorder(BorderFactory.createEtchedBorder());
        countsLabel.setBorder(BorderFactory.createEmptyBorder(2, 8, 2, 8));
        threadsLabel.setBorder(BorderFactory.createEmptyBorder(2, 8, 2, 8));
        status.add(countsLabel);
        status.add(threadsLabel);
        add(status, BorderLayout.SOUTH);
    }

    private void wireListeners() {
        ButtonHandler handler = new ButtonHandler();
        selectBtn.setActionCommand("SELECT");
        generateBtn.setActionCommand("GENERATE");
        startBtn.setActionCommand("START");
        saveBtn.setActionCommand("SAVE");
        selectBtn.addActionListener(handler);
        generateBtn.addActionListener(handler);
        startBtn.addActionListener(handler);
        saveBtn.addActionListener(handler);
    }

    /** NON-STATIC INNER CLASS: one ActionListener handles all four buttons (EVENT HANDLING). */
    private class ButtonHandler implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            String cmd = e.getActionCommand();
            if ("SELECT".equals(cmd))        onSelectFile();
            else if ("GENERATE".equals(cmd)) onGenerateSample();
            else if ("START".equals(cmd))    onStartProcessing();
            else if ("SAVE".equals(cmd))     onSaveReport();
        }
    }

    // ------------------------------------------------------------------ button actions
    private void onSelectFile() {
        JFileChooser chooser = new JFileChooser(new File(System.getProperty("user.dir")));
        chooser.setDialogTitle("Select a log file");
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            selectedFile = chooser.getSelectedFile();
            updateTitle();
            JOptionPane.showMessageDialog(this, "Selected: " + selectedFile.getAbsolutePath(),
                    "File Selected", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    private void onGenerateSample() {
        if (SAMPLE_FILE.exists()) {
            int choice = JOptionPane.showConfirmDialog(this,
                    "server_logs.txt already exists. Overwrite it with a fresh sample?",
                    "Confirm Overwrite", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
            if (choice != JOptionPane.YES_OPTION) {
                return;
            }
        }
        try {
            LogGenerator.generate(SAMPLE_FILE);
            selectedFile = SAMPLE_FILE;
            updateTitle();
            JOptionPane.showMessageDialog(this,
                    "Sample log created: " + SAMPLE_FILE.getAbsolutePath()
                            + "\n(60 valid entries + 2 malformed lines)",
                    "Sample Generated", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Could not create sample log:\n" + ex.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void onStartProcessing() {
        if (selectedFile == null || !selectedFile.exists()) {
            JOptionPane.showMessageDialog(this,
                    "No valid log file selected.\nUse 'Select Log File' or 'Generate Sample Log' first.",
                    "No File", JOptionPane.ERROR_MESSAGE);
            return;
        }

        // Reset shared state and the screen.
        synchronized (stats) {
            stats.reset();
        }
        alertArea.setText("");
        tableModel.setRowCount(0);
        lastReport = null;

        // Create and CONNECT the pipe (small 512-byte buffer so the writer sometimes has to wait).
        PipedOutputStream pipeOut = new PipedOutputStream();
        PipedInputStream pipeIn;
        try {
            pipeIn = new PipedInputStream(pipeOut, 512);   // this constructor connects both ends
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Could not create pipe:\n" + ex.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        producerTask = new LogProducerThread(selectedFile, pipeOut, stats, this);
        consumerTask = new LogConsumerThread(pipeIn, stats, this);

        // Thread lifecycle: new Thread(...) -> state NEW. start() -> RUNNABLE.
        producerThread = new Thread(producerTask, "Producer-Thread");
        consumerThread = new Thread(consumerTask, "Consumer-Thread");

        running = true;
        setBusy(true);
        refreshStatusBar();      // shows NEW / NEW
        statusTimer.start();

        // Small delay before start() so the NEW state is visible on screen.
        Timer startDelay = new Timer(700, ev -> {
            consumerThread.start();
            producerThread.start();
        });
        startDelay.setRepeats(false);
        startDelay.start();
    }

    private void onSaveReport() {
        if (running) {
            JOptionPane.showMessageDialog(this, "Please wait until processing finishes.",
                    "Busy", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (lastReport == null || lastReport.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                    "There is no alert report yet.\nRun 'Start Pipe Processing' first.",
                    "Nothing to Save", JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            ReportSerializer.save(lastReport, REPORT_FILE);                 // serialize
            ArrayList<LogEntry> check = ReportSerializer.load(REPORT_FILE); // deserialize to verify
            JOptionPane.showMessageDialog(this,
                    "Saved " + lastReport.size() + " alerts to:\n" + REPORT_FILE.getAbsolutePath()
                            + "\n\nVerification: reloaded " + check.size() + " objects from disk.",
                    "Report Saved", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException | ClassNotFoundException ex) {
            JOptionPane.showMessageDialog(this, "Serialization failed:\n" + ex.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    // ------------------------------------------------------------------ PipelineListener (runs on EDT)
    @Override
    public void onAlert(LogEntry entry) {
        alertArea.append(entry.toString() + "\n");
        alertArea.setCaretPosition(alertArea.getDocument().getLength());
        tableModel.addRow(new Object[] { entry.getLineNumber(), entry.getSeverity(), entry.getMessage() });
        refreshStatusBar();
    }

    @Override
    public void onMalformed(String info) {
        alertArea.append("[SKIPPED - malformed] " + info + "\n");
        alertArea.setCaretPosition(alertArea.getDocument().getLength());
        refreshStatusBar();
    }

    @Override
    public void onFinished() {
        running = false;
        lastReport = consumerTask.getAlertsSnapshot();
        setBusy(false);
        refreshStatusBar();

        String problem = producerTask.getErrorMessage();
        if (problem == null) {
            problem = consumerTask.getErrorMessage();
        }
        if (problem != null) {
            JOptionPane.showMessageDialog(this, problem, "Processing Problem", JOptionPane.ERROR_MESSAGE);
        } else {
            int malformed;
            synchronized (stats) {
                malformed = stats.getMalformedCount();
            }
            JOptionPane.showMessageDialog(this,
                    "Processing complete.\nAlerts received: " + lastReport.size()
                            + "\nMalformed lines skipped: " + malformed,
                    "Done", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    // ------------------------------------------------------------------ helpers
    private void refreshStatusBar() {
        int total, info, warn, error, bad;
        double pct;
        synchronized (stats) {    // take a consistent snapshot while the threads may be writing
            total = stats.getTotalLines();
            info  = stats.getInfoCount();
            warn  = stats.getWarnCount();
            error = stats.getErrorCount();
            bad   = stats.getMalformedCount();
            pct   = stats.getAlertPercentage();
        }
        countsLabel.setText(String.format(
                "INFO: %d  |  WARN: %d  |  ERROR: %d  |  Malformed skipped: %d  |  Lines scanned: %d  |  Alert rate: %.1f%%",
                info, warn, error, bad, total, pct));
        threadsLabel.setText("Producer thread: " + stateOf(producerThread)
                + "   |   Consumer thread: " + stateOf(consumerThread));
    }

    private static String stateOf(Thread t) {
        return (t == null) ? "NOT CREATED" : t.getState().toString();   // Thread.State enum
    }

    private static boolean isTerminated(Thread t) {
        return t != null && t.getState() == Thread.State.TERMINATED;
    }

    private void setBusy(boolean busy) {
        selectBtn.setEnabled(!busy);
        generateBtn.setEnabled(!busy);
        startBtn.setEnabled(!busy);
        saveBtn.setEnabled(!busy);
    }

    private void updateTitle() {
        setTitle("Producer-Consumer Log Analyzer & Pipe Processor  -  "
                + (selectedFile == null ? "no file" : selectedFile.getName()));
    }
}