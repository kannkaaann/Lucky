package jp.luckylobby;

import java.util.*;

/**
 * 建築の図面。箱状の範囲にブロック名を記録しておき、あとでまとめてワールドへ貼る。
 * 未設定のマスは空気。範囲外への set は無視する。
 */
public final class Blueprint implements Voxel {
    public final int x0, y0, z0, x1, y1, z1;
    private final int w, h, d;
    private final short[] cells;
    private final List<String> pal = new ArrayList<>();
    private final Map<String, Integer> idx = new HashMap<>();
    public int outOfBounds;

    public Blueprint(int x0, int y0, int z0, int x1, int y1, int z1) {
        this.x0 = x0; this.y0 = y0; this.z0 = z0; this.x1 = x1; this.y1 = y1; this.z1 = z1;
        w = x1 - x0 + 1; h = y1 - y0 + 1; d = z1 - z0 + 1;
        cells = new short[w * h * d];
        pal.add("air");
        idx.put("air", 0);
    }

    private int at(int x, int y, int z) { return ((y - y0) * d + (z - z0)) * w + (x - x0); }

    public boolean in(int x, int y, int z) { return x >= x0 && x <= x1 && y >= y0 && y <= y1 && z >= z0 && z <= z1; }

    @Override public void set(int x, int y, int z, String b) {
        if (!in(x, y, z)) { outOfBounds++; return; }
        Integer i = idx.get(b);
        if (i == null) { i = pal.size(); pal.add(b); idx.put(b, i); }
        cells[at(x, y, z)] = (short) (int) i;
    }

    public String get(int x, int y, int z) { return in(x, y, z) ? pal.get(cells[at(x, y, z)]) : "air"; }

    public boolean isAir(int x, int y, int z) { return !in(x, y, z) || cells[at(x, y, z)] == 0; }

    /** 空気にする(上書き用)。 */
    public void carve(int x, int y, int z) { set(x, y, z, "air"); }

    public void carveBox(int xa, int ya, int za, int xb, int yb, int zb) { fill(xa, ya, za, xb, yb, zb, "air"); }

    /** 全マスを走査。空気は含まない。 */
    public void forEach(Visitor v) {
        for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) {
            short c = cells[at(x, y, z)];
            if (c != 0) v.at(x, y, z, pal.get(c));
        }
    }

    public interface Visitor { void at(int x, int y, int z, String block); }

    public int count() { int n = 0; for (short c : cells) if (c != 0) n++; return n; }

    public Set<String> palette() { return new TreeSet<>(pal); }
}
