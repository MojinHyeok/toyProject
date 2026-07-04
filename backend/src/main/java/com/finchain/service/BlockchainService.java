package com.finchain.service;

import com.finchain.entity.TransactionLog;
import com.finchain.repository.TransactionLogRepository;
import javax.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.web3j.abi.FunctionEncoder;
import org.web3j.abi.FunctionReturnDecoder;
import org.web3j.abi.TypeReference;
import org.web3j.abi.datatypes.Address;
import org.web3j.abi.datatypes.Function;
import org.web3j.abi.datatypes.Type;
import org.web3j.abi.datatypes.generated.Uint256;
import org.web3j.crypto.Credentials;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.DefaultBlockParameterName;
import org.web3j.protocol.core.methods.request.Transaction;
import org.web3j.protocol.core.methods.response.EthCall;
import org.web3j.protocol.core.methods.response.EthGetTransactionReceipt;
import org.web3j.protocol.core.methods.response.EthSendTransaction;
import org.web3j.tx.RawTransactionManager;
import org.web3j.tx.gas.DefaultGasProvider;
import org.web3j.utils.Convert;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * BlockchainService
 *
 * Web3j를 사용해 FinChainTransfer 스마트 컨트랙트와 통신하는 서비스.
 *
 * 주요 기능:
 *  - getBalance()   : 특정 주소의 컨트랙트 내 잔액 조회
 *  - deposit()      : ETH 입금 (컨트랙트에 ETH 전송)
 *  - transfer()     : 컨트랙트 내 잔액으로 다른 주소에 송금
 *  - getTransactions(): 특정 주소의 송금 이력 조회 (MySQL)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BlockchainService {

    private final Web3j web3j;
    private final TransactionLogRepository txLogRepository;

    @Value("${blockchain.contract-address}")
    private String contractAddress;

    @Value("${blockchain.owner-private-key}")
    private String ownerPrivateKey;

    // 트랜잭션 서명에 사용할 자격증명 (개인키 → 지갑 주소 자동 계산)
    private Credentials credentials;

    // Hardhat 로컬 체인 ID
    private static final long CHAIN_ID = 31337L;

    @PostConstruct
    public void init() {
        // 개인키로 Credentials 생성 (Web3j가 트랜잭션 서명할 때 사용)
        this.credentials = Credentials.create(ownerPrivateKey);
        log.info("BlockchainService 초기화 완료. 지갑 주소: {}", credentials.getAddress());
    }

    // ─────────────────────────────────────────
    // 잔액 조회 (View 함수 — 가스비 없음)
    // ─────────────────────────────────────────

    /**
     * 특정 주소의 컨트랙트 내 ETH 잔액을 조회합니다.
     *
     * View 함수는 블록체인 상태를 변경하지 않아서 트랜잭션 없이 호출 가능.
     * 가스비가 발생하지 않음.
     *
     * @param address 조회할 지갑 주소
     * @return 잔액 (ETH 단위, BigDecimal)
     */
    public BigDecimal getBalance(String address) throws Exception {
        // 호출할 함수 정의: getBalance(address) → uint256
        Function function = new Function(
                "getBalance",
                Arrays.asList(new Address(address)),        // 입력 파라미터
                Arrays.asList(new TypeReference<Uint256>() {}) // 반환 타입
        );

        String encodedFunction = FunctionEncoder.encode(function);

        // eth_call: 트랜잭션 없이 읽기 전용 호출
        EthCall ethCall = web3j.ethCall(
                Transaction.createEthCallTransaction(
                        credentials.getAddress(),
                        contractAddress,
                        encodedFunction
                ),
                DefaultBlockParameterName.LATEST
        ).send();

        // 반환값 디코딩
        List<Type> result = FunctionReturnDecoder.decode(
                ethCall.getValue(),
                function.getOutputParameters()
        );

        BigInteger balanceWei = (BigInteger) result.get(0).getValue();

        // wei → ETH 변환 (1 ETH = 10^18 wei)
        return Convert.fromWei(balanceWei.toString(), Convert.Unit.ETHER);
    }

    // ─────────────────────────────────────────
    // 입금 (상태 변경 함수 — 가스비 발생)
    // ─────────────────────────────────────────

    /**
     * 컨트랙트에 ETH를 입금합니다.
     *
     * 상태를 변경하는 함수라 실제 트랜잭션이 생성되고 가스비가 발생.
     * 트랜잭션 해시를 반환.
     *
     * @param amountEth 입금할 ETH 양 (ETH 단위)
     * @return 트랜잭션 해시
     */
    public String deposit(BigDecimal amountEth) throws Exception {
        Function function = new Function(
                "deposit",
                Collections.emptyList(),
                Collections.emptyList()
        );

        // ETH → wei 변환
        BigInteger amountWei = Convert.toWei(amountEth.toString(), Convert.Unit.ETHER).toBigInteger();

        RawTransactionManager txManager = new RawTransactionManager(web3j, credentials, CHAIN_ID);

        EthSendTransaction tx = txManager.sendTransaction(
                DefaultGasProvider.GAS_PRICE,
                DefaultGasProvider.GAS_LIMIT,
                contractAddress,
                FunctionEncoder.encode(function),
                amountWei  // ETH 전송량 (payable)
        );

        String txHash = tx.getTransactionHash();
        log.info("입금 트랜잭션 전송 완료. txHash: {}", txHash);
        return txHash;
    }

    // ─────────────────────────────────────────
    // 송금
    // ─────────────────────────────────────────

    /**
     * 컨트랙트 내 잔액으로 다른 주소에 ETH를 송금합니다.
     *
     * @param toAddress 수신자 주소
     * @param amountEth 송금액 (ETH 단위)
     * @return 트랜잭션 해시
     */
    public String transfer(String toAddress, BigDecimal amountEth) throws Exception {
        BigInteger amountWei = Convert.toWei(amountEth.toString(), Convert.Unit.ETHER).toBigInteger();

        Function function = new Function(
                "transfer",
                Arrays.asList(
                        new Address(toAddress),
                        new Uint256(amountWei)
                ),
                Collections.emptyList()
        );

        RawTransactionManager txManager = new RawTransactionManager(web3j, credentials, CHAIN_ID);

        EthSendTransaction tx = txManager.sendTransaction(
                DefaultGasProvider.GAS_PRICE,
                DefaultGasProvider.GAS_LIMIT,
                contractAddress,
                FunctionEncoder.encode(function),
                BigInteger.ZERO  // ETH 전송 없음 (컨트랙트 내 잔액 사용)
        );

        String txHash = tx.getTransactionHash();
        log.info("송금 트랜잭션 전송 완료. from: {}, to: {}, amount: {} ETH, txHash: {}",
                credentials.getAddress(), toAddress, amountEth, txHash);

        return txHash;
    }

    // ─────────────────────────────────────────
    // 이력 조회 (MySQL)
    // ─────────────────────────────────────────

    /**
     * 특정 주소의 송금/수신 이력을 MySQL에서 조회합니다.
     * (블록체인이 아닌 오프체인 DB 조회 → 빠른 응답)
     */
    public List<TransactionLog> getTransactions(String address) {
        return txLogRepository.findByFromAddressOrToAddressOrderByCreatedAtDesc(
                address, address);
    }
}
