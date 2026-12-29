# JSP-RPG — v0.1.0

AI로 만드는 무료 Minecraft RPG. Paper 1.20.1 / Java 17, 클라이언트 모드 불필요.

## Windows 실행
1. Java 17 설치 (https://adoptium.net/temurin/releases/?version=17).
2. [Actions](https://github.com/sungpil987/JSP-RPG/actions) 에서 성공한 Build 서버 패키지 실행의 jsp-rpg-server 아티팩트를 다운로드하고 압축 해제.
3. start.bat 실행. 첫 실행 시 공식 Paper 서버를 다운로드하고 EULA 확인을 요청합니다. https://aka.ms/MinecraftEULA 를 읽고 동의하는 경우 server/eula.txt를 eula=true로 변경한 뒤 다시 실행.
4. Minecraft Java 1.20.1에서 localhost 접속. 서버 기본 설정은 로컬 전용입니다.
5. 콘솔에서 op <닉네임>으로 테스트 권한 부여.

## 테스트
- /rpg : 캐릭터 정보
- /rpg class warrior 또는 mage : 직업 선택
- /rpg skill : 직업별 스킬 (검기/화염)
- /rpg kit : 테스트 무기 (관리자)
- /rpg mob : 테스트 몬스터 소환 (관리자)
- 몬스터 처치로 경험치 획득, 레벨 상승. 접속 종료/서버 종료 시 데이터 저장.

## 개발 원칙
- 유료 플러그인/에셋 불필요. 외부 에셋은 라이선스 확인 후 출처 기록.
- 첫 버전은 외부 플러그인 의존성 없이 동작하는 테스트 기반.
- 다음 단계: MythicMobs 무료판 연동, 지역/퀘스트, 리소스팩, HUD.
- 실제 서버 실행 테스트 전. 빌드 성공과 게임 내 테스트를 별도로 검증해야 합니다.
