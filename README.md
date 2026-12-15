# Inspien EAI Assignment

Plain Java 21 + Maven. Connects an online shop's orders to accounting (FTP receipts) and shipping (DB), EAI style.

| # | Interface | Flow |
|---|-----------|------|
| 1 | Order receive | REST (order XML, EUC-KR) -> ORDER_TB |
| 2 | Receipt | order -> receipt file -> FTP |
| 3 | Shipment | scheduled ORDER_TB -> SHIPMENT_TB, STATUS update |
| 4 | Tracking | `GET /orders/status[?orderId=A001]` per-order stage, `logs/error.log` for failures |

## Package layout

Controller -> Service -> Repository, like Spring MVC, but wired by hand in `Main` (no framework).

```
com.inspien.eai
├── Main          entry point, manual constructor injection, schedules background jobs
├── Config        reads config.properties
├── setup/        step 0: call recruiting API, decrypt connection info
├── controller/   HTTP endpoints (POST /orders, GET /orders/status)
├── service/      business logic per interface
├── repository/   JDBC access to ORDER_TB / SHIPMENT_TB
├── client/       FTP transport
└── domain/       Order, Shipment records
```

## Run

```bash
cp config.properties.example config.properties   # fill in API and applicant values
mvn package
java -cp target/eai-assignment.jar com.inspien.eai.setup.Setup   # once; copy decrypted values into config.properties
java -jar target/eai-assignment.jar
```

## Notes

- An order whose USER_ID + ITEM_ID is already stored is rejected as a resend. This keeps a repeated request
  harmless (rows cannot be deleted), at the cost of also rejecting a genuine repeat purchase of the same item.
