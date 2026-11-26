package com.loganalyzer.exceptions;

/** CUSTOM CHECKED EXCEPTION: thrown when the log file contains no usable lines at all. */
public class EmptyLogFileException extends Exception {
    private static final long serialVersionUID = 1L;

    public EmptyLogFileException(String message) {
        super(message);
    }
}