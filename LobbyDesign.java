package jp.luckylobby;

import java.util.Random;

/**
 * ロビー建築(純Java)。中央の円形ドームホール + 北のゲームコンソール棟 + 南のカジノ棟 + 浮島の庭。
 * すべて自作の幾何(円・楕円・柱・アーチ)から生成する。既存ワールド/Mapのデータは一切使わない。
 */
public final class LobbyDesign {
    private LobbyDesign() {}

    public static final int X0 = -48, X1 = 48, Y0 = 44, Y1 = 98, Z0 = -52, Z1 = 70;

    // ---- 素材 ----
    static final String SQ = "smooth_quartz", QB = "quartz_block", QBR = "quartz_bricks", QP = "quartz_pillar[axis=y]",
            CQ = "chiseled_quartz_block", GOLD = "gold_block", PBB = "polished_blackstone_bricks", PB = "polished_blackstone",
            DST = "deepslate_tiles", BLK = "black_concrete", COPPER = "oxidized_cut_copper", GLASS = "light_blue_stained_glass",
            SEA = "sea_lantern", GILD = "gilded_blackstone", CHAIN = "chain[axis=y]";

    public static Blueprint create() {
        Blueprint b = new Blueprint(X0, Y0, Z0, X1, Y1, Z1);
        island(b);
        wing(b, Layout.CON_W, -1, Layout.CON_BACK_WALL_Z, 72, 4, "stone_bricks", COPPER, "spruce_planks");
        wing(b, Layout.CAS_W, +1, Layout.CAS_BACK_WALL_Z, Layout.CAS_WALL_TOP, Layout.CAS_RISE, "red_nether_bricks", COPPER, "dark_oak_planks");
        rotunda(b);
        apron(b);
        rotundaInterior(b);
        consoleHall(b);
        CasinoDesign.build(b);
        garden(b);
        return b;
    }

    // ==================================================================
    // 浮島
    // ==================================================================
    static void island(Blueprint b) {
        double a = 44, c = 58, cz = 8;
        Random r = new Random(7);
        for (int x = X0; x <= X1; x++) for (int z = Z0; z <= Z1; z++) {
            double e = Math.pow(x / a, 2) + Math.pow((z - cz) / c, 2);
            if (e > 1) continue;
            double edge = 1 - Math.sqrt(e);
            int depth = 1 + (int) (17 * Math.pow(edge, 0.75));
            b.set(x, 63, z, "grass_block");
            for (int k = 1; k <= depth; k++) {
                int y = 63 - k;
                String m = k <= 2 ? "dirt" : (r.nextInt(5) == 0 ? "andesite" : r.nextInt(7) == 0 ? "cobblestone" : "stone");
                if (k > depth - 2 && depth > 5) m = r.nextBoolean() ? "deepslate" : "cobbled_deepslate";
                b.set(x, y, z, m);
            }
        }
    }

    // ==================================================================
    // 翼(北・南): 側壁 + 樽型ヴォールト屋根
    // dir=-1 北 / +1 南。内側の半幅 W、壁高 wallTop、屋根の盛り上がり rise
    // ==================================================================
    static int vaultTop(int W, int wallTop, int rise, int x) {
        double t = x / (W + 1.0);
        return wallTop + 1 + (int) Math.round(rise * Math.sqrt(Math.max(0, 1 - t * t)));
    }

    static void wing(Blueprint b, int W, int dir, int endZ, int wallTop, int rise, String wallMat, String roofMat, String underMat) {
        int zMin = Math.min(0, endZ), zMax = Math.max(0, endZ);
        for (int z = zMin; z <= zMax; z++) for (int x = -(W + 1); x <= W + 1; x++) {
            if (Math.hypot(x, z) <= Layout.HALL_OUTER) continue;      // 円形ホール内は円形ホール側が作る
            boolean side = Math.abs(x) == W + 1, end = z == endZ;
            int top = vaultTop(W, wallTop, rise, x);
            b.set(x, 63, z, "stone_bricks");
            b.set(x, 64, z, PBB);
            if (side || end) {
                for (int y = 65; y <= (side ? wallTop + 1 : top); y++) b.set(x, y, z, wallMat);
                if (end && !side) for (int y = 65; y <= top; y++) b.set(x, y, z, wallMat);
            } else {
                b.set(x, top, z, roofMat);
                b.set(x, top - 1, z, underMat);
                for (int y = 65; y <= top - 2; y++) b.carve(x, y, z);
            }
        }
        // 外壁の付け柱(外側)と帯
        for (int z = zMin; z <= zMax; z++) {
            if (Math.hypot(W + 1, z) <= Layout.HALL_OUTER + 1) continue;
            for (int sx = -1; sx <= 1; sx += 2) {
                int x = sx * (W + 2);
                boolean pil = Math.floorMod(z, 6) == 0 && z != endZ;
                if (pil) { for (int y = 65; y <= wallTop + 1; y++) b.set(x, y, z, QP); b.set(x, wallTop + 2, z, CQ); b.set(x, 65, z, PBB); }
                b.set(x, 64, z, PBB);
            }
        }
    }

    // ==================================================================
    // 中央ホール(円形・ドーム)
    // ==================================================================
    static double ang(double x, double z) { double a = Math.toDegrees(Math.atan2(z, x)); return a < 0 ? a + 360 : a; }
    static double angDiff(double a, double b) { double d = Math.abs(a - b) % 360; return d > 180 ? 360 - d : d; }

    static void rotunda(Blueprint b) {
        final double RI = Layout.HALL_INNER, RO = Layout.HALL_OUTER;
        final int top = Layout.HALL_WALL_TOP;
        // 床と基礎
        for (int x = -19; x <= 19; x++) for (int z = -19; z <= 19; z++) {
            double d = Math.hypot(x, z);
            if (d > RO + 1.2) continue;
            b.set(x, 63, z, "stone_bricks");
            if (d <= RO) b.set(x, 64, z, SQ);
        }
        // 外壁リング
        b.ring(0, 0, RI, RO, 65, top, SQ);
        b.ring(0, 0, RO - 1.2, RO + 0.6, 65, 66, PBB);                 // 巾木(外側へ少し張り出す)
        // コーニス(軒の張り出し)
        b.ring(0, 0, RI, RO + 1.4, top, top, QBR);
        b.ring(0, 0, RO, RO + 1.4, top - 1, top - 1, GOLD);
        // 外側の付け柱
        for (int k = 0; k < 24; k++) {
            double a = Math.toRadians(k * 15 + 7.5);
            int x = (int) Math.round(Math.cos(a) * (RO + 0.6)), z = (int) Math.round(Math.sin(a) * (RO + 0.6));
            for (int y = 65; y <= top - 2; y++) b.set(x, y, z, QP);
        }
        // ドーム(楕円体の殻): 内側は石英、外側は緑青の銅 + 金のリブ
        final double cy = top + 0.5, hy = 12.5, ho = 14.5;
        for (int y = top + 1; y <= (int) (cy + ho) + 1; y++) for (int x = -19; x <= 19; x++) for (int z = -19; z <= 19; z++) {
            double d = Math.hypot(x, z);
            double inner = Math.pow(d / RI, 2) + Math.pow((y - cy) / hy, 2);
            double outer = Math.pow(d / (RO + 0.4), 2) + Math.pow((y - cy) / ho, 2);
            if (outer > 1) continue;
            if (inner <= 1) { b.carve(x, y, z); continue; }
            boolean rib = false;
            if (outer > 0.9) {
                double a = ang(x, z), step = 22.5, rem = Math.abs(((a % step) + step) % step);
                double tdist = d * Math.toRadians(Math.min(rem, step - rem));
                rib = tdist <= 0.75;
            }
            b.set(x, y, z, rib ? GOLD : (outer > 0.93 ? COPPER : (inner < 1.15 ? QBR : SQ)));
        }
        // 天窓(オキュラス)
        for (int y = 86; y <= 96; y++) for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) {
            double d = Math.hypot(x, z);
            if (d <= 3.3 && y >= 88) b.carve(x, y, z);
        }
        for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) {
            double d = Math.hypot(x, z);
            if (d <= 3.3) b.set(x, 93, z, GLASS);
            else if (d <= 4.6) { b.set(x, 93, z, GOLD); }
        }
        // 内部を確実に空ける(ホール内の円柱状の空間: 壁の内側〜ドーム下)
        for (int y = 65; y <= top; y++) for (int x = -16; x <= 16; x++) for (int z = -16; z <= 16; z++)
            if (Math.hypot(x, z) <= RI) b.carve(x, y, z);

        // 北・南の大アーチ(各棟への入口)
        arch(b, -1);
        arch(b, +1);
        // 窓(斜め4か所): 高い縦長のガラス
        for (double wa : new double[]{30, 150, 210, 330}) {
            for (int y = 68; y <= 76; y++) for (int x = -19; x <= 19; x++) for (int z = -19; z <= 19; z++) {
                double d = Math.hypot(x, z);
                if (d <= RI || d > RO) continue;
                double tdist = d * Math.toRadians(angDiff(ang(x, z), wa));
                int half = y >= 75 ? 1 : 2;     // 上へ向かって細くなるアーチ窓
                if (tdist <= half + 0.3) b.set(x, y, z, GLASS);
            }
        }
    }

    /** 中央ホールの大アーチ(幅13)。dir=-1 北 / +1 南。 */
    static void arch(Blueprint b, int dir) {
        for (int x = -7; x <= 7; x++) for (int z = 12; z <= 20; z++) for (int y = 65; y <= 80; y++) {
            double ax = Math.abs(x) - 0.0;
            double lim = 72 + 5.2 * Math.sqrt(Math.max(0, 1 - Math.pow(ax / 6.9, 2)));
            double dd = Math.hypot(x, dir * z);
            boolean inRing = dd > Layout.HALL_INNER - 1 && dd <= Layout.HALL_OUTER + 1.2;   // 円形ホールの壁の厚みだけを切る(隣の棟の屋根は削らない)
            boolean cut = inRing && Math.abs(x) <= 6 && y <= lim;
            if (cut) b.carve(x, y, dir * z);
        }
        // 縁取り: アーチの内側のライン(金)
        for (int x = -7; x <= 7; x++) for (int y = 65; y <= 80; y++) {
            double lim = 72 + 5.2 * Math.sqrt(Math.max(0, 1 - Math.pow(Math.abs(x) / 6.9, 2)));
            boolean edge = Math.abs(x) == 7 || (Math.abs(x) <= 6 && y > lim && y <= lim + 1.2);
            if (!edge) continue;
            for (int z = 12; z <= 20; z++) {
                int zz = dir * z;
                double d = Math.hypot(x, zz);
                if (d > Layout.HALL_INNER - 0.5 && d <= Layout.HALL_OUTER + 0.3 && !b.isAir(x, y, zz)) b.set(x, y, zz, y > 77 ? GOLD : QBR);
            }
        }
    }

    // ==================================================================
    // 外周の舗装(建物の周り4マス)
    // ==================================================================
    static void apron(Blueprint b) {
        boolean[][] solid = new boolean[X1 - X0 + 1][Z1 - Z0 + 1];
        for (int x = X0; x <= X1; x++) for (int z = Z0; z <= Z1; z++) solid[x - X0][z - Z0] = !b.isAir(x, 66, z);
        for (int x = X0; x <= X1; x++) for (int z = Z0; z <= Z1; z++) {
            if (!b.isAir(x, 64, z) || !b.get(x, 63, z).equals("grass_block")) continue;
            boolean near = false;
            for (int dx = -5; dx <= 5 && !near; dx++) for (int dz = -5; dz <= 5 && !near; dz++) {
                int xx = x + dx - X0, zz = z + dz - Z0;
                if (xx < 0 || zz < 0 || xx >= solid.length || zz >= solid[0].length) continue;
                if (solid[xx][zz] && dx * dx + dz * dz <= 27) near = true;
            }
            if (near) {
                b.set(x, 63, z, "stone_bricks");
                b.set(x, 64, z, ((x + z) & 1) == 0 ? "polished_andesite" : "stone_bricks");
            }
        }
    }

    // ==================================================================
    // 中央ホールの内装
    // ==================================================================
    static final String[] PAD_MAT = {"red_concrete", "blue_concrete", "lime_concrete", "yellow_concrete"};

    static void rotundaInterior(Blueprint b) {
        final double RI = Layout.HALL_INNER;
        // --- 床の模様 ---
        for (int x = -16; x <= 16; x++) for (int z = -16; z <= 16; z++) {
            double d = Math.hypot(x, z);
            if (d > RI) continue;
            String m = ((x + z) & 1) == 0 ? QB : SQ;
            double a = ang(x, z);
            if (d > 14.2) m = GOLD;
            else if (d > 13.2) m = PBB;
            else if (d > 12.4) m = GOLD;
            else if (d <= 1.7) m = GOLD;
            else if (d <= 2.8) m = BLK;
            else if (d <= 6.4) {
                // 8方向の光条
                double rem = angDiff(a % 45, 0) ;
                double tdist = d * Math.toRadians(Math.min(rem, 45 - rem));
                if (tdist <= 0.7) m = GOLD; else if (d > 5.5) m = BLK;
            } else if (d <= 7.2) m = GOLD;
            // 南北の通路(黒 + 金縁)
            if (d > 7.2 && d <= 12.4 && Math.abs(x) <= 3) m = Math.abs(x) == 3 ? GOLD : ((z & 1) == 0 ? BLK : "gray_concrete");
            b.set(x, 64, z, m);
        }
        // --- チームパッド ---
        for (int[] p : Layout.PADS) {
            int kind = p[2];
            String m = kind >= 0 ? PAD_MAT[kind] : kind == -2 ? "gray_concrete" : "white_concrete";
            for (int x = p[0] - 4; x <= p[0] + 4; x++) for (int z = p[1] - 4; z <= p[1] + 4; z++) {
                double d = Math.hypot(x - p[0], z - p[1]);
                if (d <= Layout.PAD_RADIUS) b.set(x, 64, z, m);
                else if (d <= Layout.PAD_RADIUS + 0.9) b.set(x, 64, z, GOLD);
            }
        }
        // --- 柱(15度おき)と壁面の装飾 ---
        double[] bannerAng = new double[Layout.PADS.length];
        for (int i = 0; i < bannerAng.length; i++) bannerAng[i] = ang(Layout.PADS[i][0], Layout.PADS[i][1]);
        for (int k = 0; k < 24; k++) {
            double a = k * 15.0 + 7.5;
            boolean skip = false;
            if (angDiff(a, 90) < 26 || angDiff(a, 270) < 26) skip = true;       // 大アーチ
            for (double ba : bannerAng) if (angDiff(a, ba) < 9) skip = true;       // 旗
            if (skip) continue;
            int x = (int) Math.round(Math.cos(Math.toRadians(a)) * 15.0), z = (int) Math.round(Math.sin(Math.toRadians(a)) * 15.0);
            for (int y = 65; y <= 77; y++) b.set(x, y, z, QP);
            b.set(x, 65, z, PBB); b.set(x, 66, z, QBR);
            b.set(x, 77, z, CQ); b.set(x, 78, z, GOLD);
        }
        // 壁の帯(金のライン)
        b.ring(0, 0, RI - 0.6, RI + 0.2, 66, 66, GOLD);
        b.ring(0, 0, RI - 0.6, RI + 0.2, 78, 78, GOLD);
        // 旗(チームカラーの縦長パネル)
        for (int i = 0; i < Layout.PADS.length; i++) {
            int kind = Layout.PADS[i][2];
            String m = kind >= 0 ? PAD_MAT[kind] : kind == -2 ? "gray_concrete" : "white_concrete";
            double a = bannerAng[i];
            for (int t = -2; t <= 2; t++) for (int y = 67; y <= 75; y++) {
                double r = 15.1;
                int x = (int) Math.round(Math.cos(Math.toRadians(a)) * r - t * Math.sin(Math.toRadians(a)));
                int z = (int) Math.round(Math.sin(Math.toRadians(a)) * r + t * Math.cos(Math.toRadians(a)));
                boolean frame = Math.abs(t) == 2 || y == 67 || y == 75;
                b.set(x, y, z, frame ? GOLD : m);
            }
        }
        // --- シャンデリア(オキュラスから吊る) ---
        for (int k = 0; k < 8; k++) {
            double a = Math.toRadians(k * 45);
            int x = (int) Math.round(Math.cos(a) * 5), z = (int) Math.round(Math.sin(a) * 5);
            for (int y = 83; y <= 90; y++) b.set(x, y, z, CHAIN);
        }
        b.ring(0, 0, 4.2, 5.6, 82, 82, GOLD);
        for (int k = 0; k < 16; k++) {
            double a = Math.toRadians(k * 22.5 + 11);
            int x = (int) Math.round(Math.cos(a) * 5), z = (int) Math.round(Math.sin(a) * 5);
            b.set(x, 81, z, SEA);
        }
        b.ring(0, 0, 1.2, 2.6, 79, 79, GOLD);
        for (int k = 0; k < 8; k++) {
            double a = Math.toRadians(k * 45 + 22);
            int x = (int) Math.round(Math.cos(a) * 2), z = (int) Math.round(Math.sin(a) * 2);
            b.set(x, 78, z, SEA);
        }
        for (int y = 80; y <= 90; y++) b.set(0, y, 0, CHAIN);
        b.set(0, 79, 0, SEA); b.set(0, 78, 0, GOLD);
        // 上部のリング照明(ドームの内側)
        for (int k = 0; k < 24; k++) {
            double a = Math.toRadians(k * 15);
            int x = (int) Math.round(Math.cos(a) * 15.0), z = (int) Math.round(Math.sin(a) * 15.0);
            if (b.isAir(x, 79, z)) b.set(x, 79, z, SEA);
        }
    }

    // ==================================================================
    // ゲームコンソール棟の内装
    // ==================================================================
    static void consoleHall(Blueprint b) {
        final int W = Layout.CON_W, back = Layout.CON_BACK_WALL_Z;
        // 床: 黒と濃灰の市松 + 赤い絨毯の通路
        for (int x = -W; x <= W; x++) for (int z = back + 1; z <= -8; z++) {
            if (Math.hypot(x, z) <= Layout.HALL_OUTER) continue;
            String m = ((x + z) & 1) == 0 ? PBB : "polished_deepslate";
            if (Math.abs(x) <= 2) m = "red_concrete"; else if (Math.abs(x) == 3) m = GOLD;
            b.set(x, 64, z, m);
        }
        // 奥の壁(コントロールウォール)
        for (int x = -W; x <= W; x++) {
            int top = vaultTop(W, 72, 4, x);
            for (int y = 65; y <= top; y++) b.set(x, y, back, DST);
            b.set(x, 65, back, PBB);
            b.set(x, 71, back, GILD);
        }
        // 画面(情報パネル)
        for (int x = -8; x <= 8; x++) for (int y = 72; y <= 75; y++) {
            if (y > vaultTop(W, 72, 4, x) - 2) continue;
            boolean frame = Math.abs(x) == 8 || y == 72 || y == vaultTop(W, 72, 4, x) - 2 || y == 75;
            b.set(x, y, back, frame ? GOLD : BLK);
        }
        // ボタンの台(3x3のプレート)。中央のブロックの色で機能を示す
        for (int i = 0; i < 3; i++) plate(b, Layout.CON_MODE_X[i], Layout.CON_ROW_A, i == 0 ? "lime_concrete" : i == 1 ? "red_concrete" : "yellow_concrete");
        plate(b, Layout.CON_START_X, Layout.CON_ROW_A, "emerald_block");
        plate(b, Layout.CON_STOP_X, Layout.CON_ROW_A, "redstone_block");
        for (int x : Layout.CON_SET_X) plate(b, x, Layout.CON_ROW_B, "light_blue_concrete");
        // 側壁の柱と梁、窓
        for (int sx = -1; sx <= 1; sx += 2) {
            int cx = sx * (W - 1);
            for (int z = -20; z >= -38; z -= 6) {
                for (int y = 65; y <= 72; y++) b.set(cx, y, z, QP);
                b.set(cx, 65, z, PBB); b.set(cx, 72, z, CQ); b.set(cx, 66, z, QBR);
                // 窓(柱と柱の間)
                if (z - 3 > back) for (int dz = -4; dz <= -2; dz++) for (int y = 67; y <= 71; y++) {
                    int zz = z + dz;
                    if (zz > back + 1) b.set(sx * (W + 1), y, zz, GLASS);
                }
            }
            for (int z = -18; z >= back + 1; z--) { b.set(sx * W, 73, z, GILD); }
        }
        // 梁(ヴォールトに沿った弧)とランタン
        for (int z = -22; z >= -38; z -= 6) {
            for (int x = -W; x <= W; x++) {
                int top = vaultTop(W, 72, 4, x);
                b.set(x, top - 2, z, "stripped_dark_oak_log[axis=x]");
            }
            for (int x : new int[]{-6, 0, 6}) {
                int top = vaultTop(W, 72, 4, x);
                b.set(x, top - 3, z, CHAIN);
                b.set(x, top - 4, z, CHAIN);
                b.set(x, top - 5, z, "lantern[hanging=true]");
            }
        }
        // 奥の壁の左右にラッキー像
        for (int sx = -1; sx <= 1; sx += 2) {
            int x = sx * 12;
            if (false) b.set(x, 65, back + 1, GOLD);
        }
        for (int sx = -1; sx <= 1; sx += 2) {
            int x = sx * 8, z = -20;
            b.set(x, 65, z, GOLD); b.set(x, 66, z, QBR);
            b.set(x, 67, z, "lucky:lucky_block");
            b.set(x - 1, 65, z, SEA); b.set(x + 1, 65, z, SEA);
        }
    }

    /** 壁(z=CON_BACK_WALL_Z)に3x3のボタン台を作る。 */
    static void plate(Blueprint b, int cx, int cy, String center) {
        int z = Layout.CON_BACK_WALL_Z;
        for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) b.set(cx + dx, cy + dy, z, dx == 0 && dy == 0 ? center : PBB);
        // ボタン自体は壁の手前(z+1)。南向きの石ボタン
        b.set(cx, cy, z + 1, "stone_button[face=wall,facing=south]");
    }

    // ==================================================================
    // 庭(木・街灯)
    // ==================================================================
    static void garden(Blueprint b) {
        Random r = new Random(21);
        for (int n = 0; n < 60; n++) {
            int x = r.nextInt(X1 - X0 - 6) + X0 + 3, z = r.nextInt(Z1 - Z0 - 6) + Z0 + 3;
            if (!b.get(x, 63, z).equals("grass_block") || !b.isAir(x, 64, z)) continue;
            boolean clear = true;
            for (int dx = -4; dx <= 4 && clear; dx++) for (int dz = -4; dz <= 4 && clear; dz++)
                if (!b.isAir(x + dx, 65, z + dz) || b.get(x + dx, 64, z + dz).contains("stone") || b.get(x + dx, 64, z + dz).contains("andesite")) clear = false;
            if (clear) tree(b, x, 64, z, 4 + r.nextInt(3));
        }
    }

    static void tree(Blueprint b, int x, int y, int z, int h) {
        for (int k = 0; k < h; k++) b.set(x, y + k, z, "oak_log[axis=y]");
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int dy = h - 2; dy <= h + 1; dy++) {
            double d = Math.sqrt(dx * dx + dz * dz + (dy - h + 0.5) * (dy - h + 0.5) * 1.3);
            if (d <= 2.4 && b.isAir(x + dx, y + dy, z + dz)) b.set(x + dx, y + dy, z + dz, "oak_leaves[persistent=true]");
        }
    }
}
