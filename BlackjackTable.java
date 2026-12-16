package jp.luckylobby;

import java.util.*;

/** 複数人で遊べるブラックジャックの進行(Minecraftに依存しない純Java)。ディーラーは17以上でスタンド。ブラックジャックは3:2。 */
public final class BlackjackTable {
    public interface Env {
        long bal(int seat);
        boolean take(int seat, long n);
        void give(int seat, long n);
        void changed();
        void msg(String s);
        void sfx(String kind);
    }

    public static final int SEATS = 3;
    public static final int[] BETS = {10, 50, 100, 500, 1000};
    public enum Phase { WAIT, PLAY, DEALER, RESULT }

    private final Env env;
    private final Random rnd;
    public final boolean[] seated = new boolean[SEATS];
    public final boolean[] ready = new boolean[SEATS];
    public final boolean[] playing = new boolean[SEATS];
    public final boolean[] done = new boolean[SEATS];
    public final int[] betIdx = {1, 1, 1};
    public final long[] bet = new long[SEATS];
    public final List<List<Integer>> hand = new ArrayList<>();
    public final String[] outcome = new String[SEATS];
    public final List<Integer> dealer = new ArrayList<>();
    public boolean dealerHidden = true;
    public Phase phase = Phase.WAIT;
    public int timer;                  // WAIT: 最初の「準備OK」からの経過 / PLAY: 残り
    private int[] shoe = new int[0]; private int pos;

    public BlackjackTable(Env env, Random rnd) {
        this.env = env; this.rnd = rnd;
        for (int i = 0; i < SEATS; i++) { hand.add(new ArrayList<>()); outcome[i] = ""; }
    }

    private int draw() {
        if (shoe.length - pos < 30) {
            List<Integer> l = new ArrayList<>();
            for (int d = 0; d < 4; d++) for (int c = 0; c < 52; c++) l.add(c);
            Collections.shuffle(l, rnd);
            shoe = l.stream().mapToInt(Integer::intValue).toArray(); pos = 0;
        }
        return shoe[pos++];
    }

    public static int value(List<Integer> h) {
        int sum = 0, aces = 0;
        for (int c : h) { sum += Cards.bjValue(c); if (Cards.rank(c) == 1) aces++; }
        while (aces > 0 && sum + 10 <= 21) { sum += 10; aces--; }
        return sum;
    }
    public static boolean soft(List<Integer> h) {
        int sum = 0, aces = 0;
        for (int c : h) { sum += Cards.bjValue(c); if (Cards.rank(c) == 1) aces++; }
        return aces > 0 && sum + 10 <= 21;
    }
    public long betAmount(int s) { return BETS[betIdx[s]]; }

    // ---------------------------------------------------------------- 席・操作
    public void sit(int s) { seated[s] = true; env.changed(); }

    public void leave(int s) {
        if (!seated[s]) return;
        seated[s] = false; ready[s] = false;
        if (playing[s] && phase == Phase.PLAY && !done[s]) { done[s] = true; outcome[s] = "§7退席"; bet[s] = bet[s]; playing[s] = true; checkAllDone(); }
        env.changed();
    }

    public void changeBet(int s, int d) {
        if (phase != Phase.WAIT || ready[s]) { env.msg("§7ベットの変更は準備OKの前にできます"); return; }
        betIdx[s] = Math.max(0, Math.min(BETS.length - 1, betIdx[s] + d)); env.changed();
    }

    /** 「DEAL」ボタン: 準備OK(次のラウンドに参加)。 */
    public void dealPress(int s) {
        if (phase != Phase.WAIT) return;
        if (env.bal(s) < betAmount(s)) { env.msg("§cコインが足りません(ベットを下げてください)"); return; }
        ready[s] = true;
        boolean all = true;
        for (int i = 0; i < SEATS; i++) if (seated[i] && !ready[i]) all = false;
        if (all) { startRound(); return; }
        if (timer == 0) timer = 1;
        env.sfx("click"); env.changed();
    }

    public void hit(int s) {
        if (phase != Phase.PLAY || !playing[s] || done[s]) return;
        hand.get(s).add(draw()); env.sfx("flip");
        int v = value(hand.get(s));
        if (v > 21) { done[s] = true; outcome[s] = "§cバースト"; }
        else if (v == 21) done[s] = true;
        timer = 600; checkAllDone(); env.changed();
    }

    public void stand(int s) {
        if (phase != Phase.PLAY || !playing[s] || done[s]) return;
        done[s] = true; checkAllDone(); env.changed();
    }

    public void doubleDown(int s) {
        if (phase != Phase.PLAY || !playing[s] || done[s] || hand.get(s).size() != 2) return;
        if (!env.take(s, bet[s])) { env.msg("§cダブルのコインが足りません"); return; }
        bet[s] *= 2; hand.get(s).add(draw()); env.sfx("flip");
        if (value(hand.get(s)) > 21) outcome[s] = "§cバースト";
        done[s] = true; checkAllDone(); env.changed();
    }

    // ---------------------------------------------------------------- 進行
    public void tick() {
        switch (phase) {
            case WAIT -> {
                if (timer > 0) { if (++timer >= 200) { startRound(); } else if (timer % 20 == 0) env.changed(); }
            }
            case PLAY -> {
                if (--timer <= 0) { for (int i = 0; i < SEATS; i++) if (playing[i] && !done[i]) done[i] = true; checkAllDone(); env.changed(); }
                else if (timer % 20 == 0) env.changed();
            }
            case DEALER -> {
                if (--timer <= 0) {
                    if (value(dealer) < 17) { dealer.add(draw()); env.sfx("flip"); timer = 25; env.changed(); }
                    else settle();
                }
            }
            case RESULT -> { if (--timer <= 0) resetRound(); }
        }
    }

    private void startRound() {
        List<Integer> ps = new ArrayList<>();
        for (int i = 0; i < SEATS; i++) {
            playing[i] = false; done[i] = false; outcome[i] = ""; hand.get(i).clear(); bet[i] = 0;
            if (seated[i] && ready[i] && env.take(i, betAmount(i))) { playing[i] = true; bet[i] = betAmount(i); ps.add(i); }
        }
        if (ps.isEmpty()) { Arrays.fill(ready, false); timer = 0; env.changed(); return; }
        dealer.clear(); dealerHidden = true;
        for (int r = 0; r < 2; r++) { for (int i : ps) hand.get(i).add(draw()); dealer.add(draw()); }
        env.sfx("deal");
        for (int i : ps) if (value(hand.get(i)) == 21) done[i] = true;
        phase = Phase.PLAY; timer = 600;
        // ディーラーがブラックジャックなら即決着
        if (value(dealer) == 21) { dealerHidden = false; for (int i : ps) done[i] = true; phase = Phase.DEALER; timer = 20; env.changed(); return; }
        checkAllDone(); env.changed();
    }

    private void checkAllDone() {
        if (phase != Phase.PLAY) return;
        for (int i = 0; i < SEATS; i++) if (playing[i] && !done[i]) return;
        dealerHidden = false;
        boolean anyAlive = false;
        for (int i = 0; i < SEATS; i++) if (playing[i] && value(hand.get(i)) <= 21) anyAlive = true;
        phase = Phase.DEALER; timer = anyAlive ? 25 : 1;
    }

    private void settle() {
        int dv = value(dealer); boolean dbj = dealer.size() == 2 && dv == 21;
        StringBuilder sb = new StringBuilder("§6ディーラー " + dv + (dv > 21 ? " (バースト)" : ""));
        for (int i = 0; i < SEATS; i++) {
            if (!playing[i]) continue;
            int pv = value(hand.get(i)); boolean pbj = hand.get(i).size() == 2 && pv == 21;
            long pay; String o;
            if (pv > 21) { pay = 0; o = "§cバースト -" + bet[i]; }
            else if (pbj && !dbj) { pay = bet[i] + bet[i] * 3 / 2; o = "§6§lブラックジャック! §a+" + (pay - bet[i]); }
            else if (dbj && !pbj) { pay = 0; o = "§cディーラーBJ -" + bet[i]; }
            else if (dv > 21 || pv > dv) { pay = bet[i] * 2; o = "§a勝ち +" + bet[i]; }
            else if (pv == dv) { pay = bet[i]; o = "§e引き分け(返金)"; }
            else { pay = 0; o = "§c負け -" + bet[i]; }
            if (pay > 0) env.give(i, pay);
            outcome[i] = o;
            sb.append("  §f座席").append(i + 1).append(" ").append(o);
        }
        env.msg(sb.toString()); env.sfx("win");
        phase = Phase.RESULT; timer = 120; env.changed();
    }

    private void resetRound() {
        Arrays.fill(ready, false); Arrays.fill(playing, false); Arrays.fill(done, false); Arrays.fill(bet, 0);
        for (int i = 0; i < SEATS; i++) { hand.get(i).clear(); outcome[i] = ""; }
        dealer.clear(); dealerHidden = true; phase = Phase.WAIT; timer = 0; env.changed();
    }
}
