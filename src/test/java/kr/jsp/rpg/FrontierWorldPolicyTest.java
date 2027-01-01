package kr.jsp.rpg;

import org.junit.Test;
import static org.junit.Assert.*;

public class FrontierWorldPolicyTest {
    @Test public void createsMissingWorldAndReopensOnlyOwnedWorld(){
        assertTrue(FrontierWorldPolicy.mayInitialize(false,""));
        assertTrue(FrontierWorldPolicy.mayInitialize(true,"JSP-RPG"));
        assertFalse(FrontierWorldPolicy.mayInitialize(true,""));
        assertFalse(FrontierWorldPolicy.mayInitialize(true,"another-plugin"));
        assertFalse(FrontierWorldPolicy.mayInitialize(true,"jsp-rpg"));
    }
}
