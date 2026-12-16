package jp.luckylobby;

import java.util.Random;

/** トランプ。カードは 0..51 の整数(スート*13 + (数字-1))。スート 0=♠ 1=♥ 2=♦ 3=♣。数字 1=A 11=J 12=Q 13=K。 */
public final class Cards {
    private Cards() {}

    public static final int BACK = 52;           // 裏面
    private static final String[] R = {"A", "2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K"};
    private static final String[] S = {"♠", "♥", "♦", "♣"};

    public static int rank(int c) { return c % 13 + 1; }
    public static int suit(int c) { return c / 13; }
    /** ポーカー用の強さ(A=14, K=13 ...)。 */
    public static int high(int c) { int r = rank(c); return r == 1 ? 14 : r; }
    /** ブラックジャック用の点(A=1(後で11に), 絵札=10)。 */
    public static int bjValue(int c) { int r = rank(c); return r >= 10 ? 10 : r; }
    /** テクスチャ(CustomModelData)の番号。 */
    public static int model(int c) { return c == BACK ? 1100 : 1000 + c; }

    public static String text(int c) {
        if (c < 0) return "§8--";
        if (c == BACK) return "§9■";
        String col = (suit(c) == 1 || suit(c) == 2) ? "§c" : "§f";
        return col + S[suit(c)] + R[rank(c) - 1];
    }

    public static int[] shuffledDeck(Random r) {
        int[] d = new int[52];
        for (int i = 0; i < 52; i++) d[i] = i;
        for (int i = 51; i > 0; i--) { int j = r.nextInt(i + 1); int t = d[i]; d[i] = d[j]; d[j] = t; }
        return d;
    }
}
