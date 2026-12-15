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
├── Main          entry point, manual constructor injection
├── Config        reads config.properties
├── setup/        step 0: call recruiting API, decrypt connection info
├── domain/       Order record
├── controller/   OrderController: HTTP endpoint (interface 1)
├── service/      OrderService, OrderXmlParser, ReceiptService, ShipmentService
├── repository/   JDBC access to ORDER_TB / SHIPMENT_TB
└── client/       FtpUploader: external FTP transport (interface 2)

Background jobs (receipts, shipments) run on a ScheduledExecutorService set up in Main.
```

## Run

```bash
cp config.properties.example config.properties   # fill in API and applicant values
mvn package
java -cp target/eai-assignment.jar com.inspien.eai.setup.Setup   # once; copy decrypted values into config.properties
java -jar target/eai-assignment.jar
```
