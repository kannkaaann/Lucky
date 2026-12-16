package jp.luckylobby;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.List;
import java.util.UUID;

/** ロビーの管理コンソール(ボタン)とチーム選択の床。設定はすべてロビー内で行う。 */
public final class Console {
    private static final Settings.Mode[] MODES = Settings.Mode.values();

    private static final Ui.Label[] modeL = new Ui.Label[3];
    private static final Ui.Label[] setL = new Ui.Label[6];
    private static Ui.Label info, startL, stopL;

    private static final int[][] PADS = Layout.PADS;   // {中心x, 中心z, 種別} 種別 0..3=チーム, -2=観戦, -1=おまかせ
    private static final Ui.Label[] padL = new Ui.Label[6];

    /** 建築(LobbyDesign)が壁に付けたボタンへ、押したときの動作と表示を結びつける。 */
    public static void build(ServerWorld w) {
        final int bz = Layout.CON_BTN_Z;          // ボタンは奥の壁の手前(南向き)
        for (int i = 0; i < 3; i++) {
            final Settings.Mode m = MODES[i];
            modeL[i] = Ui.wallButton(w, Layout.CON_MODE_X[i], Layout.CON_ROW_A, bz, 0, 1, 1.35, 0.9f, "",
                    p -> admin(p, () -> GameManager.settings.mode = m));
        }
        for (int i = 0; i < 6; i++) {
            final int idx = i;
            setL[i] = Ui.wallButton(w, Layout.CON_SET_X[i], Layout.CON_ROW_B, bz, 0, 1, 1.35, 0.9f, "",
                    p -> admin(p, () -> settingClick(idx)));
        }
        startL = Ui.wallButton(w, Layout.CON_START_X, Layout.CON_ROW_A, bz, 0, 1, 1.35, 1.0f, "§a§l▶ スタート", p -> admin(p, () -> {
            String err = GameManager.start(p.getServer());
            if (err != null) p.sendMessage(Util.plain(err));
        }));
        stopL = Ui.wallButton(w, Layout.CON_STOP_X, Layout.CON_ROW_A, bz, 0, 1, 1.35, 0.9f, "§c§l■ ゲーム強制終了", p -> admin(p, () -> {
            if (GameManager.current == null) p.sendMessage(Util.plain("§7進行中のゲームはありません"));
            else GameManager.stop();
        }));
        info = Ui.label(w, 0.5, 73.6, bz + 0.3, 1.5f);
        Ui.label(w, 0.5, 71.6, bz + 0.3, 0.7f).text("§7▼ モードを選び、設定を変えて、スタート §8(管理者のみ) §7▼");

        // 中央ホール: タイトル、チーム選択パッドの表示、各棟への案内
        Ui.label(w, 0.5, 73.0, 0.5, 2.4f).text("§6§l★ LUCKY LOBBY ★");
        Ui.label(w, 0.5, 70.8, 0.5, 1.0f).text("§7▼ 色の床に乗ると、そのチームで参加(PVP/レース) ▼");
        Ui.label(w, 0.5, 78.6, -14.6, 1.5f).text("§b§l▲ GAME CONSOLE ▲\n§7ゲームコンソール");
        Ui.label(w, 0.5, 78.6, 15.6, 1.5f).text("§6§l▼ CASINO ▼\n§7カジノ");
        for (int i = 0; i < PADS.length; i++) padL[i] = Ui.label(w, PADS[i][0] + 0.5, 66.6, PADS[i][1] + 0.5, 1.1f);
        refresh(w.getServer());
    }

    private static void admin(ServerPlayerEntity p, Runnable r) {
        if (!Util.isAdmin(p)) { p.sendMessage(Util.plain("§c管理者(OP/ホスト)専用です")); return; }
        r.run();
        refresh(p.getServer());
    }

    // ----- 設定ボタン(モードごとに意味が変わる) -----
    private static String teamText(Settings s) { return s.teamCount == 0 ? "個人戦" : s.teamCount + "チーム戦"; }

    private static String settingText(int i) {
        Settings s = GameManager.settings;
        return switch (s.mode) {
            case ONEBLOCK -> i == 0 ? "§7(設定なし)\n§fエンドラ討伐が目標" : "";
            case PVP -> switch (i) {
                case 0 -> "§bチーム設定\n§f" + teamText(s);
                case 1 -> "§e初期ラッキーブロック\n§f" + s.startLucky + "個";
                case 2 -> "§e制限時間\n§f" + (s.pvpMinutes == 0 ? "無制限" : s.pvpMinutes + "分");
                default -> "";
            };
            case RACE -> switch (i) {
                case 0 -> "§bチーム設定\n§f" + teamText(s);
                case 1 -> "§eコース長\n§f" + s.raceLength + "m";
                case 2 -> "§eブロック壁の間隔\n§f" + s.raceSpacing + "マス";
                case 3 -> "§e曲がり角\n§f" + (s.raceCurves ? "あり" : "なし");
                case 4 -> "§e制限時間\n§f" + s.raceMinutes + "分";
                default -> "§eランダムイベント\n§f" + (s.raceEvents ? "ON" : "OFF");
            };
        };
    }

    private static void settingClick(int i) {
        Settings s = GameManager.settings;
        switch (s.mode) {
            case PVP -> {
                if (i == 0) s.teamCount = Settings.next(Settings.TEAM_COUNTS, s.teamCount);
                if (i == 1) s.startLucky = Settings.next(Settings.LUCKY_COUNTS, s.startLucky);
                if (i == 2) s.pvpMinutes = Settings.next(Settings.PVP_MINUTES, s.pvpMinutes);
            }
            case RACE -> {
                if (i == 0) s.teamCount = Settings.next(Settings.TEAM_COUNTS, s.teamCount);
                if (i == 1) s.raceLength = Settings.next(Settings.RACE_LENGTHS, s.raceLength);
                if (i == 2) s.raceSpacing = Settings.next(Settings.RACE_SPACINGS, s.raceSpacing);
                if (i == 3) s.raceCurves = !s.raceCurves;
                if (i == 4) s.raceMinutes = Settings.next(Settings.RACE_MINUTES, s.raceMinutes);
                if (i == 5) s.raceEvents = !s.raceEvents;
            }
            default -> {}
        }
    }

    private static boolean teamActive() {
        Settings s = GameManager.settings;
        return s.mode != Settings.Mode.ONEBLOCK && s.teamCount > 0;
    }

    /** 表示を最新の設定に更新。 */
    public static void refresh(MinecraftServer server) {
        if (info == null || Lobby.world == null) return;
        Settings s = GameManager.settings;
        for (int i = 0; i < 3; i++)
            modeL[i].text((s.mode == MODES[i] ? "§a§l▶ " : "§7") + MODES[i].label + "\n§8" + (s.mode == MODES[i] ? "選択中" : "クリックで選択"));
        for (int i = 0; i < 6; i++) setL[i].text(settingText(i).isEmpty() ? "§8-" : settingText(i));
        List<ServerPlayerEntity> all = Lobby.world.getPlayers();
        long spec = all.stream().filter(p -> s.isSpectator(p.getUuid())).count();
        info.text("§6§l★ LUCKY LOBBY ★ §8v" + Util.version() + "\n§fモード: §e" + s.mode.label + "\n§7参加 §f" + (all.size() - spec) + "人 §7/ 観戦 §f" + spec + "人\n"
                + (GameManager.current == null ? "§a待機中" : "§c" + GameManager.current.name() + " 進行中"));
        int[] cnt = new int[6];
        for (ServerPlayerEntity p : all) {
            int t = s.teamOf.getOrDefault(p.getUuid(), -1);
            if (t >= 0 && t < 4) cnt[t]++; else if (t == -2) cnt[4]++; else cnt[5]++;
        }
        for (int i = 0; i < PADS.length; i++) {
            int kind = PADS[i][2];
            if (kind >= 0) {
                boolean active = teamActive() && kind < s.teamCount;
                padL[i].text(active ? Util.teamLabel(kind) + " §f" + cnt[i] + "人" : "§8" + Settings.TEAM_NAMES[kind] + "チーム §7(管理者が乗ると有効)");
            } else if (kind == -2) padL[i].text("§7観戦 §f" + cnt[4] + "人");
            else padL[i].text("§fおまかせ(自動) §f" + cnt[5] + "人");
        }
    }

    private static int tickCount;

    /** 毎tick: チーム床の判定と表示更新。 */
    public static void tick(MinecraftServer server) {
        if (Lobby.world == null) return;
        tickCount++;
        Settings s = GameManager.settings;
        if (tickCount % 5 == 0) {
            boolean changed = false;
            for (ServerPlayerEntity p : Lobby.world.getPlayers()) {
                if (p.getY() > 67 || p.getY() < 64) continue;
                for (int[] pad : PADS) {
                    if (Math.hypot(p.getX() - (pad[0] + 0.5), p.getZ() - (pad[1] + 0.5)) > Layout.PAD_RADIUS) continue;
                    int kind = pad[2];
                    if (kind >= 0 && !(teamActive() && kind < s.teamCount)) {
                        // チーム戦が無効(個人戦)のとき: 管理者が乗ったら自動で有効にする
                        if (s.mode == Settings.Mode.ONEBLOCK) { Util.actionBar(p, "§7ワンブロックではチームは使いません"); break; }
                        if (!Util.isAdmin(p)) { Util.actionBar(p, "§cチーム戦が無効です §7(管理者が乗ると有効になります)"); break; }
                        int cnt = 4;
                        for (int c : Settings.TEAM_COUNTS) if (c >= Math.max(2, kind + 1)) { cnt = c; break; }
                        s.teamCount = cnt;
                        changed = true;
                        Util.actionBar(p, "§aチーム戦を有効にしました(" + cnt + "チーム)");
                    }
                    UUID id = p.getUuid();
                    if (s.teamOf.getOrDefault(id, -1) != kind) {
                        s.teamOf.put(id, kind);
                        changed = true;
                        Util.actionBar(p, kind >= 0 ? "§f" + Util.teamLabel(kind) + " §fに参加しました" : kind == -2 ? "§7観戦にしました" : "§f自動(ランダム)にしました");
                    }
                    break;
                }
            }
            if (changed) refresh(server);
        }
        if (tickCount % 20 == 0) refresh(server);
    }
}
