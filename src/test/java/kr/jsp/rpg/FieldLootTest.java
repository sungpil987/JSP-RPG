package kr.jsp.rpg;
import org.junit.Test;
import static org.junit.Assert.*;
public class FieldLootTest {
    @Test public void missesAreBoundedAndGuaranteed(){
        for(int tier:new int[]{1,2}){
            int limit=FieldLoot.guarantee(tier);
            for(int miss=0;miss<limit-1;miss++)assertFalse(FieldLoot.drops(tier,miss,99));
            assertTrue(FieldLoot.drops(tier,limit-1,99));
            assertTrue(FieldLoot.drops(tier,Integer.MAX_VALUE,99));
            assertEquals(0,FieldLoot.streak(tier,-10));
        }
        assertFalse(FieldLoot.drops(0,Integer.MAX_VALUE,99));
        assertTrue(FieldLoot.drops(3,0,99));
    }
    @Test public void rarityOddsStayUnchanged(){
        int[][] expected={{750,230,20,0,0,0},{400,370,190,40,0,0},
                          {0,400,420,160,20,0},{0,0,400,450,130,20}};
        for(int tier=0;tier<4;tier++){
            int[] counts=new int[6];
            for(int roll=0;roll<1000;roll++)counts[FieldLoot.rank(tier,roll)]++;
            assertArrayEquals(expected[tier],counts);
        }
    }
}
