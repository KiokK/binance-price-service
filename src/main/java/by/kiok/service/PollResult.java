package by.kiok.service;

/** Outcome of one polling cycle that did not fail. */
public enum PollResult {
    /** A new snapshot was stored. */
    STORED,
    /** The source returned a snapshot we already have. */
    ALREADY_STORED,
    /** Nothing was done: the source asked for a pause and it is still active. */
    PAUSED
}
