package jp.luckylobby;

/**
 * ロビー建築の座標定義。建築コード(LobbyDesign/CasinoDesign)と、ボタン・表示を置くコード(Console/Casino)が
 * 同じ数字を見るためにここへまとめる。Minecraftに依存しない。
 * 座標系: x=東, z=南, y=上。床の表面は y=64(足元 y=65)。北(-z)がゲームコンソール、南(+z)がカジノ。
 */
public final class Layout {
    private Layout() {}

    public static final int FLOOR = 64;
    public static final int STAND = 65;

    // ---- 中央ホール(円形・ドーム) ----
    public static final double HALL_INNER = 15.5, HALL_OUTER = 17.5;
    public static final int HALL_WALL_TOP = 79;

    // ---- チーム選択パッド: {中心x, 中心z, 種別(0..3=チーム, -2=観戦, -1=おまかせ)} ----
    public static final int[][] PADS = {
            {-5, -9, 0}, {5, -9, 1}, {10, 0, 2}, {5, 9, 3}, {-5, 9, -2}, {-10, 0, -1}};
    public static final double PAD_RADIUS = 2.6;

    // ---- 北: ゲームコンソール棟 ----
    public static final int CON_W = 12;                 // 内側の半幅(x = -12..12)
    public static final int CON_BACK_WALL_Z = -42;      // 奥の壁(ボタンの裏の壁)
    public static final int CON_BTN_Z = -41;            // ボタンを置くz(南向き)
    public static final int CON_ROW_A = 66, CON_ROW_B = 69;   // ボタンの高さ(A=モード/開始/停止, B=設定)
    public static final int[] CON_MODE_X = {-10, -6, -2};
    public static final int CON_START_X = 5, CON_STOP_X = 10;
    public static final int[] CON_SET_X = {-10, -6, -2, 2, 6, 10};

    // ---- 南: カジノ棟 ----
    public static final int CAS_W = 16;                 // 内側の半幅(x = -16..16)
    public static final int CAS_BACK_WALL_Z = 58;
    public static final int CAS_WALL_TOP = 73;
    /** スロットマシンの中心z(西壁・東壁にそれぞれ並ぶ) */
    public static final int[] SLOT_Z = {30, 37, 44, 51};
    /** ブラックジャック台: 手前(北)側の面がボタン面。台は x=-7..7, z=BJ_Z0..BJ_Z0+4 */
    public static final int BJ_Z0 = 36, BJ_X0 = -7, BJ_X1 = 7;
    /** ビデオポーカー台(奥の壁際): x=-12..12, z=POKER_Z0..57。ボタンは z=POKER_Z0-1 */
    public static final int POKER_Z0 = 55;
    /** カジノの出納窓口(西壁寄り・入口付近) */
    public static final int CASHIER_Z = 22;

    /** ブラックジャックのボタンx: [ベット−, ベット＋, DEAL, HIT, STAND, DOUBLE]。zは BJ_Z0-1、高さ66、北向き */
    public static final int[] BJ_BTN_X = {-6, -4, -1, 1, 3, 5};
    /** ビデオポーカー: HOLDボタンx(カード1〜5)と、操作ボタンx [ベット−, DEAL/DRAW, ベット＋] */
    public static final int[] POKER_HOLD_X = {-8, -6, -4, -2, 0};
    public static final int[] POKER_CTL_X = {4, 6, 8};

    /** スロット筐体: dir=-1 西壁(前面は東向き) / +1 東壁(前面は西向き)。前面ブロックのx */
    public static int slotFrontX(int dir) { return dir * (CAS_W - 2); }
    /** スロットのボタンx(前面の手前の空気マス) */
    public static int slotButtonX(int dir) { return dir * (CAS_W - 3); }
    /** スロットのボタンz。k: 0=ベット− 1=SPIN 2=ベット＋(プレイヤーから見て左→右) */
    public static int slotButtonZ(int dir, int zc, int k) {
        int off = (k - 1) * 2;
        return dir < 0 ? zc - off : zc + off;
    }
    /** ボタンの向き(ブロック状態の facing) */
    public static String slotFacing(int dir) { return dir < 0 ? "east" : "west"; }
}
