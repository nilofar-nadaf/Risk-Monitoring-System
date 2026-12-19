package com.smartcart;

public class RejectedRow {
    private final int line;
    private final String id;
    private final String reason;

    public RejectedRow(int line, String id, String reason) {
        this.line = line;
        this.id = id;
        this.reason = reason;
    }

    public int getLine() { return line; }
    public String getId() { return id; }
    public String getReason() { return reason; }
}
