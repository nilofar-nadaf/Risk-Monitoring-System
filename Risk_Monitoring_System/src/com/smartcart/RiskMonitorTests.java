package com.smartcart;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


public class RiskMonitorTests {

    private static int passed = 0;
    private static int failed = 0;

    private static void check(String name, boolean condition) {
        if (condition) {
            passed++;
            System.out.println("PASS  " + name);
        } else {
            failed++;
            System.out.println("FAIL  " + name);
        }
    }

    private static Map<String, String> row(String id, String amount, String status,
                                           String logins, String device) {
        Map<String, String> m = new HashMap<>();
        m.put("transaction_id", id);
        m.put("amount", amount);
        m.put("payment_status", status);
        m.put("failed_logins", logins);
        m.put("device", device);
        return m;
    }

    private static List<String> signatures(List<Transaction> list) {
        List<String> out = new ArrayList<>();
        for (Transaction t : list) {
            out.add(t.getId() + "|" + t.getAmount() + "|" + t.getStatus() + "|"
                    + t.getFailedLogins() + "|" + t.getDevice() + "|" + t.getScore() + "|" + t.getRisk());
        }
        return out;
    }

    private static List<String> ids(List<Transaction> list) {
        List<String> out = new ArrayList<>();
        for (Transaction t : list) {
            out.add(t.getId());
        }
        return out;
    }

    private static RiskMonitor.Result run(String file) throws IOException {
        return RiskMonitor.process(RiskMonitor.loadCsv(file));
    }

    // ---- tests ----

    public static void main(String[] args) throws IOException {

        // Scoring
        int s1 = RiskMonitor.calculateScore(10000, 3, "KNOWN");
        check("10,000 / 3 logins / KNOWN scores 4 and is HIGH",
                s1 == 4 && RiskMonitor.getRiskLevel(s1).equals("HIGH"));

        int s2 = RiskMonitor.calculateScore(9999, 2, "NEW");
        check("9,999 / 2 logins / NEW scores 1 and is LOW",
                s2 == 1 && RiskMonitor.getRiskLevel(s2).equals("LOW"));

        check("all three rules together score 5", RiskMonitor.calculateScore(15000, 4, "NEW") == 5);

        String[] expectedLevels = {"LOW", "LOW", "MEDIUM", "MEDIUM", "HIGH", "HIGH"};
        boolean levelsOk = true;
        for (int s = 0; s <= 5; s++) {
            if (!RiskMonitor.getRiskLevel(s).equals(expectedLevels[s])) {
                levelsOk = false;
            }
        }
        check("score thresholds 0-1 LOW, 2-3 MEDIUM, 4-5 HIGH", levelsOk);

        // Sample data
        RiskMonitor.Result clean = run("transactions.csv");
        Summary sum = RiskMonitor.summarize(clean.valid);

        List<String> expected = new ArrayList<>();
        expected.add("TX101|2500.0|SUCCESS|0|KNOWN|0|LOW");
        expected.add("TX102|15000.0|FAILED|4|NEW|5|HIGH");
        expected.add("TX103|12000.0|SUCCESS|0|NEW|3|MEDIUM");
        expected.add("TX104|800.0|FAILED|3|KNOWN|2|MEDIUM");
        expected.add("TX105|10000.0|SUCCESS|3|KNOWN|4|HIGH");
        expected.add("TX106|500.0|PENDING|0|NEW|1|LOW");
        expected.add("TX107|7500.0|SUCCESS|1|KNOWN|0|LOW");
        expected.add("TX108|20000.0|FAILED|3|KNOWN|4|HIGH");
        check("sample data: every score and risk level matches the PDF",
                signatures(clean.valid).equals(expected));

        check("sample data: 8 valid transactions, none rejected",
                sum.total == 8 && clean.rejected.isEmpty());
        check("sample data: 4 success, 3 failed, 1 pending",
                sum.successCount == 4 && sum.failedCount == 3 && sum.pendingCount == 1);
        check("sample data: successful value INR 32,000 and 50% success rate",
                sum.successValue == 32000 && sum.successRate == 50);
        check("sample data: 3 low, 2 medium, 3 high",
                sum.lowCount == 3 && sum.mediumCount == 2 && sum.highCount == 3);
        check("sample data: highest-value transaction is TX108",
                sum.highest != null && sum.highest.getId().equals("TX108"));
        check("sample data: review queue is TX102, TX105, TX108",
                ids(sum.queue).equals(java.util.Arrays.asList("TX102", "TX105", "TX108")));

        // Search
        Transaction found = RiskMonitor.searchTransaction(clean.valid, "tx103");
        check("search TX103 finds score 3 MEDIUM (case-insensitive)",
                found != null && found.getScore() == 3 && found.getRisk().equals("MEDIUM"));
        check("search TX999 says Not found",
                RiskMonitor.searchTransaction(clean.valid, "TX999") == null
                        && RiskMonitor.searchMessage(clean.valid, "TX999").contains("Not found"));

        // Sorting ties
        List<Map<String, String>> tieRows = new ArrayList<>();
        tieRows.add(row("TX9", "20000", "SUCCESS", "3", "KNOWN"));
        tieRows.add(row("TX2", "20000", "FAILED", "3", "KNOWN"));
        tieRows.add(row("TX5", "20000", "SUCCESS", "3", "NEW"));
        RiskMonitor.Result ties = RiskMonitor.process(tieRows);
        check("review queue: higher score first, ties by ID (TX5, TX2, TX9)",
                ids(RiskMonitor.reviewQueue(ties.valid)).equals(java.util.Arrays.asList("TX5", "TX2", "TX9")));

        List<Map<String, String>> equalRows = new ArrayList<>();
        equalRows.add(row("TX8", "5000", "SUCCESS", "0", "KNOWN"));
        equalRows.add(row("TX3", "5000", "FAILED", "0", "KNOWN"));
        check("highest value tie goes to the lowest ID (TX3)",
                RiskMonitor.highestValue(RiskMonitor.process(equalRows).valid).getId().equals("TX3"));

        // Validation (bonus)
        RiskMonitor.Result dirty = run("transactions_with_bad_rows.csv");
        Summary dirtySum = RiskMonitor.summarize(dirty.valid);
        check("bad-rows file: 8 rows rejected", dirty.rejected.size() == 8);
        check("bad-rows file: valid records identical to the clean file",
                signatures(dirty.valid).equals(signatures(clean.valid)));
        check("bad-rows file: summary identical to the clean file",
                dirtySum.total == sum.total
                        && dirtySum.successValue == sum.successValue
                        && dirtySum.successRate == sum.successRate
                        && dirtySum.highCount == sum.highCount
                        && ids(dirtySum.queue).equals(ids(sum.queue)));

        String[][] badCases = {
                {"missing ID", "", "100", "SUCCESS", "0", "KNOWN"},
                {"negative amount", "A1", "-5", "SUCCESS", "0", "KNOWN"},
                {"text amount", "A2", "abc", "SUCCESS", "0", "KNOWN"},
                {"NaN amount", "A3", "NaN", "SUCCESS", "0", "KNOWN"},
                {"missing amount", "A8", "", "SUCCESS", "0", "KNOWN"},
                {"negative logins", "A4", "100", "SUCCESS", "-1", "KNOWN"},
                {"decimal logins", "A5", "100", "SUCCESS", "2.5", "KNOWN"},
                {"unknown status", "A6", "100", "REFUNDED", "0", "KNOWN"},
                {"unknown device", "A7", "100", "SUCCESS", "0", "UNKNOWN"},
        };
        for (String[] c : badCases) {
            List<Map<String, String>> one = new ArrayList<>();
            one.add(row(c[1], c[2], c[3], c[4], c[5]));
            RiskMonitor.Result r = RiskMonitor.process(one);
            check("rejects " + c[0], r.valid.isEmpty() && r.rejected.size() == 1);
        }

        List<Map<String, String>> dupRows = new ArrayList<>();
        dupRows.add(row("TX1", "-1", "SUCCESS", "0", "KNOWN"));   
        dupRows.add(row("TX1", "500", "SUCCESS", "0", "KNOWN"));  
        dupRows.add(row("TX1", "900", "FAILED", "0", "NEW"));     
        RiskMonitor.Result dup = RiskMonitor.process(dupRows);
        check("duplicate ID keeps the first valid occurrence",
                dup.valid.size() == 1 && dup.valid.get(0).getAmount() == 500 && dup.rejected.size() == 2);

        RiskMonitor.Result empty = RiskMonitor.process(new ArrayList<Map<String, String>>());
        Summary emptySum = RiskMonitor.summarize(empty.valid);
        check("empty input does not crash",
                emptySum.total == 0 && emptySum.successRate == 0 && emptySum.highest == null);

        System.out.println();
        System.out.println(passed + " passed, " + failed + " failed");
        if (failed > 0) {
            System.exit(1);
        }
    }
}
