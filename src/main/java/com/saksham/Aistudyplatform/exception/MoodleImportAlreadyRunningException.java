package com.saksham.Aistudyplatform.exception;

public class MoodleImportAlreadyRunningException extends RuntimeException {

    public MoodleImportAlreadyRunningException() {
        super("A Moodle import is already running for this account");
    }
}
