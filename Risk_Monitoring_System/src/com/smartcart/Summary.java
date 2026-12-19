package com.smartcart;
import java.util.List;

public class Summary {
    int total;
    int successCount;
    int failedCount;
    int pendingCount;
    double successValue;
    double successRate;      
    int lowCount;
    int mediumCount;
    int highCount;
    Transaction highest;     
    List<Transaction> queue; 
}
