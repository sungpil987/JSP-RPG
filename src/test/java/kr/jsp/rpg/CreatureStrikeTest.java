package kr.jsp.rpg;
import org.junit.Test;
import static org.junit.Assert.*;
public class CreatureStrikeTest {
    @Test public void attacksHaveReadableWindupAndRecovery(){
        for(String kind:new String[]{"sprout","crab","hornbeast","treant","unknown"}){
            var strike=CreatureStrike.of(kind);
            assertTrue(strike.windup()>=10&&strike.windup()%10==0);
            assertTrue(strike.recovery()>=20&&strike.recovery()%10==0);
            assertTrue(strike.reach()>0&&strike.reach()<1);
        }
        assertTrue(CreatureStrike.of("treant").windup()>CreatureStrike.of("crab").windup());
        assertTrue(CreatureStrike.of("treant").reach()>CreatureStrike.of("crab").reach());
    }
}
