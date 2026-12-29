# JSP-RPG v0.9.5 — COMBAT STABILITY

무료 Minecraft Java 1.20.1 RPG 서버. Paper / Java 17, 모드 불필요.

## 기존 서버 업데이트
1. 콘솔에서 stop으로 종료. 기존 server 폴더 전체 백업.
2. [Actions](https://github.com/sungpil987/JSP-RPG/actions)에서 가장 최근 성공한 빌드의 jsp-rpg-server 다운로드.
3. 압축 해제한 파일들을 기존 start.bat이 있는 폴더에 덮어쓰기. 기존 server 폴더와 플레이어 데이터는 그대로 보존.
4. start.bat 실행. 자동으로 새 JAR만 server/plugins에 복사. localhost 접속.

## v0.9.5 COMBAT STABILITY
- 커스텀 몬스터가 렌더링용 Display 엔티티 상태와 무관하게 서버에서 플레이어를 추적하고, 커스텀 체형 판정에 닿으면 공격하도록 보강.
- 보스는 기존 예고 패턴 공격을 유지하고 일반 커스텀 몬스터만 보조 근접 공격 경로를 사용. 안전지대와 평화 난이도에서는 공격하지 않음.
- Paper 자동 구동 및 컴파일은 CI에서 재검증. 실제 플레이 피해량·경직·애니메이션은 접속 테스트가 필요.

## v0.9.4 FIRST ARRIVAL
- 새로 접속하는 플레이어는 준비된 별도 마을 월드가 있으면 은빛 쉼터 광장으로 자동 안내되고 기본 직업 무기를 받습니다.
- 마을 설치가 아직 끝나지 않았으면 첫 방문 안내를 보류하고, 마을이 준비된 뒤 다음 접속에서 이어집니다.
- 기존에 플레이한 계정은 현재 월드와 위치를 바꾸지 않습니다. 기존 플레이어 데이터·월드는 유지됩니다.
- 실제 사람 계정 접속은 CI가 대신할 수 없으므로 자동 이동과 새 계정 판정은 서버에서 직접 확인해야 합니다.

## v0.9.3 RESOURCE PACK DIAGNOSTICS
- 리소스팩 바인드 주소와 플레이어 공지 주소를 설정으로 분리. 로컬 기본 설정은 그대로 두고 LAN/원격용 주소를 직접 지정할 수 있음.
- 리소스팩 URL에 콘텐츠 해시를 넣어 구버전 캐시 재사용을 줄임.
- `/rpg diagnose`가 팩 주소/수신 상태와 손에 든 무기의 직업키·CustomModelData를 함께 보여줌.
- LAN 설정 예시는 아래 설명 참고. 서버 방화벽과 포트 전달은 실제 환경에 맞춰야 함.

## v0.9.2 COMBAT QUALITY PATCH
- 커스텀 몬스터 근접 판정을 리소스팩 렌더링 상태에서 분리. 기본 몹 히트박스가 커스텀 모델 판정을 가로막지 않도록 보정.
- CI에서 Paper 1.20.1을 실제 실행해 JSP-RPG 로드, 커뮤니티 모델 데이터, WorldEdit 마을 스키매틱 가져오기를 확인.
- CI 검증은 서버 시작과 월드 가져오기까지 포함하며, 실제 플레이어 전투와 클라이언트 렌더링 확인은 별도.

## v0.9.1 QUALITY PATCH
- 기존 월드 시작 지점의 잘못된 안전지대 보호 제거. 실제 준비된 마을 월드만 보호.
- /rpg diagnose : 월드/지역/모드/난이도, 마을 상태, 리소스팩 상태, 보호 상태 확인.
- 신규 공개 무기 모델과 48개 모델 매핑 검증. 기존 아이템 데이터 유지.
- 피격 숫자 TextDisplay 개선 및 액션바 수치 표시. 커스텀 몬스터 근접 히트박스 보조 처리.
- 패키지에 검증된 마을 파일/WorldEdit가 있으면 start.bat이 자동 설치. 이전 실패 마을은 별도 월드에서 1회 재시도하며 원본 월드는 보존.
- /rpg town retry : 준비되지 않은 마을을 새 월드에서 재시도(OP). /rpg region haven : 실제 마을 이동.
- 빌드 성공 및 실게임 확인은 별개. 문제 시 latest.log와 /rpg diagnose 결과 제출.

## v0.9 STORY — 제1막 침묵하는 숲
- 통합 메뉴 > 퀘스트 일지 또는 NPC 안내인/길드 메뉴에서 접근. /rpg journal은 테스트용.
- 메인 4장, 서브 3개, 일일 2개, 반복 1개. NPC 대화는 인벤토리 아이콘 상세 설명으로 제공.
- 메인 3장 선택: 마을 보호(안개 숲 8마리) / 진실 조사(황혼 폐허 정예 4마리). 선택과 진행도 저장. 동일 결말, 목표만 분기.
- 지역 방문, 지역별 RPG 몬스터 및 보스 처치, 선행 퀘스트와 레벨 조건, 경험치/골드/강화 결정 보상, 추적 HUD.
- 일일 퀘스트는 한국 시간 00:00 새로 갱신되며 미수령 보상은 다음 날 이월되지 않음. 반복 의뢰는 수령 후 다시 수락 가능.
- 기존 길드 첫 사냥 의뢰와 캐릭터 데이터 보존.
- 선택 설정: 서버 종료 후 plugins/JSP-RPG/config.yml의 최상위 story.require-region-unlocks를 true로 설정하면 황혼 폐허(1장 완료), 잿빛 전장(3장 완료) 순간이동에 스토리 조건 추가. 기본값 false, 물리적 도보 진입 제한은 없음.
- Game-icons.net 기존 고정 커밋 공개 아이콘 4개 추가. 기존 리소스팩 다시 적용.
- v0.8 빌드 성공 확인(기존 v0.7 Python/SciPy 오류 해결). v0.9 실제 플레이 및 빌드 검증 전. NPC 외형은 여전히 기본 주민.

## v0.8 CLASS EXPANSION
- 전사/마법사/궁수/암살자/성기사/강령술사/창술사/무투가. 기존 직업/레벨/장비 유지.
- 통합 메뉴(아이템을 들고 Shift+Q 또는 나침반 우클릭) > 직업: 8종 선택, > 스킬: 포인트 투자/전직.
- 주력기 우클릭, 보조기 Shift+우클릭, 회피 F, 궁극기 Shift+F (전용 무기, Lv.10, MP 60, 쿨다운 45초).
- 직업별 레벨-1 포인트, 주력/보조/궁극/숙련 4개 노드, 각 5랭크. Shift+클릭 초기화 무료.
- Lv.10 전직 2개 분기: 공격형 스킬 피해 +15%, 유지력형 MP 회복 +2/초와 전투 피해 추가 감소 8%p. 분기 이름은 직업별로 다르지만 분기별 전용 스킬은 후속 개발.
- 신규 무기 모델: FrenchKrab 공개 창 및 클로, 기존 공개 검/지팡이 재사용. 일부 희귀도는 동일 외형.
- 전투 연출은 기본 파티클과 사운드 조합, 신규 외부 스킬 이펙트팩 미포함. 궁극기 일부는 공통 광역 구조, 추가 차별화 필요.
- v0.7 빌드 실패 원인(SciPy 소스 빌드/OpenBLAS 누락) 수정: Python 3.11 및 binary wheel 고정.
- /rpg talents, /rpg ultimate (테스트용). 기존 외부 플러그인 재설치 불필요.
- v0.8 실제 컴파일/게임 검증 전.

## v0.7 MONSTERS
- FrenchKrab CC BY 4.0 원본 4개 몬스터 모델/텍스처 및 idle/walk/attack 키프레임을 기존 JSP 리소스팩에 포함. 원본에 없는 애니메이션은 idle 대체, 키프레임 선형 보간.
- 사냥터 자동 스폰: 타락한 묘목, 바위 갑각충, 뿔 야수, 고목 파수꾼/고대 숲의 군주.
- 보스 2페이즈, 지면 강타/뿌리 폭발, 원형 위험 표시, 보스 체력바. 기존 보상과 길드 의뢰 연동.
- 관리자 테스트 /rpg beast sprout|crab|hornbeast|treant (treant는 보스). 마을은 평화 난이도라 사냥터에서 테스트.
- 접속 리소스팩 성공 시 커스텀 외형 표시. 수동 설치한 경우 /rpg models 전환. 팩 미적용/표시 제한 초과 시 기본 허스크 외형 유지.
- 기존 MythicMobs, WorldEdit, 마을, 플레이어 데이터 유지. 기존 MythicMobs 자체 모델은 변경하지 않음.
- 표시 엔티티 180개 상한. 기본 마크 허스크 히트박스/AI 사용; 커스텀 체형과 완벽히 일치하지 않음. 실제 렌더링과 애니메이션, 성능, 보스 패턴은 실기 검증 필요.

## v0.6 WORLD EXPANSION
- 기존 서버 및 MythicMobs는 그대로 유지. 새 서버를 만들지 마세요.
- 서버를 종료하고 setup-town.bat을 실행(YES). 공개 맵/WorldEdit 7.2.15를 패키지에서 복사하거나 공식 배포처에서 내려받습니다. 자동 맵 다운로드가 막히면 브라우저에서 ZIP/.schem을 받은 뒤 파일 경로 입력.
- start.bat 실행: 첫 마을 가져오기는 별도 jsp_haven 월드에서만 진행. 기존 world는 절대 변경하지 않음. 큰 맵 가져오기 중 지연 가능. 완료 후 지역 지도 > 은빛 쉼터로 이동.
- 마을 안내인/대장장이/상인/길드 NPC 우클릭. 안내, 공방, 골드 상점, 첫 사냥 의뢰.
- 통합 메뉴 > 모험가 길드에서 의뢰 수락/보상도 가능. RPG 몬스터 5마리 처치 보상 150골드/결정 5개.
- OP 명령: /rpg town import (아직 가져오지 않은 경우), /rpg town npc guide|smith|merchant|guild (마을 내부 NPC 위치 조정).
- 공개 건축: Mossheart Village Survival Hub, BuildSchem, CC BY-NC 4.0. https://www.schemcraft.com/schematics/mossheart-village-survival-hub
- 가져오기가 실패하면 자동으로 재시도하거나 월드를 덮어쓰지 않습니다. latest.log 보내주세요. 맵 미설치 상태에서도 기존 RPG와 길드 메뉴는 동작합니다.
- 마을의 NPC는 현재 기본 주민 모델입니다. 외부 커스텀 NPC 모델은 이후 작업.

## v0.5 WORLD & COMMUNITY ART
- 실제 공개 모델 12종 (FrenchKrab 검/단검 7, Magic-RP 지팡이/활 5), Game-icons.net UI 13개. 기존 CustomModelData 및 장비 유지. 일부 등급은 동일 모델 공유.
- 4개 지역: 은빛 쉼터(1), 안개 숲(1), 황혼 폐허(5), 잿빛 전장(12). 통합 메뉴 > 지역 지도에서 이동. 자동 사냥 몹, 레벨 해금, 전투 중 이동 제한, 안전지대.
- 기존 월드 지형을 그대로 이용. 기본 위치는 월드 스폰에서 상대 좌표. 안전한 지점이 없으면 OP /rpg region set haven|woods|ruins|abyss 로 위치 지정. v0.6은 별도 마을 맵 가져오기 지원.
- 새 공개 에셋은 빌드 시 고정 커밋에서 가져오며 출처는 docs/ASSET-LICENSES.md 및 리소스팩 CREDITS.md.
- 기존 MythicMobs 재설치 금지. 자체 사냥터 몹은 기존 보상 엔진과 연결되고 기존 MythicMobs 몬스터도 유지.
- Shift+Q (아이템을 들고) 또는 나침반 우클릭으로 메뉴.

## v0.4 VISUAL
- 기존 서버와 MythicMobs 유지. 재설치 불필요.
- 접속 시 리소스팩 적용 허용. 서버 내부 HTTP는 localhost:8765 (로컬 전용). 실패 시 JSP-ResourcePack.zip을 클라이언트 resourcepacks 폴더에 직접 복사해 선택.
- 아이템을 든 상태 Shift+Q 또는 지급된 모험가의 나침반 우클릭으로 통합 메뉴. 빈손 Shift+Q는 서버에서 감지할 수 없음.
- /rpg 또는 /rpg menu : 메뉴, /rpg help : 개발 명령어, /rpg pack : 리소스팩 재요청.
- 캐릭터, 직업 선택, 스킬 정보, 공방, 환경 설정, 메뉴 복귀.
- 4개 직업 무기 x 6개 희귀도 모델 매핑, v0.5부터 공개 에셋 사용, 기존 무기 자동 모델 적용.
- HP 보스바, MP/EXP 액션바, 머리 위 피해량 표시, 설정에서 HUD/피해량/자동 팩 전환.
- 기본 방어구/몬스터 외형 및 기본 인벤토리 틀은 유지. 완전한 자유키/GUI는 추후 클라이언트 모드 필요.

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
v0.1 접속 성공. v0.2 MythicMobs 소환 성공 (사용자 확인), v0.4 빌드 성공. v0.5 빌드 성공. v0.6 CI 성공, 실제 마을 가져오기 검증 전. v0.7 CI 실패, v0.8에 수정 포함. 몬스터 모델은 후속 작업. 무료 에셋 및 플러그인만 허용.
