const { ethers, network } = require("hardhat");

/**
 * FinChainTransfer 컨트랙트 배포 스크립트
 *
 * 로컬 배포:   npx hardhat run scripts/deploy.js --network localhost
 * Sepolia:     npx hardhat run scripts/deploy.js --network sepolia
 */
async function main() {
  console.log("======================================");
  console.log("  FinChain Transfer 컨트랙트 배포 시작");
  console.log(`  네트워크: ${network.name}`);
  console.log("======================================\n");

  // 배포 계정 확인
  const [deployer] = await ethers.getSigners();
  const balance = await ethers.provider.getBalance(deployer.address);

  console.log(`배포 계정: ${deployer.address}`);
  console.log(`계정 잔액: ${ethers.formatEther(balance)} ETH\n`);

  // FinChainTransfer 배포
  console.log("FinChainTransfer 배포 중...");
  const FinChainTransfer = await ethers.getContractFactory("FinChainTransfer");
  const contract = await FinChainTransfer.deploy();
  await contract.waitForDeployment();

  const contractAddress = await contract.getAddress();
  console.log(`✅ FinChainTransfer 배포 완료!`);
  console.log(`   컨트랙트 주소: ${contractAddress}`);
  console.log(`   배포자(Owner): ${deployer.address}\n`);

  // application.yml에 붙여넣을 값 출력
  console.log("======================================");
  console.log("  SpringBoot application.yml 설정값");
  console.log("======================================");
  console.log(`blockchain:`);
  console.log(`  contract-address: "${contractAddress}"`);
  console.log(`  owner-private-key: "YOUR_PRIVATE_KEY"`);
  if (network.name === "localhost") {
    console.log(`  rpc-url: "http://127.0.0.1:8545"`);
  }
  console.log("======================================\n");

  // ABI 파일 위치 안내
  console.log("📄 ABI 파일 위치:");
  console.log(
    "   artifacts/contracts/FinChainTransfer.sol/FinChainTransfer.json"
  );
  console.log("   → backend/src/main/resources/abi/ 에 복사하세요\n");
}

main()
  .then(() => process.exit(0))
  .catch((err) => {
    console.error("배포 실패:", err);
    process.exit(1);
  });
