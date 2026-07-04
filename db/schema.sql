-- FinChain Transfer DB 스키마
-- MySQL 8.0+

CREATE DATABASE IF NOT EXISTS finchain_db
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE finchain_db;

-- ─────────────────────────────────────────────────
-- 트랜잭션 로그 테이블
-- 블록체인 이벤트(TransferEvent)를 오프체인에 동기화
-- ─────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS tx_logs (
    id             BIGINT          NOT NULL AUTO_INCREMENT,
    tx_hash        VARCHAR(66)     NOT NULL COMMENT '이더리움 트랜잭션 해시 (0x 포함)',
    block_number   BIGINT          NOT NULL COMMENT '트랜잭션이 포함된 블록 번호',
    from_address   VARCHAR(42)     NOT NULL COMMENT '송금자 지갑 주소',
    to_address     VARCHAR(42)     NOT NULL COMMENT '수신자 지갑 주소',
    amount         DECIMAL(36, 18) NOT NULL COMMENT '송금액 (ETH 단위)',
    chain_timestamp DATETIME       NOT NULL COMMENT '블록 타임스탬프 (온체인 기준)',
    created_at     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT 'DB 저장 시각',

    PRIMARY KEY (id),
    UNIQUE KEY uq_tx_hash (tx_hash),
    INDEX idx_from_address (from_address),
    INDEX idx_to_address   (to_address),
    INDEX idx_chain_timestamp (chain_timestamp)
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci
  COMMENT='블록체인 송금 이벤트 오프체인 로그';


-- ─────────────────────────────────────────────────
-- 지갑(사용자) 테이블
-- 서비스 내부 사용자와 이더리움 지갑 주소 매핑
-- ─────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS wallets (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    nickname       VARCHAR(50)  NOT NULL COMMENT '사용자 닉네임',
    address        VARCHAR(42)  NOT NULL COMMENT '이더리움 지갑 주소',
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (id),
    UNIQUE KEY uq_address (address)
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci
  COMMENT='서비스 지갑 등록 테이블';
