package com.loganalyzer.io;

import com.loganalyzer.models.LogEntry;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.ArrayList;

/**
 * OBJECT SERIALIZATION = converting a live Java object graph into a byte stream (and back).
 * Requirement: the class (and everything it references) implements Serializable.
 * ObjectOutputStream.writeObject()  -> serialize
 * ObjectInputStream.readObject()    -> deserialize (needs a cast + may throw ClassNotFoundException)
 * 'transient' fields (LogEntry.receivedAtMillis) are skipped and come back as 0.
 */
public final class ReportSerializer {

    private ReportSerializer() { }

    public static void save(ArrayList<LogEntry> report, File file) throws IOException {
        ObjectOutputStream oos = null;
        try {
            // FileOutputStream (bytes to disk) -> BufferedOutputStream (speed) -> ObjectOutputStream (objects)
            oos = new ObjectOutputStream(new BufferedOutputStream(new FileOutputStream(file)));
            oos.writeObject(report);   // ArrayList and all its LogEntry objects are serialized
            oos.flush();
        } finally {
            if (oos != null) {
                oos.close();
            }
        }
    }

    @SuppressWarnings("unchecked")
    public static ArrayList<LogEntry> load(File file) throws IOException, ClassNotFoundException {
        ObjectInputStream ois = null;
        try {
            ois = new ObjectInputStream(new BufferedInputStream(new FileInputStream(file)));
            return (ArrayList<LogEntry>) ois.readObject();
        } finally {
            if (ois != null) {
                ois.close();
            }
        }
    }
}