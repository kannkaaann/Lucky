package jp.luckylobby;

/**
 * カジノ棟の内装(純Java)。赤い絨毯の床、金の柱、シャンデリア、スロットマシン8台、
 * ブラックジャック台、ビデオポーカーのカウンター、出納窓口。すべて自作の形状。
 * ボタンはすべて「壁(筐体・カウンターの垂直な面)」に取り付ける。
 */
final class CasinoDesign {
    private CasinoDesign() {}

    static final String GOLD = "gold_block", PBB = "polished_blackstone_bricks", BLK = "black_concrete", GILD = "gilded_blackstone",
            SEA = "sea_lantern", SHROOM = "shroomlight", RNB = "red_nether_bricks", CHAIN = "chain[axis=y]";
    static final String[] ACCENT = {"red_concrete", "blue_concrete", "purple_concrete", "lime_concrete"};

    static void build(Blueprint b) {
        final int W = Layout.CAS_W, back = Layout.CAS_BACK_WALL_Z;
        floor(b, W, back);
        walls(b, W, back);
        // スロットマシン(西壁: 東向き / 東壁: 西向き)
        for (int i = 0; i < Layout.SLOT_Z.length; i++) {
            slotMachine(b, -1, Layout.SLOT_Z[i], ACCENT[i]);
            slotMachine(b, +1, Layout.SLOT_Z[i], ACCENT[(i + 2) % 4]);
        }
        blackjack(b);
        poker(b, back);
        cashier(b);
        chandeliers(b, W);
        pillars(b, W);
        lounge(b);
    }

    // ------------------------------------------------------------------
    static void floor(Blueprint b, int W, int back) {
        for (int x = -W; x <= W; x++) for (int z = 8; z <= back - 1; z++) {
            if (Math.hypot(x, z) <= Layout.HALL_OUTER) continue;
            String m = "red_wool";
            // 金の縁取り(壁際)
            if (Math.abs(x) == W) m = "black_wool";
            else if (Math.abs(x) == W - 1 || z == back - 1) m = GOLD;
            // 中央の黒い通路と菱形
            else if (Math.abs(x) <= 2) m = (Math.abs(x) == 2) ? GOLD : BLK;
            else {
                // 菱形モチーフ(5マス周期)
                int px = Math.floorMod(x, 6) - 3, pz = Math.floorMod(z, 6) - 3;
                if (Math.abs(px) + Math.abs(pz) <= 1) m = "yellow_wool";
                else if (Math.abs(px) + Math.abs(pz) == 2) m = "black_wool";
            }
            b.set(x, 64, z, m);
        }
        // 入口の金の帯
        for (int x = -W; x <= W; x++) { int z = 19; if (Math.hypot(x, z) > Layout.HALL_OUTER) b.set(x, 64, z, GOLD); }
        // 中央のメダリオン(円形の模様)
        double cx = 0, cz = 26;
        for (int x = -8; x <= 8; x++) for (int z = 18; z <= 34; z++) {
            double d = Math.hypot(x - cx, z - cz);
            if (d <= 7.5 && Math.hypot(x, z) > Layout.HALL_OUTER + 0.5) {
                if (d <= 1.5) b.set(x, 64, z, GOLD);
                else if (d <= 3) b.set(x, 64, z, BLK);
                else if (d <= 4.5) b.set(x, 64, z, "red_wool");
                else if (d <= 5.5) b.set(x, 64, z, GOLD);
                else if (d <= 7.5) b.set(x, 64, z, BLK);
            }
        }
    }

    // ------------------------------------------------------------------
    static void walls(Blueprint b, int W, int back) {
        for (int sx = -1; sx <= 1; sx += 2) {
            int x = sx * (W + 1);
            for (int z = 8; z <= back; z++) {
                if (Math.hypot(x, z) <= Layout.HALL_OUTER + 1) continue;
                for (int y = 65; y <= Layout.CAS_WALL_TOP + 1; y++) {
                    String m = RNB;
                    if (y <= 66) m = PBB;
                    else if (y == 67 || y == Layout.CAS_WALL_TOP) m = GOLD;
                    else if (Math.floorMod(z, 6) == 0) m = GILD;
                    b.set(x, y, z, m);
                }
            }
        }
        for (int x = -(W + 1); x <= W + 1; x++) {
            int top = LobbyDesign.vaultTop(W, Layout.CAS_WALL_TOP, 5, x);
            for (int y = 65; y <= top; y++) {
                String m = RNB;
                if (y <= 66) m = PBB;
                else if (y == 67) m = GOLD;
                else if (Math.floorMod(x, 6) == 0) m = GILD;
                b.set(x, y, back, m);
            }
        }
    }

    // ------------------------------------------------------------------
    /** dir=-1: 西壁の筐体(前面は東向き) / +1: 東壁の筐体(前面は西向き)。 */
    static void slotMachine(Blueprint b, int dir, int zc, String accent) {
        int wallX = dir * (Layout.CAS_W + 1);            // 壁
        int in = -dir;                                  // 室内へ向かう向き(+1=東)
        int backX = wallX + in;                          // 筐体の最奥
        int midX = backX + in, frontX = backX + 2 * in;   // 中・前面
        String facing = in > 0 ? "east" : "west";
        // 本体(奥行3 x 幅5 x 高さ)
        for (int dz = -2; dz <= 2; dz++) {
            int z = zc + dz;
            for (int k = 0; k < 3; k++) {
                int x = backX + k * in;
                b.fill(x, 65, z, x, 66, z, k == 2 ? PBB : BLK);       // 台座
                b.fill(x, 67, z, x, 71, z, k == 2 ? BLK : BLK);       // 胴体
                b.fill(x, 72, z, x, 72, z, GOLD);                    // 天板の帯
                b.fill(x, 73, z, x, 73, z, BLK);
            }
            // 前面の飾り(左右の縁だけ金)
            if (Math.abs(dz) == 2) b.fill(frontX, 67, z, frontX, 71, z, GOLD);
        }
        // リール窓: 前面をガラスに、中をくり抜いて光源を入れる
        for (int dz = -1; dz <= 1; dz++) for (int y = 68; y <= 70; y++) {
            int z = zc + dz;
            b.set(frontX, y, z, "glass");
            b.set(midX, y, z, "air");
        }
        for (int dz = -1; dz <= 1; dz++) { b.set(midX, 71, zc + dz, SEA); b.set(midX, 67, zc + dz, "black_concrete"); }
        // 操作盤(前面の垂直な壁にボタン): 左=ベット− / 中央=SPIN / 右=ベット＋
        // 前面の2段(y=66)にプレートを置く。ボタンは前面の手前(frontX+in)に付く
        int bx = frontX + in;
        // 操作盤の向き: 筐体の左右(南北方向)。dir=-1(西壁,東向き)のとき、プレイヤーから見て右は南(+z)
        String[] plate = {"red_concrete", GOLD, "lime_concrete"};
        for (int k = 0; k < 3; k++) {
            int pzk = Layout.slotButtonZ(dir, zc, k);
            b.set(frontX, 66, pzk, plate[k]);
            b.set(bx, 66, pzk, "stone_button[face=wall,facing=" + facing + "]");
        }
        // 上の看板
        for (int dz = -2; dz <= 2; dz++) b.set(frontX, 72, zc + dz, dz == 0 ? accent : GOLD);
        for (int dz = -2; dz <= 2; dz++) b.set(frontX, 73, zc + dz, Math.abs(dz) == 2 ? GOLD : accent);
        b.set(frontX, 74, zc, SHROOM);
        // 筐体の両脇に小さな柱ランプ
        for (int dz : new int[]{-3, 3}) { b.set(backX + in, 65, zc + dz, GILD); b.set(backX + in, 66, zc + dz, "lantern[hanging=false]"); }
    }

    // ------------------------------------------------------------------
    /** ブラックジャック台: x=BJ_X0..BJ_X1, z=BJ_Z0..BJ_Z0+4 の2段カウンター。ボタンは北面(z=BJ_Z0-1)。 */
    static void blackjack(Blueprint b) {
        int z0 = Layout.BJ_Z0, z1 = z0 + 4;
        for (int x = Layout.BJ_X0; x <= Layout.BJ_X1; x++) for (int z = z0; z <= z1; z++) {
            boolean rim = x == Layout.BJ_X0 || x == Layout.BJ_X1 || z == z0 || z == z1;
            b.set(x, 65, z, rim ? "dark_oak_planks" : "polished_blackstone");
            b.set(x, 66, z, rim ? "dark_oak_planks" : "polished_blackstone");
            b.set(x, 67, z, rim ? "dark_oak_slab[type=bottom]" : "green_carpet");
        }
        for (int x = Layout.BJ_X0; x <= Layout.BJ_X1; x += 2) { b.set(x, 65, z0 - 0, "dark_oak_planks"); }
        // 金の角柱とランプ
        for (int x : new int[]{Layout.BJ_X0, Layout.BJ_X1}) for (int z : new int[]{z0, z1}) {
            b.fill(x, 65, z, x, 68, z, GOLD);
            b.set(x, 69, z, SEA);
        }
        // ボタン板(北面の前面ブロックを色分け)+ボタン
        int[] bx = Layout.BJ_BTN_X;
        String[] plate = {"red_concrete", "lime_concrete", GOLD, "yellow_concrete", "orange_concrete", "purple_concrete"};
        for (int i = 0; i < bx.length; i++) {
            b.set(bx[i], 66, z0, plate[i]);
            b.set(bx[i], 66, z0 - 1, "stone_button[face=wall,facing=north]");
        }
        // 足元の飾り(椅子)
        for (int x = -5; x <= 5; x += 2) { b.set(x, 65, z1 + 2, "spruce_stairs[facing=north,half=bottom]"); }
    }

    // ------------------------------------------------------------------
    /** ビデオポーカー: 奥の壁際に幅25のカウンター。ボタンはカウンターの北面(z=POKER_Z0-1)。 */
    static void poker(Blueprint b, int back) {
        int z0 = Layout.POKER_Z0;
        for (int x = -12; x <= 12; x++) for (int z = z0; z <= back - 1; z++) {
            b.set(x, 65, z, "dark_oak_planks");
            b.set(x, 66, z, z == z0 ? "dark_oak_planks" : "polished_blackstone");
        }
        for (int x = -12; x <= 12; x++) b.set(x, 67, z0, "dark_oak_slab[type=bottom]");
        // 壁面のスクリーン(青い額縁 + 黒の画面)
        for (int x = -11; x <= 11; x++) for (int y = 68; y <= 76; y++) {
            int top = LobbyDesign.vaultTop(Layout.CAS_W, Layout.CAS_WALL_TOP, 5, x);
            if (y > top - 2) continue;
            boolean frame = Math.abs(x) == 11 || y == 68 || y == 76 || y == top - 2;
            b.set(x, y, back, frame ? GOLD : (y <= 72 ? "blue_concrete" : BLK));
        }
        int[] hold = Layout.POKER_HOLD_X;
        for (int x : hold) { b.set(x, 66, z0, "white_concrete"); b.set(x, 66, z0 - 1, "stone_button[face=wall,facing=north]"); }
        int[] ctl = Layout.POKER_CTL_X;
        String[] plate = {"red_concrete", GOLD, "lime_concrete"};
        for (int i = 0; i < 3; i++) { b.set(ctl[i], 66, z0, plate[i]); b.set(ctl[i], 66, z0 - 1, "stone_button[face=wall,facing=north]"); }
        // 角柱
        for (int x : new int[]{-12, 12}) { b.fill(x, 65, z0, x, 69, z0, GOLD); b.set(x, 70, z0, SEA); }
    }

    // ------------------------------------------------------------------
    /** 出納窓口(西壁寄り・入口付近): 壁面に金のプレートとボタン。 */
    static void cashier(Blueprint b) {
        int z = Layout.CASHIER_Z, wallX = -(Layout.CAS_W + 1);
        for (int dz = -2; dz <= 2; dz++) for (int y = 65; y <= 70; y++) {
            boolean frame = Math.abs(dz) == 2 || y == 65 || y == 70;
            b.set(wallX, y, z + dz, frame ? GOLD : "black_concrete");
        }
        b.set(wallX, 66, z, GOLD);
        b.set(wallX + 1, 66, z, "stone_button[face=wall,facing=east]");
        for (int dz = -2; dz <= 2; dz += 4) { b.set(wallX + 1, 65, z + dz, GILD); b.set(wallX + 1, 66, z + dz, "lantern[hanging=false]"); }
        // 反対側の壁にも同じ飾り(ここはボタンなし)
        for (int dz = -2; dz <= 2; dz++) for (int y = 65; y <= 70; y++) {
            boolean frame = Math.abs(dz) == 2 || y == 65 || y == 70;
            b.set(-wallX, y, z + dz, frame ? GOLD : "blue_concrete");
        }
    }

    // ------------------------------------------------------------------
    static void chandeliers(Blueprint b, int W) {
        int[][] pos = {{0, 24}, {0, 40}, {0, 50}, {-9, 33}, {9, 33}};
        for (int[] p : pos) chandelier(b, p[0], p[1], W);
    }

    static void chandelier(Blueprint b, int x, int z, int W) {
        int top = LobbyDesign.vaultTop(W, Layout.CAS_WALL_TOP, 5, x) - 2;   // 天井の最下段(空気の最上段)
        int ringY = top - 5;
        for (int y = ringY + 1; y <= top; y++) b.set(x, y, z, CHAIN);
        b.set(x, ringY, z, GOLD);
        for (int[] d : new int[][]{{2, 0}, {-2, 0}, {0, 2}, {0, -2}}) {
            b.set(x + d[0], ringY, z + d[1], GOLD);
            b.set(x + d[0], ringY - 1, z + d[1], SEA);
        }
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) b.set(x + d[0], ringY, z + d[1], GOLD);
        for (int[] d : new int[][]{{1, 1}, {-1, 1}, {1, -1}, {-1, -1}}) b.set(x + d[0], ringY - 1, z + d[1], SHROOM);
        b.set(x, ringY - 1, z, SEA);
        b.set(x, ringY - 2, z, GOLD);
    }

    // ------------------------------------------------------------------
    static void pillars(Blueprint b, int W) {
        // 通路沿いの金の柱(中央の遊技エリアを囲む)
        for (int[] p : new int[][]{{-9, 24}, {9, 24}, {-9, 48}, {9, 48}}) {
            b.fill(p[0], 65, p[1], p[0], 73, p[1], "quartz_pillar[axis=y]");
            b.set(p[0], 65, p[1], PBB);
            b.set(p[0], 73, p[1], GOLD);
            b.set(p[0], 66, p[1], GOLD);
        }
    }

    // ------------------------------------------------------------------
    /** ラウンジ(装飾): 丸テーブルとキャンドル。ジャックポット像(ラッキーブロック)。 */
    static void lounge(Blueprint b) {
        // ジャックポット台座(ブラックジャック台の背後に1つ)
        int cx = 0, cz = 46;
        b.disc(cx, cz, 2.5, 65, 65, GOLD);
        b.disc(cx, cz, 1.6, 66, 66, BLK);
        b.set(cx, 67, cz, "lucky:lucky_block");
        for (int[] d : new int[][]{{2, 0}, {-2, 0}, {0, 2}, {0, -2}}) { b.set(cx + d[0], 66, cz + d[1], SEA); }
        // 丸テーブル
        for (int[] t : new int[][]{{-9, 41}, {9, 41}}) {
            b.set(t[0], 65, t[1], "dark_oak_fence");
            b.set(t[0], 66, t[1], "dark_oak_fence");
            b.disc(t[0], t[1], 1.5, 67, 67, "dark_oak_planks");
            b.set(t[0], 68, t[1], "red_candle[candles=3,lit=true]");
            for (int[] d : new int[][]{{2, 0}, {-2, 0}, {0, 2}, {0, -2}}) b.set(t[0] + d[0], 65, t[1] + d[1], "spruce_stairs[facing=north,half=bottom]");
        }
    }
}
