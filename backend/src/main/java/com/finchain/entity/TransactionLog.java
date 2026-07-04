package com.finchain.entity;

import javax.persistence.*;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 트랜잭션 로그 엔티티 (오프체인 DB 저장용)
 *
 * 블록체인 상의 TransferEvent를 수신하면 이 테이블에도 기록합니다.
 * → 빠른 조회, 검색, 통계 분석을 위한 오프체인 인덱스 역할
 */
@Entity
@Table(name = "tx_logs")
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TransactionLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 이더리움 트랜잭션 해시 (온체인 원본 식별자) */
    @Column(name = "tx_hash", nullable = false, unique = true, length = 66)
    private String txHash;

    /** 블록 번호 */
    @Column(name = "block_number", nullable = false)
    private Long blockNumber;

    /** 송금자 지갑 주소 */
    @Column(name = "from_address", nullable = false, length = 42)
    private String fromAddress;

    /** 수신자 지갑 주소 */
    @Column(name = "to_address", nullable = false, length = 42)
    private String toAddress;

    /** 송금액 (단위: ETH, 소수점 18자리) */
    @Column(name = "amount", nullable = false, precision = 36, scale = 18)
    private BigDecimal amount;

    /** 온체인 타임스탬프 (블록 timestamp) */
    @Column(name = "chain_timestamp", nullable = false)
    private LocalDateTime chainTimestamp;

    /** DB 저장 시각 */
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
