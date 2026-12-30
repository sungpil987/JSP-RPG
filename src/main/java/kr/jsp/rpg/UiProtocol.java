package kr.jsp.rpg;

import java.nio.charset.StandardCharsets;

/** PacketByteBuf string framing for the jsp:rpg_ui plugin channel. */
public final class UiProtocol {
    private UiProtocol() {}

    // All commands are printable ASCII and short enough for a single VarInt byte.
    public static String request(byte[] bytes) {
        if (bytes.length < 2 || bytes.length > 65 || bytes[0] != bytes.length - 1) return "";
        for (int i = 1; i < bytes.length; i++) {
            if (bytes[i] < 32 || bytes[i] > 126) return "";
        }
        return new String(bytes, 1, bytes.length - 1, StandardCharsets.US_ASCII);
    }

    public static int skillSlot(String request) {
        if (request.length() != 6 || !request.startsWith("CAST|")) return -1;
        int slot = request.charAt(5) - '0';
        return slot >= 0 && slot < 4 ? slot : -1;
    }

    public static byte[] frame(String payload) {
        byte[] body = payload.getBytes(StandardCharsets.UTF_8);
        int n = body.length;
        int prefix = n < 128 ? 1 : n < 16384 ? 2 : 3;
        if (n + prefix > 32766) return null;
        byte[] result = new byte[n + prefix];
        System.arraycopy(body, 0, result, prefix, n);
        for (int i = 0; i < prefix; i++, n >>>= 7) {
            result[i] = (byte)((n & 127) | (n >= 128 ? 128 : 0));
        }
        return result;
    }
}
