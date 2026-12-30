package kr.jsp.rpg;

import java.util.Locale;

/** Per-player transient feedback. Times are monotonic milliseconds. */
final class CombatFeed {
    private static final class Burst {
        long first, last;
        int count, criticals;
        double total;

        void add(long now, double amount, boolean critical) {
            if (count == 0 || now - last > 250 || now - first >= 1000) {
                first = now;
                count = criticals = 0;
                total = 0;
            }
            last = now;
            count++;
            total += amount;
            if (critical) criticals++;
        }

        String render(long now, boolean outgoing) {
            if (count == 0 || now - last >= 1300) return "";
            String label = outgoing ? "§e⚔ 준 피해 " : "§c♥ 받은 피해 ";
            return label + number(total)
                + (count > 1 ? " §f" + count + "회" : "")
                + (criticals > 0 ? " §6✦ 치명타 " + criticals : "");
        }
    }

    private final Burst dealt = new Burst(), taken = new Burst();

    static String number(double amount) {
        return amount > 0 && amount < .05 ? "<0.1" : String.format(Locale.ROOT,"%.1f",amount);
    }

    String hit(long now, double amount, boolean outgoing, boolean critical) {
        if (Double.isFinite(amount) && amount > 0)
            (outgoing ? dealt : taken).add(now, amount, outgoing && critical);
        return render(now);
    }

    String snapshot(boolean outgoing) {
        Burst burst = outgoing ? dealt : taken;
        return "HIT1|" + (outgoing ? "O" : "I") + "|" + number(burst.total)
            + "|" + burst.count + "|" + burst.criticals;
    }

    String render(long now) {
        String out = dealt.render(now,true), in = taken.render(now,false);
        if (out.isEmpty()) return in;
        return in.isEmpty() ? out : out + " §8│ " + in;
    }
}
