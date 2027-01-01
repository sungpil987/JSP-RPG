// Drive the first-play menus against the isolated Paper server in CI.
const assert = require('node:assert/strict');
const fs = require('node:fs');
const { setTimeout: delay } = require('node:timers/promises');
const { createBot } = require('mineflayer');

const options = {
    host: '127.0.0.1',
    port: 25575,
    username: 'JspPlaytest',
    auth: 'offline',
    version: '1.20.1'
};
const bot = createBot(options);
bot.on('kicked', reason => console.error('Disconnected:', reason));
bot.on('error', error => console.error(error));
bot.on('messagestr', message => console.log('Server:', message));

async function until(label, predicate) {
    for (let i = 0; i < 160; i++) {
        const result = predicate();
        if (result) return result;
        await delay(100);
    }
    throw new Error('Timed out waiting for ' + label);
}

async function click(slot, label, client = bot, button = 0) {
    const previous = client.currentWindow;
    assert(previous?.slots[slot], 'Missing menu item at ' + slot);
    // The server closes this window or replaces it. Some protocol versions
    // reject the click promise when the old window closes before its ACK.
    client.clickWindow(slot, button, 0).catch(error => console.log('Click response:', error.message));
    // Open Window and Window Items arrive separately, sometimes across ticks.
    await until(label, () => {
        const next = client.currentWindow;
        return next && next !== previous && next.slots.slice(0, next.inventoryStart).some(Boolean);
    });
}

async function trigger(slot, client = bot) {
    assert(client.currentWindow?.slots[slot], 'Missing menu item at ' + slot);
    client.clickWindow(slot, 0, 0).catch(error => console.log('Click response:', error.message));
}

async function openMain(client = bot) {
    const compass = await until('menu compass', () => client.inventory.items().find(item => item.name === 'compass'));
    if (client.heldItem?.name !== 'compass') await client.equip(compass, 'hand');
    client.activateItem();
    await until('main menu', () => client.currentWindow?.slots[27]?.name === 'paper');
}

async function run() {
    await until('starter weapon', () => bot.entity && bot.inventory.items().some(item => item.name === 'iron_sword'));
    const ammoFrames = [];
    bot._client.on('custom_payload', packet => {
        if (packet.channel !== 'jsp:rpg_ui') return;
        const bytes = packet.data;
        if (bytes.length < 2 || bytes[0] !== bytes.length - 1) return;
        const line = bytes.subarray(1).toString('utf8');
        if (line.startsWith('AMMO|')) ammoFrames.push(line);
    });
    bot._client.write('custom_payload', {channel:'minecraft:register', data:Buffer.from('jsp:rpg_ui')});
    await openMain();
    await click(13, 'class selection');
    await click(14, 'choose archer');
    await click(14, 'repeat archer selection');
    bot.closeWindow(bot.currentWindow);
    const bow = await until('starter bow', () => bot.inventory.items().find(item => item.name === 'bow'));
    const arrows = await until('starter arrows', () => bot.inventory.items().find(item => item.name === 'arrow'));
    const ammo = () => bot.inventory.slots.slice(9,46).reduce((sum,item) => sum + (item?.name === 'arrow' ? item.count : 0),0);
    assert.equal(ammo(),16,'Archer supplies must be granted once');
    await until('archer ammo packet', () => ammoFrames.at(-1) === 'AMMO|16');
    await bot.equip(bow,'hand');
    await bot.equip(arrows,'off-hand');
    await until('offhand arrows', () => bot.inventory.slots[45]?.name === 'arrow');
    await bot.look(0,1.1,true);
    let fired = false;
    let ammoHud = false;
    bot.on('entitySpawn', entity => { if(entity.name === 'arrow') fired = true; });
    bot.on('actionBar', message => { if(String(message).includes('화살 15개 남음')) ammoHud = true; });
    bot._client.on('action_bar', packet => { if(String(packet.text ?? '').includes('화살 15개 남음')) ammoHud = true; });
    bot.activateItem();
    await delay(1350);
    bot.deactivateItem();
    await until('native arrow launch and ammo cost', () => fired && ammo() === 15);
    await until('ammo action-bar feedback', () => ammoHud);
    await until('post-shot ammo packet', () => ammoFrames.at(-1) === 'AMMO|15');
    await bot.unequip('off-hand');
    await openMain();
    await click(13, 'classes after bow shot');
    await click(10, 'return to warrior');
    bot.closeWindow(bot.currentWindow);
    await until('warrior hides ammunition', () => ammoFrames.at(-1) === 'AMMO|-1');
    console.log('Paper ammo packets verified', ammoFrames);
    console.log('Bow verified single supply, offhand draw, arrow spawn and one arrow spent');
    await openMain();
    await click(27, 'first adventure');
    assert.equal(bot.currentWindow.slots[11]?.name, 'paper');
    await click(11, 'guild')
    const supply = () => {
        const offer = bot.currentWindow.slots[24];
        assert.equal(offer?.name, 'arrow');
        const lore = JSON.stringify(offer.nbt);
        assert(lore.includes('보유 화살 '+ammo()+'개'), 'Supply count differs from inventory');
        const gold = Number(lore.match(/잔액 (\d+) 골드/)[1]);
        return { gold, count: ammo() };
    };
    const locked = supply();
    await click(24, 'locked guild supplies');
    assert.deepEqual(supply(), locked, 'Locked offer must not charge or grant arrows');
    let accepted = false;
    bot.on('messagestr', message => { if (message.includes('첫 번째 사냥 의뢰 수락')) accepted = true; });
    await click(22, 'updated guild')
    await until('hunt acceptance', () => accepted);
    await click(36, 'return to main menu');
    await click(27, 'first adventure again');
    let discoveredWoods = false;
    bot.on('messagestr', message => {
        if (message.includes('새 지역 발견: 안개 숲')) discoveredWoods = true;
    });
    await trigger(13);
    await until('travel to the Mist Woods', () => discoveredWoods && !bot.currentWindow);
    await openMain();
    await click(27, 'first adventure in the hunting region');
    await click(20, 'workshop');
    assert.equal(bot.currentWindow.slots[10]?.name, 'barrier');
    bot.closeWindow(bot.currentWindow);
    await openMain();
    await click(27, 'first adventure after workshop');
    await click(22, 'first dungeon menu');
    assert.equal(bot.currentWindow.slots[11]?.name, 'iron_door');
    const origin = bot.entity.position.clone();
    console.log("Dungeon origin", origin, bot.game.gameMode);
    assert.equal(bot.game.gameMode, "survival");
    let entered = false;
    let incoming = false;
    let outgoing = false;
    let floatingLoss = false;
    let floatingHit = false;
    function observeDamage(message) {
        const line = message.toString();
        incoming ||= /받은 피해\s+[0-9]/.test(line);
        outgoing ||= /준 피해\s+[0-9]/.test(line);
    }
    bot.on('actionBar', observeDamage);
    bot._client.on('action_bar', packet => observeDamage(packet.text ?? ''));
    bot._client.on('system_chat', packet => {
        if (packet.isActionBar) observeDamage(packet.content);
    });
    bot._client.on('entity_metadata', packet => {
        if (bot.entities[packet.entityId]?.name !== 'text_display') return;
        for (const entry of packet.metadata) {
            if (typeof entry.value !== 'string') continue;
            const value = entry.value;
            if (/-[0-9]+[.][0-9]/.test(value)) floatingLoss = true;
            else if (/[0-9]+[.][0-9]/.test(value)) floatingHit = true;
        }
    });
    bot.on('messagestr', message => { if (message.includes('웨이브의 모든 적')) entered = true; });
    await trigger(11);
    await until('normal dungeon entry', () => entered && bot.game.gameMode === 'adventure');
    let dungeonGearBlocked = false;
    const observeDungeonGear = message => { if (message.includes('던전 진행 중에는 장비를 변경할 수 없습니다')) dungeonGearBlocked = true; };
    bot.on('messagestr', observeDungeonGear);
    bot.chat('/rpg gear');
    await until('gear edit blocked during dungeon', () => dungeonGearBlocked);
    bot.off('messagestr', observeDungeonGear);
    console.log('Dungeon equipment guard verified');
    // Keep the protocol client stationary during knockback. Paper still resolves range and damage.
    bot.physicsEnabled = false;
    const sword = bot.inventory.items().find(item => item.name === 'iron_sword');
    assert(sword, 'Missing starter sword');
    await bot.equip(sword, 'hand');
    await until('dungeon mob damages the player', () => bot.health < 20 && incoming);
    // Keep the protocol fixture alive after proving incoming damage; this only
    // protects the CI bot and does not change the server's combat rules.
    bot.chat('/effect give @s resistance 10 4 true');
    await delay(250);
    for (let attempt = 0; attempt < 8 && !outgoing; attempt++) {
        const enemy = bot.nearestEntity(entity => entity.name === 'zombie'
            && entity.position.distanceTo(bot.entity.position) < 3);
        if (enemy) {
            console.log("Counterattack", enemy.id, bot.heldItem?.name, enemy.position.distanceTo(bot.entity.position));
            bot.attack(enemy);
        }
        await delay(350);
    }
    console.log('Combat signals', { incoming, outgoing, floatingHit, floatingLoss });
    assert(outgoing, 'Starter sword should deal damage');
    await until('both floating damage numbers', () => floatingHit && floatingLoss);
    await openMain();
    await click(26, 'active dungeon');
    let returned = false;
    bot.on('messagestr', message => {
        if (message.includes('입장 전 위치로 복귀했습니다')) returned = true;
    });
    await trigger(15);
    await until('confirmed return to original location and game mode', () => returned);
    await until('survival after voluntary return', () => bot.game.gameMode === 'survival');
    console.log('Dungeon return', bot.entity.position, bot.game.gameMode);
    console.log('FIRST_HUNT_FIXTURE_READY');
    let progress = 0;
    let claims = 0;
    let enhanced = false;
    bot.on('messagestr', message => {
        const match = message.match(/첫 사냥\] ([1-4])\/5/);
        if (match) progress = Number(match[1]);
        if (message.includes('의뢰 보상 수령!')) claims++;
        if (message.includes('강화 성공! +1')) {
            const stats = message.match(/공격력 (\d+) → (\d+)/);
            assert(stats, 'Missing enhancement attack comparison');
            assert.equal(Number(stats[2]) - Number(stats[1]), 2);
            enhanced = true;
        }
    });
    const nearbyHusks = () => Object.values(bot.entities).filter(entity => entity.name === 'husk'
        && entity.position.distanceTo(bot.entity.position) < 3).length;
    await until('all five first hunt fixture mobs', () => nearbyHusks() === 5);
    await bot.equip(bot.inventory.items().find(item => item.name === 'iron_sword'), 'hand');
    let slamCount = 0;
    bot.on('messagestr', message => {
        const result = message.match(/지면 강타! (\d+)마리 적중/);
        if (result) slamCount = Number(result[1]);
    });
    bot.setControlState('sneak', true);
    await delay(250);
    bot.activateItem();
    await delay(150);
    bot.setControlState('sneak', false);
    await until('confirmed ground slam count', () => slamCount >= 5 && nearbyHusks() === 0 && progress === 4);
    console.log('Ground slam verified five fixture kills and confirmed hit report', slamCount);
    for (let i = 0; i < 60; i++) {
        const enemy = bot.nearestEntity(entity => entity.name === 'husk'
            && entity.position.distanceTo(bot.entity.position) < 3);
        if (enemy) bot.attack(enemy);
        await delay(180);
        if (!bot.nearestEntity(entity => entity.name === 'husk'
                && entity.position.distanceTo(bot.entity.position) < 3) && progress===4) break;
    }
    assert.equal(progress, 4, 'Quest should count four interim kills');
    await openMain();
    await click(20, 'guild reward menu');
    await click(22, 'claim first hunt reward');
    await until('first hunt reward', () => claims===1);
    const reward = await until('guild weapon', () => bot.inventory.items().find(
        item => item.name==='iron_sword' && JSON.stringify(item.nbt).includes('길드 수습 무기')));
    await click(22, 'click claimed reward again');
    assert.equal(claims, 1, 'Guild reward must be claimed only once');
    const beforeBundle = supply();
    await click(24, 'buy a guild arrow bundle');
    await until('arrow inventory sync', () => ammo() === beforeBundle.count + 16);
    assert.deepEqual(supply(), {gold: beforeBundle.gold - 15, count: beforeBundle.count + 16});
    console.log('Supply verified locked offer, 16 arrows and 15 gold debit');
    await click(36, 'main menu after reward');
    await click(29, 'workshop with compass');
    assert.equal(bot.currentWindow.slots[10]?.name, 'barrier');
    const wallet = () => JSON.stringify(bot.currentWindow.slots[16].nbt);
    const beforeSelection = wallet();
    await click(1, 'workshop bag');
    await click(49, 'cancel workshop selection');
    assert.equal(wallet(), beforeSelection);
    assert.equal(bot.heldItem?.name, 'compass');
    await click(1, 'reopen workshop bag');
    const pick = bot.currentWindow.slots.slice(0,45).findIndex(item =>
        item?.name === reward.name && JSON.stringify(item.nbt).includes('길드 수습 무기'));
    assert(pick >= 9);
    assert(JSON.stringify(bot.currentWindow.slots[pick].nbt).includes('30 G · 결정 2개'));
    const protectedItem = item => JSON.stringify(item?.nbt ?? {}).includes('잠금 · 드롭');
    // The preceding combat keeps equipment mutations locked briefly; wait for the explicit server window.
    await delay(5200);
    await click(pick, 'protect sword in workshop bag', bot, 1);
    assert(protectedItem(bot.currentWindow.slots[pick]));
    assert.equal(bot.heldItem?.name, 'compass');
    await click(pick, 'select reward sword');
    assert.equal(wallet(), beforeSelection);
    assert.equal(bot.currentWindow.slots[10]?.name, 'anvil');
    assert(JSON.stringify(bot.currentWindow.slots[4].nbt).includes('길드 수습 무기'));
    assert(!JSON.stringify(bot.currentWindow.slots[4].nbt).includes('아이템과 교환'));
    console.log('Workshop bag verified cancellation, free selection and clean weapon metadata');
    assert.equal(bot.currentWindow.slots[7].name, 'tripwire_hook');
    await click(7, 'unprotect sword');
    assert(!protectedItem(bot.currentWindow.slots[4]));
    // Damage arrives with an unlocked, affordable weapon already quoted.
    const quotedSword = JSON.stringify(bot.currentWindow.slots[4].nbt);
    let hitSent = false;
    const waits = [];
    function observeCombat(message) {
        if (message.includes('WORKSHOP_HIT_SENT')) hitSent = true;
        const match = message.match(/장비 변경까지 ([1-5])초 남음/);
        if (match) waits.push(Number(match[1]));
    }
    bot.on('messagestr', observeCombat);
    console.log('WORKSHOP_COMBAT_READY');
    await until('combat fixture sent', () => hitSent);
    for (const [slot,mode] of [[10,0],[15,1],[14,1],[7,0]]) {
        const expected = waits.length + 1;
        bot.clickWindow(slot,0,mode).catch(error => console.log('Combat click:',error.message));
        await until('combat rejection '+slot, () => waits.length === expected);
    }
    bot.off('messagestr', observeCombat);
    // The skill tree remains readable during combat, but every build mutation must
    // use the same server-side combat lock as the workshop.
    let buildRejects = 0;
    const observeBuild = message => {
        if (message.includes('스킬 빌드 변경까지')) buildRejects++;
    };
    bot.on('messagestr', observeBuild);
    bot.chat('/rpg talents');
    await until('skill tree during combat', () => bot.currentWindow?.slots[10]?.name === 'paper');
    const skillHeader = JSON.stringify(bot.currentWindow.slots[4]?.nbt ?? {});
    assert(skillHeader.includes('전투 중 · 변경까지'), 'Skill tree must show live combat lock status');
    console.log('Skill tree combat status visible', skillHeader.includes('전투 중 · 변경까지'));
    bot.clickWindow(31, 0, 1).catch(error => console.log('Skill reset click:', error.message));
    await until('skill reset blocked during combat', () => buildRejects >= 1);
    bot.chat('/rpg class mage');
    await until('class change blocked during combat', () => buildRejects >= 2);
    bot.off('messagestr', observeBuild);
    console.log('Combat build guard verified skill reset and class change rejection', buildRejects);
    bot.closeWindow(bot.currentWindow);
    bot.chat('/rpg gear');
    await until('workshop reopened after skill guard', () => bot.currentWindow?.slots[1]);
    await click(1, 'read bag during combat');
    await click(49, 'refresh quote during combat');
    assert.equal(wallet(),beforeSelection);
    assert.equal(JSON.stringify(bot.currentWindow.slots[4].nbt),quotedSword);
    console.log('Combat workshop verified denied enhance, sale, salvage and lock with unchanged sword and wallet', waits);
    // The server lock is five seconds, but protocol packets can arrive a
    // tick after the rejection message. Use a fixed margin so the test does
    // not race the authoritative server timer.
    console.log('COMBAT_GUARD_CLEANUP');
    await delay(8000);
    await click(7, 'protect again');
    console.log('COMBAT_GUARD_READY');
    assert(protectedItem(bot.currentWindow.slots[4]));
    const blocked = new Set();
    function observeLock(message) {
        if (message.includes('잠금 장비는 판매')) blocked.add('sell');
        if (message.includes('잠금 장비는 재련하거나 분해')) blocked.add('salvage');
    }
    bot.on('messagestr', observeLock);
    for (const [slot, action] of [[15,'sell'],[14,'salvage']]) {
        bot.clickWindow(slot,0,1).catch(error => console.log('Shift click:',error.message));
        await until('blocked '+action, () => blocked.has(action));
    }
    bot.off('messagestr', observeLock);
    assert.equal(wallet(),beforeSelection);
    console.log('Workshop protection verified bag toggle, hand unlock/relock, denied sale and salvage');
    await trigger(10);
    await until('enhanced guild weapon', () => enhanced);
    console.log('First hunt verified five fixture kills, one reward claim and first enhancement');
    bot.closeWindow(bot.currentWindow);
    const fieldHealthBefore=bot.health;
    let fieldIncoming=false,fieldOutgoing=false;
    const observeFieldDamage=message=>{
        const line=message?.toString?.()??String(message??'');
        if(/받은 피해\s+[0-9]/.test(line))fieldIncoming=true;
        if(/준 피해\s+[0-9]/.test(line))fieldOutgoing=true;
    };
    bot.on('messagestr',observeFieldDamage);
    bot.on('actionBar',observeFieldDamage);
    bot._client.on('action_bar',packet=>observeFieldDamage(packet.text??''));
    bot._client.on('system_chat',packet=>{if(packet.isActionBar)observeFieldDamage(packet.content);});
    bot.chat('/rpg beast sprout');
    const fieldCreature=await until('custom field creature',()=>bot.nearestEntity(entity=>
        entity.name==='husk'&&entity.position.distanceTo(bot.entity.position)<18));
    for(let attempt=0;attempt<12&&!fieldOutgoing;attempt++){
        const current=bot.entities[fieldCreature.id];
        if(current&&current.position.distanceTo(bot.entity.position)<4.1)bot.attack(current);
        await delay(350);
    }
    await until('custom field creature damage to player',()=>bot.health<fieldHealthBefore&&fieldIncoming);
    await until('player damage to custom field creature',()=>fieldOutgoing);
    bot.off('messagestr',observeFieldDamage);
    bot.off('actionBar',observeFieldDamage);
    console.log('Field creature verified two-way damage with live custom mob combat');
    console.log('FIELD_CREATURE_CLEANUP');
    await until('field fixture removed',()=>!bot.entities[fieldCreature.id]);
    await delay(5500);
    bot.chat('/rpg sockettest');
    const socketTestGear = await until('socket test gear', () => bot.inventory.items().find(item =>
        JSON.stringify(item.nbt ?? {}).includes('Paper 소켓 검증 장비')));
    await bot.equip(socketTestGear,'hand');
    bot.chat('/rpg gear');
    await until('socket gear workshop', () => JSON.stringify(bot.currentWindow?.slots[21]?.nbt ?? {}).includes('보석 소켓'));
    await click(21,'open socket workbench');
    assert.equal(bot.currentWindow?.slots[10]?.name,'redstone');
    assert.equal(bot.currentWindow?.slots[12]?.name,'emerald');
    trigger(10);
    await until('attack gem preview', () => JSON.stringify(bot.currentWindow?.slots[22]?.nbt ?? {}).includes('미리보기'));
    const attackPreview=JSON.stringify(bot.currentWindow.slots[22].nbt);
    assert(attackPreview.includes('40 G')&&attackPreview.includes('결정 2개')&&attackPreview.includes('공격력')&&attackPreview.includes('가방 공간 사용 없음'));
    const attackMenu=bot.currentWindow;
    bot.clickWindow(22,0,1).catch(error=>console.log('Socket apply:',error.message));
    await until('first socket installed',()=>bot.currentWindow&&bot.currentWindow!==attackMenu
        &&JSON.stringify(bot.currentWindow.slots[4]?.nbt??{}).includes('홍염 공격 보석'));
    assert(JSON.stringify(bot.currentWindow.slots[4].nbt).includes('홍염 공격 보석'));
    assert(JSON.stringify(bot.currentWindow.slots[21]?.nbt??{}).includes('1/2'));
    await click(21,'reopen two-socket preview');
    trigger(12);
    await until('defense gem preview',()=>JSON.stringify(bot.currentWindow?.slots[22]?.nbt??{}).includes('미리보기'));
    const defensePreview=JSON.stringify(bot.currentWindow.slots[22].nbt);
    assert(defensePreview.includes('50 G')&&defensePreview.includes('결정 2개')&&defensePreview.includes('방어력'));
    const defenseMenu=bot.currentWindow;
    bot.clickWindow(22,0,1).catch(error=>console.log('Socket apply:',error.message));
    await until('second socket installed',()=>bot.currentWindow&&bot.currentWindow!==defenseMenu
        &&JSON.stringify(bot.currentWindow.slots[4]?.nbt??{}).includes('비취 방어 보석'));
    const socketed=JSON.stringify(bot.currentWindow.slots[4].nbt);
    assert(socketed.includes('홍염 공격 보석')&&socketed.includes('비취 방어 보석')&&socketed.includes('2/2'));
    await click(21,'verify full socket menu');
    assert.equal(bot.currentWindow?.slots[22]?.name,'barrier');
    console.log('Socket GUI verified two previews, exact costs, mixed stat bonuses, and full-socket refusal');
    bot.closeWindow(bot.currentWindow);
    bot.chat('/rpg gear');
    await until('socket protection workshop',()=>bot.currentWindow?.slots[15]?.name==='gold_nugget'
        &&JSON.stringify(bot.currentWindow.slots[4]?.nbt??{}).includes('Paper 소켓 검증 장비'));
    const socketedItemBeforeCleanup=JSON.stringify(bot.currentWindow.slots[4].nbt);
    const socketWalletBeforeCleanup=JSON.stringify(bot.currentWindow.slots[16].nbt);
    const socketProtection=new Set();
    const observeSocketProtection=message=>{
        if(message.includes('보석이 장착된 장비는 판매할 수 없습니다'))socketProtection.add('sale');
        if(message.includes('보석이 장착된 장비는 분해할 수 없습니다'))socketProtection.add('salvage');
    };
    bot.on('messagestr',observeSocketProtection);
    for(const [slot,action] of [[15,'sale'],[14,'salvage']]){
        bot.clickWindow(slot,0,1).catch(error=>console.log('Socket protection click:',error.message));
        await until('socketed gear '+action+' protection',()=>socketProtection.has(action));
        assert.equal(JSON.stringify(bot.currentWindow?.slots[4]?.nbt??{}),socketedItemBeforeCleanup);
        assert.equal(JSON.stringify(bot.currentWindow?.slots[16]?.nbt??{}),socketWalletBeforeCleanup);
    }
    bot.off('messagestr',observeSocketProtection);
    console.log('Socketed gear sale and salvage denied with item and wallet unchanged');
    bot.closeWindow(bot.currentWindow);
    bot.chat('/rpg gear');
    await until('gear workshop for bulk protection',()=>bot.currentWindow?.slots[15]?.name==='gold_nugget');
    await click(23,'open bulk cleanup');
    await until('bulk gear cleanup',()=>bot.currentWindow?.title?.includes('장비 일괄 정리'));
    assert(JSON.stringify(bot.currentWindow?.slots[4]?.nbt??{}).includes('정리 대상 0개'));
    const bulkSocketGearBefore=JSON.stringify(bot.inventory.items().find(item=>JSON.stringify(item.nbt??{}).includes('Paper 소켓 검증 장비'))?.nbt??{});
    const bulkWalletBefore=JSON.stringify(bot.currentWindow?.slots[6]?.nbt??{});
    for(const [slot,action] of [[48,'bulk sale'],[50,'bulk salvage']]){
        bot.clickWindow(slot,0,1).catch(error=>console.log('Bulk socket protection click:',error.message));
        await delay(200);
        assert.equal(JSON.stringify(bot.inventory.items().find(item=>JSON.stringify(item.nbt??{}).includes('Paper 소켓 검증 장비'))?.nbt??{}),bulkSocketGearBefore);
        assert.equal(JSON.stringify(bot.currentWindow?.slots[6]?.nbt??{}),bulkWalletBefore);
        console.log('Socketed gear preserved through '+action+' with zero eligible targets');
    }
    bot.closeWindow(bot.currentWindow);
    await openMain();
    const loreAt = (client, slot) => JSON.stringify(client.currentWindow?.slots[slot]?.nbt ?? {});
    await click(18, 'open hunt journal');
    await click(14, 'track grove bronze', bot, 1);
    assert(loreAt(bot,39).includes('숲의 포자병'));
    await click(41, 'cycle incomplete species');
    assert(loreAt(bot,39).includes('이끼 사냥꾼'));
    await click(39, 'select tracked dungeon');
    assert(loreAt(bot,2).includes('가시뿌리'));
    await click(22, 'switch to ember');
    await click(22, 'return to crypt');
    bot.closeWindow(bot.currentWindow);
    await openMain();
    await click(24, 'story journal');
    assert(loreAt(bot, 4).includes('/11 챕터 완료'));
    assert(loreAt(bot, 39).includes('새벽의 세 번의 종'));
    assert(loreAt(bot, 39).includes('잠김'));
    assert(loreAt(bot, 18).includes('반복 의뢰'));
    await click(16, 'weekly quests');
    await click(19, 'three different themes');
    await click(31, 'accept weekly');
    await click(45, 'back to weekly');
    await click(12, 'side stories');
    assert(loreAt(bot, 33).includes('잠김'));
    await click(31, 'undelivered letter');
    assert(loreAt(bot, 4).includes('배달되지 않은 편지'));
    await click(31, 'accept letter');
    assert(loreAt(bot, 20).includes('0/1'));
    await click(41, 'normal dungeon for full clear');
    entered = false;
    returned = false;
    const guaranteeText = client => JSON.stringify(client.currentWindow?.slots[4]?.nbt ?? {})
        .match(/전설 이상 확정까지 최대 [0-9]+회/)?.[0];
    assert.equal(guaranteeText(bot), '전설 이상 확정까지 최대 10회');
    assert(loreAt(bot, 2).includes('봉인의 십자'));
    let crossWarning = false, crossResolved = false;
    bot.on('messagestr', message => {
        if (message.includes('[보스 예고] 봉인의 십자')) crossWarning = true;
        if (crossWarning && /\[보스\] 봉인의 십자 · (피격|방어 성공|회피 성공)/.test(message)) crossResolved = true;
    });
    let nextGuarantee;
    let clears = 0;
    let rewards = 0;
    bot.on('messagestr', message => {
        if (message.includes('[던전 장비]')) {
            nextGuarantee = '전설 이상 확정까지 최대 ' + (message.includes('전설 이상 획득') ? 10 : 9) + '회';
        }
        if (message.includes('클리어 시간')) clears++;
        if (message.includes('[테마 보상]')) rewards++;
    });
    await trigger(11);
    await until('second dungeon entry', () => entered);
    const stages = ['zombie', 'zombie', 'skeleton', 'wither_skeleton'];
    let oldX;
    for (let i = 0; i < stages.length; i++) {
        await until('live mobs in chamber '+(i+1), () => {
            const position = bot.entity.position;
            return (oldX===undefined || Math.abs(position.x-oldX)>10)
                && Object.values(bot.entities).some(entity => entity.name === stages[i]
                    && entity.position.distanceTo(position) < 12);
        });
        oldX = bot.entity.position.x;
        if (i === stages.length - 1) {
            const empty = () => bot.inventory.slots.slice(9,45).filter(item => !item).length;
            console.log('INBOX_FILL_SLOTS=' + empty());
            await until('full storage before boss reward', () => empty() === 0);
            await until('crypt warning followed by impact', () => crossResolved);
            console.log('Crypt signature warning and impact verified before boss defeat');
        }
        console.log('DUNGEON_FIXTURE_WAVE_'+(i+1));
    }
    await until('clear rewards and return', () => clears===1 && rewards===1 && returned);
    const trophiesHeld = () => bot.inventory.items().filter(item =>
        JSON.stringify(item.nbt ?? {}).includes('dungeon_trophy')).reduce((n,item) => n + item.count, 0);
    assert.equal(trophiesHeld(), 0);
    await openMain();
    await click(26, 'full bag dungeon rewards');
    assert(nextGuarantee);
    assert.equal(guaranteeText(bot), nextGuarantee);
    const inboxText = () => JSON.stringify(bot.currentWindow?.slots[6]?.nbt ?? {});
    assert(inboxText().includes('지금 수령 가능 0개'), 'Expected no room for rewards');
    await click(6, 'claim with no room');
    assert(inboxText().includes('지금 수령 가능 0개'), 'Full bag lost pending items');
    bot.closeWindow(bot.currentWindow);
    console.log('INBOX_ONE_SLOT');
    await until('one free slot', () => bot.inventory.slots.slice(9,45).filter(item => !item).length === 1);
    await openMain();
    const mainInbox = () => JSON.stringify(bot.currentWindow?.slots[35]?.nbt ?? {});
    assert(mainInbox().includes('증표만 수령 1/1개'));
    await click(35, 'claim only the trophy from main', bot, 1);
    assert(!mainInbox().includes('미수령 0묶음'));
    assert(!mainInbox().includes('증표만 수령'));
    await click(26, 'dungeon after selective claim');
    const pending = inboxText();
    await click(6, 'retry trophy only without trophies', bot, 1);
    assert.equal(inboxText(), pending);
    bot.closeWindow(bot.currentWindow);
    await until('exactly one trophy before clearing filler', () => trophiesHeld() === 1);
    console.log('Selective claim verified one free slot, one trophy, untouched remainder and empty retry');
    console.log('INBOX_CLEAR_FILLER');
    await until('free storage', () => !bot.inventory.items().some(item => item.name === 'wooden_hoe'));
    await openMain();
    await click(26, 'reward inbox with space');
    assert(inboxText().includes('보관 0개'));
    await click(6, 'collect overflow');
    assert(inboxText().includes('미수령 0묶음'));
    await click(6, 'empty inbox again');
    bot.closeWindow(bot.currentWindow);
    await until('one recovered trophy', () => trophiesHeld() === 1);
    console.log('Inbox verified full storage, retained rewards, preview, claim and empty retry');
    await until('crypt trophy in inventory', () => bot.inventory.items().some(
        item => item.name==='amethyst_shard' && JSON.stringify(item.nbt).includes('석실의 파편')));
    console.log('Normal dungeon verified four waves, one clear, trophy and confirmed return');
    // Death must end only the run and return the real player's gear intact.
    await openMain();
    await click(26, 'dungeon before death');
    entered = false;
    const beforeDeath = bot.entity.position.clone();
    let died = false;
    let deathRecovered = false;
    bot.once('death', () => { died = true; });
    bot.on('messagestr', message => {
        if (message.includes('중단된 도전을 종료하고 입장 전 위치로 복귀했습니다')) deathRecovered = true;
    });
    await trigger(11);
    await until('death test entry', () => entered && bot.game.gameMode === 'adventure');
    console.log('DUNGEON_DEATH_FIXTURE_READY');
    await until('dungeon death and respawn', () => died && deathRecovered && bot.game.gameMode === 'survival' && bot.health > 0);
    assert(bot.entity.position.distanceTo(beforeDeath) < 3, 'Wrong death recovery position');
    await until('death preserved enhanced weapon and trophy', () => {
        const inventory = bot.inventory.items();
        return inventory.some(item => item.name === 'iron_sword' && JSON.stringify(item.nbt).includes('길드 수습 무기') && JSON.stringify(item.nbt).includes('강화 1/10'))
            && inventory.filter(item => item.name === 'amethyst_shard' && JSON.stringify(item.nbt).includes('석실의 파편')).reduce((sum,item)=>sum+item.count,0) === 1;
    });
    console.log('Dungeon death verified original location, survival mode and retained weapon/trophy');
    // Interrupt a fresh attempt so the normal quit and login handlers must restore the same player.
    await openMain();
    await click(26, 'dungeon before disconnect');
    entered = false;
    const beforeDisconnect = bot.entity.position.clone();
    await trigger(11);
    await until('interrupted dungeon entry', () => entered && bot.game.gameMode === 'adventure');
    const ended = new Promise(resolve => bot.once('end', resolve));
    bot.quit();
    await ended;
    await delay(1200);
    const reconnect = createBot({...options});
    let recovered = false;
    reconnect.on('messagestr', message => {
        console.log('Reconnect:', message);
        if (message.includes('중단된 도전을 종료하고 입장 전 위치로 복귀했습니다')) recovered = true;
    });
    reconnect._client.on('game_state_change', packet => {
        console.log('Game state', packet.reason, packet.gameMode);
    });
    try {
        await until('recovery confirmation on reconnect', () => recovered);
        await until('survival restoration', () => reconnect.game.gameMode === 'survival');
        console.log('Recovered position and mode', reconnect.entity.position, reconnect.game.gameMode);
        assert(reconnect.entity.position.distanceTo(beforeDisconnect) < 3, 'Wrong recovery position');
        const inventory = reconnect.inventory.items();
        const guildWeapons = inventory.filter(item => item.name === 'iron_sword'
            && JSON.stringify(item.nbt).includes('길드 수습 무기'));
        assert.equal(guildWeapons.length, 1);
        assert(protectedItem(guildWeapons[0]), 'Lost equipment lock on reconnect');
        console.log('Protected guild sword verified after reconnect');
        assert(JSON.stringify(guildWeapons[0].nbt).includes('강화 1/10'), 'Missing +1 enhancement');
        const trophies = inventory.filter(item => item.name === 'amethyst_shard'
            && JSON.stringify(item.nbt).includes('석실의 파편'));
        assert.equal(trophies.reduce((sum, item) => sum + item.count, 0), 1);
        console.log('Reconnect verified location, survival, one enhanced guild sword and one trophy');
        const count = key => reconnect.inventory.items()
            .filter(item => JSON.stringify(item.nbt ?? {}).includes(key))
            .reduce((sum, item) => sum + item.count, 0);
        const before = count('upgrade_shard');
        await openMain(reconnect);
        await click(26, 'dungeon menu after recovery', reconnect);
        assert.equal(guaranteeText(reconnect), nextGuarantee, 'Death or reconnect changed guarantee');
        await click(23, 'exchange desk', reconnect);
        await click(15, 'incomplete set preview', reconnect);
        assert.equal(reconnect.currentWindow.slots[13]?.name, 'barrier');
        await click(22, 'back from incomplete set', reconnect);
        await click(11, 'single trophy preview', reconnect);
        assert.equal(reconnect.currentWindow.slots[13]?.name, 'lime_dye');
        await click(22, 'cancel single exchange', reconnect);
        reconnect.closeWindow(reconnect.currentWindow);
        await delay(300);
        assert.equal(count('dungeon_trophy'), 1);
        assert.equal(count('upgrade_shard'), before);
        await openMain(reconnect);
        await click(26, 'dungeon after cancellation', reconnect);
        await click(23, 'exchange after cancellation', reconnect);
        await click(11, 'single trophy cost', reconnect);
        await click(13, 'confirm single exchange', reconnect);
        await click(11, 'spent trophy preview', reconnect);
        assert.equal(reconnect.currentWindow.slots[13]?.name, 'barrier');
        reconnect.closeWindow(reconnect.currentWindow);
        await until('one trophy for four shards', () => count('dungeon_trophy') === 0 && count('upgrade_shard') === before + 4);
        console.log('Exchange verified set shortage, cancellation, exactly four shards and blocked repeat');
        await openMain(reconnect);
        await click(24, 'journal after reconnect', reconnect);
        await click(12, 'side stories after reconnect', reconnect);
        await click(31, 'completed letter', reconnect);
        assert(loreAt(reconnect, 31).includes('보상 수령'));
        await click(31, 'claim letter reward', reconnect);
        await until('three letter shards', () => count('upgrade_shard') === before + 7);
        // A claimed quest ignores slot 31 and leaves the current window open.
        assert(loreAt(reconnect, 31).includes('완료'));
        await trigger(31, reconnect);
        await click(45, 'back to side quests', reconnect);
        assert.equal(count('upgrade_shard'), before + 7);
        assert(loreAt(reconnect, 31).includes('완료'));
        assert(loreAt(reconnect, 33).includes('수락 가능'));
        await click(16, 'weekly progress after reconnect', reconnect);
        assert(loreAt(reconnect, 19).includes('1/3'));
        reconnect.closeWindow(reconnect.currentWindow);
        console.log('Journal verified chapter gates, concurrent weekly credit, reconnect, single claim and next unlock');
        if (process.env.JSP_RESTART_CHECK_PATH) {
            await openMain(reconnect);
            await click(15, 'advancement at level ten or above', reconnect);
            assert(loreAt(reconnect, 21).includes('연속 베기'));
            assert(loreAt(reconnect, 23).includes('철벽'));
            await click(21, 'choose blade specialization', reconnect);
            assert(loreAt(reconnect, 4).includes('검성'));
            assert(loreAt(reconnect, 12).includes('연속 베기'));
            reconnect.closeWindow(reconnect.currentWindow);
            console.log('Blade specialization verified in skill tree');
            // Match the first stationary fixture during knockback from boss attacks.
            reconnect.physicsEnabled = false;
            reconnect.on("kicked", reason => console.error("Circuit disconnect:", reason));
            let huntMoved=false;
            reconnect._client.on('boss_bar',packet=>{
                if(JSON.stringify(packet.title??'').includes('서리 궁수'))huntMoved=true;
            });
            let circuitAwards = 0, chamberClears = 0;
            const warnings = new Set(), impacts = new Set();
            reconnect.on('messagestr', message => {
                for (const name of ['가시뿌리', '화염 장벽']) {
                    if (message.includes('[보스 예고] ' + name)) warnings.add(name);
                    if (warnings.has(name) && message.includes('[보스] ' + name + ' · ')) impacts.add(name);
                }
                if (message.includes('[순회 완주]') && message.includes('300 G') && message.includes('8개')) circuitAwards++;
                if (message.includes('클리어 시간')) chamberClears++;
            });
            const routes = [
                ['가시뿌리', ['husk','cave_spider','stray','ravager']],
                ['화염 장벽', ['zombified_piglin','wither_skeleton','blaze','blaze']]
            ];
            for (const [index,[name,mobs]] of routes.entries()) {
                reconnect.chat('/rpg dungeon');
                await until('circuit menu', () => reconnect.currentWindow?.slots[8]?.name === 'ender_eye');
                assert(loreAt(reconnect,8).includes('순회 '+(index+1)+'/3'));
                if (index===0) {
                    await click(13,'hard circuit',reconnect);
                    assert(loreAt(reconnect,8).includes('고난도 던전 순회 0/3'));
                    await click(13,'normal circuit',reconnect);
                }
                await click(8,'choose missing theme',reconnect);
                assert(loreAt(reconnect,2).includes(name));
                await trigger(11,reconnect);
                let lastX;
                for (const [wave,mob] of mobs.entries()) {
                    await until('circuit '+name+' '+mob, () => {
                        const pos=reconnect.entity.position;
                        return reconnect.game.gameMode==='adventure' && (lastX===undefined || Math.abs(pos.x-lastX)>10)
                            && Object.values(reconnect.entities).some(e=>e.name===mob && e.position.distanceTo(pos)<12);
                    });
                    lastX=reconnect.entity.position.x;
                    if (wave===3) await until(name+' warning and impact',()=>impacts.has(name));
                    console.log('DUNGEON_FIXTURE_WAVE_'+(5+index*4+wave));
                }
                await until('circuit return',()=>chamberClears===index+1 && reconnect.game.gameMode==='survival');
                console.log('Boss warning, impact and clear verified',name);
            }
            assert.equal(circuitAwards,1);
            console.log('Circuit verified three themes and one bonus');
            const beforeBook=count('upgrade_shard');
            await openMain(reconnect);
            await click(18,'vanilla bestiary',reconnect);
            assert(huntMoved,'Missing automatic next target in boss bar');
            assert(loreAt(reconnect,39).includes('보상 수령 가능'));
            assert(loreAt(reconnect,13).includes('봉인 수호자'));
            assert(loreAt(reconnect,22).includes('목표 미달'));
            await click(22,'locked silver medal',reconnect);
            assert.equal(count('upgrade_shard'),beforeBook);
            for (const slot of [13,14,15]) {
                assert(loreAt(reconnect,slot).includes('좌클릭하여 수령'));
                await click(slot,'claim dungeon bronze '+slot,reconnect);
                assert(loreAt(reconnect,slot).includes('수령 완료'));
            }
            await until('three bronze bonuses',()=>count('upgrade_shard')===beforeBook+9);
            await click(13,'duplicate bronze claim',reconnect);
            assert.equal(count('upgrade_shard'),beforeBook+9);
            assert(loreAt(reconnect,4).includes('메달 수령 3/21'));
            assert(loreAt(reconnect,39).includes('추적 중인 메달 없음'));
            await click(23,'pin silver for restart',reconnect,1);
            await click(41,'next silver target',reconnect);
            assert(loreAt(reconnect,39).includes('이끼 사냥꾼'));
            console.log('Hunt tracking verified route, cycling, auto advance and claim cleanup');
            console.log('Bestiary verified three bronze medals, silver gate and duplicate rejection');
            reconnect.closeWindow(reconnect.currentWindow);
            const origin = reconnect.entity.position.clone();
            const shards = count('upgrade_shard');
            await openMain(reconnect);
            await click(26, 'dungeon before full server restart', reconnect);
            assert(loreAt(reconnect,8).includes('일반 던전 순회 0/3'));
            assert(loreAt(reconnect,8).includes('누적 완주 1회'));
            await click(8,'select crypt for restart',reconnect);
            let restartedEntry = false;
            reconnect.on('messagestr', message => { if (message.includes('웨이브의 모든 적')) restartedEntry = true; });
            await trigger(11, reconnect);
            await until('restart fixture entry', () => restartedEntry && reconnect.game.gameMode === 'adventure');
            fs.writeFileSync(process.env.JSP_RESTART_CHECK_PATH, JSON.stringify({
                x:origin.x,y:origin.y,z:origin.z,shards,
                socketedGems:['홍염 공격 보석','비취 방어 보석']
            }));
            console.log('Full restart fixture prepared with original location, enhanced sword, shard count, and socketed gear');
            const disconnected = new Promise(resolve => reconnect.once('end', resolve));
            reconnect.quit();
            await disconnected;
        }
    } finally {
        reconnect.quit();
    }
    console.log('Ammo HUD verified after native bow launch');
    console.log('First-play protocol smoke passed: login, starter weapon, guild acceptance, forest travel, workshop, normal dungeon, starter sword, two-way damage displays and return');
}

run().catch(error => {
    console.error(error);
    process.exitCode = 1;
}).finally(() => bot.quit());
