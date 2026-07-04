package com.finchain.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.http.HttpService;

/**
 * Web3j 설정 클래스
 *
 * Web3j는 이더리움 노드(Hardhat / Sepolia)와 통신하기 위한 Java 라이브러리입니다.
 * HTTP RPC 방식으로 연결하며, Spring Bean으로 등록하여 서비스 계층에서 주입받아 사용합니다.
 */
@Configuration
public class Web3jConfig {

    @Value("${blockchain.rpc-url}")
    private String rpcUrl;

    /**
     * Web3j 빈 등록
     * - HttpService: HTTP RPC로 이더리움 노드에 연결
     * - 로컬: http://127.0.0.1:8545 (Hardhat 노드)
     * - 테스트넷: Alchemy/Infura Sepolia RPC URL
     */
    @Bean
    public Web3j web3j() {
        return Web3j.build(new HttpService(rpcUrl));
    }
}
