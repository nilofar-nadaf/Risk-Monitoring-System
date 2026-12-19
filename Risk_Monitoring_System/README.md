# E-commerce Transaction Risk Monitoring System

A Java-based project developed for the **Campus to Corporate – Industry Readiness Challenge** by UNIQUE System Skills (India).

## About the Project

This project monitors e-commerce transactions and identifies potentially risky payments using predefined rules. It generates a risk score and identifies transactions that need manual review.

## Technologies Used
- Java (Core Java)
- CSV File Handling
- Java Collections
- File Handling

## Risk Detection Rules

| Condition | Points |
|---|---:|
| Amount ≥ ₹10,000 | +2 |
| Failed login attempts ≥ 3 | +2 |
| New device | +1 |

**Risk Levels:**
- 0–1: LOW
- 2–3: MEDIUM
- 4–5: HIGH

## Features
- Transaction risk score calculation.
- LOW, MEDIUM and HIGH risk classification.
- High-risk transaction review queue.
- Highest-value transaction identification.
- Transaction search by ID.
- CSV data validation.
- Duplicate transaction detection.
- Summary reports.
- 29 test cases.

## Project Structure

```text
E-commerce-Risk-Monitoring/
│
├── RiskMonitor.java
├── Transaction.java
├── RejectedRow.java
├── Summary.java
├── RiskMonitorTests.java
│
├── transactions.csv
├── transactions_with_bad_rows.csv
│
├── sample_output.txt
├── sample_output_bad_rows.txt
└── README.md
```

## How to Run

**Requirements:** Java 8 or newer.

1. Clone the repository.
2. Open the project folder in a terminal.
3. Compile the Java files:

```bash
javac *.java
```

4. Run the program:

```bash
java RiskMonitor
```

5. Run the tests:

```bash
java RiskMonitorTests
```

## Sample Results

| Metric | Result |
|---|---:|
| Total Transactions | 8 |
| Successful Payments | 4 |
| Failed Payments | 3 |
| Pending Payments | 1 |
| LOW Risk | 3 |
| MEDIUM Risk | 2 |
| HIGH Risk | 3 |

**High-Risk Review Queue:** TX102, TX105, TX108

## Testing

The project includes 29 test cases covering risk calculations, score boundaries, CSV validation, duplicate handling, searching, sorting and empty input.

## Important Note

A HIGH-risk transaction is flagged for manual review. It does not necessarily mean fraud. Payment status does not affect the risk score.

All transaction data used in this project is synthetic and created for demonstration purposes.