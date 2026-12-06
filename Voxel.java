package jp.luckylobby;

/**
 * ブロックを置くだけの最小インターフェース(Minecraftに依存しない純Java)。
 * ブロックは "quartz_block" や "oak_stairs[facing=north,half=bottom]" のような文字列で表す。
 * 名前空間なしは minecraft: 、"lucky:lucky_block" のように : があればそのModのブロック。
 * 図面(Blueprint)でも、実ワールド(McVoxel)でも同じ建築コードが使える。
 */
public interface Voxel {
    void set(int x, int y, int z, String block);

    default void fill(int x1, int y1, int z1, int x2, int y2, int z2, String b) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++)
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) set(x, y, z, b);
    }

    /** 外側の面だけ(中は触らない)。 */
    default void shell(int x1, int y1, int z1, int x2, int y2, int z2, String b) {
        int ax = Math.min(x1, x2), bx = Math.max(x1, x2), ay = Math.min(y1, y2), by = Math.max(y1, y2),
                az = Math.min(z1, z2), bz = Math.max(z1, z2);
        for (int x = ax; x <= bx; x++) for (int y = ay; y <= by; y++) for (int z = az; z <= bz; z++)
            if (x == ax || x == bx || y == ay || y == by || z == az || z == bz) set(x, y, z, b);
    }

    /** 円盤(中心 cx,cz 半径 r、y1..y2)。 */
    default void disc(double cx, double cz, double r, int y1, int y2, String b) {
        int R = (int) Math.ceil(r) + 1;
        for (int x = (int) Math.floor(cx) - R; x <= (int) Math.ceil(cx) + R; x++)
            for (int z = (int) Math.floor(cz) - R; z <= (int) Math.ceil(cz) + R; z++)
                if (Math.hypot(x - cx, z - cz) <= r) for (int y = y1; y <= y2; y++) set(x, y, z, b);
    }

    /** 円環(rIn < d <= rOut)。 */
    default void ring(double cx, double cz, double rIn, double rOut, int y1, int y2, String b) {
        int R = (int) Math.ceil(rOut) + 1;
        for (int x = (int) Math.floor(cx) - R; x <= (int) Math.ceil(cx) + R; x++)
            for (int z = (int) Math.floor(cz) - R; z <= (int) Math.ceil(cz) + R; z++) {
                double d = Math.hypot(x - cx, z - cz);
                if (d > rIn && d <= rOut) for (int y = y1; y <= y2; y++) set(x, y, z, b);
            }
    }

    static String stair(String mat, String facing, boolean top) {
        return mat + "_stairs[facing=" + facing + ",half=" + (top ? "top" : "bottom") + "]";
    }

    static String slab(String mat, boolean top) { return mat + "_slab[type=" + (top ? "top" : "bottom") + "]"; }
}
