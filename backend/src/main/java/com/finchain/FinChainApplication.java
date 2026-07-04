package com.finchain;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * FinChain Transfer - 블록체인 기반 금융 송금 서비스
 *
 * 기술 스택:
 *  - SpringBoot 3.x
 *  - Web3j (이더리움 연동)
 *  - MySQL (트랜잭션 로그 오프체인 저장)
 *  - Hardhat Local Node → Sepolia Testnet
 */
@SpringBootApplication
public class FinChainApplication {
    public static void main(String[] args) {
        SpringApplication.run(FinChainApplication.class, args);
    }
}
