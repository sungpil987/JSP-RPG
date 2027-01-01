"""Boot Paper 1.20.1 with the packaged plugin, town map, and WorldEdit."""
import json
import io
import os
import pathlib
import re
import shutil
import subprocess
import sys
import tempfile
import time
import urllib.request
import zipfile

ROOT = pathlib.Path(__file__).resolve().parents[1]
MAPS = ROOT / "dist" / "community-maps"
VERSION = re.search(r"<version>([^<]+)</version>", (ROOT / "pom.xml").read_text(encoding="utf-8")).group(1)
PLUGIN = ROOT / "target" / f"jsp-rpg-{VERSION}.jar"
MAP = MAPS / "haven.schem"
WORLDEDIT = MAPS / "worldedit-bukkit-7.2.15.jar"
UA = {"User-Agent": f"JSP-RPG-CI/{VERSION} (https://github.com/sungpil987/JSP-RPG)"}


def get(url):
    request = urllib.request.Request(url, headers=UA)
    with urllib.request.urlopen(request, timeout=60) as response:
        return response.read()


def paper_jar(destination):
    builds = json.loads(get("https://fill.papermc.io/v3/projects/paper/versions/1.20.1/builds"))
    stable = [build for build in builds if build.get("channel") == "STABLE"]
    build = max(stable or builds, key=lambda item: item["id"])
    url = build["downloads"]["server:default"]["url"]
    destination.write_bytes(get(url))


def main():
    server_book = (ROOT / "src/main/java/kr/jsp/rpg/Bestiary.java").read_text(encoding="utf-8")
    client_book = (ROOT / "client/src/main/java/kr/jsp/rpg/client/MonsterBook.java").read_text(encoding="utf-8")
    keys = re.findall(r'"([a-z0-9_]+)"', server_book.split("IDS=List.of(")[1].split(");")[0])
    if len(set(keys)) != 24 or keys != re.findall(r'new Entry\("([a-z0-9_]+)"', client_book):
        raise SystemExit("Monster journal species order mismatch")
    if server_book.split("GROUPS={")[1].split("}")[0] != client_book.split("START={")[1].split("}")[0]:
        raise SystemExit("Monster journal category mismatch")
    with tempfile.TemporaryDirectory() as classes:
        subprocess.run(["javac", "-encoding", "UTF-8", "--release", "17", "-d", classes,
                        str(ROOT / "src/main/java/kr/jsp/rpg/UiProtocol.java"),
                        str(ROOT / "client/src/main/java/kr/jsp/rpg/client/ContractJournal.java"),
                        str(ROOT / "client/src/main/java/kr/jsp/rpg/client/TrailGuide.java"),
                        str(ROOT / "client/src/main/java/kr/jsp/rpg/client/RpgData.java"),
                        str(ROOT / "client/src/main/java/kr/jsp/rpg/client/SkillBar.java"),
                        str(ROOT / "client/src/main/java/kr/jsp/rpg/client/CombatPanel.java"),
                        str(ROOT / "client/src/main/java/kr/jsp/rpg/client/EffectTiming.java"),
                        str(ROOT / "client/src/main/java/kr/jsp/rpg/client/MonsterBook.java"),
                        str(ROOT / "client/src/main/java/kr/jsp/rpg/client/ForgeQuote.java"),
                        str(ROOT / "tools/UiProtocolCheck.java")], check=True)
        subprocess.run(["java", "-cp", classes, "kr.jsp.rpg.client.UiProtocolCheck"], check=True)
    dungeon_source = (ROOT / "src" / "main" / "java" / "kr" / "jsp" / "rpg" / "Dungeon.java").read_text(encoding="utf-8")
    dungeon_contract = [
        "cleanupSlot(run.slot())",
        "boolean boss=wave==3",
        'default->{Skeleton ranged=world.spawn(spawn,Skeleton.class)',
        "활 파수꾼",
        "private void cleanupSlot(int slot)",
        'path+".slot",slot',
        "record Run(int slot, int wave, Location origin, boolean hard, String theme, long startedAt, DungeonLoot target)",
        "startWave(killer,run.slot(),next,run.hard(),run.theme(),run.startedAt(),run.target())",
        "isolateDamage(EntityDamageByEntityEvent event)",
        "isolateTarget(EntityTargetLivingEntityEvent event)",
        "plugin.recoverBetweenWaves(killer)",
        'themeKey(run.theme())',
        'private String theme(Player player)',
        'case "crypt"->"grove"',
        "dungeon_boss",
        "dungeonMobs.remove(mobId,killer.getUniqueId())",
        "e.setKeepInventory(true)",
        "player.saveData()",
        "startBossPattern(player,slot,hard)",
        "followupPending=true",
        "BossAttack.plan(active.theme(),hard,phaseTwo,followupPending,cycle)",
        "attack.hits(",
        "drawDanger(player,marked,attack,warning)",
        "연속 강타",
        "warning-=5",
        "stopBossPattern(player.getUniqueId())",
        "private void updateBossBar(Player player,Monster boss)",
        "봉인의 수호자",
        "private void clearBossBar(UUID id)",
        'killer.sendActionBar("§c⚔ 구역 "+(run.wave()+1)+"/4 · 남은 적 "+remaining+" · "+formatRecord(System.currentTimeMillis()-run.startedAt()))',
    ]
    missing_contract = [marker for marker in dungeon_contract if marker not in dungeon_source]
    if missing_contract:
        raise SystemExit("Dungeon regression guard failed: " + ", ".join(missing_contract))
    story_contract_source = (ROOT / "src" / "main" / "java" / "kr" / "jsp" / "rpg" / "Story.java").read_text(encoding="utf-8")
    dungeon_weekly_contract = ["new Quest(\"w1\",\"weekly\",\"삼중 봉인의 정복\"", "WeekFields.ISO.weekBasedYear()", 'q.group.equals("weekly")', 'key(a,q)+".themes."+theme', 'new String[]{"main","side","daily","weekly","repeat"}', "서로 다른 테마", "target.distinct()", "if(p.getConfig().getBoolean(path,false))continue"]
    missing_weekly = [marker for marker in dungeon_weekly_contract if marker not in story_contract_source]
    if missing_weekly:
        raise SystemExit("Weekly dungeon quest regression: " + ", ".join(missing_weekly))
    dungeon_daily_status_contract = ["case \"active\"->done(a,q)?\"보상 수령 가능\":\"진행 중 \"", "dungeonQuestSummary(Player a,String theme)"]
    missing_status = [marker for marker in dungeon_daily_status_contract if marker not in story_contract_source]
    if missing_status:
        raise SystemExit("Dungeon daily quest status regression: " + ", ".join(missing_status))
    dungeon_daily_ui_contract = ["dungeonQuestSummary(Player a,String theme)", "plugin.story().dungeonQuestSummary(player,selected)", "길드 일일 던전 의뢰", "plugin.story().open(player,\"daily\")"]
    missing_daily_ui = [marker for marker in dungeon_daily_ui_contract if marker not in story_contract_source + dungeon_source]
    if missing_daily_ui:
        raise SystemExit("Dungeon daily quest menu regression: " + ", ".join(missing_daily_ui))
    dungeon_daily_contract = ["new Quest(\"d4\",\"daily\",\"침묵 석실의 봉인\"", "new Quest(\"d5\",\"daily\",\"이끼 성소의 정화\"", "new Quest(\"d6\",\"daily\",\"잿불 요새 토벌\"", "void dungeonClear(Player a,String theme,boolean hard)", "plugin.story().dungeonClear(player,run.theme(),run.hard())", "target.accepts(theme,hard)"]
    missing_daily = [marker for marker in dungeon_daily_contract if marker not in story_contract_source + dungeon_source]
    if missing_daily:
        raise SystemExit("Dungeon daily quest integration regression: " + ", ".join(missing_daily))
    dungeon_collection_contract = ["showThemeTrophies(inv,player)", "보유 수량:", "dungeon_trophy", "inventory.setItem(18+i"]
    missing_collection = [marker for marker in dungeon_collection_contract if marker not in dungeon_source]
    if missing_collection:
        raise SystemExit("Dungeon trophy collection UI regression: " + ", ".join(missing_collection))
    dungeon_reward_contract = ["themeTrophy(run.theme())", "dungeon_trophy", "던전 테마 공략 증표", "inbox.deliver(player"]
    dungeon_exchange_contract = ["private void openExchange(Player player)", "slot==23", "private boolean consumeTrophies(Player player,Map<String,Integer> costs)", "§7비용: 해당 테마 증표 1개", "§7각 증표 1개씩 필요", "§a보상: 강화 결정 18개", "inbox.deliver(player,plugin.equipment().shards(reward))"]
    missing_exchange = [marker for marker in dungeon_exchange_contract if marker not in dungeon_source]
    if missing_exchange:
        raise SystemExit("Dungeon trophy exchange regression: " + ", ".join(missing_exchange))
    missing_reward = [marker for marker in dungeon_reward_contract if marker not in dungeon_source]
    if missing_reward:
        raise SystemExit("Dungeon theme reward regression: " + ", ".join(missing_reward))
    dungeon_themes = ['"grove"->"망각의 숲 성소"', '"ember"->"잿불 요새"', 'Material.MOSS_BLOCK', 'Material.CRIMSON_PLANKS', 'case "grove"->{Ravager guard=world.spawn(spawn,Ravager.class)', 'case "ember"->{Blaze guard=world.spawn(spawn,Blaze.class)', '§d던전 테마: ', 'slot==22']
    missing_themes = [marker for marker in dungeon_themes if marker not in dungeon_source]
    if missing_themes:
        raise SystemExit("Themed dungeon regression: " + ", ".join(missing_themes))
    creature_source = (ROOT / "src" / "main" / "java" / "kr" / "jsp" / "rpg" / "Creatures.java").read_text(encoding="utf-8")
    creature_contract = ["String diagnostic(Player player)", "커스텀 몬스터=12블록 안에 없음", "판정폭×높이=", "표시파트=", "replaceVanillaStrike(", "resolvingStrike.add(id)", "PendingStrike(", "meleeReach(mob,victim,pending.profile())", "strikes.keySet().removeIf"]
    missing_creature = [marker for marker in creature_contract if marker not in creature_source]
    if missing_creature:
        raise SystemExit("Creature diagnostics regression guard failed: " + ", ".join(missing_creature))
    plugin_source = (ROOT / "src" / "main" / "java" / "kr" / "jsp" / "rpg" / "RpgPlugin.java").read_text(encoding="utf-8")
    skill_contract = ["castState.castEpoch!=epoch", "states.get(p.getUniqueId())!=castState", "onSkillTeleport(PlayerTeleportEvent e)", "groundAim(p,style.secondaryOffset())", "skillSound(j)", "combatMode(p)"]
    pvp_contract = ["if(e.getEntity() instanceof Player victim)", "visuals.markCritical(e,critical)", "visuals.damage(p,victim,e.getFinalDamage(),critical)", "EventPriority.HIGHEST"]
    target_contract = ["LivingEntity mob=!player.isDead()&&flag(player,\"hud\")&&flag(player,\"target\")?target(player):null;", "private LivingEntity target(Player player)", "private Player playerTarget(Player viewer)", "other.getGameMode()==GameMode.SURVIVAL||other.getGameMode()==GameMode.ADVENTURE", "if(playerTarget)name=\"⚔ \"+name+\" · \"+p.jobLabel((Player)mob);", "targetBar.setColor(playerTarget?BarColor.BLUE:BarColor.PURPLE);"]
    visuals_source = (ROOT / "src" / "main" / "java" / "kr" / "jsp" / "rpg" / "Visuals.java").read_text(encoding="utf-8")
    if any(marker not in plugin_source for marker in skill_contract + pvp_contract) or any(marker not in visuals_source for marker in target_contract):
        raise SystemExit("Skill/PvP target lifecycle regression")
    if "creatures.diagnostic(p)" not in plugin_source:
        raise SystemExit("Combat diagnostics command regression guard failed")
    equipment_source = (ROOT / "src" / "main" / "java" / "kr" / "jsp" / "rpg" / "Equipment.java").read_text(encoding="utf-8")
    accessory_contract = ['nextInt(8)', 'case 5->"반지"', 'case 6->"목걸이"', 'default->"망토"', '".accessories."+key', 'for(String accessory:List.of("반지","목걸이","망토"))', 'case "반지","목걸이","망토"', 'equipmentSlot>7']
    missing_accessory = [marker for marker in accessory_contract if marker not in equipment_source]
    if missing_accessory:
        raise SystemExit("Accessory equipment regression: " + ", ".join(missing_accessory))
    bridge_source = (ROOT / "src" / "main" / "java" / "kr" / "jsp" / "rpg" / "ClientBridge.java").read_text(encoding="utf-8")
    if "p.sendPluginMessage(plugin,CHANNEL,frame)" not in bridge_source or "getServer().sendPluginMessage" in bridge_source:
        raise SystemExit("UI reply must only reach its owner")
    if '"SYNC7".equals(request)' not in bridge_source or 'fields.add(equipped(plugin.equipment().accessoryForClient' not in bridge_source:
        raise SystemExit("Accessory SYNC7 contract regression")
    accessory_craft_contract = ['private void craftAccessory(Player p,String target,String theme,String title,long cost,int crystals)', 'trophyCount(p,theme)<1', 'gold(p)<cost||count(p)<crystals', 'give(p,item)', 'commitWorkshop(p)', 'consumeTrophy(p,theme)', 'private ItemStack craftedAccessory(String target,String title)', 'UUID.randomUUID().toString()', 'inv.setItem(18,button(Material.GOLD_NUGGET,"§9봉인 반지 제작"', 'inv.setItem(20,button(Material.AMETHYST_SHARD,"§b이끼 목걸이 제작"', 'inv.setItem(24,button(Material.PHANTOM_MEMBRANE,"§6잿불 망토 제작"', 'clicked==18||clicked==20||clicked==24']
    missing_craft = [marker for marker in accessory_craft_contract if marker not in equipment_source]
    if missing_craft:
        raise SystemExit("Accessory crafting regression: " + ", ".join(missing_craft))
    set_contract = ['private Map<String,Integer> activeSets(Player p)', 'sets.getOrDefault("석실 수호",0)>=2', 'sets.getOrDefault("황혼 감시자",0)>=2', 'sets.getOrDefault("봉인 파수",0)>=2', 'sets.getOrDefault("고대 수호",0)>=4', 'setDamageReduction(target)', 'setKey,PersistentDataType.STRING,switch(target)']
    missing_set = [marker for marker in set_contract if marker not in equipment_source]
    if missing_set:
        raise SystemExit("Distinct set bonus regression: " + ", ".join(missing_set))
    screen_source = (ROOT / "client" / "src" / "main" / "java" / "kr" / "jsp" / "rpg" / "client" / "RpgScreen.java").read_text(encoding="utf-8")
    screen_contract = ['String[] slots={"주무기","투구","갑옷","각반","장화","반지","목걸이","망토"}', 'for(int slot=0;slot<8;slot++)', 'item.equals("미장착")?MUTED:rarityColor(item)']
    missing_screen = [marker for marker in screen_contract if marker not in screen_source]
    if missing_screen:
        raise SystemExit("Accessory client screen regression: " + ", ".join(missing_screen))
    regions_source = (ROOT / "src" / "main" / "java" / "kr" / "jsp" / "rpg" / "Regions.java").read_text(encoding="utf-8")
    region_contract = ['new Zone("frost","서리 봉우리"', 'new Zone("dunes","붉은 모래바다"', 'new Zone("volcano","화염 분화구"', 'case "frost"->EntityType.STRAY', 'case "volcano"->EntityType.BLAZE', 'case 12->"frost"', 'case 47->"dunes"', 'case 16->"volcano"']
    missing_regions = [marker for marker in region_contract if marker not in regions_source]
    if missing_regions:
        raise SystemExit("Seven-region world regression: " + ", ".join(missing_regions))
    frontier_contract = ['private static final String FRONTIER="jsp_rpg_frontier"', 'regions.frontier.owner', 'folder.exists()', 'shapeFrontierTerrain(zone,biome,baseY)', 'Material.LODESTONE', 'landmarks-v1', 'existing worlds were not touched', 'activateWaystone(PlayerInteractEvent event)', 'indexFrontierProtection()', 'else indexFrontierProtection()', 'protectLandmark(BlockBreakEvent event)', 'protectedLandmarks.contains(blockKey(block))', 'p.visuals().open(event.getPlayer(),"world")']
    missing_frontier = [marker for marker in frontier_contract if marker not in regions_source]
    if missing_frontier:
        raise SystemExit("Non-destructive frontier generation regression: " + ", ".join(missing_frontier))
    story_source = (ROOT / "src" / "main" / "java" / "kr" / "jsp" / "rpg" / "Story.java").read_text(encoding="utf-8")
    story_contract = ['new Quest("m5","main"', 'new Quest("m6","main"', 'new Quest("m7","main"', 'new Quest("s4","side"', 'new Quest("s5","side"', 'new Quest("s6","side"', 'new Quest("d3","daily"', 'claimed(a,"m6")']
    missing_story = [marker for marker in story_contract if marker not in story_source]
    if missing_story:
        raise SystemExit("Expanded region story regression: " + ", ".join(missing_story))
    atlas_source = (ROOT / "src" / "main" / "java" / "kr" / "jsp" / "rpg" / "Regions.java").read_text(encoding="utf-8")
    atlas_contract = ["Material.FILLED_MAP", "class AtlasRenderer extends MapRenderer", "canvas.setPixelColor", "paintedAtlas.add"]
    missing_atlas = [marker for marker in atlas_contract if marker not in atlas_source]
    if missing_atlas:
        raise SystemExit("Atlas map renderer regression: " + ", ".join(missing_atlas))
    discovery_source = (ROOT / "src" / "main" / "java" / "kr" / "jsp" / "rpg" / "Regions.java").read_text(encoding="utf-8")
    discovery_contract = ["private boolean discovered(Player player,String id)", "private void discover(Player player,Zone zone)", "p.awardExperience(player,75)", "발견 기록 있음"]
    missing_discovery = [marker for marker in discovery_contract if marker not in discovery_source]
    if missing_discovery:
        raise SystemExit("Region discovery regression guard failed: " + ", ".join(missing_discovery))
    bridge_source = (ROOT / "src" / "main" / "java" / "kr" / "jsp" / "rpg" / "ClientBridge.java").read_text(encoding="utf-8")
    if 'request.startsWith("UNEQUIP|")' not in bridge_source or "unequipSlot(player,Integer.parseInt(request.substring(8)))" not in bridge_source:
        raise SystemExit("Client equipment unequip bridge regression")
    equipment_source = (ROOT / "src" / "main" / "java" / "kr" / "jsp" / "rpg" / "Equipment.java").read_text(encoding="utf-8")
    if "equipChecked(player,Integer.parseInt(parts[1]),parts[2])" not in bridge_source or "selectionToken(ItemStack item)" not in equipment_source:
        raise SystemExit("Checked equipment selection regression")
    if "String clientGearDetail(ItemStack item)" not in equipment_source:
        raise SystemExit("Equipment client detail regression")
    if '"SYNC4".equals(request)' not in bridge_source or "clientGearDetail(item)" not in bridge_source:
        raise SystemExit("SYNC4 equipment detail regression")
    if '"SYNC5".equals(request)' not in bridge_source or 'request.startsWith("LOCK|")' not in bridge_source or "toggleLock(player,Integer.parseInt(request.substring(5)))" not in bridge_source:
        raise SystemExit("SYNC5 equipment lock bridge regression")
    if "gear_locked" not in equipment_source or "protectLockedDrop" not in equipment_source or "isLocked(item)" not in equipment_source:
        raise SystemExit("Server locked gear protection regression")
    data_source = (ROOT / "client" / "src" / "main" / "java" / "kr" / "jsp" / "rpg" / "client" / "RpgData.java").read_text(encoding="utf-8")
    if 'p.length==116&&p[0].equals("SYNC4")' not in data_source or 'p.length==116&&p[0].equals("SYNC5")' not in data_source or 'p.length==125&&p[0].equals("SYNC6")' not in data_source or 'p.length==128&&p[0].equals("SYNC7")' not in data_source or "inventoryInfo=info" not in data_source or "if(v2||v3||v4||v5||v6||v7)" not in data_source:
        raise SystemExit("SYNC4-SYNC7 client parser regression")
    client_main = (ROOT / "client" / "src" / "main" / "java" / "kr" / "jsp" / "rpg" / "client" / "JspClient.java").read_text(encoding="utf-8")
    if 'newest.writeString("SYNC7")' not in client_main or client_main.count('writeString("SYNC') != 1 or 'request.writeString("LOCK|"+slot)' not in client_main:
        raise SystemExit("Single SYNC7 polling regression")
    equipment_contract = ["gear_set", "private int setPieces(Player p)", "var sets=activeSets(items)", "attackMultiplier(player)*setAttackMultiplier(sets)", "shots.put(shot,profile(player,event.getBow()))", "attack=shots.get(shot)", "attack.damage(e.getDamage(),critical)", "setDamageReduction(target)", "setTwoBonus(set)", "setFourBonus(set)", 'sets.getOrDefault("석실 수호",0)>=2', 'sets.getOrDefault("황혼 감시자",0)>=2', 'sets.getOrDefault("봉인 파수",0)>=2', 'sets.getOrDefault("고대 수호",0)>=4', "세트 · "]
    missing_equipment = [marker for marker in equipment_contract if marker not in equipment_source]
    if missing_equipment:
        raise SystemExit("Equipment set bonus regression guard failed: " + ", ".join(missing_equipment))
    hud_source = (ROOT / "client" / "src" / "main" / "java" / "kr" / "jsp" / "rpg" / "client" / "RpgHud.java").read_text(encoding="utf-8")
    minimap_contract = ["drawMiniMap(c,mapX+7,mapY+9)", "Heightmap.Type.WORLD_SURFACE", "MINI_CELLS=17", "client.player.getYaw()"]
    missing_minimap = [marker for marker in minimap_contract if marker not in hud_source]
    if missing_minimap:
        raise SystemExit("Terrain minimap regression guard failed: " + ", ".join(missing_minimap))
    client_source = (ROOT / "client" / "src" / "main" / "java" / "kr" / "jsp" / "rpg" / "client" / "RpgScreen.java").read_text(encoding="utf-8")
    client_contract = [
        'drawCenteredTextWithShadow(textRenderer,"해제"',
        "unequipEquipmentSlot(slot)",
        'raritySort?"정렬: 희귀도":"정렬: 기본순"',
        "int[] order=inventoryOrder(d)",
        "int slot=inventoryOrder(JspClient.DATA)[visualSlot]",
        "button==1",
        "장비 옵션 동기화 대기",
        "filterChip(c,x+14,y+35,54,\"전체\"",
        "filterChip(c,x+74,y+35,54,\"무기\"",
        "filterChip(c,x+134,y+35,54,\"방어구\"",
        "inventoryMatches(data,i)",
        "inventorySearch+=chr",
        "GLFW.GLFW_KEY_BACKSPACE",
        "int[] result=new int[36];java.util.Arrays.fill(result,-1)",
        "RpgData.GearInfo info=selectedInventorySlot>=0?d.inventoryInfo[selectedInventorySlot]:null",
        "info.requiredLevel()",
        "info.effectiveAttack()",
        "info.effectiveDefense()",
        "d.comparison(info)",
        "actionY=gy+278",
        "mouseY>=gy+278&&mouseY<gy+295",
        "InventoryScreen.drawEntity",
        "browsePart(slot)",
        "jobName(info.job())",
        'filterChip(c,x+194,y+35,48,"잠금"',
        "info.locked()",
        "button==2&&JspClient.DATA.connected",
        "toggleGearLock(slot)",
        'node(c,x+mapW*.29,y+mapH*.25,"서리 봉우리","frost"',
        'node(c,x+mapW*.30,y+mapH*.75,"붉은 모래","dunes"',
        'node(c,x+mapW*.81,y+mapH*.36,"화염 분화구","volcano"',
    ]
    missing_client = [marker for marker in client_contract if marker not in client_source]
    if missing_client:
        raise SystemExit("Client inventory management regression: " + ", ".join(missing_client))
    if "boolean locked" not in data_source:
        raise SystemExit("SYNC5 gear lock field regression")
    visual_source = (ROOT / "src" / "main" / "java" / "kr" / "jsp" / "rpg" / "Visuals.java").read_text(encoding="utf-8")
    visual_contract = [
        "public void incomingDamage(org.bukkit.event.entity.EntityDamageByEntityEvent event)",
        'floatDamage(target,label,(critical?"§6§l✦ -":"§c§l-")+number)',
        'feedback(target,event.getFinalDamage(),false,critical)',
        'feedback(player,amount,true,critical)',
        'attacker instanceof Player',
        'String summary=feed.hit(nowMillis(),amount,outgoing,critical)',
        'if(focused(player))combatMessage(player,feed.snapshot(outgoing))',
        'else player.sendActionBar(summary)',
    ]
    missing_visual = [marker for marker in visual_contract if marker not in visual_source]
    if missing_visual:
        raise SystemExit("Damage feedback regression guard failed: " + ", ".join(missing_visual))
    map_ui = (ROOT / "client" / "src" / "main" / "java" / "kr" / "jsp" / "rpg" / "client" / "RpgScreen.java").read_text(encoding="utf-8")
    map_ui_contract = ['d.discoveries+" / 7"', 'private String regionName(String id)', 'case "volcano"->"화염 분화구"', 'private String regionBiome(String id)', 'private String regionThreat(String id)', '"주요 위협: "+regionThreat(selectedRegion)', '"지역 웨이스톤으로도 이동 가능"']
    missing_map_ui = [marker for marker in map_ui_contract if marker not in map_ui]
    if missing_map_ui:
        raise SystemExit("Seven-region map detail regression: " + ", ".join(missing_map_ui))
    client_main = (ROOT / "client" / "src" / "main" / "java" / "kr" / "jsp" / "rpg" / "client" / "JspClient.java").read_text(encoding="utf-8")
    bridge_source = (ROOT / "src" / "main" / "java" / "kr" / "jsp" / "rpg" / "ClientBridge.java").read_text(encoding="utf-8")
    dungeon_access = ['mapButton(c,sx,sy+218,Math.max(100,sw-8),"던전 메뉴 열기",d.connected)', 'JspClient.openDungeonMenu()', 'request.writeString("DUNGEON")', 'static void openDungeonMenu()', '"DUNGEON".equals(request)', 'plugin.dungeon().open(player)']
    missing_dungeon_access = [marker for marker in dungeon_access if marker not in map_ui + client_main + bridge_source]
    if missing_dungeon_access:
        raise SystemExit("Client-to-server dungeon menu regression: " + ", ".join(missing_dungeon_access))
    if not PLUGIN.is_file():
        raise SystemExit(f"Missing built plugin: {PLUGIN}")
    if not MAP.is_file() or not WORLDEDIT.is_file():
        raise SystemExit("The town smoke check requires the verified schematic and WorldEdit from dist/community-maps")

    with tempfile.TemporaryDirectory(prefix="jsp-paper-smoke-") as temporary:
        server_dir = pathlib.Path(temporary)
        paper = server_dir / "paper.jar"
        paper_jar(paper)
        plugins = server_dir / "plugins"
        maps = plugins / "JSP-RPG" / "maps"
        maps.mkdir(parents=True)
        shutil.copy2(PLUGIN, plugins / "JSP-RPG.jar")
        shutil.copy2(MAP, maps / "haven.schem")
        shutil.copy2(WORLDEDIT, plugins / WORLDEDIT.name)
        (server_dir / "eula.txt").write_text("eula=true\n", encoding="ascii")
        (server_dir / "server.properties").write_text(
            "server-ip=127.0.0.1\nserver-port=25575\nonline-mode=false\n"
            "level-seed=12345\ndifficulty=normal\nview-distance=4\nsimulation-distance=3\n",
            encoding="ascii",
        )
        log_path = server_dir / "paper-smoke.log"
        with log_path.open("w", encoding="utf-8") as log:
            process = subprocess.Popen(
                ["java", "-Djsp.rpg.verify-dungeon-themes=true", "-Djsp.rpg.verify-trails=true", "-Djsp.rpg.socket-smoke=true", "-Xms512M", "-Xmx2G", "-jar", str(paper), "--nogui"],
                cwd=server_dir,
                stdin=subprocess.PIPE,
                stdout=log,
                stderr=subprocess.STDOUT,
                text=True,
            )
            deadline = time.monotonic() + 240
            text = ""
            while time.monotonic() < deadline:
                time.sleep(2)
                log.flush()
                text = log_path.read_text(encoding="utf-8", errors="replace")
                if "Done (" in text and "은빛 쉼터 가져오기 완료" in text:
                    break
                if process.poll() is not None:
                    break
            required = ["Enabling JSP-RPG", "Loaded community creature models:", "Dedicated dungeon world and five chamber route generated.", "Dungeon layout verified for crypt: five chambers, doors, passage, floor, walls, boss ring, and final-room trim.",
            "Dungeon theme runtime verified: crypt, grove, ember; five chambers and passages.",
            "Enhancement transfer verified for eight classes and serialized equipment",
            "Bulk cleanup verified protected gear, stale selection and shard placement",
            "Selective reforge verified weapon and armor choices, retention and serialization",
            "Equipment sockets verified legacy defaults, two gem types, costs, and serialized stats",
            "Dungeon inbox verified partial delivery, full capacity and YAML metadata",
            "Hunt forge verified 24 class weapon round trips",
            "Hunt forge verified 12 trimmed armor round trips",
            "Frontier keepers verified: 3 villagers after reindex",
            "Frontier lodge readback: 3 lodges, 0 restored,", "Frontier lodge readback: 3 lodges, 3 restored,",
            "Frontier guardians and modeled relics verified: 9", "Frontier trail readback: 9 sites,", "Frontier trails reindexed without block writes: 9",
            "JSP-RPG frontier world verified: frost shrine, dune gate, and volcanic waystone built in a separate world.",
        ]
            missing = [marker for marker in required if marker not in text]
            if "은빛 쉼터 가져오기 완료" not in text:
                missing.append("successful town schematic import")
            if not (server_dir / "jsp_rpg_frontier").is_dir():
                missing.append("isolated frontier world folder")
            backups=plugins/"JSP-RPG"/"backups"
            if not backups.is_dir() or not list(backups.glob("config-*.yml")):
                missing.append("player-data config snapshot")
            equipment_source=(ROOT/"src/main/java/kr/jsp/rpg/Equipment.java").read_text(encoding="utf-8")
            visuals_source=(ROOT/"src/main/java/kr/jsp/rpg/Visuals.java").read_text(encoding="utf-8")
            if "refreshAccessoryModels(Player p)" not in equipment_source or "p.equipment().refreshAccessoryModels(player);" not in visuals_source:
                missing.append("legacy equipped accessory model migration on pack send")
            if not missing:
                try:
                    with urllib.request.urlopen("http://127.0.0.1:8765/jsp-pack.zip", timeout=10) as response:
                        pack_bytes = response.read()
                    with zipfile.ZipFile(io.BytesIO(pack_bytes)) as pack:
                        if pack.testzip() is not None or "pack.mcmeta" not in pack.namelist():
                            raise ValueError("resource pack ZIP validation failed")
                        paper = json.loads(pack.read("assets/minecraft/models/item/paper.json"))
                        for cmd in (9102, 9118, 9119, 9104, 9120):
                            refs = [e["model"] for e in paper["overrides"] if e["predicate"].get("custom_model_data") == cmd]
                            if len(refs) != 1:
                                raise ValueError(f"Workshop binding {cmd}")
                            path = refs[0].split(":")[1]
                            tex = json.loads(pack.read(f"assets/jsp/models/{path}.json"))["textures"]["layer0"]
                            if not pack.read(f"assets/jsp/textures/{tex.split(':')[1]}.png").startswith(b"\x89PNG"):
                                raise ValueError(f"Workshop texture {cmd}")
                        if any(name not in pack.read("CREDITS.md") for name in (b"Checked Shield", b"Crown Coin")):
                            raise ValueError("Missing workshop attribution")
                        print("Verified 5 workshop bindings, textures and credits")
                        models = [entry["model"] for entry in paper["overrides"]
                                  if entry["predicate"].get("custom_model_data") == 9117]
                        if len(models) != 1 or not models[0].startswith("jsp:item/"):
                            raise ValueError("Missing dungeon inbox model")
                        model = models[0].split(":", 1)[1]
                        pack.read(f"assets/jsp/models/{model}.json")
                        pack.read(f"assets/jsp/textures/{model}.png")
                        manifest = json.loads(pack.read("jsp-weapon-manifest.json"))
                        expected_bases = ("iron_sword", "blaze_rod", "bow", "iron_sword",
                                          "iron_sword", "blaze_rod", "iron_sword", "iron_sword")
                        weapons = manifest["weapons"]
                        if manifest["schema"] != 1 or len(weapons) != 48:
                            raise ValueError("weapon manifest count/schema")
                        by_cmd = {entry["cmd"]: entry for entry in weapons}
                        if len(by_cmd) != 48:
                            raise ValueError("duplicate weapon CMD")
                        for job, base in enumerate(expected_bases):
                            seen_models = set()
                            model = json.loads(pack.read(f"assets/minecraft/models/item/{base}.json"))
                            for rank in range(6):
                                cmd = 1000 + job * 10 + rank
                                entry = by_cmd[cmd]
                                if (entry["job"], entry["rank"], entry["base"]) != (job, rank, base):
                                    raise ValueError(f"weapon manifest mismatch {cmd}")
                                matches = [o["model"] for o in model["overrides"]
                                           if o["predicate"].get("custom_model_data") == cmd]
                                if matches != [entry["model"]] or entry["model"] in seen_models:
                                    raise ValueError(f"weapon model binding mismatch {cmd}")
                                seen_models.add(entry["model"])
                                namespace, model_name = entry["model"].split(":", 1)
                                pack.read(f"assets/{namespace}/models/{model_name}.json")
                        print("HTTP pack verified exact 48 class/rank bindings and distinct model references")
                        for accessory, base in enumerate(("gold_nugget", "amethyst_shard", "phantom_membrane")):
                            model = json.loads(pack.read(f"assets/minecraft/models/item/{base}.json"))
                            for rank in range(6):
                                cmd = 9300 + accessory * 10 + rank
                                matches = [entry for entry in model.get("overrides", [])
                                           if entry.get("predicate", {}).get("custom_model_data") == cmd]
                                model_ref = matches[0].get("model", "") if len(matches) == 1 else ""
                                namespace, model_name = model_ref.split(":", 1) if ":" in model_ref else ("minecraft", model_ref)
                                model_path = f"assets/{namespace}/models/{model_name}.json" if model_ref else ""
                                if len(matches) != 1 or model_path not in pack.namelist():
                                    raise ValueError(f"missing accessory model binding {base}:{cmd} -> {model_path}")
                except Exception as error:
                    missing.append(f"HTTP resource pack delivery ({error})")
            if not missing and os.environ.get("GITHUB_ACTIONS") == "true":
                try:
                    transcript = server_dir / "first-play.log"
                    with transcript.open("w", encoding="utf-8") as output, subprocess.Popen(
                        ["node", str(ROOT / "tools" / "first_play_smoke.cjs")],
                        cwd=ROOT, stdout=output, stderr=subprocess.STDOUT,
                        env={**os.environ, "JSP_RESTART_CHECK_PATH": str(server_dir / "restart-expected.json")}
                    ) as client:
                        deadline = time.monotonic() + 320
                        spawned = workshop_hit = test_admin = field_creature_cleared = False
                        combat_guard_buffer = False
                        combat_guard_paused = False
                        guard_finished = False
                        dungeon_wave = 0
                        bag_filled = bag_partial = bag_cleared = False
                        death_fixture = False
                        wave_types = ("zombie", "zombie", "skeleton", "wither_skeleton",
                                      "husk", "cave_spider", "stray", "ravager",
                                      "zombified_piglin", "wither_skeleton", "blaze", "blaze")
                        try:
                            while client.poll() is None and time.monotonic() < deadline:
                                recent = transcript.read_text(encoding="utf-8", errors="replace")
                                if not test_admin and "JspPlaytest joined the game" in recent:
                                    process.stdin.write("op JspPlaytest\n")
                                    process.stdin.flush()
                                    test_admin = True
                                if not field_creature_cleared and "FIELD_CREATURE_CLEANUP" in recent:
                                    process.stdin.write(
                                        "execute at JspPlaytest run kill @e[type=minecraft:husk,distance=..10,sort=nearest,limit=1]\n"
                                    )
                                    process.stdin.flush()
                                    field_creature_cleared = True
                                fill = re.search(r"INBOX_FILL_SLOTS=(\d+)", recent)
                                if fill and not bag_filled:
                                    slots = int(fill.group(1))
                                    assert 0 < slots <= 36
                                    # Keep the stationary client alive through a complete telegraph.
                                    process.stdin.write("effect give JspPlaytest minecraft:resistance 60 4 true\n")
                                    process.stdin.write(f"give JspPlaytest minecraft:wooden_hoe {slots}\n")
                                    process.stdin.flush()
                                    bag_filled = True
                                if bag_filled and not bag_partial and "INBOX_ONE_SLOT" in recent:
                                    process.stdin.write("clear JspPlaytest minecraft:wooden_hoe 1\n")
                                    process.stdin.flush()
                                    bag_partial = True
                                if bag_filled and not bag_cleared and "INBOX_CLEAR_FILLER" in recent:
                                    process.stdin.write("clear JspPlaytest minecraft:wooden_hoe\n")
                                    process.stdin.flush()
                                    bag_cleared = True
                                if dungeon_wave < len(wave_types) and f"DUNGEON_FIXTURE_WAVE_{dungeon_wave + 1}" in recent:
                                    # Accelerate this run with attributed damage. Native mobs and rewards stay in use.
                                    kind = wave_types[dungeon_wave]
                                    if dungeon_wave in (4, 8):
                                        process.stdin.write("effect give JspPlaytest minecraft:resistance 35 4 true\n")
                                    process.stdin.write(
                                        f"execute at JspPlaytest as @e[type=minecraft:{kind},distance=..14] "
                                        "run damage @s 1000 minecraft:player_attack by JspPlaytest\n"
                                    )
                                    process.stdin.flush()
                                    dungeon_wave += 1
                                if not death_fixture and "DUNGEON_DEATH_FIXTURE_READY" in recent:
                                    process.stdin.write("kill JspPlaytest\n")
                                    process.stdin.flush()
                                    death_fixture = True
                                if not workshop_hit and "WORKSHOP_COMBAT_READY" in recent:
                                    process.stdin.write(
                                        'effect clear JspPlaytest minecraft:resistance\n'
                                        'execute at JspPlaytest run summon minecraft:husk ~2 ~ ~ {NoAI:1b,Silent:1b,Tags:["jsp_workshop_test"]}\n'
                                        'execute at JspPlaytest run damage JspPlaytest 2 minecraft:mob_attack by @e[tag=jsp_workshop_test,limit=1,sort=nearest]\n'
                                        'execute at JspPlaytest run kill @e[tag=jsp_workshop_test,distance=..5]\n'
                                        'say WORKSHOP_HIT_SENT\n'
                                    )
                                    process.stdin.flush()
                                    workshop_hit = True
                                if not combat_guard_buffer and "Combat build guard verified skill reset and class change rejection" in recent:
                                    # Keep the protocol client alive while the UI test waits out the
                                    # combat lock; this does not change the plugin's combat state.
                                    process.stdin.write(
                                        "effect give JspPlaytest minecraft:regeneration 12 4 true\n"
                                        "kill @e[type=!minecraft:player,distance=..12]\n"
                                    )
                                    process.stdin.flush()
                                    combat_guard_buffer = True
                                if not guard_finished and not combat_guard_paused and "COMBAT_GUARD_CLEANUP" in recent:
                                    # Pause the isolated smoke world while the client waits
                                    # out the authoritative combat lock; restore it immediately
                                    # after the protected action succeeds.
                                    process.stdin.write(
                                        "difficulty peaceful\n"
                                        "kill @e[type=!minecraft:player,distance=..12]\n"
                                        "effect give JspPlaytest minecraft:regeneration 12 4 true\n"
                                    )
                                    process.stdin.flush()
                                    combat_guard_paused = True
                                if combat_guard_paused and "COMBAT_GUARD_READY" in recent:
                                    process.stdin.write("difficulty normal\n")
                                    process.stdin.flush()
                                    combat_guard_paused = False
                                    guard_finished = True
                                if not spawned and "FIRST_HUNT_FIXTURE_READY" in recent:
                                    # Stationary one-hit fixtures use the normal tagged-mob reward path.
                                    process.stdin.write("effect give JspPlaytest minecraft:resistance 60 4 true\n")
                                    for x, z in ((1, 0), (-1, 0), (0, 1), (0, -1), (1, 1)):
                                        nbt = '{NoAI:1b,Health:1.0f,BukkitValues:{"jsp-rpg:test_mob":1b}}'
                                        process.stdin.write(f"execute at JspPlaytest run summon minecraft:husk ~{x} ~ ~{z} {nbt}\n")
                                    process.stdin.flush()
                                    spawned = True
                                time.sleep(.2)
                            if client.poll() is None:
                                raise subprocess.TimeoutExpired(client.args, 320)
                            if client.returncode:
                                raise subprocess.CalledProcessError(client.returncode, client.args)
                        finally:
                            if client.poll() is None:
                                client.kill()
                                client.wait()
                            print(transcript.read_text(encoding="utf-8"))
                except (subprocess.SubprocessError, OSError) as error:
                    missing.append(f"first-play protocol test ({error})")
            if process.poll() is None and process.stdin:
                process.stdin.write("stop\n")
                process.stdin.flush()
                try:
                    process.wait(timeout=45)
                except subprocess.TimeoutExpired:
                    process.terminate()
                    process.wait(timeout=10)
            text = log_path.read_text(encoding="utf-8", errors="replace")
            if missing or process.returncode not in (0, None):
                print(text[-16000:])
                detail = ", ".join(missing) if missing else f"Paper exited with status {process.returncode}"
                raise SystemExit("Paper smoke check failed: " + detail)
            if os.environ.get("GITHUB_ACTIONS") == "true":
                expected = server_dir / "restart-expected.json"
                if not expected.is_file():
                    raise SystemExit("Full restart fixture missing")
                restart_log = server_dir / "paper-restart.log"
                with restart_log.open("w", encoding="utf-8") as output:
                    restarted = subprocess.Popen(
                        ["java", "-Xms512M", "-Xmx2G", "-jar", str(server_dir / "paper.jar"), "--nogui"],
                        cwd=server_dir, stdin=subprocess.PIPE, stdout=output,
                        stderr=subprocess.STDOUT, text=True,
                    )
                    try:
                        deadline = time.monotonic() + 180
                        while time.monotonic() < deadline:
                            if restarted.poll() is not None:
                                raise RuntimeError("Second Paper process exited")
                            if "Done (" in restart_log.read_text(encoding="utf-8", errors="replace"):
                                break
                            time.sleep(1)
                        else:
                            raise RuntimeError("Second Paper startup timed out")
                        subprocess.run(["node", str(ROOT / "tools" / "restart_check.cjs"), str(expected)],
                                       cwd=ROOT, check=True, timeout=45)
                    except Exception:
                        print(restart_log.read_text(encoding="utf-8", errors="replace")[-16000:])
                        raise
                    finally:
                        if restarted.poll() is None:
                            restarted.stdin.write("stop\n")
                            restarted.stdin.flush()
                            try:
                                restarted.wait(timeout=45)
                            except subprocess.TimeoutExpired:
                                restarted.kill()
                                restarted.wait()
                    if restarted.returncode != 0:
                        raise SystemExit(f"Second Paper process exited {restarted.returncode}")
            for line in text.splitlines():
                if "Frontier lodge readback:" in line or "Frontier keepers verified:" in line: print(line)
            print("Paper startup, plugin, dungeon world/chamber generation, HTTP resource pack delivery, 48 weapon bindings, town import, and player-data backup verified.")


if __name__ == "__main__":
    main()
