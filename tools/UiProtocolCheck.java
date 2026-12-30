package kr.jsp.rpg.client;

import kr.jsp.rpg.UiProtocol;
import java.util.Arrays;
import java.util.Base64;
import static java.nio.charset.StandardCharsets.UTF_8;

public final class UiProtocolCheck {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    private static String read(byte[] packet) {
        int n = 0, pos = 0;
        do {
            n |= (packet[pos] & 127) << (7 * pos);
        } while (packet[pos++] < 0);
        check(pos + n == packet.length);
        return new String(packet, pos, n, UTF_8);
    }

    private static String encode(String s) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(s.getBytes(UTF_8));
    }

    public static void main(String[] args) {
        check(UiProtocol.request(new byte[]{5,'S','Y','N','C','7'}).equals("SYNC7"));
        for (String cmd : new String[]{"SYNC","SYNC3","LOCK|35","TRAVEL|volcano","EQUIP|0","UNEQUIP|7","DUNGEON"})
            check(cmd.equals(UiProtocol.request(UiProtocol.frame(cmd))));
        for (byte[] bad : new byte[][]{{},{0},{1,0},{1,65,66},{2,65},{1,-1},new byte[66]})
            check(UiProtocol.request(bad).isEmpty());
        for (int n : new int[]{0,127,128,16383,16384,32763}) {
            String s = "A".repeat(n);
            check(read(UiProtocol.frame(s)).equals(s));
        }
        check(UiProtocol.frame("A".repeat(32764)) == null);
        for (int version = 1; version <= 7; version++) {
            String[] f = new String[new int[]{0,18,31,80,116,116,125,128}[version]];
            Arrays.fill(f,"0");
            f[0] = version == 1 ? "SYNC" : "SYNC" + version;
            f[7] = "전사";
            f[9] = "volcano";
            f[16] = "침묵하는 숲";
            if (version >= 3) {
                Arrays.fill(f,31,67,"");
                f[66] = encode("서리 반지");
                int count = version >= 6 ? 7 : 4;
                f[67 + count*2 - 1] = "1";
                f[67 + count*3 - 1] = "22";
                f[67 + count*3] = "1";
                if (version >= 4) {
                    int start = 68 + count*3;
                    Arrays.fill(f,start,start+36,"");
                    f[start+35] = encode("반지~4~2~15~8~3~1~전사" + (version >= 5 ? "~1" : ""));
                }
            }
            if (version == 7) {f[125]="달 반지";f[126]="목걸이";f[127]="별 망토";}
            RpgData data = new RpgData();
            data.accept(read(UiProtocol.frame(String.join("|",f))));
            check(data.connected && data.questTitle.equals("침묵하는 숲"));
            if (version >= 3) {
                int last = version >= 6 ? 6 : 3;
                check(data.regionDiscovered[last] && data.regionLevels[last]==22 && data.travelCooling);
                check(data.inventoryGear[35].equals("서리 반지"));
            }
            if (version >= 4) check(data.inventoryInfo[35].attack()==8 && data.inventoryInfo[35].locked()==(version>=5));
            if (version == 7) check(data.accessories[2].equals("별 망토"));
        }
        System.out.println("UI protocol passed: framing, commands, malformed packets, Korean SYNC1-7, gear and regions");
    }
}
