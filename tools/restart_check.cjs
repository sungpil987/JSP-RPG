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
        return swords.length===1&&JSON.stringify(swords[0].nbt).includes('강화 1/10')&&count('upgrade_shard')===expected.shards;
    });
    assert.equal(count('dungeon_trophy'),0,'spent trophy reappeared after restart');
    console.log('Full Paper restart verified return position, survival mode, enhanced guild sword, shard count and spent trophy');
}
run().catch(error=>{console.error(error);process.exitCode=1;}).finally(()=>bot.quit());
