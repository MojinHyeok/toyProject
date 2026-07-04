const { expect } = require("chai");
const { ethers } = require("hardhat");

/**
 * FinChainTransfer 스마트 컨트랙트 테스트 스위트
 *
 * 테스트 항목:
 *  1. 배포 및 초기 상태 검증
 *  2. 입금(deposit) 기능
 *  3. 잔액 조회(getBalance) 기능
 *  4. 송금(transfer) 기능 및 이벤트
 *  5. 출금(withdraw) 기능
 *  6. Ownable 패턴 (pause / unpause / transferOwnership)
 *  7. 예외 처리 (잔액 부족, 정지 상태, 재진입 등)
 */
describe("FinChainTransfer", function () {
  let finChain;
  let owner, alice, bob, attacker;

  // 테스트용 ETH 금액 상수 (ethers v6 기준)
  const ONE_ETH  = ethers.parseEther("1.0");
  const HALF_ETH = ethers.parseEther("0.5");
  const ZERO     = 0n;

  // 각 테스트 전 컨트랙트 재배포
  beforeEach(async function () {
    [owner, alice, bob, attacker] = await ethers.getSigners();

    const FinChainFactory = await ethers.getContractFactory("FinChainTransfer");
    finChain = await FinChainFactory.deploy();
    await finChain.waitForDeployment();
  });

  // ─────────────────────────────────────────
  // 1. 배포 및 초기 상태
  // ─────────────────────────────────────────
  describe("배포 및 초기 상태", function () {
    it("소유자가 배포자로 설정되어야 한다", async function () {
      expect(await finChain.owner()).to.equal(owner.address);
    });

    it("초기 paused 상태는 false여야 한다", async function () {
      expect(await finChain.paused()).to.equal(false);
    });
  });

  // ─────────────────────────────────────────
  // 2. 입금 (deposit)
  // ─────────────────────────────────────────
  describe("입금 (deposit)", function () {
    it("이더를 입금하면 잔액이 증가해야 한다", async function () {
      await finChain.connect(alice).deposit({ value: ONE_ETH });
      expect(await finChain.getBalance(alice.address)).to.equal(ONE_ETH);
    });

    it("DepositEvent 이벤트가 발생해야 한다", async function () {
      await expect(finChain.connect(alice).deposit({ value: ONE_ETH }))
        .to.emit(finChain, "DepositEvent")
        .withArgs(alice.address, ONE_ETH);
    });

    it("0 ETH 입금 시 revert 되어야 한다", async function () {
      await expect(
        finChain.connect(alice).deposit({ value: 0 })
      ).to.be.revertedWith("FinChain: 입금액은 0보다 커야 합니다");
    });

    it("paused 상태에서 입금 시 revert 되어야 한다", async function () {
      await finChain.connect(owner).pause();
      await expect(
        finChain.connect(alice).deposit({ value: ONE_ETH })
      ).to.be.revertedWith("FinChain: 컨트랙트가 현재 정지 상태입니다");
    });
  });

  // ─────────────────────────────────────────
  // 3. 잔액 조회 (getBalance)
  // ─────────────────────────────────────────
  describe("잔액 조회 (getBalance)", function () {
    it("입금 전 잔액은 0이어야 한다", async function () {
      expect(await finChain.getBalance(alice.address)).to.equal(ZERO);
    });

    it("address(0) 조회 시 revert 되어야 한다", async function () {
      await expect(
        finChain.getBalance(ethers.ZeroAddress)
      ).to.be.revertedWith("FinChain: 유효하지 않은 주소입니다");
    });

    it("소유자는 컨트랙트 총 잔액을 조회할 수 있어야 한다", async function () {
      await finChain.connect(alice).deposit({ value: ONE_ETH });
      expect(await finChain.connect(owner).getContractBalance()).to.equal(ONE_ETH);
    });

    it("소유자가 아니면 컨트랙트 총 잔액 조회 시 revert 되어야 한다", async function () {
      await expect(
        finChain.connect(alice).getContractBalance()
      ).to.be.revertedWith("FinChain: 소유자만 실행할 수 있습니다");
    });
  });

  // ─────────────────────────────────────────
  // 4. 송금 (transfer)
  // ─────────────────────────────────────────
  describe("송금 (transfer)", function () {
    beforeEach(async function () {
      // alice가 1 ETH 입금
      await finChain.connect(alice).deposit({ value: ONE_ETH });
    });

    it("alice → bob 0.5 ETH 송금 시 잔액이 변경되어야 한다", async function () {
      await finChain.connect(alice).transfer(bob.address, HALF_ETH);

      expect(await finChain.getBalance(alice.address)).to.equal(HALF_ETH);
      expect(await finChain.getBalance(bob.address)).to.equal(HALF_ETH);
    });

    it("TransferEvent 이벤트가 발생해야 한다", async function () {
      const tx = await finChain.connect(alice).transfer(bob.address, HALF_ETH);
      const receipt = await tx.wait();
      const block = await ethers.provider.getBlock(receipt.blockNumber);

      await expect(tx)
        .to.emit(finChain, "TransferEvent")
        .withArgs(alice.address, bob.address, HALF_ETH, block.timestamp);
    });

    it("잔액 초과 송금 시 revert 되어야 한다", async function () {
      const tooMuch = ethers.parseEther("2.0");
      await expect(
        finChain.connect(alice).transfer(bob.address, tooMuch)
      ).to.be.revertedWith("FinChain: 잔액이 부족합니다");
    });

    it("자기 자신에게 송금 시 revert 되어야 한다", async function () {
      await expect(
        finChain.connect(alice).transfer(alice.address, HALF_ETH)
      ).to.be.revertedWith("FinChain: 자기 자신에게 송금할 수 없습니다");
    });

    it("address(0)으로 송금 시 revert 되어야 한다", async function () {
      await expect(
        finChain.connect(alice).transfer(ethers.ZeroAddress, HALF_ETH)
      ).to.be.revertedWith("FinChain: 수신자 주소가 유효하지 않습니다");
    });

    it("0 ETH 송금 시 revert 되어야 한다", async function () {
      await expect(
        finChain.connect(alice).transfer(bob.address, 0)
      ).to.be.revertedWith("FinChain: 송금액은 0보다 커야 합니다");
    });

    it("paused 상태에서 송금 시 revert 되어야 한다", async function () {
      await finChain.connect(owner).pause();
      await expect(
        finChain.connect(alice).transfer(bob.address, HALF_ETH)
      ).to.be.revertedWith("FinChain: 컨트랙트가 현재 정지 상태입니다");
    });
  });

  // ─────────────────────────────────────────
  // 5. 출금 (withdraw)
  // ─────────────────────────────────────────
  describe("출금 (withdraw)", function () {
    beforeEach(async function () {
      await finChain.connect(alice).deposit({ value: ONE_ETH });
    });

    it("출금 후 잔액이 감소해야 한다", async function () {
      await finChain.connect(alice).withdraw(HALF_ETH);
      expect(await finChain.getBalance(alice.address)).to.equal(HALF_ETH);
    });

    it("WithdrawEvent 이벤트가 발생해야 한다", async function () {
      await expect(finChain.connect(alice).withdraw(HALF_ETH))
        .to.emit(finChain, "WithdrawEvent")
        .withArgs(alice.address, HALF_ETH);
    });

    it("잔액 초과 출금 시 revert 되어야 한다", async function () {
      const tooMuch = ethers.parseEther("2.0");
      await expect(
        finChain.connect(alice).withdraw(tooMuch)
      ).to.be.revertedWith("FinChain: 잔액이 부족합니다");
    });
  });

  // ─────────────────────────────────────────
  // 6. Ownable 패턴
  // ─────────────────────────────────────────
  describe("Ownable 패턴", function () {
    it("소유자가 pause를 실행할 수 있어야 한다", async function () {
      await finChain.connect(owner).pause();
      expect(await finChain.paused()).to.equal(true);
    });

    it("소유자가 아닌 계정이 pause 시 revert 되어야 한다", async function () {
      await expect(
        finChain.connect(alice).pause()
      ).to.be.revertedWith("FinChain: 소유자만 실행할 수 있습니다");
    });

    it("소유자가 unpause를 실행할 수 있어야 한다", async function () {
      await finChain.connect(owner).pause();
      await finChain.connect(owner).unpause();
      expect(await finChain.paused()).to.equal(false);
    });

    it("PausedEvent 이벤트가 발생해야 한다", async function () {
      await expect(finChain.connect(owner).pause())
        .to.emit(finChain, "PausedEvent")
        .withArgs(true);
    });

    it("소유권을 이전할 수 있어야 한다", async function () {
      await finChain.connect(owner).transferOwnership(alice.address);
      expect(await finChain.owner()).to.equal(alice.address);
    });

    it("address(0)으로 소유권 이전 시 revert 되어야 한다", async function () {
      await expect(
        finChain.connect(owner).transferOwnership(ethers.ZeroAddress)
      ).to.be.revertedWith("FinChain: 새 소유자 주소가 유효하지 않습니다");
    });
  });

  // ─────────────────────────────────────────
  // 7. receive() — 직접 ETH 전송
  // ─────────────────────────────────────────
  describe("receive() 직접 ETH 전송", function () {
    it("직접 ETH 전송 시 잔액에 반영되어야 한다", async function () {
      await alice.sendTransaction({
        to: await finChain.getAddress(),
        value: ONE_ETH,
      });
      expect(await finChain.getBalance(alice.address)).to.equal(ONE_ETH);
    });
  });
});
