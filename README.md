# JSP-RPG v0.3.0 — EQUIPMENT

무료 Minecraft Java 1.20.1 RPG 서버. Paper / Java 17, 모드 불필요.

## 기존 서버 업데이트
1. 콘솔에서 stop으로 종료. 기존 server 폴더 전체 백업.
2. [Actions](https://github.com/sungpil987/JSP-RPG/actions)에서 v0.3 성공 빌드의 jsp-rpg-server 다운로드.
3. 압축 해제한 파일들을 기존 start.bat이 있는 폴더에 덮어쓰기. 기존 server 폴더는 그대로 보존.
4. start.bat 실행. 자동으로 새 JAR만 server/plugins에 복사. localhost 접속.

## v0.3 장비
- 기존 MythicMobs가 작동하면 재설치하지 마세요. 기존 server 폴더 유지.
- /rpg gear : 손에 든 장비 강화(+10), 재련, 분해(Shift 클릭).
- /rpg stats : 장비 스탯과 재화. /rpg loot : OP 테스트 장비 및 재화.
- 일반 몹/자체 몹/MythicMobs 처치 보상, 6개 희귀도, 무기/4개 방어구 슬롯, 레벨/직업 조건. 장비 스탯은 전투에 반영.
- MythicMobs 연동은 선택 기능; 실기 검증 필요.

## 신규 서버
Java 17 설치(https://adoptium.net/temurin/releases/?version=17), 아티팩트 압축 해제 후 start.bat. EULA(https://aka.ms/MinecraftEULA)를 읽고 동의할 경우 server/eula.txt에 eula=true 지정 후 재실행.

## 테스트
- /rpg : 정보 및 도움말
- /rpg class warrior|mage|archer|assassin : 직업 선택, 해당 무기 지급
- 전용 무기 우클릭: 주력기 / Shift+우클릭: 보조기 / F: 회피
- /rpg skill 1 또는 2, /rpg dodge : 명령어 대체
- /rpg kit : 전용 무기 지급 (OP)
- /rpg mob soldier|elite|boss : 테스트 몬스터 (OP)
- 마나 자연회복, 쿨타임, 콤보, 레벨/경험치 유지.
- 서버 콘솔에서 op <닉네임>으로 관리 권한 지정 가능.
- 현재 활은 스킬용 무기이며 기본 활 당기기는 우클릭 스킬에 의해 대체됩니다.

## 선택: MythicMobs 무료판 (5.7.2 재시도)
서버 종료 후 install-mythic.bat 실행. Modrinth 공식 버전 ID FTWvGuE5에서 5.7.2를 받아 SHA512 확인 후 이전 MythicMobs JAR와 설정을 별도 백업합니다.
수동 설치: https://modrinth.com/plugin/mythicmobs/version/5.7.2
서버를 시작하여 plugins, mm version 확인. 정상일 때 stop 후 apply-mythic-content.bat 실행, 다시 시작.
5.6.2 초기화 오류에 대한 대체 버전 시도이며 실제 서버 구동 검증은 아직 하지 않았습니다.

## 개발 상태
v0.1 접속 성공. v0.2 MythicMobs 소환 성공 (사용자 확인), v0.3은 실제 플레이 검증 전. 외형은 기본 마크 모델이며 커스텀 리소스팩/3D 모델은 후속 작업. 무료 에셋 및 플러그인만 허용.
