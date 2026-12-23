package com.saksham.Aistudyplatform.exception;

public class QuizLockedException extends RuntimeException {
    public QuizLockedException() { super("A quiz cannot be edited after an attempt has been submitted"); }
}
