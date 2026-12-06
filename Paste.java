package jp.luckylobby;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Property;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** 図面(Blueprint)や建築コード(Voxel)の文字列ブロックを、実際のワールドへ置く。 */
public final class Paste {
    private static final Logger LOG = LoggerFactory.getLogger("luckylobby");
    private static final Map<String, BlockState> CACHE = new HashMap<>();
    private static final Set<String> WARNED = new HashSet<>();

    private Paste() {}

    /** "oak_stairs[facing=north,half=bottom]" のような文字列をブロック状態にする。 */
    public static BlockState state(String spec) {
        BlockState cached = CACHE.get(spec);
        if (cached != null) return cached;
        String id = spec, props = "";
        int br = spec.indexOf('[');
        if (br >= 0) { id = spec.substring(0, br); props = spec.substring(br + 1, spec.length() - 1); }
        Identifier ident = id.contains(":") ? new Identifier(id) : new Identifier("minecraft", id);
        BlockState s;
        if (Registries.BLOCK.containsId(ident)) {
            Block block = Registries.BLOCK.get(ident);
            s = block.getDefaultState();
            if (!props.isEmpty()) {
                for (String kv : props.split(",")) {
                    String[] p = kv.split("=");
                    if (p.length != 2) continue;
                    Property<?> prop = block.getStateManager().getProperty(p[0].trim());
                    if (prop != null) s = withProp(s, prop, p[1].trim());
                }
            }
        } else {
            if (WARNED.add(id)) LOG.warn("ブロック {} が見つからないので代わりに金ブロックを使います", id);
            s = Blocks.GOLD_BLOCK.getDefaultState();
        }
        CACHE.put(spec, s);
        return s;
    }

    private static <T extends Comparable<T>> BlockState withProp(BlockState s, Property<T> prop, String value) {
        Optional<T> v = prop.parse(value);
        return v.isPresent() ? s.with(prop, v.get()) : s;
    }

    /** 土台が無いと壊れて消えるブロック(ボタン・ランタン・カーペット等)。2回目にまとめて置く。 */
    static boolean needsSupport(String spec) {
        int br = spec.indexOf('[');
        String id = br >= 0 ? spec.substring(0, br) : spec;
        return id.endsWith("_button") || id.equals("lantern") || id.equals("soul_lantern") || id.endsWith("_carpet")
                || id.endsWith("candle") || id.endsWith("_pressure_plate") || id.endsWith("torch");
    }

    /**
     * 図面の範囲を丸ごとワールドに合わせる(図面に無いマスは空気にする)。違うマスだけ置くので、
     * 2回目以降の起動は速い。置いたブロック数を返す。
     */
    public static int apply(ServerWorld w, Blueprint bp) {
        int changed = 0;
        BlockState air = Blocks.AIR.getDefaultState();
        for (int pass = 0; pass < 2; pass++) {
            for (int y = bp.y0; y <= bp.y1; y++) for (int z = bp.z0; z <= bp.z1; z++) for (int x = bp.x0; x <= bp.x1; x++) {
                String n = bp.get(x, y, z);
                boolean air0 = n.equals("air");
                boolean attached = !air0 && needsSupport(n);
                if (pass == 0 && attached) continue;
                if (pass == 1 && !attached) continue;
                BlockState target = air0 ? air : state(n);
                BlockPos pos = new BlockPos(x, y, z);
                if (w.getBlockState(pos) != target) {
                    w.setBlockState(pos, target, Block.NOTIFY_LISTENERS);
                    changed++;
                }
            }
        }
        return changed;
    }

    /** 建築コード(Voxel)をそのままワールドへ書く版。レース場の演出などに使う。 */
    public static final class WorldVoxel implements Voxel {
        private final ServerWorld w;
        public WorldVoxel(ServerWorld w) { this.w = w; }
        @Override public void set(int x, int y, int z, String b) {
            w.setBlockState(new BlockPos(x, y, z), state(b), Block.NOTIFY_LISTENERS);
        }
    }
}
