package com.smartcart;

public class Transaction {
    private final String id;
    private final double amount;
    private final String status;     
    private final int failedLogins;
    private final String device;      
    private int score;
    private String risk;              

    public Transaction(String id, double amount, String status, int failedLogins, String device) {
        this.id = id;
        this.amount = amount;
        this.status = status;
        this.failedLogins = failedLogins;
        this.device = device;
    }

    public String getId() { return id; }
    public double getAmount() { return amount; }
    public String getStatus() { return status; }
    public int getFailedLogins() { return failedLogins; }
    public String getDevice() { return device; }
    public int getScore() { return score; }
    public String getRisk() { return risk; }

    public void setScore(int score) { this.score = score; }
    public void setRisk(String risk) { this.risk = risk; }
}
