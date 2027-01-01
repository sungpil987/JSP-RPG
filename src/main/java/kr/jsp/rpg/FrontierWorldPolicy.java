package kr.jsp.rpg;

/** Guards automatic frontier creation from reusing a world without our ownership marker. */
final class FrontierWorldPolicy {
    private static final String OWNER="JSP-RPG";

    private FrontierWorldPolicy(){}

    static boolean mayInitialize(boolean destinationExists,String owner){
        return !destinationExists||OWNER.equals(owner);
    }
}
