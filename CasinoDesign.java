package jp.luckylobby;

/**
 * カジノ棟の内装(純Java)。すべて座って遊ぶ前提で、座った目線(y≈66.4)に合わせた低い作り。
 * スロット6台(両壁に3台ずつ・椅子つき)、ブラックジャック卓(3席)、ポーカー卓(4席)、出納窓口、ラウンジ。
 * ボタンはすべて筐体・卓の垂直な面に取り付ける。図形はすべて自作。
 */
final class CasinoDesign {
    private CasinoDesign() {}

    static final String GOLD = "gold_block", PBB = "polished_blackstone_bricks", BLK = "black_concrete", GILD = "gilded_blackstone",
            SEA = "sea_lantern", SHROOM = "shroomlight", RNB = "red_nether_bricks", CHAIN = "chain[axis=y]", BTN = "stone_button[face=wall,facing=%s]";
    static final String[] ACCENT = {"red_concrete", "blue_concrete", "purple_concrete", "lime_concrete", "orange_concrete", "cyan_concrete"};

    static void build(Blueprint b) {
        final int W = Layout.CAS_W, back = Layout.CAS_BACK_WALL_Z;
        floor(b, W, back);
        walls(b, W, back);
        int n = 0;
        for (int zc : Layout.SLOT_Z) { slotMachine(b, -1, zc, ACCENT[n++ % 6]); slotMachine(b, +1, zc, ACCENT[n++ % 6]); }
        blackjack(b);
        poker(b);
        cashier(b);
        chandeliers(b, W);
        pillars(b, W);
        lounge(b);
        backWall(b, back);
    }

    static int ceil(int x) { return LobbyDesign.vaultTop(Layout.CAS_W, Layout.CAS_WALL_TOP, Layout.CAS_RISE, x) - 2; }

    // ------------------------------------------------------------------
    static void floor(Blueprint b, int W, int back) {
        for (int x = -W; x <= W; x++) for (int z = 8; z <= back - 1; z++) {
            if (Math.hypot(x, z) <= Layout.HALL_OUTER) continue;
            String m = "red_wool";
            if (Math.abs(x) == W) m = "black_wool";
            else if (Math.abs(x) == W - 1 || z == back - 1) m = GOLD;
            else if (Math.abs(x) <= 2) m = (Math.abs(x) == 2) ? GOLD : BLK;
            else {
                int px = Math.floorMod(x, 6) - 3, pz = Math.floorMod(z, 6) - 3;
                if (Math.abs(px) + Math.abs(pz) <= 1) m = "yellow_wool";
                else if (Math.abs(px) + Math.abs(pz) == 2) m = "black_wool";
            }
            b.set(x, 64, z, m);
        }
        for (int x = -W; x <= W; x++) { int z = 19; if (Math.hypot(x, z) > Layout.HALL_OUTER) b.set(x, 64, z, GOLD); }
        double cx = 0, cz = 26;
        for (int x = -8; x <= 8; x++) for (int z = 18; z <= 34; z++) {
            double d = Math.hypot(x - cx, z - cz);
            if (d <= 7.5 && Math.hypot(x, z) > Layout.HALL_OUTER + 0.5) {
                if (d <= 1.5) b.set(x, 64, z, GOLD);
                else if (d <= 3) b.set(x, 64, z, BLK);
                else if (d <= 4.5) b.set(x, 64, z, "red_wool");
                else if (d <= 5.5) b.set(x, 64, z, GOLD);
                else b.set(x, 64, z, BLK);
            }
        }
        // 卓・椅子まわりの床を濃色にして、遊ぶ場所を分かりやすく
        for (int x = Layout.BJ_X0 - 1; x <= Layout.BJ_X1 + 1; x++) for (int z = Layout.BJ_SEAT_Z - 2; z <= Layout.BJ_BACK_Z + 1; z++) b.set(x, 64, z, ((x + z) & 1) == 0 ? "green_concrete" : "lime_concrete");
        for (int x = Layout.PK_X0 - 1; x <= Layout.PK_X1 + 1; x++) for (int z = Layout.PK_SEAT[0][1] - 2; z <= Layout.PK_SEAT[2][1] + 1; z++) b.set(x, 64, z, ((x + z) & 1) == 0 ? "blue_concrete" : "cyan_concrete");
    }

    // ------------------------------------------------------------------
    static void walls(Blueprint b, int W, int back) {
        int top = Layout.CAS_WALL_TOP;
        for (int sx = -1; sx <= 1; sx += 2) {
            int x = sx * (W + 1);
            for (int z = 8; z <= back; z++) {
                if (Math.hypot(x, z) <= Layout.HALL_OUTER + 1) continue;
                for (int y = 65; y <= top + 1; y++) {
                    String m = RNB;
                    if (y <= 66) m = PBB;
                    else if (y == 67 || y == top) m = GOLD;
                    else if (Math.floorMod(z, 6) == 0) m = GILD;
                    b.set(x, y, z, m);
                }
            }
        }
    }

    static void backWall(Blueprint b, int back) {
        for (int x = -(Layout.CAS_W + 1); x <= Layout.CAS_W + 1; x++) {
            int t = LobbyDesign.vaultTop(Layout.CAS_W, Layout.CAS_WALL_TOP, Layout.CAS_RISE, x);
            for (int y = 65; y <= t; y++) {
                String m = RNB;
                if (y <= 66) m = PBB;
                else if (y == 67) m = GOLD;
                else if (Math.floorMod(x, 6) == 0) m = GILD;
                b.set(x, y, back, m);
            }
        }
        // 奥の壁の紋章(金の円とラッキーブロック)
        for (int x = -6; x <= 6; x++) for (int y = 66; y <= 74; y++) {
            double d = Math.hypot(x, y - 70);
            if (d <= 4.2 && d > 3.2) b.set(x, y, back, GOLD);
            else if (d <= 3.2) b.set(x, y, back, BLK);
        }
        b.set(0, 70, back, "lucky:lucky_block");
    }

    // ------------------------------------------------------------------
    /**
     * スロット筐体(dir=-1: 西壁 / +1: 東壁)。座って遊ぶ。
     * 横から見た図(西壁・プレイヤーは右): 壁 | 本体3マス(背面/空洞/前面) | 張り出し台 | ボタン下段 | 椅子
     *   y=65: 本体+張り出し台(下段ボタン=SPIN/ベット) / y=66: 前面の板(上段ボタン=STOP×3)
     *   y=67..68: リール窓(ガラス・奥の空洞に表示) / y=69: 看板 / y=70: 天板
     */
    static void slotMachine(Blueprint b, int dir, int zc, String accent) {
        int unitFront = Layout.slotUnitFrontX(dir), in = -dir;
        int backX = unitFront + 2 * dir, midX = unitFront + dir;      // 背面・空洞
        String facing = Layout.slotFacing(dir);
        for (int dz = -3; dz <= 3; dz++) {
            int z = zc + dz;
            for (int x : new int[]{backX, midX, unitFront}) {
                for (int y = 65; y <= 70; y++) b.set(x, y, z, BLK);
            }
            // 張り出し台(y=65)
            b.set(Layout.slotDeckX(dir), 65, z, PBB);
            // 前面の金の縁
            if (Math.abs(dz) == 3) for (int y = 66; y <= 70; y++) b.set(unitFront, y, z, GOLD);
        }
        // リール窓: 前面ガラス+空洞(中に表示エンティティが入る)
        for (int dz = -2; dz <= 2; dz++) for (int y = 67; y <= 68; y++) {
            b.set(unitFront, y, zc + dz, "glass");
            b.set(midX, y, zc + dz, "air");
        }
        for (int dz = -3; dz <= 3; dz += 6) for (int y = 67; y <= 68; y++) b.set(midX, y, zc + dz, "air");
        for (int dz = -2; dz <= 2; dz++) { b.set(midX, 69, zc + dz, SEA); b.set(midX, 66, zc + dz, BLK); }
        // 看板
        for (int dz = -2; dz <= 2; dz++) b.set(unitFront, 69, zc + dz, dz == 0 ? accent : (Math.abs(dz) == 1 ? BLK : accent));
        b.set(unitFront, 70, zc, SHROOM);
        // 上段ボタン(STOP×3)と下段ボタン(ベット−/SPIN/ベット＋)
        String[] stopPlate = {"orange_concrete", "orange_concrete", "orange_concrete"};
        String[] lowPlate = {"red_concrete", GOLD, "lime_concrete"};
        for (int k = 0; k < 3; k++) {
            int z = Layout.slotCol(dir, zc, k);
            b.set(unitFront, 66, z, stopPlate[k]);
            b.set(Layout.slotRowBX(dir), 66, z, String.format(BTN, facing));
            b.set(Layout.slotDeckX(dir), 65, z, lowPlate[k]);
            b.set(Layout.slotRowAX(dir), 65, z, String.format(BTN, facing));
        }
        // 椅子(背もたれは壁と反対側=プレイヤーの後ろ)。dir=-1なら高い側は東
        b.set(Layout.slotSeatX(dir), 65, zc, Voxel.stair("dark_oak", in > 0 ? "east" : "west", false));
        b.set(Layout.slotSeatX(dir), 64, zc, "dark_oak_planks");
        // 椅子の脇のランプ
        for (int dz : new int[]{-3, 3}) { b.set(Layout.slotSeatX(dir), 65, zc + dz, GILD); b.set(Layout.slotSeatX(dir), 66, zc + dz, "lantern[hanging=false]"); }
    }

    // ------------------------------------------------------------------
    static void seatStair(Blueprint b, int x, int z, int dz) {
        // dz=+1: 南向きに座る → 背もたれは北 / dz=-1: 北向きに座る → 背もたれは南
        b.set(x, 65, z, Voxel.stair("dark_oak", dz > 0 ? "north" : "south", false));
    }

    static void button(Blueprint b, int x, int z, int dz, String plate, int apronZ) {
        b.set(x, 65, apronZ, plate);
        b.set(x, 65, apronZ - dz, String.format(BTN, dz > 0 ? "north" : "south"));
    }

    /** ブラックジャック: 3席。卓(緑のフェルト)の奥は黒い背景板で、白いカードが読みやすい。 */
    static void blackjack(Blueprint b) {
        int z0 = Layout.BJ_APRON_Z, z1 = Layout.BJ_Z1;
        for (int x = Layout.BJ_X0; x <= Layout.BJ_X1; x++) for (int z = z0; z <= z1; z++) {
            b.set(x, 65, z, z == z0 ? "dark_oak_planks" : "dark_oak_planks");
            b.set(x, 66, z, "green_carpet");
        }
        for (int z = z0; z <= z1; z++) for (int x : new int[]{Layout.BJ_X0, Layout.BJ_X1}) b.set(x, 66, z, "dark_oak_slab[type=bottom]");
        // 背景板(ディーラーの後ろ)
        for (int x = Layout.BJ_X0; x <= Layout.BJ_X1; x++) for (int y = 65; y <= 68; y++) b.set(x, y, Layout.BJ_BACK_Z, y == 68 ? GOLD : BLK);
        for (int x : new int[]{Layout.BJ_X0, Layout.BJ_X1}) { for (int y = 65; y <= 69; y++) b.set(x, y, Layout.BJ_BACK_Z, GOLD); b.set(x, 70, Layout.BJ_BACK_Z, SEA); }
        // 座席ごとに: 椅子 + 5つのボタン(手前の面) 左→右: ベット− / DEAL(HIT) / STAND / DOUBLE / ベット＋
        String[] plate = {"red_concrete", GOLD, "orange_concrete", "purple_concrete", "lime_concrete"};
        for (int sx : Layout.BJ_SEAT_X) {
            seatStair(b, sx, Layout.BJ_SEAT_Z, 1);
            b.set(sx, 64, Layout.BJ_SEAT_Z, "dark_oak_planks");
            for (int k = 0; k < 5; k++) button(b, Layout.btnX(sx, k, 1), Layout.BJ_BTN_Z, 1, plate[k], Layout.BJ_APRON_Z);
        }
    }

    /** ポーカー(テキサスホールデム): 4席。向かい合わせの2席ずつ。 */
    static void poker(Blueprint b) {
        for (int x = Layout.PK_X0; x <= Layout.PK_X1; x++) for (int z = Layout.PK_Z0; z <= Layout.PK_Z1; z++) {
            b.set(x, 65, z, "dark_oak_planks");
            b.set(x, 66, z, "blue_carpet");
        }
        for (int z = Layout.PK_Z0; z <= Layout.PK_Z1; z++) for (int x : new int[]{Layout.PK_X0, Layout.PK_X1}) b.set(x, 66, z, "dark_oak_slab[type=bottom]");
        for (int x = Layout.PK_X0; x <= Layout.PK_X1; x++) for (int z : new int[]{Layout.PK_Z0, Layout.PK_Z1}) if (Math.abs(x) >= 7) b.set(x, 66, z, "dark_oak_slab[type=bottom]");
        // 卓の中央に飾りの金のライン(場のカードの下)
        for (int x = -2; x <= 3; x++) b.set(x, 66, 50, "light_blue_carpet");
        String[] plate = {"red_concrete", "lime_concrete", GOLD, "purple_concrete", "light_blue_concrete"};   // FOLD / CALL / RAISE / ALL-IN / 額
        for (int[] s : Layout.PK_SEAT) {
            seatStair(b, s[0], s[1], s[2]);
            b.set(s[0], 64, s[1], "dark_oak_planks");
            int apron = s[2] > 0 ? Layout.PK_Z0 : Layout.PK_Z1;
            for (int k = 0; k < 5; k++) button(b, Layout.btnX(s[0], k, s[2]), s[1] + s[2], s[2], plate[k], apron);
        }
        // 卓の四隅の金の柱とランプ(低め)
        for (int x : new int[]{Layout.PK_X0, Layout.PK_X1}) for (int z : new int[]{Layout.PK_Z0, Layout.PK_Z1}) { b.fill(x, 66, z, x, 67, z, GOLD); b.set(x, 68, z, SEA); }
    }

    // ------------------------------------------------------------------
    static void cashier(Blueprint b) {
        int z = Layout.CASHIER_Z, wallX = -(Layout.CAS_W + 1);
        for (int dz = -2; dz <= 2; dz++) for (int y = 65; y <= 69; y++) {
            boolean frame = Math.abs(dz) == 2 || y == 65 || y == 69;
            b.set(wallX, y, z + dz, frame ? GOLD : BLK);
        }
        b.set(wallX, 66, z, GOLD);
        b.set(wallX + 1, 66, z, String.format(BTN, "east"));
        for (int dz = -2; dz <= 2; dz += 4) { b.set(wallX + 1, 65, z + dz, GILD); b.set(wallX + 1, 66, z + dz, "lantern[hanging=false]"); }
        for (int dz = -2; dz <= 2; dz++) for (int y = 65; y <= 69; y++) {
            boolean frame = Math.abs(dz) == 2 || y == 65 || y == 69;
            b.set(-wallX, y, z + dz, frame ? GOLD : "blue_concrete");
        }
    }

    // ------------------------------------------------------------------
    static void chandeliers(Blueprint b, int W) {
        for (int[] p : new int[][]{{0, 24}, {0, 41}, {0, 50}, {-11, 41}, {11, 41}}) chandelier(b, p[0], p[1]);
    }

    /** 天井にくっつけた低めの照明(遊ぶ場所の文字や札と重ならない高さ y>=69)。 */
    static void chandelier(Blueprint b, int x, int z) {
        int top = ceil(x);
        int ringY = top - 2;
        for (int y = ringY + 1; y <= top; y++) b.set(x, y, z, CHAIN);
        b.set(x, ringY, z, GOLD);
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) b.set(x + d[0], ringY, z + d[1], GOLD);
        for (int[] d : new int[][]{{2, 0}, {-2, 0}, {0, 2}, {0, -2}}) { b.set(x + d[0], ringY, z + d[1], GOLD); b.set(x + d[0], ringY - 1, z + d[1], SEA); }
        for (int[] d : new int[][]{{1, 1}, {-1, 1}, {1, -1}, {-1, -1}}) b.set(x + d[0], ringY - 1, z + d[1], SHROOM);
        b.set(x, ringY - 1, z, SEA);
    }

    static void pillars(Blueprint b, int W) {
        for (int[] p : new int[][]{{-10, 24}, {10, 24}, {-13, 56}, {13, 56}}) {
            b.fill(p[0], 65, p[1], p[0], 69, p[1], "quartz_pillar[axis=y]");
            b.set(p[0], 65, p[1], PBB);
            b.set(p[0], 66, p[1], GOLD);
            b.set(p[0], 69, p[1], GOLD);
        }
    }

    static void lounge(Blueprint b) {
        // ジャックポット台座(入口の円形模様の中心)
        int cx = 0, cz = 26;
        b.disc(cx, cz, 2.5, 65, 65, GOLD);
        b.disc(cx, cz, 1.6, 66, 66, BLK);
        b.set(cx, 67, cz, "lucky:lucky_block");
        for (int[] d : new int[][]{{2, 0}, {-2, 0}, {0, 2}, {0, -2}}) b.set(cx + d[0], 66, cz + d[1], SEA);
        // 丸テーブル(装飾)
        for (int[] t : new int[][]{{-10, 41}, {10, 41}}) {
            b.set(t[0], 65, t[1], "dark_oak_fence");
            b.set(t[0], 66, t[1], "dark_oak_fence");
            b.disc(t[0], t[1], 1.5, 67, 67, "dark_oak_planks");
            b.set(t[0], 68, t[1], "red_candle[candles=3,lit=true]");
        }
    }
}
