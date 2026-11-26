package com.loganalyzer.io;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;

/** Creates a realistic sample server_logs.txt: 60 valid lines + 2 malformed lines = 62 lines. */
public final class LogGenerator {

    private static final int TOTAL_ENTRIES = 60;

    private static final String[] INFO_MSGS = {
        "User login successful for user_id=1042",
        "Cache warmed up in 230ms",
        "Scheduled backup completed successfully",
        "Health check OK on node-3",
        "Config reloaded from /etc/app.conf",
        "Session created for 192.168.1.15",
        "GET /api/v1/orders served in 48ms"
    };
    private static final String[] WARN_MSGS = {
        "Memory usage at 82 percent",
        "Slow database query took 3.4s",
        "Retrying connection to payment gateway (attempt 2)",
        "Disk usage on /var at 88 percent",
        "Deprecated API endpoint /v1/legacy called"
    };
    private static final String[] ERROR_MSGS = {
        "NullPointerException in OrderService.process()",
        "Database connection timeout after 30s",
        "Failed to write /var/log/app.log: permission denied",
        "Payment gateway returned HTTP 503",
        "OutOfMemoryError: Java heap space in worker-7",
        "Unhandled exception in AuthController"
    };

    private LogGenerator() { }

    /** Generates the sample file only if it does not exist yet (project works out of the box). */
    public static void ensureSampleExists(File file) throws IOException {
        if (!file.exists()) {
            generate(file);
        }
    }

    public static void generate(File file) throws IOException {
        PrintWriter out = null;
        try {
            out = new PrintWriter(new BufferedWriter(new FileWriter(file)));
            int infoIdx = 0, warnIdx = 0, errIdx = 0;

            for (int i = 0; i < TOTAL_ENTRIES; i++) {
                // The two intentionally malformed lines (no severity tag).
                if (i == 17) out.println("### CORRUPTED ENTRY ### disk sector read failure ??");
                if (i == 41) out.println("2024-05-12 10:20:45 server restarted without severity tag");

                String ts = String.format("2024-05-12 10:%02d:%02d", i / 2, (i % 2) * 30 + (i % 5));
                int r = i % 10;
                if (r == 3 || r == 7) {
                    out.println(ts + " [WARN] " + WARN_MSGS[warnIdx++ % WARN_MSGS.length]);
                } else if (r == 9) {
                    out.println(ts + " [ERROR] " + ERROR_MSGS[errIdx++ % ERROR_MSGS.length]);
                } else {
                    out.println(ts + " [INFO] " + INFO_MSGS[infoIdx++ % INFO_MSGS.length]);
                }
            }
        } finally {
            // finally ALWAYS runs, so the file handle is released even if an exception occurred.
            if (out != null) {
                out.close();
            }
        }
    }
}