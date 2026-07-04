package com.finchain.controller;

import com.finchain.dto.ApiResponse;
import com.finchain.dto.DepositRequest;
import com.finchain.dto.TransferRequest;
import com.finchain.entity.TransactionLog;
import com.finchain.service.BlockchainService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import javax.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * TransferController
 *
 * 블록체인 송금 서비스 REST API
 *
 * [엔드포인트 목록]
 *  GET  /api/balance/{address}      - 잔액 조회
 *  POST /api/deposit                - 입금
 *  POST /api/transfer               - 송금
 *  GET  /api/transactions/{address} - 송금 이력 조회
 */
@Slf4j
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "FinChain Transfer API", description = "블록체인 기반 송금 서비스 API")
public class TransferController {

    private final BlockchainService blockchainService;

    // ─────────────────────────────────────────
    // 잔액 조회
    // ─────────────────────────────────────────

    @GetMapping("/balance/{address}")
    @Operation(summary = "잔액 조회", description = "특정 지갑 주소의 컨트랙트 내 ETH 잔액을 조회합니다")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getBalance(
            @Parameter(description = "조회할 이더리움 지갑 주소 (0x...)")
            @PathVariable String address) {

        try {
            BigDecimal balance = blockchainService.getBalance(address);
            log.info("잔액 조회 | address: {} | balance: {} ETH", address, balance);

            return ResponseEntity.ok(ApiResponse.ok(
                    "잔액 조회 성공",
                    Map.of("address", address, "balance", balance, "unit", "ETH")
            ));
        } catch (Exception e) {
            log.error("잔액 조회 실패 | address: {} | error: {}", address, e.getMessage());
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    // ─────────────────────────────────────────
    // 입금
    // ─────────────────────────────────────────

    @PostMapping("/deposit")
    @Operation(summary = "입금", description = "컨트랙트에 ETH를 입금합니다")
    public ResponseEntity<ApiResponse<Map<String, Object>>> deposit(
            @Valid @RequestBody DepositRequest request) {

        try {
            String txHash = blockchainService.deposit(request.getAmount());
            log.info("입금 완료 | amount: {} ETH | txHash: {}", request.getAmount(), txHash);

            return ResponseEntity.ok(ApiResponse.ok(
                    "입금이 완료되었습니다",
                    Map.of("txHash", txHash, "amount", request.getAmount(), "unit", "ETH")
            ));
        } catch (Exception e) {
            log.error("입금 실패 | error: {}", e.getMessage());
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    // ─────────────────────────────────────────
    // 송금
    // ─────────────────────────────────────────

    @PostMapping("/transfer")
    @Operation(summary = "송금", description = "컨트랙트 내 잔액으로 다른 주소에 ETH를 송금합니다")
    public ResponseEntity<ApiResponse<Map<String, Object>>> transfer(
            @Valid @RequestBody TransferRequest request) {

        try {
            String txHash = blockchainService.transfer(request.getToAddress(), request.getAmount());
            log.info("송금 완료 | to: {} | amount: {} ETH | txHash: {}",
                    request.getToAddress(), request.getAmount(), txHash);

            return ResponseEntity.ok(ApiResponse.ok(
                    "송금이 완료되었습니다",
                    Map.of(
                            "txHash", txHash,
                            "toAddress", request.getToAddress(),
                            "amount", request.getAmount(),
                            "unit", "ETH"
                    )
            ));
        } catch (Exception e) {
            log.error("송금 실패 | error: {}", e.getMessage());
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    // ─────────────────────────────────────────
    // 송금 이력 조회
    // ─────────────────────────────────────────

    @GetMapping("/transactions/{address}")
    @Operation(summary = "송금 이력 조회", description = "특정 주소의 송금/수신 이력을 조회합니다 (MySQL 오프체인 조회)")
    public ResponseEntity<ApiResponse<List<TransactionLog>>> getTransactions(
            @Parameter(description = "조회할 이더리움 지갑 주소 (0x...)")
            @PathVariable String address) {

        try {
            List<TransactionLog> logs = blockchainService.getTransactions(address);
            log.info("이력 조회 | address: {} | count: {}", address, logs.size());

            return ResponseEntity.ok(ApiResponse.ok(
                    logs.size() + "건의 이력을 조회했습니다",
                    logs
            ));
        } catch (Exception e) {
            log.error("이력 조회 실패 | address: {} | error: {}", address, e.getMessage());
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }
}
