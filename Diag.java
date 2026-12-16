package jp.luckylobby;

import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

/** /lucky diag: 動かないときに状況を表示する(スクリーンショットで報告してもらうため)。 */
public final class Diag {
    private Diag() {}

    public static List<String> report(ServerPlayerEntity p) {
        List<String> l = new ArrayList<>();
        ServerWorld w = p.getServerWorld();
        BlockPos bp = p.getBlockPos();
        l.add("§6[診断] Lucky Lobby v" + Util.version());
        l.add("§7世界: §f" + w.getRegistryKey().getValue() + " §7(ロビー: §f" + (w == Lobby.world) + "§7)");
        l.add(String.format("§7位置: §f%.1f, %.1f, %.1f §7/ 乗り物: §f%s", p.getX(), p.getY(), p.getZ(), p.getVehicle() == null ? "なし" : "あり"));
        l.add("§7足元(1): §f" + Registries.BLOCK.getId(w.getBlockState(bp.down()).getBlock()) + " §7足元(2): §f" + Registries.BLOCK.getId(w.getBlockState(bp.down(2)).getBlock())
                + " §7/ チャンク読込: §f" + w.isChunkLoaded(bp));
        if (GameManager.current != null) l.addAll(GameManager.current.diagLines());
        else l.add("§7進行中のゲーム: なし");
        return l;
    }
}
