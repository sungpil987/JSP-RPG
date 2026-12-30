package kr.jsp.rpg;

import org.junit.Test;
import static org.junit.Assert.*;

public class BestiaryTest {
    @Test public void onlyTheFirstKillOfTheFinalMissingSpeciesCompletesAGroup(){
        int[] counts=new int[24];
        int completed=0;
        for(int i=23;i>=0;i--){
            counts[i]=1;
            if(Bestiary.completes(i,counts))completed++;
            counts[i]=2;
            assertFalse(Bestiary.completes(i,counts));
        }
        assertEquals(6,completed);
    }
    @Test public void rewardsStopAtFifteen(){
        int total=0;
        for(int n=1;n<=100;n++)total+=Bestiary.bonus(n);
        assertEquals(190,total);
        assertEquals(0,Bestiary.bonus(16));
        assertEquals(20,Bestiary.bonus(1));
        assertEquals(50,Bestiary.bonus(5));
        assertEquals(120,Bestiary.bonus(15));
    }
}
