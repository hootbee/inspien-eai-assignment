# Inspien EAI Assignment

Java 21 + Spring Boot 4 + Maven. Connects an online shop's orders to accounting (FTP receipts) and shipping (DB), EAI style.

| # | Interface | Flow |
|---|-----------|------|
| 1 | Order receive | REST (order XML, EUC-KR) -> ORDER_TB |
| 2 | Receipt | order -> receipt file -> FTP |
| 3 | Shipment | scheduled ORDER_TB -> SHIPMENT_TB, STATUS update |
| 4 | Tracking | `GET /orders/status[?orderId=A001]` per-order stage, `logs/error.log` for failures |

## Package layout

Controller -> Service -> Repository (Spring MVC, Spring Data JPA, @Transactional, @Scheduled, Lombok).

```
com.inspien.eai
├── EaiApplication  entry point (@SpringBootApplication, @EnableScheduling)
├── config/       JPA setup for the two DBs, config.properties bindings
├── setup/        step 0: call recruiting API, decrypt connection info
├── controller/   HTTP endpoints (POST /orders, GET /orders/status)
├── service/      business logic per interface
├── repository/   Spring Data JPA repositories for ORDER_TB / SHIPMENT_TB
├── client/       FTP transport
├── domain/       Order, Shipment JPA entities
└── dto/          API response bodies
```

## Run

```bash
cp config.properties.example config.properties   # fill in API and applicant values
mvn package
java -jar target/eai-assignment.jar setup   # once; copy decrypted values into config.properties
java -jar target/eai-assignment.jar
```

Send an order and check its progress:

```bash
curl -X POST http://localhost:8080/orders -H "Content-Type: application/xml; charset=EUC-KR" --data-binary @order.xml
curl "http://localhost:8080/orders/status?orderId=A001"
```

The response lists saved orders and rejected ones with the reason. Receipts (every 30 s) and shipments (every 60 s)
follow on their own, and the order then shows `COMPLETED`.

## Notes

- An order whose USER_ID + ITEM_ID is already stored is rejected as a resend. This keeps a repeated request
  harmless (rows cannot be deleted), at the cost of also rejecting a genuine repeat purchase of the same item.
