package kr.jsp.rpg;

import org.bukkit.configuration.MemoryConfiguration;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class FrontierContractsTest {
    @Test public void contractCanBeClaimedOncePerDayAndProgressSurvivesMidnight(){
        var config=new MemoryConfiguration();
        String key="player.frontierContracts.frost";
        assertEquals(FrontierContracts.Phase.AVAILABLE,FrontierContracts.phase(config,key,100,6));
        config.set(key+".active",true);
        config.set(key+".kills",5);
        assertEquals(FrontierContracts.Phase.ACTIVE,FrontierContracts.phase(config,key,101,6));
        config.set(key+".kills",6);
        assertEquals(FrontierContracts.Phase.READY,FrontierContracts.phase(config,key,101,6));
        config.set(key+".active",false);
        config.set(key+".claimedDay",101L);
        assertEquals(FrontierContracts.Phase.CLAIMED,FrontierContracts.phase(config,key,101,6));
        assertEquals(FrontierContracts.Phase.AVAILABLE,FrontierContracts.phase(config,key,102,6));
        assertEquals(FrontierContracts.Phase.AVAILABLE,FrontierContracts.phase(config,"player.frontierContracts.dunes",101,8));
    }

    @Test public void malformedSavedProgressIsClampedForDisplayAndReadiness(){
        var config=new MemoryConfiguration();
        String key="player.frontierContracts.frost";
        config.set(key+".active",true);
        config.set(key+".kills",-9);
        assertEquals(0,FrontierContracts.progress(config,key,6));
        assertEquals(FrontierContracts.Phase.ACTIVE,FrontierContracts.phase(config,key,100,6));
        config.set(key+".kills",Integer.MAX_VALUE);
        assertEquals(6,FrontierContracts.progress(config,key,6));
        assertEquals(FrontierContracts.Phase.READY,FrontierContracts.phase(config,key,100,6));
    }
}
