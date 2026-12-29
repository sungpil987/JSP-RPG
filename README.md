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

## 선택: MythicMobs 무료판 (설치 핫픽스)
서버 종료 후 install-mythic.bat 실행. 공식 CurseForge 무료 5.6.2 (1.20.1 지원) 고정 및 공개 MD5 일치 확인.
다운로드 오류 시 https://dev.curseforge.com/projects/mythicmobs/files/5271321 에서 JAR를 받아 server/plugins 에 넣고 install-mythic.bat 재실행. 기존 다른 MythicMobs JAR는 서버를 종료한 후 폴더 밖으로 이동. 설정 폴더는 보존.
서버 재시작 후 콘솔에서 plugins, mm version, mm mobs list. 게임에서 OP 권한으로 /mm mobs spawn JSPBandit 1 또는 /mm mobs spawn JSPGuardian 1.
설치와 YAML은 실제 환경 검증 필요. 자체 코어는 외부 플러그인 없이 동작.

## 개발 상태
v0.1 접속 성공. v0.2는 실제 플레이 검증 전. 외형은 기본 마크 모델이며 커스텀 리소스팩/3D 모델은 후속 작업. 무료 에셋 및 플러그인만 허용.
