package jp.luckylobby;

import org.slf4j.LoggerFactory;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;
import net.minecraft.world.dimension.DimensionTypes;
import xyz.nucleoid.fantasy.Fantasy;
import xyz.nucleoid.fantasy.RuntimeWorldHandle;

/** ロビー: 円形ドームホール + コンソール棟 + カジノ棟。操作はすべて壁のボタンと床のパッドで行い、インベントリは使わない。 */
public final class Lobby {
    public static final Identifier ID = new Identifier("luckylobby", "lobby");
    public static ServerWorld world;
    private static RuntimeWorldHandle handle;
    public static final BlockPos SPAWN = new BlockPos(0, 65, 0);

    public static void init(MinecraftServer server) {
        handle = Fantasy.get(server).getOrOpenPersistentWorld(ID,
                WorldFactory.voidConfig(server, DimensionTypes.OVERWORLD, 6000, false));
        world = handle.asWorld();
        // 建築の範囲すべてを常にロード状態にする(浮島・各棟・表示エンティティのため)
        for (int cx = Math.floorDiv(LobbyDesign.X0, 16); cx <= Math.floorDiv(LobbyDesign.X1, 16); cx++)
            for (int cz = Math.floorDiv(LobbyDesign.Z0, 16); cz <= Math.floorDiv(LobbyDesign.Z1, 16); cz++)
                world.setChunkForced(cx, cz, true);
        build(server);
    }

    /** ロビーを(再)構築する。/lucky rebuild でも呼べる。 */
    public static void build(MinecraftServer server) {
        // 以前の表示を片付ける
        server.getCommandManager().executeWithPrefix(
                server.getCommandSource().withWorld(world).withSilent(), "kill @e[tag=ll_label]");
        // 建築(中央ドームホール・コンソール棟・カジノ棟・浮島)を図面から作り、ワールドへ合わせる。
        // 図面の範囲内は丸ごと置き換わるので、以前のバージョンの建物は自動的に消える。
        long t0 = System.currentTimeMillis();
        Blueprint plan = LobbyDesign.create();
        int changed = Paste.apply(world, plan);
        LoggerFactory.getLogger("luckylobby").info("ロビーの建築: 図面 {} ブロック / ワールドへ {} ブロック変更 ({} ms)", plan.count(), changed, System.currentTimeMillis() - t0);
        Ui.clear();
        Console.build(world);
        Casino.build(world);
        LoggerFactory.getLogger("luckylobby").info("Lucky Lobby v{} : ロビーを構築しました(壁ボタン版)", Util.version());
    }

    // ---------- プレイヤー処理 ----------

    public static void resetPlayer(ServerPlayerEntity p) {
        p.getInventory().clear();
        p.clearStatusEffects();
        p.setHealth(p.getMaxHealth());
        p.getHungerManager().setFoodLevel(20);
        p.getHungerManager().setSaturationLevel(5f);
        p.setExperienceLevel(0);
        p.setExperiencePoints(0);
        p.setFireTicks(0);
        p.fallDistance = 0;
    }

    public static void sendToLobby(ServerPlayerEntity p) {
        resetPlayer(p);
        p.changeGameMode(GameMode.ADVENTURE);
        p.teleport(world, 0.5, 65, 0.5, 180f, 0f);
        p.setSpawnPoint(world.getRegistryKey(), SPAWN, 180f, true, false);
        p.getServer().getCommandManager().executeWithPrefix(
                p.getServer().getCommandSource().withSilent(), "team leave " + p.getName().getString());
    }

    public static void onJoin(ServerPlayerEntity p) {
        if (world == null || GameManager.isActiveParticipant(p.getUuid())) return;
        sendToLobby(p);
        p.sendMessage(Util.plain("§6[Lucky Lobby v" + Util.version() + "] §fようこそ！ ボタンをクリックして操作します。待ち時間はカジノで遊べます。"));
        Console.refresh(p.getServer());
    }

    public static void tick(MinecraftServer server) {
        if (world == null) return;
        for (ServerPlayerEntity p : world.getPlayers()) {
            if (p.getY() < 40) p.teleport(world, 0.5, 65, 0.5, 180f, 0f);
            if (server.getTicks() % 100 == 0) p.getHungerManager().setFoodLevel(20);
        }
        Console.tick(server);
        Casino.tick(server);
    }

    public static boolean isLobbyPlayer(ServerPlayerEntity p) { return p.getServerWorld() == world; }
}
