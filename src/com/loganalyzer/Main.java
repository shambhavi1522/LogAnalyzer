package com.loganalyzer;

import com.loganalyzer.io.LogGenerator;
import com.loganalyzer.ui.LogAnalyzerFrame;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.io.File;
import java.io.IOException;

/** Entry point. The GUI is created on the Event Dispatch Thread, the safe way to launch Swing. */
public class Main {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
                // fall back to the default look and feel
            }

            File sample = new File("server_logs.txt");
            try {
                LogGenerator.ensureSampleExists(sample);   // auto-create sample log if missing
            } catch (IOException e) {
                JOptionPane.showMessageDialog(null, "Could not create sample log:\n" + e.getMessage(),
                        "Startup Error", JOptionPane.ERROR_MESSAGE);
            }

            new LogAnalyzerFrame(sample).setVisible(true);
        });
    }
}