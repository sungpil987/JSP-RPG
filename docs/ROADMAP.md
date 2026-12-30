# JSP-RPG Roadmap

Progress measures implemented and verified player-facing scope, not the number of classes or files. CI compilation, asset checks, and Paper startup checks are reported separately from live player testing. The previous 42% estimate was optimistic for the stated MMORPG-sized target and is replaced below.

## Current checkpoint

| Update | Status | Evidence and remaining work |
| --- | --- | --- |
| 0.1 Foundation | Partial | Paper plugin and Windows launcher exist. Backup/restore and upgrade safety need real-world checks. |
| 0.2 Combat | Partial | Skills and MythicMobs hooks exist. Confirm player-to-mob and mob-to-player damage, cooldowns, and balance in a live client. |
| 0.3 Equipment | Partial | Gear, enhancement, and drops exist. Sets, accessories, crafting, and end-to-end save compatibility remain. |
| 0.4 Visual | Partial | CI validates 48 weapon model/rank bindings and texture references. All-class rendering and client pack delivery still need live client checks. |
| 0.5 World & Art | Partial | Four regions and generated creature art exist. Most regions still use existing terrain rather than authored RPG maps. |
| 0.6 Town | CI runtime passed | Paper 1.20.1 imported the 156×84×140 Mossheart schematic into a separate world. In-game spawn, travel, NPC interaction, and preservation of a user's existing worlds still need player-side confirmation. |
| 0.7 Monsters | Partial | Four community models with 103 baked parts and animation frames are packaged. Visual fidelity, hitbox alignment, attack patterns, and performance need live client checks. |
| 0.8 Classes | Partial | Eight base jobs and skills exist. Advancement branches are not meaningfully differentiated in play. |
| 0.9 Story | Partial | First-act quests and save data exist. Verify unlocks, choices, rewards, and reload persistence with a player. |
| 0.9.1 Quality patch | CI passed | Generated resource pack, compiled plugin, and packaged town files. No Paper runtime test was present in this version. |
| 0.9.2 Combat quality | CI passed | Paper 1.20.1 booted with JSP-RPG and WorldEdit; automatic town schematic import succeeded. Custom mob swing checks no longer depend on display rendering and allow the tagged custom mob through the vanilla hitbox obstruction check. Actual player combat and resource-pack visuals remain unverified. |
| 0.9.3 Pack diagnostics | CI passed | Paper served the generated pack over HTTP; CI validated the ZIP and all 48 weapon model bindings. Bind/advertised hosts are configurable, URL cache key follows pack SHA-1, and `/rpg diagnose` reports held item model data. Client-side rendering and LAN connectivity remain unverified. |
| 0.9.4 First arrival | CI passed | New accounts are queued to enter the imported town and receive the default class weapon. Returning accounts are not moved. The pending flag survives a missing/not-yet-imported town and resumes on a later login. Paper boot and town import passed; real account login/teleport remains unverified. |
| 0.9.5 Combat stability | CI passed | Tagged custom monsters now select a nearby survival/adventure player and apply server-side melee damage when the player overlaps the model-sized attack volume. Bosses keep their telegraphed attacks. Paper boot, town import, and pack checks passed; live client damage and animation remain unverified. |
| 0.9.6 Weapon variety | CI passed | Six rank models per class are now distinct, with 48 checked bindings, validation of bow pull-state model references, and additional pinned community assets. Paper boot and pack checks passed; in-game item rendering and alignment remain unverified. |
| 0.9.7 Target HUD | CI passed | Optional aim-target display reports a vanilla or tagged custom monster's name and current/max HP in the action bar. Paper startup/town-import smoke checks passed; aim selection remains unverified in a live client. |
| 0.9.8 Target health bar | CI passed | Adds a dedicated segmented target boss bar with live current/max HP and cleanup when targeting ends, HUD is disabled, or the player quits. Compile, resource checks, Paper startup, and town import passed; client visibility and readability remain unverified. |
| 0.9.9 Combat diagnostics | CI passed | `/rpg diagnose` explains whether the current town protection blocks damage and reports HUD, target, and damage display settings. Compile, resource checks, Paper startup, and town import passed; real player combat remains unverified. |
| 0.9.10 Adventure boss support | CI passed | Boss target selection and delayed area damage now treat Survival and Adventure players consistently, matching custom-mob retaliation. Compile, resource checks, Paper startup, and town import passed; live boss telegraphs and damage remain unverified. |
| 0.9.11 Shared creature hitbox | CI passed | Custom-mob melee, retaliation, and target selection now use one model-sized bounds method, reducing divergence between what can be targeted and hit. Compile, resource checks, Paper startup, and town import passed; real client alignment remains unverified. |
| 0.9.12 Hitbox consistency follow-up | CI passed | Confirms the shared bounding calculation is used by melee, retaliation, and custom-target selection, with the same per-model dimensions. Compile, resource checks, Paper startup, and town import passed; actual visual alignment remains an in-game check. |
| 0.9.13 Adventure combat fix | CI passed | Player swing detection now shares Survival/Adventure eligibility with mob retaliation and boss attacks. Compile, resource checks, Paper startup, and town import passed; real client combat remains unverified. |
| 0.9.14 Boss HUD cleanup | CI passed | Hides the generic target health bar for tagged bosses so their dedicated phase boss bar is not duplicated; keeps target name/HP action-bar text. Compile, resource checks, Paper startup, and town import passed; client layout remains unverified. |
| 0.10.0 Player-data safety | CI passed | Creates a daily rolling snapshot of the plugin config (player progression), retains seven, and reports backup status in `/rpg diagnose`. Paper smoke confirmed snapshot creation; restore procedure and world backups remain unverified. |
| 0.11.0 Solo dungeon slice | CI passed | Separate `jsp_dungeon` world, five chambers, four waves, boss, GUI entry/exit, failure cleanup, and rewards. Startup smoke checked world/chamber generation. Live combat and reward behavior were not verified. |
| 0.12.0 Dungeon combat stability | CI passed | Corrects wave scans, spawn sequencing, boss cue, entry height, and saved instance cleanup. Actions run 52556309693 compiled Java 17, booted Paper 1.20.1, generated the dungeon world, imported the town and validated pack delivery. Real combat, clear rewards, and reconnect behavior remain unverified. |

| 0.13.0 Damage number readability | CI passed | Player-scoped floating damage text, extended view range and rise/fade animation compile and load on Paper 1.20.1. Run 52557847376 also verified dungeon-world startup, town import, and pack delivery. Damage-number visibility/readability in a real client remains unverified. |

| 0.14.0 Dungeon difficulty | CI passed | Adds persisted normal/hard selection, 1.6× enemy health, 1.35× attack damage, separate hard-clear count, and additional XP, gold, and upgrade shards. Run 52559092979 compiled and started Paper 1.20.1 with dungeon generation, town import, and pack checks passing. Real balance and clear/reward behavior need a live client. |

| 0.15.0 Boss telegraph | CI passed | Adds a 1.5-second ground-slam warning, a larger/stronger second phase, hard-mode scaling, and cancellation on clear/death/quit. Run 52560156725 compiled and started Paper 1.20.1; dungeon world, town import, and pack checks passed. Telegraph clarity, dodge timing, and damage balance remain live-client checks. |

| 0.16.0 Dungeon records | CI passed | Adds per-player clear counts by difficulty and saved fastest clear times, displayed in the dungeon menu and completion message. Run 52562556670 compiled Java 17 and started Paper 1.20.1; dungeon generation, town import, and pack checks passed. Real clear/save persistence still needs client verification. |

| 0.17.0 Incoming damage feedback | CI passed | Adds red floating numbers and an action-bar amount for damage received from monsters/projectiles, sharing the outgoing-damage animation and visibility preference. Run 52573668207 compiled Java 17 and booted Paper 1.20.1; dungeon generation, town import, resource-pack delivery, weapon bindings, and player-data backup passed. Real-client visibility/readability, damage timing, and actual combat still need user-side verification. |
| 0.18.0 Dungeon wave HUD | CI passed | Shows the remaining tagged enemies in the active dungeon wave after each kill, while preserving the existing transition to the next chamber. Run 52594336673 compiled Java 17, packaged the server, started Paper 1.20.1, generated dungeon chambers, imported the town, served the resource pack, and verified weapon bindings/player-data backup. Actual client action-bar behavior and wave progression remain unverified. |
| 0.19.0 Combat diagnostics | CI passed | Extends `/rpg diagnose` with nearest custom creature model ID, distance, authoritative model hitbox dimensions, valid display-part count, and server AI target. Run 52605604079 compiled Java 17 and passed Paper 1.20.1 startup, dungeon generation, town import, pack delivery, weapon bindings, and data-backup checks. Client visual alignment and live combat remain unverified. |
| 0.20.0 Dungeon progress HUD | CI passed | Combines current chamber, remaining enemies, and elapsed run time in the post-kill action bar. Existing wave transitions and clear records remain unchanged. Run 52615506030 compiled Java 17 and passed Paper 1.20.1 startup, dungeon generation, town import, pack delivery, weapon bindings, and player-data backup. Live-client visibility and update timing remain unverified. |
| 0.21.0 Dungeon boss HUD | CI passed | Adds a dedicated boss bar with HP and phase color/title transition at 50% health, cleaned on dungeon exit/death/shutdown. Run 52626240420 compiled Java 17 and passed Paper 1.20.1 startup, dungeon generation, town import, pack delivery, weapon bindings, and player-data backup. Client visibility and phase timing remain unverified. |
| 0.22.0 Shared combat aim | CI passed | [Run 52634948080](https://github.com/sungpil987/JSP-RPG/actions/runs/52634948080) passed four Java geometry tests and Paper startup checks. HUD, assisted melee and piercing skills use the same model bounds and wall distance. Skill width remains 0.7 blocks. The smoke server has no player, so live damage and HUD alignment are still unverified. |
| 0.23.0 Combat feedback | CI passed | [Run 52635946842](https://github.com/sungpil987/JSP-RPG/actions/runs/52635946842) passed all eight Java 17 tests and Paper startup. Damage summaries track outgoing and incoming bursts independently, with confirmed equipment crit counts and a separate slam subtitle. Four feed tests cover expiry, burst totals, sustained hits and small/invalid amounts. A separate local Java 21 check passed 10,000 randomized paired bursts. No client or live combat verification yet. |
| 0.24.0 던전 웨이브 전환 | CI 통과 | 웨이브 정리 후 3초 카운트다운과 이동 안내 추가. 도전 상태가 달라지면 예약 전환을 무시. Actions 52636968356에서 Java 테스트 8개와 Paper 기동, 던전 생성, 마을 가져오기, 리소스팩, 백업 검사 통과. 카운트다운 연출과 중단 상황은 실플레이 검증이 남음. |
| 0.25.0 던전 보상 안내 | CI 통과 | 클리어 화면에 난이도별 확정 경험치·골드와 채팅에 강화 결정, 보장 장비 희귀도 범위를 표시. 보상표는 Equipment.reward tier 3 규칙과 맞춤. Actions 52638110555에서 Java 테스트 8개와 Paper 기동, 던전 생성, 마을, 리소스팩, 백업 검사 통과. 실제 플레이어에게 지급되는지는 실플레이 검증이 남음. |
| 0.26.0 보스 2페이즈 연속 강타 | CI 통과 | 체력 절반 아래에서 기본 지면 강타 후 플레이어의 새 위치를 다시 표시하고 짧은 준비 시간 뒤 연속 강타. 2페이즈 표식, 소리, 회전 주기가 구분됨. 생존 보스가 중간에 사라지면 패턴 작업 정리. Paper smoke 회귀검사에 새 패턴 확인 추가. Actions 52638668777에서 Java 테스트 8개, Paper 기동, 던전 생성, 리소스팩, 마을과 데이터 백업 확인 통과. 연속 강타의 실제 타이밍과 회피는 플레이 검증이 남음. |
| 0.27.0 원거리 던전 웨이브 | CI 통과 | 3구역을 활을 쏘는 해골 파수꾼 2마리로 분화. 메뉴에 근접·원거리·보스 순서를 표시하고, 몬스터를 모두 웨이브 관리와 보스/사망 정리에 포함. Actions 52641544692에서 Java 테스트 8개, Paper 기동, 던전 생성, 리소스팩, 마을 및 플레이어 데이터 백업 검사 통과. 실제 화살 피해와 방 안에서의 전투 감각은 게임 검증이 남음. |
| 0.28.0 장비 세트 효과 | CI 통과 | 희귀도 2 이상 방어구에 세트 이름 부여. 같은 세트 2부위 공격력 3%, 4부위 받는 피해 8% 감소. 아이템 설명과 장비 능력치 화면에 세트 현황 표시. 기존 장비에는 세트 태그를 소급해 쓰지 않음. Actions 52643226085에서 Java 테스트 8개와 Paper 기동, 던전 생성, 리소스팩, 마을 및 데이터 백업 확인 통과. 실제 장착 조합과 전투 피해는 실플레이 검증이 남음. |
| 0.29.0 대륙형 월드맵 UI | CI 통과 | 지역 선택 화면을 54칸 지도형 GUI로 변경. 색으로 바다·숲·설원·사막·화산 권역을 구분하고, 기존 4개 지역만 실제 이동 가능하게 배치. 아직 미구현인 설원·사막·화산은 준비 중으로 표시해 허위 목적지를 막음. 기존 월드 지형 자체를 바꾸지는 않으며, Actions 52644449559에서 월드맵 슬롯 배치와 클릭 경계 검사, Java 테스트 8개 및 Paper 기동을 확인. 실제 월드 지형은 아직 교체하지 않았으며 본격 대륙 월드 제작은 후속 작업. |
| 0.30.0 지역 발견 기록 | CI 통과 | 플레이어가 기존 지역에 처음 들어가면 발견 기록 저장, 탐험 경험치 75 지급. 지도에 현재 위치 이름과 발견 상태 표시. 저장은 플레이어별 config 키로 기록하며 기존 데이터와 충돌하지 않음. 재접속 후 발견 보존 및 보상 중복 방지를 검토. Actions 52645660131에서 월드맵 슬롯·클릭 검사, 발견 로직 회귀검사, Java 테스트 8개, Paper 기동 및 기존 데이터 백업 확인 통과. 실제 지역 최초 진입과 재접속 보존은 플레이 검증이 남음. |
| 0.31.0 월드맵 탐험 진행도 | CI 통과 | 지도 상단에 현재 지역, 발견 지역 수/전체 수, 첫 발견 경험치를 함께 표시. 맵 노드별 발견 배지와 연결되어 탐험 기록 확인 가능. 기존 좌표/지역 데이터 사용. 실제 첫 진입 보상 및 재접속 이후 기록은 플레이 검증 필요. |
| 0.33.0 Fabric HUD·캐릭터·월드맵 기반 | CI 통과 | Fabric 1.20.1 클라이언트 모듈. J키 화면 전환, 서버 연결 HUD, 캐릭터 능력치와 대륙 지도 화면. Paper 플러그인 메시지로 실제 레벨·체력·마나·골드·직업·지역·발견 데이터를 전달. 서버 단독 플레이 호환. Actions 52650234587에서 Fabric Gradle 빌드와 Paper Maven/Paper smoke 모두 통과. 별도 서버·클라이언트 아티팩트 생성. 장비/퀘스트 UI, 실제 1.20.1 클라이언트 실행, 설치 편의는 남음. |

| 0.34.0 다크 판타지 UI 리워크 | CI 통과 | Fabric J키 화면을 금색 이중 테두리·코너 리벳·탭·상태 패널로 재구성. 캐릭터 화면에 서버 동기화 체력/마나/경험치 게이지와 골드/지역/발견 현황을 추가하고, 월드맵은 4개 실제 지역을 대륙 위 노드·연결 경로와 생물군계 라벨로 표시. 데이터에 없는 지역별 발견 상태는 임의로 표시하지 않음. 공개 CC0 UI 키트를 조사했으나 배포 페이지에서 원본 아카이브 직접 확보가 되지 않아 외부 그래픽 파일을 가져왔다고 주장하지 않음. Actions 52651543959에서 Fabric 클라이언트와 서버 아티팩트 생성, Paper 1.20.1 기동/마을 가져오기 검사를 통과. 실제 Minecraft 클라이언트 화면/해상도·가독성 검증은 남음. |

| 0.35.0 장착 장비 UI 연동 | CI 통과 | Paper의 기존 장비 인벤토리를 읽어 주무기·투구·갑옷·각반·장화를 전용 클라이언트에 전달. 캐릭터 화면에 슬롯별 실장착 이름을 표시하며 빈 슬롯은 미장착 처리. 기존 플레이어 데이터 형식과 장비 아이템은 변경하지 않음. Actions 52655652102에서 Fabric 클라이언트와 Paper 빌드, Paper 기동·마을 가져오기 검사를 통과. 장착/해제 실시간 반영과 실제 게임 화면 검증은 남음. |

| 0.36.0 HUD 자원바·좁은 화면 대응 | CI 통과 | Fabric HUD에 체력·마나·경험치 바를 함께 표시하고 폭 460px 미만에서 상단 레벨/골드·지역 패널을 축소. 게이지 값은 서버 동기화 데이터를 사용하고 0/max 경계에서 안전하게 그리도록 처리. Actions 52657268469에서 Fabric 클라이언트와 Paper 서버 빌드, Paper 기동·마을 가져오기 검사 통과. 실제 스케일별 가독성은 클라이언트 확인 필요. |

| 0.37.0 퀘스트 추적 HUD 연동 | CI 통과 | 서버 Story의 실제 추적 퀘스트 이름, 처치 목표 진행도와 지역 방문 조건을 `jsp:rpg_ui`로 전송해 Fabric HUD 우측 카드에 표시. 추적 해제 시 숨김. 기존 퀘스트 저장 구조와 Paper BossBar는 유지. 실제 UI 갱신과 화면 가독성은 검증 대기. |

| 0.38.0 퀘스트 일지 탭 | CI 통과 | Actions run 52660546226에서 Fabric client build, Maven plugin package, Paper 1.20.1 startup/town import smoke가 모두 통과. J키 메뉴에 활성 추적 의뢰 이름과 서버 목표를 표시하고 연결 전/추적 없음 상태를 구분. 실제 플레이 화면 입력·가독성은 사용자 클라이언트 확인 대기. |
| 0.39.0 HUD 개인화 | CI 통과 | Actions run 52663759111에서 Fabric 클라이언트 빌드, Java 17 서버 JAR 패키징, Paper 1.20.1 기동·마을 임포트 스모크가 통과. J키 메뉴에서 HUD 크기(75–140%), 표시 여부, 상태 패널·미니맵·퀘스트 카드 위치를 바꾸고 클라이언트 JSON에 저장. 게임 화면 배치와 조작은 실제 플레이 검증 대기. |
| 0.40.0 서버 연동 장비 탭 | CI 통과 | Actions run 52665408507에서 Fabric 클라이언트, Java 17 서버 JAR, Paper 기동·마을 임포트 스모크 통과. SYNC2로 서버가 계산한 공격·방어·치명타, 세트/강화 결정 수, 스킬 이름·랭크·포인트를 읽기 전용 장비 화면에 전달. 레거시 SYNC 요청은 계속 지원. 가방 전체 탐색·교체 행동과 실게임 화면은 아직 미검증. |
| 0.41.0 장비 가방·빠른 장착 | CI 통과 | Actions run 52667208858에서 Fabric 클라이언트 빌드, Java 17 서버 JAR, Paper 기동·마을 임포트 스모크 통과. 기존 인벤토리 중 RPG 장비만 화면에 표시하고, 선택 시 서버가 슬롯·직업·레벨을 검사해 장착 후 능력치/인벤토리를 다시 전송. 악성/범위 밖 클릭은 서버에서 거부. 실제 UI 조작과 장착 후 플레이 확인은 대기. |
| 0.42.0 서버 연동 월드맵 이동 | CI 통과 | Actions run 52671007780에서 Fabric 클라이언트 빌드, Java 17 서버 JAR, Paper 기동·마을 임포트 스모크 통과. 네 지역의 레벨·스토리·마을 준비·발견 상태와 전투 후 제한을 SYNC3로 표시. 지도 노드 선택 후 이동 버튼이 서버 `Regions.travel`의 기존 조건과 안전 지점 검사를 사용. 실게임 위치·화면 가독성은 확인 대기. |

| 0.43.0 침묵의 지하성 석실 리워크 | CI 통과 | [Actions run 52674417031](https://github.com/sungpil987/JSP-RPG/actions/runs/52674417031)에서 Java 17 Maven 빌드, Fabric 클라이언트, Paper 1.20.1 기동과 런타임 구조 검사 통과. 5개 석실에 테마별 바닥/테두리, 코너 기둥·조명, 보스 전투 링을 추가하고 기존 5칸 통로와 일치하는 출입구를 만듦. Paper에서 통로 폭·보스 링·마지막 방 금장 타일을 실제 블록 상태로 검사. 마을 임포트, 리소스팩 HTTP 전달·48개 무기 바인딩, 플레이어 데이터 백업도 통과. 무료 후보 중 Dungeons and Taverns는 공식 Modrinth 페이지에 ARR로 표시되어 재배포하지 않음. 실제 전투 이동·시야·룸 체감은 플레이 검증 대기. |

| 0.44.0 현지 지형 미니맵 | CI 통과 | [Actions run 52677803532](https://github.com/sungpil987/JSP-RPG/actions/runs/52677803532)에서 Fabric 클라이언트 빌드, Java 17 Maven 테스트 8개, Paper 1.20.1 기동·던전 구조·마을 임포트·리소스팩 전달·48개 무기 바인딩·데이터 백업 검사를 통과. HUD 미니맵을 클라이언트에 로드된 지표 블록 종류/높이 기반의 지형 타일로 변경하고, 플레이어 방향표식·경사 음영·10틱 캐시 갱신을 추가. 서버 프로토콜 및 저장 데이터는 변경하지 않음. 실제 해상도, 지형 경계와 바이옴별 색감은 플레이 검증 대기. |
| 0.44.0은 지도 그래픽 보강만으로 전체 진행률을 올리지 않음. |

| 0.45.0 서버 검증 장비 해제 | CI 통과 | [Actions run 52679160010](https://github.com/sungpil987/JSP-RPG/actions/runs/52679160010)에서 Java 17 빌드, 8개 기존 Java 테스트, Fabric 클라이언트 빌드, Paper 1.20.1 기동·마을 임포트·던전·리소스팩·48개 무기 바인딩·데이터 백업 검사 통과. 장착 탭에 주무기·방어구 해제 버튼 추가. 서버에서 슬롯·장비 태그·가방 빈 칸 확인 후 이동하고 SYNC3로 화면을 갱신. 기존 NBT/저장 형식 유지. 실제 버튼 클릭과 가방 가득 참 동작은 게임에서 검증 대기. |
| 0.46.0 가방 정렬·상세 패널 | CI 통과 | [Actions run 52685810276](https://github.com/sungpil987/JSP-RPG/actions/runs/52685810276)에서 Fabric 클라이언트 빌드, Java 17 Paper 플러그인 빌드와 Paper 1.20.1 기동/마을 임포트 스모크가 모두 통과. Fabric 장비 가방에 기본/희귀도 정렬 전환, 희귀도순(신화→전설→영웅→희귀→고급→일반), 같은 등급이면 기존 슬롯 순서 유지, 빈 슬롯 후순위 배치를 추가. 좌클릭은 기존 서버 검증 장착을 호출하고 우클릭은 선택 장비 정보와 실제 가방 슬롯 번호를 보여줌. 정렬 화면의 시각 슬롯을 원래 서버 슬롯에 매핑해 잘못된 장비를 장착하지 않도록 처리. 서버 프로토콜·저장 형식 변경 없음. 실제 조작과 화면 가독성은 실플레이 검증 필요. |
| 0.47.0 가방 검색·분류 | CI 통과 | [Actions run 52687703631](https://github.com/sungpil987/JSP-RPG/actions/runs/52687703631)에서 Fabric 클라이언트 빌드, Java 17 플러그인 빌드와 Paper 1.20.1 기동·마을 임포트 스모크 통과. 가방에서 전체/무기/방어구 필터와 이름 검색, Backspace 수정·× 초기화, 현재 선택 상태 표시를 추가. 필터 결과는 원래 인벤토리 슬롯 순서/번호와 매핑되고 결과 밖의 빈 표시 칸은 장착 요청으로 처리하지 않음. 희귀도 정렬과 함께 사용 가능하며 서버 프로토콜·플레이어 데이터는 변경하지 않음. 실제 타이핑·클릭·화면 배치는 게임 검증 대기.
| 0.48.0 서버 연동 장비 상세 | CI 통과 | [Actions run 52691816679](https://github.com/sungpil987/JSP-RPG/actions/runs/52691816679)에서 Fabric 클라이언트 빌드, Java 17 Paper 플러그인 빌드, Paper 1.20.1 기동·마을 임포트 스모크가 통과. 기존 SYNC/SYNC2/SYNC3 메시지를 유지하면서 SYNC4로 가방 장비의 실제 부위·희귀도·강화·요구 레벨·공격/방어/치명타·직업 제한 정보를 Fabric에 전달. 선택 패널은 이름 문자열을 추측하지 않고 서버 아이템 PDC 값을 표시. 저장 형식 변경 없음. 실제 클라이언트의 상세 동기화와 화면 배치는 게임 검증 대기. |
| 0.49.0 장비 잠금·분실 방지 | CI 통과 | [Actions run 52693838201](https://github.com/sungpil987/JSP-RPG/actions/runs/52693838201)에서 Fabric 클라이언트 빌드와 Java 17 플러그인 빌드, Paper 1.20.1 기동·던전 생성·마을 임포트·HTTP 리소스팩·무기 바인딩·플레이어 데이터 백업 검사를 통과. 장비 아이템 PDC에 서버 권위 잠금 상태를 저장하고, Fabric 가방의 잠금 필터·중클릭 토글·잠금 표식과 상세 정보를 연동. 잠긴 장비는 드롭 이벤트와 공방 분해에서 거부. 기존 저장 형식은 유지하고 구형 SYNC/SYNC2/SYNC3/SYNC4 파서 호환. 실제 중클릭 동작, 잠금 상태 재접속 유지, 드롭/분해 차단은 게임 내 검증 대기. |
| 0.50.0 대륙 확장·제2막 퀘스트 | CI 통과 | [Actions run 52696520379](https://github.com/sungpil987/JSP-RPG/actions/runs/52696520379)에서 Fabric 빌드와 Java 17 Paper 빌드, Paper 1.20.1 기동·던전 생성·마을 임포트·리소스팩·48개 무기 바인딩·백업 smoke 통과. 서리 봉우리(Lv.15), 붉은 모래바다(Lv.18), 화염 분화구(Lv.22)를 서버 이동/레벨 해금/지역 탐험·몬스터 생성에 연결하고 Stray·Husk·Blaze 계열 지역 개체와 분화구 보스 출현을 추가. Paper 지도와 Fabric 대륙 지도에 7개 노드와 이동 상태 표시. 스토리에 메인 3장, 지역 서브 의뢰 3개, 위험 개체 일일 의뢰 1개 추가. 기존 월드 저장은 보존하고 목적지는 기존 월드의 지역 좌표를 사용. 실제 좌표의 지형 적합성·전투 밸런스·퀘스트 완료/저장과 지도 조작은 클라이언트 검증 대기. 이 세 지역은 현재 자연 지형 기반이며 전용 건축물/새 별도 대륙 월드는 아직 구현되지 않음. |
| 0.51.0 비파괴 개척 대륙·지역 랜드마크 | CI 통과 | [Actions run 52698719840](https://github.com/sungpil987/JSP-RPG/actions/runs/52698719840)에서 Fabric 빌드, Java 17 플러그인 빌드, Paper 1.20.1 시작과 dungeon/town/resource-pack/player-backup smoke 통과. 신규 `jsp_rpg_frontier` 월드가 없을 때만 자동 생성하고, 같은 이름의 기존 폴더가 소유 표식 없이 있으면 건드리지 않고 새 지역을 비활성화. 독립 월드 안에 설원·사막·황무지형 화산 지형 패치, 서리 성소·모래 관문·화산 웨이스톤을 생성. Paper 시작 시 웨이스톤/바닥 블록을 검증하고 CI에서 frontier 월드 폴더와 성공 로그를 확인. 기존 월드와 플레이어 데이터는 수정하지 않음. 실제 클라이언트의 지형 품질·이동 도착점·랜드마크 시야/전투는 플레이 확인 대기. |

## Estimated completion by area

These conservative estimates are against the full requested game, not percentages of code written.

| Area | Estimate |
| --- | ---: |
| Foundation, persistence, and packaging | 35% |
| Combat and classes | 25% |
| Equipment and economy | 18% |
| Art, HUD, and client experience | 20% |
| World, town, and travel | 22% |
| Story and quests | 15% |
| Dungeon, raid, life skills, collection, cosmetics, and endgame | 8% |
| **Overall** | **About 25%** |

## Next work

1. In a live client, aim at a custom mob with a wall directly behind it. Check the target bar and one damage number per successful melee swing. Move behind the wall and confirm both disappear. Line up two mobs before a wall and one behind it, then verify that an archer ray hits only the first two, once each. Repeat with a second player in front to check melee obstruction. Trade hits in Adventure mode within 1.3 seconds and compare both totals to the individual numbers. Check gold crit marks, the damage toggle and the slam subtitle during a piercing skill. Check first arrival, pack acceptance and held item CMD via `/rpg diagnose` for all eight classes.
2. Check the actual town arrival, region travel, NPC placement, and that existing world/player data remain intact after upgrading.
3. Fix confirmed client-side failures; verify model scale/hand alignment across all 48 class-rank combinations and add repeatable combat checks where a player/client harness can exercise them.
4. Test the dungeon wave progression, five-wide chamber connections, and restart cleanup end-to-end. The current chamber art is authored in the plugin; only replace it with a third-party map when redistribution and modification terms are explicit.
5. In a live client, verify unequip, sort toggle, right-click details, category filters, search typing/clear, sorted-slot mapping, full-bag rejection, SYNC4/SYNC5 detailed gear data, locked filter and middle-click toggle, lock persistence across reconnect, drop/dismantle prevention, and full-bag rejection; then add drag-and-drop after those interactions pass. Continue licensed UI texture integration when source files are retrievable.
6. Verify all seven region nodes, level/story gates, arrival points, terrain and mob balance in a live client. The new frost/desert/volcano landmarks are in a separate automatically generated frontier world; continue with larger authored settlements, dungeons and connected routes while keeping existing worlds untouched, then equipment 2.0 and differentiated advancement branches.

No gameplay completion percentage should increase from a successful compile or server boot alone.
