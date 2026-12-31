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
    await click(20, 'workshop');
    assert.equal(bot.currentWindow.slots[10]?.name, 'barrier');
    bot.closeWindow(bot.currentWindow);
    await openMain();
    await click(27, 'first adventure after workshop');
    await click(22, 'first dungeon menu');
    assert.equal(bot.currentWindow.slots[11]?.name, 'iron_door');
    console.log('First-play protocol smoke passed: login, starter weapon, guide, guild acceptance, workshop, dungeon menu');
}

run().catch(error => {
    console.error(error);
    process.exitCode = 1;
}).finally(() => bot.quit());
