package com.smartcart;

public class RiskMonitorBadRows {

    public static void main(String[] args) {
        RiskMonitor.main(new String[] {
                "transactions_with_bad_rows.csv",
                "--search", "TX101"      // TX101 appears twice: the first row is kept
        });
    }
}
