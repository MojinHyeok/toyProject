# FinChain Transfer

> 블록체인 기반 간단 금융 송금 서비스  
> Solidity 스마트 컨트랙트 + Spring Boot 백엔드 연동 Toy 프로젝트

---

## 📌 프로젝트 개요

이더리움 스마트 컨트랙트를 직접 작성하고, Spring Boot 백엔드와 연동하여  
**입금 → 송금 → 이력 조회**의 전체 흐름을 구현한 블록체인 기반 금융 서비스입니다.

| 항목 | 내용 |
|------|------|
| 프로젝트명 | FinChain Transfer |
| 목적 | 스마트 컨트랙트 개발/배포 + Spring Boot 연동 경험 |
| 네트워크 | Hardhat 로컬 이더리움 노드 (Chain ID: 31337) |

---

## 🛠 기술 스택

| 영역 | 기술 |
|------|------|
| 스마트 컨트랙트 | Solidity 0.8.20 |
| 컨트랙트 개발 도구 | Hardhat, Chai (테스트) |
| 백엔드 | Spring Boot 2.7.18 (Java 11) |
| 블록체인 연동 | Web3j 4.9.8 |
| 데이터베이스 | MySQL 8.0 (오프체인 이력 저장) |
| API 문서 | Swagger UI (springdoc-openapi 1.7.0) |
| 빌드 도구 | Maven |

---

## 🏗 아키텍처

```
┌─────────────────────────────────────────────────────┐
│                   Client (Swagger UI)                │
└────────────────────────┬────────────────────────────┘
                         │ HTTP REST API
┌────────────────────────▼────────────────────────────┐
│              Spring Boot (Port 8080)                 │
│                                                      │
│  TransferController                                  │
│       │                                              │
│  BlockchainService  ◄──────────────────────────┐    │
│       │  Web3j (RawTransactionManager)          │    │
│       │  eth_call / sendRawTransaction          │    │
│                                                 │    │
│  EventListenerService                           │    │
│       │  ethLogFlowable (비동기 이벤트 구독)     │    │
│       │                                         │    │
│  MySQL (tx_logs 테이블)  ◄───────────────────────    │
└────────────────────────┬────────────────────────────┘
                         │ JSON-RPC (HTTP)
┌────────────────────────▼────────────────────────────┐
│         Hardhat Local Node (Port 8545)               │
│                                                      │
│         FinChainTransfer.sol                         │
│         0x5FbDB2315678afecb367f032d93F642f64180aa3  │
└─────────────────────────────────────────────────────┘
```

### 온체인 vs 오프체인

| 구분 | 저장 위치 | 설명 |
|------|----------|------|
| 잔액 / 트랜잭션 | 블록체인 (온체인) | 스마트 컨트랙트 state 변수 |
| 송금 이력 | MySQL (오프체인) | EventListener가 이벤트 감지 후 동기화 |

---

## 📂 프로젝트 구조

```
finchain-transfer/
├── contracts/
│   └── FinChainTransfer.sol          # 스마트 컨트랙트
├── test/
│   └── FinChainTransfer.test.js      # Hardhat 테스트 (27개)
├── scripts/
│   └── deploy.js                     # 배포 스크립트
├── artifacts/                        # 컴파일된 ABI/bytecode (자동 생성)
├── hardhat.config.js
├── db/
│   └── schema.sql                    # MySQL 스키마
└── backend/
    └── src/main/java/com/finchain/
        ├── config/
        │   └── Web3jConfig.java      # Web3j Bean 설정
        ├── entity/
        │   └── TransactionLog.java   # JPA 엔티티
        ├── repository/
        │   └── TransactionLogRepository.java
        ├── service/
        │   ├── BlockchainService.java      # 컨트랙트 호출 로직
        │   └── EventListenerService.java   # 이벤트 구독/MySQL 동기화
        ├── controller/
        │   └── TransferController.java     # REST API
        └── dto/
            ├── TransferRequest.java
            ├── DepositRequest.java
            └── ApiResponse.java
```

---

## ⚙️ 스마트 컨트랙트 핵심 설계

### FinChainTransfer.sol 주요 기능

| 함수 | 설명 |
|------|------|
| `deposit()` | ETH를 컨트랙트에 입금 (payable) |
| `transfer(to, amount)` | 컨트랙트 내 잔액으로 다른 주소에 송금 |
| `withdraw(amount)` | 오너가 컨트랙트에서 ETH 인출 |
| `getBalance(addr)` | 특정 주소의 잔액 조회 (view) |
| `pause() / unpause()` | 긴급 일시정지 (Circuit Breaker 패턴) |

---

## 🚀 실행 방법

### 사전 준비

- Node.js 18+
- Java 11
- MySQL 8.0
- Maven

### 1. DB 세팅

```sql
-- MySQL Workbench에서 실행
SOURCE db/schema.sql;
```

### 2. Hardhat 로컬 노드 실행

```bash
npm install
npx hardhat node
# → 127.0.0.1:8545 에서 로컬 이더리움 노드 시작
```

### 3. 스마트 컨트랙트 배포

```bash
# 새 터미널에서
npx hardhat run scripts/deploy.js --network localhost
# → 컨트랙트 주소 출력 (application.yml에 복사)
```

### 4. Spring Boot 실행

```bash
cd backend
mvn spring-boot:run
# → http://localhost:8080
```

### 5. Swagger UI 접속

```
http://localhost:8080/swagger-ui.html
```

---

## 📡 API 명세

| Method | Endpoint | 설명 |
|--------|----------|------|
| GET | `/api/balance/{address}` | 지갑 주소의 컨트랙트 내 ETH 잔액 조회 |
| POST | `/api/deposit` | 컨트랙트에 ETH 입금 |
| POST | `/api/transfer` | 컨트랙트 내 잔액으로 다른 주소에 ETH 송금 |
| GET | `/api/transactions/{address}` | 특정 주소의 송금/수신 이력 조회 (MySQL) |

### 요청/응답 예시

**POST /api/deposit**
```json
// Request
{ "amount": 1.0 }

// Response
{
  "success": true,
  "message": "입금이 완료되었습니다",
  "data": {
    "txHash": "0xabc123...",
    "amount": 1.0,
    "unit": "ETH"
  }
}
```

**POST /api/transfer**
```json
// Request
{
  "toAddress": "0x70997970C51812dc3A010C7d01b50e0d17dc79C8",
  "amount": 0.5
}

// Response
{
  "success": true,
  "message": "송금이 완료되었습니다",
  "data": {
    "txHash": "0xdef456...",
    "toAddress": "0x70997970C51812dc3A010C7d01b50e0d17dc79C8",
    "amount": 0.5,
    "unit": "ETH"
  }
}
```



---

## 📝 테스트

```bash
npx hardhat test
```

총 **27개** 테스트 케이스:
- deposit / withdraw / getBalance 기본 동작
- transfer 잔액 부족 / 정상 송금
- onlyOwner 접근 제어
- pause / unpause (Circuit Breaker)
- receive() fallback

