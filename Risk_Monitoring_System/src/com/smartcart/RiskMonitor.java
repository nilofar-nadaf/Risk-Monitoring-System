package com.smartcart;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Scanner;
import java.util.Set;


public class RiskMonitor {

    static final double HIGH_AMOUNT = 10000;   
    static final int HIGH_FAILED_LOGINS = 3;   

    static final List<String> VALID_STATUSES = Arrays.asList("SUCCESS", "FAILED", "PENDING");
    static final List<String> VALID_DEVICES = Arrays.asList("KNOWN", "NEW");

    static final String DEFAULT_FILE = "transactions.csv";
    static final String LINE = "------------------------------------------------------------------";

    
    static class Result {
        List<Transaction> valid = new ArrayList<>();
        List<RejectedRow> rejected = new ArrayList<>();
    }


    
    public static int calculateScore(double amount, int failedLogins, String device) {
        int score = 0;
        if (amount >= HIGH_AMOUNT) {
            score += 2;
        }
        if (failedLogins >= HIGH_FAILED_LOGINS) {
            score += 2;
        }
        if ("NEW".equals(device)) {
            score += 1;
        }
        return score;
    }

    
    public static String getRiskLevel(int score) {
        if (score >= 4) {
            return "HIGH";
        }
        if (score >= 2) {
            return "MEDIUM";
        }
        return "LOW";
    }

    /** Plain-English list of the rules that fired (helps the reviewer). */
    public static String riskReasons(Transaction t) {
        List<String> reasons = new ArrayList<>();
        if (t.getAmount() >= HIGH_AMOUNT) {
            reasons.add("amount >= " + fmtAmount(HIGH_AMOUNT));
        }
        if (t.getFailedLogins() >= HIGH_FAILED_LOGINS) {
            reasons.add(HIGH_FAILED_LOGINS + "+ failed logins");
        }
        if ("NEW".equals(t.getDevice())) {
            reasons.add("new device");
        }
        return reasons.isEmpty() ? "none" : String.join(", ", reasons);
    }

    private static String text(Map<String, String> row, String key) {
        String value = row.get(key);
        return value == null ? "" : value.trim();
    }

    
    public static Transaction validateRow(Map<String, String> row) {
        String id = text(row, "transaction_id").toUpperCase();
        if (id.isEmpty()) {
            throw new IllegalArgumentException("missing transaction ID");
        }

        
        String rawAmount = text(row, "amount");
        if (rawAmount.isEmpty()) {
            throw new IllegalArgumentException("missing amount");
        }
        if (!rawAmount.matches("[+-]?(\\d+(\\.\\d*)?|\\.\\d+)")) {
            throw new IllegalArgumentException("amount '" + rawAmount + "' is not a number");
        }
        double amount = Double.parseDouble(rawAmount);
        if (amount < 0) {
            throw new IllegalArgumentException("amount " + rawAmount + " is negative");
        }

        // Payment status: must be one of the known values.
        String status = text(row, "payment_status").toUpperCase();
        if (!VALID_STATUSES.contains(status)) {
            throw new IllegalArgumentException(
                    "unknown payment status '" + text(row, "payment_status") + "'");
        }

        
        String rawLogins = text(row, "failed_logins");
        int logins;
        try {
            logins = Integer.parseInt(rawLogins);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "failed logins '" + rawLogins + "' is not a whole number");
        }
        if (logins < 0) {
            throw new IllegalArgumentException("failed logins " + logins + " is negative");
        }

        
        String device = text(row, "device").toUpperCase();
        if (!VALID_DEVICES.contains(device)) {
            throw new IllegalArgumentException("unknown device '" + text(row, "device") + "'");
        }

        return new Transaction(id, amount, status, logins, device);
    }

 
    public static Result process(List<Map<String, String>> rows) {
        Result result = new Result();
        Set<String> seen = new HashSet<>();

        for (int i = 0; i < rows.size(); i++) {
            Map<String, String> row = rows.get(i);
            int line = i + 2;                       // line 1 is the header
            if (row.containsKey("_line")) {
                line = Integer.parseInt(row.get("_line"));
            }
            String rawId = text(row, "transaction_id");

            try {
                Transaction t = validateRow(row);
                if (seen.contains(t.getId())) {
                    throw new IllegalArgumentException("duplicate transaction ID " + t.getId());
                }
                seen.add(t.getId());
                t.setScore(calculateScore(t.getAmount(), t.getFailedLogins(), t.getDevice()));
                t.setRisk(getRiskLevel(t.getScore()));
                result.valid.add(t);
            } catch (IllegalArgumentException e) {
                result.rejected.add(new RejectedRow(line, rawId.isEmpty() ? "(blank)" : rawId,
                        e.getMessage()));
            }
        }
        return result;
    }

    
    public static List<Map<String, String>> loadCsv(String fileName) throws IOException {
        Path path = Paths.get(fileName);
        List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
        if (lines.isEmpty()) {
            throw new IOException("the file is empty");
        }

        String headerLine = lines.get(0);
        if (headerLine.startsWith("\uFEFF")) {          
            headerLine = headerLine.substring(1);
        }
        String[] headers = headerLine.split(",", -1);
        for (int i = 0; i < headers.length; i++) {
            headers[i] = headers[i].trim().toLowerCase();
        }

        List<String> headerList = Arrays.asList(headers);
        for (String required : new String[] {"transaction_id", "amount", "payment_status",
                "failed_logins", "device"}) {
            if (!headerList.contains(required)) {
                throw new IOException("CSV is missing column: " + required);
            }
        }

        List<Map<String, String>> rows = new ArrayList<>();
        for (int i = 1; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.trim().isEmpty()) {
                continue;                                  
            }
            String[] parts = line.split(",", -1);
            Map<String, String> row = new HashMap<>();
            for (int c = 0; c < headers.length; c++) {
                row.put(headers[c], c < parts.length ? parts[c] : "");
            }
            row.put("_line", String.valueOf(i + 1));       // real line number in the file
            rows.add(row);
        }
        return rows;
    }

    public static List<Transaction> reviewQueue(List<Transaction> records) {
        List<Transaction> high = new ArrayList<>();
        for (Transaction t : records) {
            if ("HIGH".equals(t.getRisk())) {
                high.add(t);
            }
        }
        high.sort(new Comparator<Transaction>() {
            @Override
            public int compare(Transaction a, Transaction b) {
                if (a.getScore() != b.getScore()) {
                    return Integer.compare(b.getScore(), a.getScore());   
                }
                return a.getId().compareTo(b.getId());                    
            }
        });
        return high;
    }

    public static Transaction highestValue(List<Transaction> records) {
        Transaction best = null;
        for (Transaction t : records) {
            if (best == null
                    || t.getAmount() > best.getAmount()
                    || (t.getAmount() == best.getAmount() && t.getId().compareTo(best.getId()) < 0)) {
                best = t;
            }
        }
        return best;
    }

    public static Summary summarize(List<Transaction> records) {
        Summary s = new Summary();
        s.total = records.size();

        for (Transaction t : records) {
            switch (t.getStatus()) {
                case "SUCCESS":
                    s.successCount++;
                    s.successValue += t.getAmount();
                    break;
                case "FAILED":
                    s.failedCount++;
                    break;
                default:
                    s.pendingCount++;
                    break;
            }
            switch (t.getRisk()) {
                case "HIGH":
                    s.highCount++;
                    break;
                case "MEDIUM":
                    s.mediumCount++;
                    break;
                default:
                    s.lowCount++;
                    break;
            }
        }

        s.successRate = s.total == 0 ? 0 : (s.successCount * 100.0 / s.total);
        s.highest = highestValue(records);
        s.queue = reviewQueue(records);
        return s;
    }

    
    public static Transaction searchTransaction(List<Transaction> records, String query) {
        String q = query.trim().toUpperCase();
        for (Transaction t : records) {
            if (t.getId().equals(q)) {
                return t;
            }
        }
        return null;
    }

    public static String searchMessage(List<Transaction> records, String query) {
        if (query.trim().isEmpty()) {
            return "Please enter a transaction ID.";
        }
        String q = query.trim().toUpperCase();
        Transaction t = searchTransaction(records, query);
        if (t == null) {
            return "Search " + q + ": Not found (no transaction with this ID)";
        }
        return "Search " + q + ": Score " + t.getScore() + ", " + t.getRisk()
                + " | INR " + fmtAmount(t.getAmount()) + ", " + t.getStatus() + ", "
                + t.getFailedLogins() + " failed login(s), " + t.getDevice() + " device";
    }


    public static String fmtAmount(double value) {
        if (value == Math.rint(value)) {
            return String.format(Locale.US, "%,.0f", value);
        }
        return String.format(Locale.US, "%,.2f", value);
    }

    public static String fmtPercent(double value) {
        DecimalFormat df = new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.US));
        return df.format(value) + "%";
    }

    static void printTransactions(List<Transaction> records) {
        System.out.println();
        System.out.println("=== ALL TRANSACTIONS ===");
        System.out.printf("%-16s%13s  %-15s%9s  %s%n",
                "Transaction ID", "Amount (INR)", "Payment status", "Score / 5", "Risk");
        System.out.println(LINE);
        for (Transaction t : records) {
            System.out.printf("%-16s%13s  %-15s%9d  %s%n",
                    t.getId(), fmtAmount(t.getAmount()), t.getStatus(), t.getScore(), t.getRisk());
        }
    }

    static void printReviewQueue(List<Transaction> queue) {
        System.out.println();
        System.out.println("=== HIGH-RISK REVIEW QUEUE (manual review, not confirmed fraud) ===");
        if (queue.isEmpty()) {
            System.out.println("No HIGH-risk transactions.");
            return;
        }
        System.out.printf("%-16s%13s  %-9s%5s  %s%n",
                "Transaction ID", "Amount (INR)", "Status", "Score", "Why flagged");
        System.out.println(LINE);
        for (Transaction t : queue) {
            System.out.printf("%-16s%13s  %-9s%5d  %s%n",
                    t.getId(), fmtAmount(t.getAmount()), t.getStatus(), t.getScore(),
                    riskReasons(t));
        }
    }

    static void printSummary(Summary s) {
        System.out.println();
        System.out.println("=== BUSINESS SUMMARY ===");
        System.out.println("Valid transactions: " + s.total + " | Successful: " + s.successCount
                + " | Failed: " + s.failedCount + " | Pending: " + s.pendingCount);
        System.out.println("Successful payment value: INR " + fmtAmount(s.successValue)
                + " | Success rate: " + fmtPercent(s.successRate));
        System.out.println("Low: " + s.lowCount + " | Medium: " + s.mediumCount
                + " | High: " + s.highCount);
        if (s.highest != null) {
            System.out.println("Highest-value transaction: " + s.highest.getId()
                    + " (INR " + fmtAmount(s.highest.getAmount()) + ")");
        } else {
            System.out.println("Highest-value transaction: none");
        }
        List<String> ids = new ArrayList<>();
        for (Transaction t : s.queue) {
            ids.add(t.getId());
        }
        System.out.println("High-risk review queue: " + (ids.isEmpty() ? "none" : String.join(", ", ids)));
    }

    static void printRejected(List<RejectedRow> rejected) {
        System.out.println();
        System.out.println("=== REJECTED ROWS (not used in any total) ===");
        if (rejected.isEmpty()) {
            System.out.println("None. All rows were valid.");
            return;
        }
        System.out.printf("%-6s%-14s%s%n", "Line", "ID", "Reason");
        System.out.println(LINE);
        for (RejectedRow r : rejected) {
            System.out.printf("%-6d%-14s%s%n", r.getLine(), r.getId(), r.getReason());
        }
    }


    public static void main(String[] args) {
        String fileName = DEFAULT_FILE;
        List<String> searches = new ArrayList<>();

        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("--search") && i + 1 < args.length) {
                searches.add(args[++i]);
            } else {
                fileName = args[i];
            }
        }

        List<Map<String, String>> rows;
        try {
            rows = loadCsv(fileName);
        } catch (java.nio.file.NoSuchFileException e) {
            System.out.println("Could not read '" + fileName + "': file not found. "
                    + "Run the program from the folder that contains the CSV file.");
            System.exit(1);
            return;
        } catch (IOException e) {
            System.out.println("Could not read '" + fileName + "': " + e.getMessage());
            System.exit(1);
            return;
        }

        Result result = process(rows);
        Summary summary = summarize(result.valid);

        System.out.println("Input file: " + Paths.get(fileName).getFileName()
                + " | rows read: " + rows.size()
                + " | valid: " + result.valid.size()
                + " | rejected: " + result.rejected.size());
        printTransactions(result.valid);
        printReviewQueue(summary.queue);
        printSummary(summary);
        printRejected(result.rejected);

        System.out.println();
        System.out.println("=== SEARCH BY TRANSACTION ID ===");
        if (!searches.isEmpty()) {
            for (String q : searches) {
                System.out.println(searchMessage(result.valid, q));
            }
            return;
        }

        Scanner scanner = new Scanner(System.in);
        while (true) {
            System.out.print("Enter a transaction ID to search (press Enter to exit): ");
            if (!scanner.hasNextLine()) {
                System.out.println();
                break;
            }
            String q = scanner.nextLine();
            if (q.trim().isEmpty()) {
                break;
            }
            System.out.println(searchMessage(result.valid, q));
        }
    }
}
