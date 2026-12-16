package jp.luckylobby;

import java.util.*;

/**
 * テキサスホールデム(プレイヤー同士で賭ける)の進行。Minecraftに依存しない純Java。
 * 手札2枚、場に5枚(フロップ3枚 → ターン1枚 → リバー1枚)。各ストリートで賭けを行い、最後にショーダウン。
 * チップは所持コインをそのまま使う(賭けた時点で引き、勝ったら受け取る)。オールイン時のサイドポット対応。
 */
public final class Holdem {
    public interface Env {
        long bal(int seat);
        boolean take(int seat, long n);
        void give(int seat, long n);
        void changed();
        void msg(String s);
        void sfx(String kind);
    }

    public static final int SEATS = 4;
    public static final long SB = 10, BB = 20;
    public static final int[] RAISES = {20, 50, 100, 500, 1000};
    public enum Phase { WAIT, BET, RUNOUT, RESULT }
    public enum Act { FOLD, CALL, RAISE, ALLIN }

    private final Env env;
    private final Random rnd;

    public final boolean[] seated = new boolean[SEATS];
    public final boolean[] inHand = new boolean[SEATS];
    public final boolean[] folded = new boolean[SEATS];
    public final boolean[] allIn = new boolean[SEATS];
    public final boolean[] acted = new boolean[SEATS];
    public final boolean[] revealed = new boolean[SEATS];
    public final long[] bet = new long[SEATS];        // 今のストリートで出した額
    public final long[] total = new long[SEATS];      // このハンドで出した合計
    public final int[] raiseIdx = new int[SEATS];
    public final int[][] hole = new int[SEATS][2];
    public final int[] board = {-1, -1, -1, -1, -1};
    public int shown;                                  // 公開済みの場のカード枚数
    public Phase phase = Phase.WAIT;
    public String street = "";
    public int dealer = -1, turn = -1;
    public long currentBet;
    public int timer;
    public String result = "";
    private int[] deck; private int deckPos;

    public Holdem(Env env, Random rnd) { this.env = env; this.rnd = rnd; }

    // ---------------------------------------------------------------- 席
    public void sit(int s) { seated[s] = true; env.changed(); }

    public void leave(int s) {
        if (!seated[s]) return;
        seated[s] = false;
        if (inHand[s] && !folded[s] && (phase == Phase.BET || phase == Phase.RUNOUT)) {
            folded[s] = true;
            env.msg("§7席を立ったのでフォールド扱いになりました");
            if (phase == Phase.BET) { if (turn == s) after(); else if (live() <= 1) after(); }
            else if (phase == Phase.RUNOUT && live() <= 1) { winBy(); }
        }
        env.changed();
    }

    public int pot() { long p = 0; for (long t : total) p += t; return (int) p; }
    public long toCall(int s) { return Math.max(0, currentBet - bet[s]); }
    public long raiseAmount(int s) { return RAISES[raiseIdx[s]]; }
    public int live() { int n = 0; for (int i = 0; i < SEATS; i++) if (inHand[i] && !folded[i]) n++; return n; }

    private int eligibleCount() { int n = 0; for (int i = 0; i < SEATS; i++) if (seated[i] && env.bal(i) >= BB) n++; return n; }

    // ---------------------------------------------------------------- 進行(毎tick)
    public void tick() {
        switch (phase) {
            case WAIT -> {
                if (eligibleCount() >= 2) { if (++timer >= 160) startHand(); else if (timer % 20 == 0) env.changed(); }
                else if (timer != 0) { timer = 0; env.changed(); }
            }
            case BET -> {
                if (turn >= 0 && --timer <= 0) {
                    if (bet[turn] >= currentBet) { env.msg("§7時間切れ: チェック"); act(turn, Act.CALL); }
                    else { env.msg("§7時間切れ: フォールド"); act(turn, Act.FOLD); }
                } else if (timer % 20 == 0) env.changed();
            }
            case RUNOUT -> { if (--timer <= 0) runoutStep(); }
            case RESULT -> { if (--timer <= 0) { reset(); } }
        }
    }

    private void reset() {
        Arrays.fill(inHand, false); Arrays.fill(folded, false); Arrays.fill(allIn, false); Arrays.fill(acted, false);
        Arrays.fill(revealed, false); Arrays.fill(bet, 0); Arrays.fill(total, 0);
        for (int[] h : hole) { h[0] = h[1] = -1; }
        Arrays.fill(board, -1); shown = 0; currentBet = 0; turn = -1; street = ""; phase = Phase.WAIT; timer = 0;
        env.changed();
    }

    private int next(int from, boolean needAct) {
        for (int k = 1; k <= SEATS; k++) {
            int i = (from + k) % SEATS;
            if (!inHand[i] || folded[i]) continue;
            if (needAct && (allIn[i] || (acted[i] && bet[i] >= currentBet))) continue;
            return i;
        }
        return -1;
    }

    private void startHand() {
        reset();
        List<Integer> ps = new ArrayList<>();
        for (int i = 0; i < SEATS; i++) if (seated[i] && env.bal(i) >= BB) ps.add(i);
        if (ps.size() < 2) return;
        for (int i : ps) inHand[i] = true;
        deck = Cards.shuffledDeck(rnd); deckPos = 0;
        dealer = next(dealer < 0 ? -1 : dealer, false);
        for (int r = 0; r < 2; r++) for (int i = 0; i < SEATS; i++) if (inHand[i]) hole[i][r] = deck[deckPos++];
        int sb, bb;
        if (ps.size() == 2) { sb = dealer; bb = next(dealer, false); } else { sb = next(dealer, false); bb = next(sb, false); }
        commit(sb, SB); commit(bb, BB);
        currentBet = Math.max(bet[sb], bet[bb]);
        phase = Phase.BET; street = "プリフロップ";
        turn = next(bb, true);
        env.msg("§6新しいハンド開始 §7(SB " + SB + " / BB " + BB + ")");
        env.sfx("deal");
        if (turn < 0) { endStreet(); return; }
        timer = 600; env.changed();
    }

    private void commit(int s, long n) {
        n = Math.min(n, env.bal(s));
        if (n > 0 && env.take(s, n)) { bet[s] += n; total[s] += n; env.sfx("chip"); }
        if (env.bal(s) <= 0) allIn[s] = true;
    }

    // ---------------------------------------------------------------- 操作
    public boolean canAct(int s) { return phase == Phase.BET && turn == s && inHand[s] && !folded[s]; }

    public void act(int s, Act a) {
        if (!canAct(s)) return;
        long prev = currentBet;
        switch (a) {
            case FOLD -> folded[s] = true;
            case CALL -> commit(s, toCall(s));
            case RAISE -> commit(s, toCall(s) + RAISES[raiseIdx[s]]);
            case ALLIN -> commit(s, env.bal(s));
        }
        acted[s] = true;
        if (bet[s] > currentBet) currentBet = bet[s];
        if (currentBet > prev) for (int i = 0; i < SEATS; i++) if (i != s) acted[i] = false;
        if (a == Act.RAISE || (a == Act.ALLIN && currentBet > prev)) env.msg("§e座席" + (s + 1) + " がレイズ → " + currentBet);
        after();
    }

    public void changeRaise(int s, int d) { raiseIdx[s] = Math.max(0, Math.min(RAISES.length - 1, raiseIdx[s] + d)); env.changed(); }
    public void cycleRaise(int s) { raiseIdx[s] = (raiseIdx[s] + 1) % RAISES.length; env.changed(); }

    private void after() {
        if (live() <= 1) { winBy(); return; }
        int n = next(turn < 0 ? 0 : turn, true);
        if (n < 0) { endStreet(); return; }
        turn = n; timer = 600; env.changed();
    }

    private void winBy() {
        int w = -1;
        for (int i = 0; i < SEATS; i++) if (inHand[i] && !folded[i]) w = i;
        long p = pot();
        if (w >= 0) { env.give(w, p); result = "§a座席" + (w + 1) + " の勝ち(全員フォールド) +" + p; revealed[w] = false; }
        else {   // 誰も残っていない: 出した分を返す
            for (int i = 0; i < SEATS; i++) if (total[i] > 0) env.give(i, total[i]);
            result = "§7全員が退席したためハンドを無効にしました(返金)";
        }
        env.msg(result); env.sfx("win");
        phase = Phase.RESULT; timer = 160; turn = -1; env.changed();
    }

    private void endStreet() {
        Arrays.fill(bet, 0); Arrays.fill(acted, false); currentBet = 0; turn = -1;
        int canAct = 0;
        for (int i = 0; i < SEATS; i++) if (inHand[i] && !folded[i] && !allIn[i]) canAct++;
        if (shown >= 5) { showdown(); return; }
        if (canAct <= 1) { phase = Phase.RUNOUT; timer = 30; street = "オープン"; env.changed(); return; }
        reveal();
        turn = next(dealer, true);
        if (turn < 0) { phase = Phase.RUNOUT; timer = 30; env.changed(); return; }
        phase = Phase.BET; timer = 600; env.changed();
    }

    private void reveal() {
        if (shown == 0) { for (int k = 0; k < 3; k++) board[k] = deck[deckPos++]; shown = 3; street = "フロップ"; }
        else if (shown == 3) { board[3] = deck[deckPos++]; shown = 4; street = "ターン"; }
        else if (shown == 4) { board[4] = deck[deckPos++]; shown = 5; street = "リバー"; }
        env.sfx("flip");
    }

    private void runoutStep() {
        if (shown >= 5) { showdown(); return; }
        reveal(); timer = 40; env.changed();
    }

    // ---------------------------------------------------------------- ショーダウンとポット分配
    private void showdown() {
        long[] score = new long[SEATS];
        for (int i = 0; i < SEATS; i++) if (inHand[i] && !folded[i]) {
            int[] seven = {hole[i][0], hole[i][1], board[0], board[1], board[2], board[3], board[4]};
            score[i] = best(seven); revealed[i] = true;
        }
        long[] won = new long[SEATS];
        TreeSet<Long> levels = new TreeSet<>();
        for (long t : total) if (t > 0) levels.add(t);
        long prev = 0;
        for (long lv : levels) {
            long piece = 0;
            for (int i = 0; i < SEATS; i++) piece += Math.min(total[i], lv) - Math.min(total[i], prev);
            List<Integer> elig = new ArrayList<>();
            for (int i = 0; i < SEATS; i++) if (inHand[i] && !folded[i] && total[i] >= lv) elig.add(i);
            if (elig.isEmpty()) for (int i = 0; i < SEATS; i++) if (inHand[i] && !folded[i]) elig.add(i);
            long top = -1; for (int i : elig) top = Math.max(top, score[i]);
            List<Integer> win = new ArrayList<>();
            for (int i : elig) if (score[i] == top) win.add(i);
            if (win.isEmpty()) { prev = lv; continue; }
            long share = piece / win.size(), rem = piece - share * win.size();
            for (int k = 0; k < win.size(); k++) won[win.get(k)] += share + (k == 0 ? rem : 0);
            prev = lv;
        }
        StringBuilder sb = new StringBuilder("§6ショーダウン: ");
        for (int i = 0; i < SEATS; i++) {
            if (won[i] > 0) env.give(i, won[i]);
            if (inHand[i] && !folded[i]) sb.append("§f座席").append(i + 1).append(" ").append(describe(score[i]))
                    .append(won[i] > 0 ? " §a+" + won[i] : "").append("  ");
        }
        result = sb.toString().trim();
        env.msg(result); env.sfx("win");
        phase = Phase.RESULT; timer = 200; turn = -1; env.changed();
    }

    // ---------------------------------------------------------------- 役の判定
    public static long best(int[] seven) {
        long best = -1;
        for (int a = 0; a < 7; a++) for (int b = a + 1; b < 7; b++) {
            int[] five = new int[5]; int k = 0;
            for (int i = 0; i < 7; i++) if (i != a && i != b) five[k++] = seven[i];
            best = Math.max(best, eval5(five));
        }
        return best;
    }

    /** 5枚の強さ。上位ビットが役(0..8)、下位に5つのキッカーを4ビットずつ。 */
    public static long eval5(int[] c) {
        int[] v = new int[5];
        boolean flush = true;
        for (int i = 0; i < 5; i++) { v[i] = Cards.high(c[i]); if (Cards.suit(c[i]) != Cards.suit(c[0])) flush = false; }
        Arrays.sort(v);                                     // 昇順
        int[] cnt = new int[15];
        for (int x : v) cnt[x]++;
        boolean straight = true;
        for (int i = 1; i < 5; i++) if (v[i] != v[i - 1] + 1) straight = false;
        int straightHigh = v[4];
        if (!straight && v[4] == 14 && v[0] == 2 && v[1] == 3 && v[2] == 4 && v[3] == 5) { straight = true; straightHigh = 5; }
        List<int[]> groups = new ArrayList<>();             // {個数, 数字}
        for (int x = 14; x >= 2; x--) if (cnt[x] > 0) groups.add(new int[]{cnt[x], x});
        groups.sort((p, q) -> p[0] != q[0] ? q[0] - p[0] : q[1] - p[1]);
        int cat;
        if (straight && flush) cat = 8;
        else if (groups.get(0)[0] == 4) cat = 7;
        else if (groups.get(0)[0] == 3 && groups.get(1)[0] == 2) cat = 6;
        else if (flush) cat = 5;
        else if (straight) cat = 4;
        else if (groups.get(0)[0] == 3) cat = 3;
        else if (groups.get(0)[0] == 2 && groups.get(1)[0] == 2) cat = 2;
        else if (groups.get(0)[0] == 2) cat = 1;
        else cat = 0;
        long s = cat;
        if (straight) { s = (s << 20) | ((long) straightHigh << 16); }
        else {
            s <<= 20; int sh = 16;
            for (int[] g : groups) for (int k = 0; k < g[0]; k++) { s |= (long) g[1] << sh; sh -= 4; }
        }
        return s;
    }

    public static String describe(long score) {
        return switch ((int) (score >> 20)) {
            case 8 -> (((score >> 16) & 15) == 14 ? "ロイヤルフラッシュ" : "ストレートフラッシュ");
            case 7 -> "フォーカード"; case 6 -> "フルハウス"; case 5 -> "フラッシュ"; case 4 -> "ストレート";
            case 3 -> "スリーカード"; case 2 -> "ツーペア"; case 1 -> "ワンペア"; default -> "ハイカード";
        };
    }
}
