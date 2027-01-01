// Verify the same account after stopping Paper and restarting the same folder.
const assert=require('node:assert/strict');
const fs=require('node:fs');
const {setTimeout:delay}=require('node:timers/promises');
const {createBot}=require('mineflayer');
const expected=JSON.parse(fs.readFileSync(process.argv[2],'utf8'));
const bot=createBot({host:'127.0.0.1',port:25575,username:'JspPlaytest',auth:'offline',version:'1.20.1'});
let recovered=false,failed=null;
bot.on('messagestr',message=>{console.log('Restart:',message);if(message.includes('중단된 도전을 종료하고 입장 전 위치로 복귀했습니다'))recovered=true;});
bot.on('error',error=>{failed=error;});
bot.on('kicked',reason=>{failed=new Error(String(reason));});
async function until(label,predicate){
    for(let i=0;i<300;i++){if(failed)throw failed;if(predicate())return;await delay(100);}
    throw new Error('Timeout: '+label);
}
async function run(){
    await until('saved return confirmation',()=>recovered&&bot.entity&&bot.game.gameMode==='survival'&&Math.hypot(bot.entity.position.x-expected.x,bot.entity.position.y-expected.y,bot.entity.position.z-expected.z)<3);
    const inventory=()=>bot.inventory.items();
    const count=key=>inventory().filter(item=>JSON.stringify(item.nbt??{}).includes(key)).reduce((sum,item)=>sum+item.count,0);
    await until('persisted sword and shard count',()=>{
        const swords=inventory().filter(item=>item.name==='iron_sword'&&JSON.stringify(item.nbt??{}).includes('길드 수습 무기'));
        const socketed=inventory().filter(item=>JSON.stringify(item.nbt??{}).includes('Paper 소켓 검증 장비'));
        return swords.length===1&&JSON.stringify(swords[0].nbt).includes('강화 1/10')&&count('upgrade_shard')===expected.shards
            &&socketed.length===1&&(expected.socketedGems??[]).every(gem=>JSON.stringify(socketed[0].nbt).includes(gem));
    });
    const savedSocketed=inventory().filter(item=>JSON.stringify(item.nbt??{}).includes('Paper 소켓 검증 장비'));
    assert.equal(savedSocketed.length,1,'Socketed test gear must survive a full Paper restart');
    for(const gem of expected.socketedGems??[])assert(JSON.stringify(savedSocketed[0].nbt).includes(gem),`Missing persisted gem: ${gem}`);
    assert(!inventory().some(item=>JSON.stringify(item.nbt??{}).includes('dungeon_trophy')
        && JSON.stringify(item.nbt).includes('석실의 파편')), 'spent crypt trophy reappeared after restart');
    bot.chat('/rpg');
    await until('main bestiary button',()=>bot.currentWindow?.slots[18]?.name==='book');
    bot.clickWindow(18,0,0).catch(()=>{});
    await until('saved medals',()=>JSON.stringify(bot.currentWindow?.slots[4]?.nbt??{}).includes('메달 수령 3/21'));
    for(const slot of [13,14,15])assert.equal(bot.currentWindow.slots[slot].name,'lime_dye');
    assert(JSON.stringify(bot.currentWindow.slots[39].nbt).includes('이끼 사냥꾼'));
    console.log('Hunt tracking verified preferred species after restart');
    console.log('Bestiary medal claims verified after restart');
    bot.closeWindow(bot.currentWindow);
    bot.chat('/rpg talents');
    await until('persisted blade specialization',()=>JSON.stringify(bot.currentWindow?.slots[12]?.nbt??{}).includes('연속 베기'));
    bot.closeWindow(bot.currentWindow);
    await bot.equip(inventory().find(item=>item.name==='iron_sword'&&JSON.stringify(item.nbt??{}).includes('길드 수습 무기')), 'hand');
    let procs=0, hit=false;
    bot.on('messagestr',message=>{
        if(message.includes('[전직] 연속 베기'))procs++;
        if(/지면 강타! [1-9]\d*마리 적중/.test(message))hit=true;
    });
    bot.chat('/rpg dungeon');
    await until('dungeon menu',()=>bot.currentWindow?.slots[11]?.name==='iron_door');
    const circuit=JSON.stringify(bot.currentWindow.slots[8].nbt);
    assert(circuit.includes('누적 완주 1회') && circuit.includes('순회 0/3'));
    bot.clickWindow(11,0,0).catch(()=>{});
    await until('zombies in range',()=>bot.game.gameMode==='adventure'&&Object.values(bot.entities).some(e=>e.name==='zombie'&&e.position.distanceTo(bot.entity.position)<5));
    bot.chat('/rpg skill 2');
    await until('confirmed specialization and speed',()=>hit&&procs>0&&bot.entity.effects[1]);
    await delay(250);
    assert.equal(procs,1);
    console.log('Blade specialization verified after Paper restart, ground slam hit and single speed proc');
    console.log('Full Paper restart verified return position, survival mode, enhanced sword, shard count, spent trophy, and both socketed gems');
}
run().catch(error=>{console.error(error);process.exitCode=1;}).finally(()=>bot.quit());
