package kr.jsp.rpg;

import static org.junit.Assert.*;
import org.junit.Test;

public class DungeonCircuitTest {
    @Test public void anyOrderRepeatsAndStacksWithFirstClear(){
        for(boolean hard:new boolean[]{false,true})for(String a:DungeonObjective.THEMES)
            for(String b:DungeonObjective.THEMES)if(!b.equals(a)){
                var start=new DungeonCircuit(hard,0,0);
                var one=start.clear(a).state();
                assertTrue(one.clear(a).duplicate());
                assertEquals(one,one.clear(a).state());
                var two=one.clear(b).state();
                assertEquals(2,two.count());
                assertFalse(two.cleared(two.next()));
                var reward=DungeonLoot.Reward.of(hard,true);
                assertEquals(reward,two.clear(a).addTo(reward));
                var last=two.clear(two.next());
                assertTrue(last.completed());
                assertEquals(0,last.state().count());
                assertEquals(1,last.state().rounds());
                assertEquals(hard?1150:550,last.addTo(reward).gold());
                assertEquals(hard?29:16,last.addTo(reward).shards());
                assertEquals(reward.xp(),last.addTo(reward).xp());
                assertFalse(last.state().clear(a).completed());
            }
    }
    @Test public void invalidProgressCannotGrantBonus(){
        for(int mask:new int[]{-1,7,8,Integer.MAX_VALUE}){
            var route=new DungeonCircuit(false,mask,-1);
            assertEquals(0,route.rounds());
            assertFalse(route.clear("ember").completed());
        }
        assertEquals(Integer.MAX_VALUE,new DungeonCircuit(true,3,Integer.MAX_VALUE).clear("ember").state().rounds());
    }
}
