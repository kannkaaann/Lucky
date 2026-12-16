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

    // ---- 南: カジノ棟(すべて座って遊ぶ。座った目線 y≈66.4 に合わせた低い作り) ----
    public static final int CAS_W = 16;                 // 内側の半幅(x = -16..16)
    public static final int CAS_BACK_WALL_Z = 58;
    public static final int CAS_WALL_TOP = 70, CAS_RISE = 4;
    public static final int CASHIER_Z = 22;             // 出納窓口(西壁寄り・入口付近)

    // スロット: 両壁に3台ずつ。1台は幅7(zc-3..zc+3)。前に椅子(座る)、ボタンは筐体の前面
    public static final int[] SLOT_Z = {30, 38, 46};
    public static int slotUnitFrontX(int dir) { return dir * (CAS_W - 2); }   // 本体の前面ブロック
    public static int slotDeckX(int dir) { return dir * (CAS_W - 3); }        // 張り出し台(高さ65だけ)
    public static int slotRowAX(int dir) { return dir * (CAS_W - 4); }        // 下段ボタン(y=65)の空気マス
    public static int slotRowBX(int dir) { return dir * (CAS_W - 3); }        // 上段ボタン(y=66)の空気マス
    public static int slotSeatX(int dir) { return dir * (CAS_W - 5); }        // 椅子
    /** プレイヤーから見て左→右(k=0,1,2)の列のz。 dir=-1(西の台)は南が左。 */
    public static int slotCol(int dir, int zc, int k) { return dir < 0 ? zc + (1 - k) * 2 : zc + (k - 1) * 2; }
    /** ボタン/リール窓が向いている向き(ブロック状態の facing) */
    public static String slotFacing(int dir) { return dir < 0 ? "east" : "west"; }
    /** 椅子に座った人が向く向き(yaw)。西の台=西向き(90) / 東の台=東向き(-90) */
    public static float slotYaw(int dir) { return dir < 0 ? 90f : -90f; }
    public static double slotReelX(int dir) { return slotUnitFrontX(dir) + dir + 0.5; }

    // ブラックジャック: 3席。座席は北側(z=BJ_SEAT_Z)で南(ディーラー側)を向く。ボタンは卓の手前の面(y=65, z=BJ_BTN_Z)
    public static final int[] BJ_SEAT_X = {-6, 0, 6};
    public static final int BJ_SEAT_Z = 31, BJ_BTN_Z = 32, BJ_APRON_Z = 33, BJ_Z1 = 37, BJ_BACK_Z = 38, BJ_X0 = -9, BJ_X1 = 9;

    // ポーカー(テキサスホールデム): 4席。{x, z, 向き(+1=南向き/-1=北向き)}。卓は z=PK_Z0..PK_Z1
    public static final int[][] PK_SEAT = {{-4, 45, 1}, {4, 45, 1}, {-4, 54, -1}, {4, 54, -1}};
    public static final int PK_X0 = -7, PK_X1 = 7, PK_Z0 = 47, PK_Z1 = 52;
    /** 座席の前の5つのボタン(左→右 k=0..4)のx。dz=+1(南向き)は東が左。ボタンのz=座席のz+dz、高さ65 */
    public static int btnX(int seatX, int k, int dz) { return dz > 0 ? seatX + (2 - k) : seatX - (2 - k); }
}
