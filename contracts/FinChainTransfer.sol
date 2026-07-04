// SPDX-License-Identifier: MIT
pragma solidity ^0.8.0;

/**
 * @title FinChainTransfer
 * @notice  블록체인 개발자 채용 토이프로젝트
 * @dev 잔액 조회, 이더 송금, 거래 이벤트 로깅, 소유자 권한 제어를 지원하는 금융 송금 컨트랙트
 *      재진입 공격(Reentrancy Attack) 방어 패턴 적용
 */
contract FinChainTransfer {

    // ─────────────────────────────────────────
    // 상태 변수
    // ─────────────────────────────────────────

    /// @notice 컨트랙트 소유자 주소
    address public owner;

    /// @notice 컨트랙트 일시정지 여부 (소유자만 변경 가능)
    bool public paused;

    /// @notice 재진입 공격 방지용 잠금 변수
    bool private _locked;

    /// @notice 주소별 입금 잔액 (단위: wei)
    mapping(address => uint256) private balances;

    // ─────────────────────────────────────────
    // 이벤트 정의
    // ─────────────────────────────────────────

    /**
     * @notice 송금 발생 시 기록되는 이벤트
     * @param from     송금자 주소
     * @param to       수신자 주소
     * @param amount   송금액 (wei)
     * @param timestamp 트랜잭션 타임스탬프
     */
    event TransferEvent(
        address indexed from,
        address indexed to,
        uint256 amount,
        uint256 timestamp
    );

    /**
     * @notice 입금 발생 시 기록되는 이벤트
     * @param depositor 입금자 주소
     * @param amount    입금액 (wei)
     */
    event DepositEvent(
        address indexed depositor,
        uint256 amount
    );

    /**
     * @notice 출금 발생 시 기록되는 이벤트
     * @param withdrawer 출금자 주소
     * @param amount     출금액 (wei)
     */
    event WithdrawEvent(
        address indexed withdrawer,
        uint256 amount
    );

    /**
     * @notice 컨트랙트 일시정지 상태 변경 이벤트
     * @param isPaused 정지 여부
     */
    event PausedEvent(bool isPaused);

    // ─────────────────────────────────────────
    // 접근 제어 제어자 (Modifier)
    // ─────────────────────────────────────────

    /// @dev 소유자만 실행 가능 (Ownable 패턴)
    modifier onlyOwner() {
        require(msg.sender == owner, unicode"FinChain: 소유자만 실행할 수 있습니다");
        _;
    }

    /// @dev 컨트랙트가 정지 상태가 아닐 때만 실행 가능
    modifier whenNotPaused() {
        require(!paused, unicode"FinChain: 컨트랙트가 현재 정지 상태입니다");
        _;
    }

    /// @dev 재진입 공격 방지 (Reentrancy Guard)
    modifier nonReentrant() {
        require(!_locked, unicode"FinChain: 재진입이 감지되었습니다");
        _locked = true;
        _;
        _locked = false;
    }

    // ─────────────────────────────────────────
    // 생성자
    // ─────────────────────────────────────────

    /**
     * @notice 컨트랙트 배포 시 배포자를 소유자로 설정
     */
    constructor() {
        owner = msg.sender;
        paused = false;
        _locked = false;
    }

    // ─────────────────────────────────────────
    // 핵심 기능 함수
    // ─────────────────────────────────────────

    /**
     * @notice 컨트랙트에 이더를 입금하여 잔액을 충전합니다
     * @dev ETH를 전송하면서 호출해야 합니다 (payable)
     */
    function deposit() external payable whenNotPaused {
        require(msg.value > 0, unicode"FinChain: 입금액은 0보다 커야 합니다");

        balances[msg.sender] += msg.value;

        emit DepositEvent(msg.sender, msg.value);
    }

    /**
     * @notice 지정된 주소로 이더를 송금합니다
     * @dev Checks-Effects-Interactions 패턴 적용으로 재진입 공격 방어
     * @param to     수신자 주소
     * @param amount 송금액 (wei)
     */
    function transfer(address payable to, uint256 amount)
        external
        whenNotPaused
        nonReentrant
    {
        // ── Checks (유효성 검사) ──
        require(to != address(0), unicode"FinChain: 수신자 주소가 유효하지 않습니다");
        require(to != msg.sender, unicode"FinChain: 자기 자신에게 송금할 수 없습니다");
        require(amount > 0, unicode"FinChain: 송금액은 0보다 커야 합니다");
        require(balances[msg.sender] >= amount, unicode"FinChain: 잔액이 부족합니다");

        // ── Effects (상태 변경) ──
        balances[msg.sender] -= amount;
        balances[to] += amount;

        // ── Interactions (외부 호출) ──
        (bool success, ) = to.call{value: amount}("");
        require(success, unicode"FinChain: 이더 전송에 실패했습니다");

        emit TransferEvent(msg.sender, to, amount, block.timestamp);
    }

    /**
     * @notice 잔액을 출금합니다
     * @dev Checks-Effects-Interactions 패턴 적용
     * @param amount 출금액 (wei)
     */
    function withdraw(uint256 amount)
        external
        whenNotPaused
        nonReentrant
    {
        // ── Checks ──
        require(amount > 0, unicode"FinChain: 출금액은 0보다 커야 합니다");
        require(balances[msg.sender] >= amount, unicode"FinChain: 잔액이 부족합니다");

        // ── Effects ──
        balances[msg.sender] -= amount;

        // ── Interactions ──
        (bool success, ) = payable(msg.sender).call{value: amount}("");
        require(success, unicode"FinChain: 출금 전송에 실패했습니다");

        emit WithdrawEvent(msg.sender, amount);
    }

    // ─────────────────────────────────────────
    // 조회 함수 (View)
    // ─────────────────────────────────────────

    /**
     * @notice 특정 주소의 컨트랙트 내 잔액을 조회합니다
     * @param account 조회할 지갑 주소
     * @return 잔액 (wei)
     */
    function getBalance(address account) external view returns (uint256) {
        require(account != address(0), unicode"FinChain: 유효하지 않은 주소입니다");
        return balances[account];
    }

    /**
     * @notice 컨트랙트가 보유한 총 ETH 잔액을 조회합니다 (소유자 전용)
     * @return 컨트랙트 총 잔액 (wei)
     */
    function getContractBalance() external view onlyOwner returns (uint256) {
        return address(this).balance;
    }

    // ─────────────────────────────────────────
    // 소유자 전용 관리 함수 (Ownable 패턴)
    // ─────────────────────────────────────────

    /**
     * @notice 컨트랙트를 일시정지합니다 (긴급 상황 대응용)
     */
    function pause() external onlyOwner {
        paused = true;
        emit PausedEvent(true);
    }

    /**
     * @notice 컨트랙트 일시정지를 해제합니다
     */
    function unpause() external onlyOwner {
        paused = false;
        emit PausedEvent(false);
    }

    /**
     * @notice 컨트랙트 소유권을 이전합니다
     * @param newOwner 새로운 소유자 주소
     */
    function transferOwnership(address newOwner) external onlyOwner {
        require(newOwner != address(0), unicode"FinChain: 새 소유자 주소가 유효하지 않습니다");
        owner = newOwner;
    }

    // ─────────────────────────────────────────
    // Fallback / Receive
    // ─────────────────────────────────────────

    /**
     * @notice 직접 ETH 전송 수신 처리 (deposit과 동일하게 잔액에 반영)
     */
    receive() external payable {
        if (msg.value > 0) {
            balances[msg.sender] += msg.value;
            emit DepositEvent(msg.sender, msg.value);
        }
    }
}
