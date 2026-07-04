package com.finchain.service;

import com.finchain.entity.TransactionLog;
import com.finchain.repository.TransactionLogRepository;
import javax.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.web3j.abi.EventEncoder;
import org.web3j.abi.TypeReference;
import org.web3j.abi.datatypes.Address;
import org.web3j.abi.datatypes.Event;
import org.web3j.abi.datatypes.generated.Uint256;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.DefaultBlockParameterName;
import org.web3j.protocol.core.methods.request.EthFilter;
import org.web3j.utils.Convert;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;

/**
 * EventListenerService
 *
 * 블록체인에서 발생하는 TransferEvent를 실시간으로 수신하여 MySQL에 저장합니다.
 *
 * 동작 방식:
 *  1. SpringBoot 시작 시 @PostConstruct로 이벤트 구독 시작
 *  2. 누군가 transfer() 함수를 호출하면 컨트랙트가 TransferEvent를 emit
 *  3. Web3j가 해당 이벤트를 수신
 *  4. TransactionLog 엔티티로 변환해서 MySQL에 저장
 *
 * 이게 "온체인 → 오프체인 동기화" 핵심 패턴이야.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EventListenerService {

    private final Web3j web3j;
    private final TransactionLogRepository txLogRepository;

    @Value("${blockchain.contract-address}")
    private String contractAddress;

    /**
     * TransferEvent 정의
     * Solidity의 event TransferEvent(address indexed from, address indexed to, uint256 amount, uint256 timestamp)
     * 와 동일한 구조로 선언해야 올바르게 디코딩됨
     */
    private static final Event TRANSFER_EVENT = new Event(
            "TransferEvent",
            Arrays.asList(
                    new TypeReference<Address>(true) {},   // indexed: from
                    new TypeReference<Address>(true) {},   // indexed: to
                    new TypeReference<Uint256>(false) {},  // amount
                    new TypeReference<Uint256>(false) {}   // timestamp
            )
    );

    @PostConstruct
    public void startListening() {
        log.info("TransferEvent 리스너 시작. 컨트랙트: {}", contractAddress);

        // 이벤트 필터 설정: 이 컨트랙트에서 발생하는 TransferEvent만 구독
        EthFilter filter = new EthFilter(
                DefaultBlockParameterName.LATEST,
                DefaultBlockParameterName.LATEST,
                contractAddress
        ).addSingleTopic(EventEncoder.encode(TRANSFER_EVENT));

        // 이벤트 구독 (비동기 스트림)
        web3j.ethLogFlowable(filter).subscribe(
                eventLog -> {
                    try {
                        // indexed 파라미터는 topics에서, non-indexed는 data에서 추출
                        String fromAddress = "0x" + eventLog.getTopics().get(1).substring(26);
                        String toAddress   = "0x" + eventLog.getTopics().get(2).substring(26);

                        // data 디코딩 (amount, timestamp)
                        String data = eventLog.getData().substring(2); // 0x 제거
                        BigInteger amountWei  = new BigInteger(data.substring(0, 64), 16);
                        BigInteger chainTs    = new BigInteger(data.substring(64, 128), 16);

                        // wei → ETH
                        BigDecimal amountEth = Convert.fromWei(amountWei.toString(), Convert.Unit.ETHER);

                        // timestamp → LocalDateTime
                        LocalDateTime chainTimestamp = LocalDateTime.ofInstant(
                                Instant.ofEpochSecond(chainTs.longValue()),
                                ZoneId.of("Asia/Seoul")
                        );

                        // 중복 저장 방지
                        String txHash = eventLog.getTransactionHash();
                        if (txLogRepository.existsByTxHash(txHash)) {
                            return;
                        }

                        // MySQL 저장
                        TransactionLog log2 = TransactionLog.builder()
                                .txHash(txHash)
                                .blockNumber(eventLog.getBlockNumber().longValue())
                                .fromAddress(fromAddress)
                                .toAddress(toAddress)
                                .amount(amountEth)
                                .chainTimestamp(chainTimestamp)
                                .build();

                        txLogRepository.save(log2);
                        log.info("이벤트 저장 완료 | from: {} → to: {} | {} ETH | txHash: {}",
                                fromAddress, toAddress, amountEth, txHash);

                    } catch (Exception e) {
                        log.error("이벤트 처리 실패: {}", e.getMessage(), e);
                    }
                },
                error -> log.error("이벤트 리스너 오류: {}", error.getMessage())
        );
    }
}
