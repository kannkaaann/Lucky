package jp.luckylobby;

import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.item.Item;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtFloat;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * ロビー内の「壁ボタン」と、空中に浮かぶ文字/アイテム表示。インベントリ画面は使わない。
 * ボタンのブロック自体は建築(LobbyDesign/CasinoDesign)が壁に取り付けてある。
 * ここでは「そのボタンを押したら何をするか」の登録と、ボタンの近くに出す文字の管理をする。
 */
public final class Ui {
    private static final Logger LOG = LoggerFactory.getLogger("luckylobby");
    private static final Map<Long, Consumer<ServerPlayerEntity>> BUTTONS = new HashMap<>();

    public static void clear() { BUTTONS.clear(); }

    /** ブロックをクリックしたときの動作を登録する(椅子など)。 */
    public static void onClick(BlockPos pos, Consumer<ServerPlayerEntity> action) { BUTTONS.put(pos.asLong(), action); }

    /** ボタンのクリックを処理。登録されたボタンなら true。 */
    public static boolean click(BlockPos pos, ServerPlayerEntity p) {
        Consumer<ServerPlayerEntity> a = BUTTONS.get(pos.asLong());
        if (a == null) return false;
        p.getServerWorld().playSound(null, pos, SoundEvents.BLOCK_STONE_BUTTON_CLICK_ON, SoundCategory.BLOCKS, 0.6f, 1.3f);
        a.accept(p);
        return true;
    }

    /**
     * 壁に取り付け済みのボタン(位置 x,y,z)に動作を登録する。
     * (fx,fz) はボタンが向いている方向(南向き=(0,1) / 北向き=(0,-1) / 東向き=(1,0) / 西向き=(-1,0))。
     * 文字は、ボタンの少し手前・少し上に浮かべる。
     */
    public static Label wallButton(ServerWorld w, int x, int y, int z, int fx, int fz, double labelDy, float scale,
                                   String text, Consumer<ServerPlayerEntity> action) {
        BlockPos pos = new BlockPos(x, y, z);
        BlockState st = w.getBlockState(pos);
        if (!st.isIn(BlockTags.BUTTONS))
            LOG.warn("壁ボタンの位置 ({}, {}, {}) にボタンがありません(建築と座標がずれています): {}", x, y, z, st.getBlock());
        BUTTONS.put(pos.asLong(), action);
        Label l = label(w, x + 0.5 + fx * 0.25, y + labelDy, z + 0.5 + fz * 0.25, scale);
        if (text != null) l.text(text);
        return l;
    }

    public static Label label(ServerWorld w, double x, double y, double z, float scale) {
        return new Label(w, "text_display", x, y, z, scale);
    }

    public static Label itemLabel(ServerWorld w, double x, double y, double z, float scale) {
        return new Label(w, "item_display", x, y, z, scale);
    }

    /** トランプ用: 常にこちらを向いて立つカード(縦だけ回転)。card() で絵柄を変える。 */
    public static Label cardLabel(ServerWorld w, double x, double y, double z, float scale) {
        Label l = new Label(w, "item_display", x, y, z, scale);
        l.billboard = "vertical";
        return l;
    }

    public static final class Label {
        private final ServerWorld world;
        private final String type;
        private final double x, y, z;
        private final float scale;
        private UUID id;
        private String last = "";
        String billboard = "center";

        Label(ServerWorld w, String type, double x, double y, double z, float scale) {
            this.world = w; this.type = type; this.x = x; this.y = y; this.z = z; this.scale = scale;
        }

        private Entity entity() { return id == null ? null : world.getEntity(id); }

        /** 文字を変更(§カラーコード・改行可)。 */
        public void text(String s) {
            if (s.equals(last) && entity() != null) return;
            last = s;
            apply(n -> {
                n.putString("text", Text.Serializer.toJson(Text.literal(s)));
                n.putInt("line_width", 400);
            });
        }

        /** 表示するアイテムを変更。 */
        public void item(Item it) {
            String key = Registries.ITEM.getId(it).toString();
            if (key.equals(last) && entity() != null) return;
            last = key;
            apply(n -> {
                NbtCompound c = new NbtCompound();
                c.putString("id", key);
                c.putByte("Count", (byte) 1);
                n.put("item", c);
                n.putString("item_display", "fixed");
            });
        }

        /** トランプの絵柄(Cards の番号。-1=非表示、Cards.BACK=裏面)。モデルは Mod 内のテクスチャ。 */
        public void card(int c) {
            String key = "card:" + c;
            if (key.equals(last) && entity() != null) return;
            last = key;
            apply(n -> {
                NbtCompound it = new NbtCompound();
                if (c < 0) { it.putString("id", "minecraft:air"); it.putByte("Count", (byte) 1); }
                else {
                    it.putString("id", "minecraft:paper");
                    it.putByte("Count", (byte) 1);
                    NbtCompound tag = new NbtCompound();
                    tag.putInt("CustomModelData", Cards.model(c));
                    it.put("tag", tag);
                }
                n.put("item", it);
                n.putString("item_display", "fixed");
            });
        }

        /** 表示を消す(エンティティは残す)。 */
        public void clearText() { text(""); }

        private void apply(Consumer<NbtCompound> f) {
            Entity e = entity();
            if (e == null) {
                e = Registries.ENTITY_TYPE.get(new Identifier(type)).create(world);
                if (e == null) return;
                e.refreshPositionAndAngles(x, y, z, 0f, 0f);
                e.addCommandTag("ll_label");
                NbtCompound n = e.writeNbt(new NbtCompound());
                n.putString("billboard", billboard);
                if (scale != 1f) n.put("transformation", transform(scale));
                f.accept(n);
                e.readNbt(n);
                world.spawnEntity(e);
                id = e.getUuid();
            } else {
                NbtCompound n = e.writeNbt(new NbtCompound());
                f.accept(n);
                e.readNbt(n);
            }
        }
    }

    private static NbtCompound transform(float s) {
        NbtCompound t = new NbtCompound();
        t.put("translation", floats(0, 0, 0));
        t.put("left_rotation", floats(0, 0, 0, 1));
        t.put("scale", floats(s, s, s));
        t.put("right_rotation", floats(0, 0, 0, 1));
        return t;
    }

    private static NbtList floats(float... v) {
        NbtList l = new NbtList();
        for (float f : v) l.add(NbtFloat.of(f));
        return l;
    }
}
