package com.example.standupbot.intelligence;

/** Temporary service failure or invalid model output; safe for the heuristic fallback. */
public class GeminiFallbackException extends RuntimeException {
    public GeminiFallbackException(String message) { super(message); }
    public GeminiFallbackException(String message, Throwable cause) { super(message, cause); }
}
