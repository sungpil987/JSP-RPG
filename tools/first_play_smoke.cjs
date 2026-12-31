// Drive the first-play menus against the isolated Paper server in CI.
const assert = require('node:assert/strict');
const { setTimeout: delay } = require('node:timers/promises');
const { createBot } = require('mineflayer');

const bot = createBot({
    host: '127.0.0.1',
    port: 25575,
    username: 'JspPlaytest',
    auth: 'offline',
    version: '1.20.1'
});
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

async function click(slot, label) {
    const previous = bot.currentWindow;
    assert(previous?.slots[slot], 'Missing menu item at ' + slot);
    // The server closes this window or replaces it. Some protocol versions
    // reject the click promise when the old window closes before its ACK.
    bot.clickWindow(slot, 0, 0).catch(error => console.log('Click response:', error.message));
    await until(label, () => bot.currentWindow && bot.currentWindow !== previous);
}

async function trigger(slot) {
    assert(bot.currentWindow?.slots[slot], 'Missing menu item at ' + slot);
    bot.clickWindow(slot, 0, 0).catch(error => console.log('Click response:', error.message));
}

async function openMain() {
    const compass = await until('menu compass', () => bot.inventory.items().find(item => item.name === 'compass'));
    if (bot.heldItem?.name !== 'compass') await bot.equip(compass, 'hand');
    bot.activateItem();
    await until('main menu', () => bot.currentWindow?.slots[27]?.name === 'paper');
}

async function run() {
    await until('starter weapon', () => bot.entity && bot.inventory.items().some(item => item.name === 'iron_sword'));
    await openMain();
    await click(27, 'first adventure');
    assert.equal(bot.currentWindow.slots[11]?.name, 'paper');
    await click(11, 'guild')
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
    console.log("Dungeon origin", origin);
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
    // Keep the protocol client stationary during knockback. Paper still resolves range and damage.
    bot.physicsEnabled = false;
    const sword = bot.inventory.items().find(item => item.name === 'iron_sword');
    assert(sword, 'Missing starter sword');
    await bot.equip(sword, 'hand');
    await until('dungeon mob damages the player', () => bot.health < 20 && incoming);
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
    console.log('Dungeon return', bot.entity.position, bot.game.gameMode);
    console.log('First-play protocol smoke passed: login, starter weapon, guild acceptance, forest travel, workshop, normal dungeon, starter sword, two-way damage displays and return');
}

run().catch(error => {
    console.error(error);
    process.exitCode = 1;
}).finally(() => bot.quit());
