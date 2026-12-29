# JSP-RPG v0.2.0 — COMBAT

무료 Minecraft Java 1.20.1 RPG 서버. Paper / Java 17, 모드 불필요.

## 기존 서버 업데이트
1. 콘솔에서 stop으로 종료. 기존 server 폴더 전체 백업.
2. [Actions](https://github.com/sungpil987/JSP-RPG/actions)에서 v0.2 성공 빌드의 jsp-rpg-server 다운로드.
3. 압축 해제한 파일들을 기존 start.bat이 있는 폴더에 덮어쓰기. 기존 server 폴더는 그대로 보존.
4. start.bat 실행. 자동으로 새 JAR만 server/plugins에 복사. localhost 접속.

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

## 선택: MythicMobs 무료판 (브라우저 설치)
서버 종료 후 [공식 무료 5.6.2](https://www.curseforge.com/minecraft/bukkit-plugins/mythicmobs/files/5271321)를 브라우저에서 다운로드. CurseForge의 웹 인증 때문에 PowerShell에서 사이트를 직접 다운로드하지 않습니다.
install-mythic.bat 실행 시 Downloads 폴더의 MythicMobs-5.6.2.jar를 확인하거나 파일 경로를 입력받습니다. 공식 MD5를 확인하고 서버 플러그인과 샘플 YAML을 설치하며 기존 설정은 보존합니다.
또는 JAR를 server/plugins에 직접 복사한 후 install-mythic.bat 실행. 서버 재시작 후 콘솔에서 plugins, mm version, mm mobs list. 게임에서 OP 권한으로 /mm mobs spawn JSPBandit 1 또는 /mm mobs spawn JSPGuardian 1.
실제 로딩 및 YAML은 별도 검증 필요.

## 개발 상태
v0.1 접속 성공. v0.2는 실제 플레이 검증 전. 외형은 기본 마크 모델이며 커스텀 리소스팩/3D 모델은 후속 작업. 무료 에셋 및 플러그인만 허용.
