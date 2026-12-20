# 인스피언 EAI 과제

온라인 쇼핑몰의 주문을 회계(FTP 영수증)와 운송회사(DB)에 자동으로 연계하는 애플리케이션입니다.

기술 스택: Java 21, Spring Boot 4, Spring Data JPA, Maven

## 기능

| # | 기능 | 실행 시점 | 흐름 |
|---|------|-----------|------|
| 1 | 주문 수신 | `POST /orders` 요청 | 주문 XML → 검증 → `ORDER_TB` 저장 |
| 2 | 영수증 전송 | 30초마다 | `ORDER_TB` → 주문별 영수증 XML → FTP 업로드 |
| 3 | 배송 등록 | 60초마다 | 신규 주문 → `SHIPMENT_TB` 저장 → 주문 `STATUS`를 `N`에서 `Y`로 변경 |
| 4 | 처리 현황 조회 | `GET /orders/status` 요청 | 주문별 처리 단계 조회, 실패 내역은 `logs/error.log` |

## 실행 방법

Java 21과 Maven이 필요합니다.

```bash
# 1. 설정 파일을 만들고 API 인증 정보와 지원자 정보를 입력합니다.
cp config.properties.example config.properties

# 2. 빌드와 단위 테스트
mvn package

# 3. 접속 정보를 받아 복호화합니다. 처음 한 번만 실행하고,
#    setup-output/에 저장된 결과를 config.properties에 옮겨 적습니다.
java -jar target/eai-assignment.jar setup

# 4. 애플리케이션 실행
java -jar target/eai-assignment.jar
```

실행하면 영수증 전송과 배송 등록 작업이 바로 시작됩니다.

## API 사용 예시

주문 전송:

```bash
curl -X POST http://localhost:8080/orders -H "Content-Type: application/xml; charset=EUC-KR" --data-binary @order.xml
```

저장한 주문과 거부한 주문(사유 포함)을 JSON으로 응답합니다. `charset`을 생략하면 EUC-KR로 읽습니다.

처리 현황 조회:

```bash
curl "http://localhost:8080/orders/status"               # 전체 주문
curl "http://localhost:8080/orders/status?orderId=A001"  # 주문 1건
```

모든 처리가 끝난 주문은 `COMPLETED`, 남은 작업이 있으면 `WAITING RECEIPT`, `WAITING SHIPMENT`처럼 표시됩니다.

## 패키지 구조

Controller → Service → Repository 3계층입니다.

```
com.inspien.eai
├── EaiApplication  시작 지점
├── config/         DB 두 개의 JPA 설정, config.properties 값 연결
├── setup/          접속 정보 수신과 복호화
├── controller/     HTTP API (POST /orders, GET /orders/status)
├── service/        기능별 업무 로직
├── repository/     ORDER_TB, SHIPMENT_TB 접근
├── client/         FTP 전송
├── domain/         Order, Shipment 엔티티
└── dto/            API 응답 형식
```

## 설계에서 고려한 점

- **장애 분리**: 영수증과 배송은 주문 API와 분리한 주기 작업입니다. FTP나 운송회사 DB에 장애가 나도 주문은 계속 받고, 복구되면 밀린 작업을 다음 주기에 처리합니다.
- **영수증 중복 방지**: 파일명을 `이름_주문번호.xml`로 고정하고, FTP 목록에 이미 있는 파일은 건너뜁니다.
- **배송 중복과 누락 방지**: 배송을 먼저 저장하고 주문 상태를 나중에 바꿉니다. 중간에 실패하면 주문이 `N`으로 남아 다시 처리되고, 이미 등록된 배송은 건너뜁니다.
- **부분 처리**: 정상 주문은 저장하고, 필수값 누락이나 고객 정보 없음 같은 불량 주문은 사유와 함께 거부합니다.

## 알려진 한계

- 이미 저장된 `USER_ID`와 `ITEM_ID` 조합은 재전송으로 보고 거부합니다. 주문 XML에 고유번호가 없어서, 같은 고객이 같은 상품을 다시 주문한 경우도 거부됩니다.
- 주문번호는 마지막 번호에 1을 더해 만듭니다. 동시 요청이 같은 번호를 받으면 늦은 요청은 전체가 롤백되고 `409`를 응답하며, 그대로 다시 보내면 됩니다.
