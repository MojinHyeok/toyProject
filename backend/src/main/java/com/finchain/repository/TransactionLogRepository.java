package com.finchain.repository;

import com.finchain.entity.TransactionLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TransactionLogRepository extends JpaRepository<TransactionLog, Long> {

    /** 특정 주소가 송금한 이력 조회 */
    List<TransactionLog> findByFromAddressOrderByCreatedAtDesc(String fromAddress);

    /** 특정 주소가 수신한 이력 조회 */
    List<TransactionLog> findByToAddressOrderByCreatedAtDesc(String toAddress);

    /** 주소가 관련된 모든 이력 (송금 + 수신) */
    List<TransactionLog> findByFromAddressOrToAddressOrderByCreatedAtDesc(
            String fromAddress, String toAddress);

    /** 트랜잭션 해시로 중복 체크 */
    Optional<TransactionLog> findByTxHash(String txHash);

    boolean existsByTxHash(String txHash);
}
