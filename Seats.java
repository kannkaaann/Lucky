package jp.luckylobby;

import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 椅子。階段ブロックを右クリックすると、見えない足場(アーマースタンド)に乗って座る。Shiftで立つ。
 * カジノの遊びはすべて、ここで座った人だけが操作できる。
 */
public final class Seats {
    private Seats() {}

    public interface Listener {
        void onSit(ServerPlayerEntity p);
        void onLeave(UUID id);
    }

    public static final class Seat {
        final ServerWorld w;
        final int x, y, z;
        final float yaw;
        final Listener listener;
        final Ui.Label hint;
        ArmorStandEntity stand;
        public UUID user;

        Seat(ServerWorld w, int x, int y, int z, float yaw, Listener l) {
            this.w = w; this.x = x; this.y = y; this.z = z; this.yaw = yaw; this.listener = l;
            this.hint = Ui.label(w, x + 0.5, y + 1.05, z + 0.5, 0.6f);
            this.hint.text("§7▼ クリックで座る");
        }

        public boolean isUser(ServerPlayerEntity p) { return user != null && user.equals(p.getUuid()); }
    }

    private static final List<Seat> ALL = new ArrayList<>();

    public static void clear() {
        for (Seat s : ALL) if (s.stand != null && !s.stand.isRemoved()) s.stand.discard();
        ALL.clear();
    }

    /** 椅子ブロックの位置(階段の座標)・座ったときに向く向き(yaw)・イベントを登録する。 */
    public static Seat add(ServerWorld w, int x, int y, int z, float yaw, Listener l) {
        Seat s = new Seat(w, x, y, z, yaw, l);
        ALL.add(s);
        Ui.onClick(new BlockPos(x, y, z), p -> sit(s, p));
        return s;
    }

    public static Seat seatOf(UUID id) {
        for (Seat s : ALL) if (id.equals(s.user)) return s;
        return null;
    }

    private static void sit(Seat s, ServerPlayerEntity p) {
        if (GameManager.isActiveParticipant(p.getUuid())) return;
        if (s.user != null && !s.user.equals(p.getUuid())) {
            ServerPlayerEntity u = p.getServer().getPlayerManager().getPlayer(s.user);
            if (u != null && u.getVehicle() == s.stand) { Util.actionBar(p, "§cその席は使用中です"); return; }
            release(s);
        }
        Seat old = seatOf(p.getUuid());
        if (old != null && old != s) release(old);
        if (s.user != null) return;     // すでに自分が座っている
        s.user = p.getUuid();
        p.teleport(s.w, s.x + 0.5, s.y + 0.15, s.z + 0.5, s.yaw, 20f);
        ArmorStandEntity st = new ArmorStandEntity(s.w, s.x + 0.5, s.y + 0.15, s.z + 0.5);
        NbtCompound n = st.writeNbt(new NbtCompound());
        n.putBoolean("Invisible", true);
        n.putBoolean("Marker", true);
        n.putBoolean("NoGravity", true);
        n.putBoolean("Silent", true);
        st.readNbt(n);
        st.addCommandTag("ll_label");
        s.w.spawnEntity(st);
        s.stand = st;
        p.startRiding(st, true);
        s.hint.text("");
        Util.actionBar(p, "§aこの席に座りました §7(Shiftで立ちます)");
        s.listener.onSit(p);
    }

    private static void release(Seat s) {
        UUID id = s.user;
        s.user = null;
        if (s.stand != null && !s.stand.isRemoved()) s.stand.discard();
        s.stand = null;
        s.hint.text("§7▼ クリックで座る");
        if (id != null) s.listener.onLeave(id);
    }

    /** 毎tick: 立ち上がった人・退出した人の席を空ける。 */
    public static void tick(MinecraftServer server) {
        for (Seat s : ALL) {
            if (s.user == null) continue;
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(s.user);
            if (p == null || s.stand == null || s.stand.isRemoved() || p.getVehicle() != s.stand || p.getServerWorld() != s.w) release(s);
        }
    }
}
