package jp.luckylobby;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.*;

/**
 * ロビーのカジノ。すべて椅子に座って、卓・筐体の前面のボタンで遊ぶ。
 *  - スロット: SPINで回し、STOPボタンを自分で押して1リールずつ止める(目押し)
 *  - ブラックジャック: 3席で同時に遊べる(ディーラー対プレイヤー)
 *  - ポーカー: テキサスホールデム(4席・プレイヤー同士で賭ける)
 * 札は Mod 内のトランプのテクスチャ(minecraft:paper + CustomModelData)で表示する。
 */
public final class Casino {
    static final Random RND = new Random();
    static final int[] BETS = {10, 50, 100, 500, 1000};
    static final List<Slot> slots = new ArrayList<>();
    static BjTable bj;
    static PokerTable poker;

    public static void build(ServerWorld w) {
        Seats.clear();
        slots.clear();
        for (int zc : Layout.SLOT_Z) { slots.add(new Slot(w, -1, zc)); slots.add(new Slot(w, +1, zc)); }
        bj = new BjTable(w);
        poker = new PokerTable(w);
        Ui.wallButton(w, -(Layout.CAS_W), 66, Layout.CASHIER_Z, 1, 0, 1.7, 0.9f, "§e§l所持コイン確認\n§7ボタンで表示",
                p -> { ensureCoins(p); p.sendMessage(Util.plain("§e所持コイン: §f" + bal(p))); });
        Ui.label(w, 0.5, 68.5, 20.5, 1.3f).text("§6§l★ CASINO ★\n§f椅子をクリックして座り、前のボタンで遊ぼう(Shiftで立つ)\n§7最初は1000コイン / スロット・ブラックジャック・ポーカー");
        Ui.label(w, 0.5, 67.2, 28.0, 0.9f).text("§7◀ スロット(両壁) ▶\n§aブラックジャック §7| §bポーカー(奥)");
    }

    public static void tick(MinecraftServer s) {
        if (bj == null) return;
        for (Slot sl : slots) sl.tick();
        bj.tick();
        poker.tick();
        Seats.tick(s);
    }

    // ---------------------------------------------------------------- 共通
    static void ensureCoins(ServerPlayerEntity p) {
        if (Coins.get(p.getServer(), p.getUuid()) < 10) {
            Coins.set(p.getServer(), p.getUuid(), 500);
            p.sendMessage(Util.plain("§e[カジノ] コインが尽きたので救済コイン §f500 §eを支給しました"));
        }
    }

    static long bal(ServerPlayerEntity p) { return Coins.get(p.getServer(), p.getUuid()); }

    static void sound(ServerWorld w, BlockPos pos, SoundEvent s, float pitch) { w.playSound(null, pos, s, SoundCategory.BLOCKS, 1f, pitch); }

    static void fx(ServerWorld w, double x, double y, double z, boolean win) {
        w.spawnParticles(win ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.SMOKE, x, y, z, 25, 1.0, 0.5, 0.5, 0.05);
        sound(w, BlockPos.ofFloored(x, y, z), win ? SoundEvents.ENTITY_PLAYER_LEVELUP : SoundEvents.ENTITY_VILLAGER_NO, 1f);
    }

    static void sfx(ServerWorld w, double x, double y, double z, String kind) {
        BlockPos pos = BlockPos.ofFloored(x, y, z);
        switch (kind) {
            case "deal" -> sound(w, pos, SoundEvents.ITEM_BOOK_PAGE_TURN, 1.2f);
            case "flip" -> sound(w, pos, SoundEvents.ITEM_BOOK_PAGE_TURN, 1.7f);
            case "chip" -> sound(w, pos, SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.4f);
            case "win" -> sound(w, pos, SoundEvents.ENTITY_PLAYER_LEVELUP, 1.2f);
            default -> sound(w, pos, SoundEvents.BLOCK_STONE_BUTTON_CLICK_ON, 1.3f);
        }
    }

    /** 席に座っている本人だけが操作できる。 */
    static boolean mine(Seats.Seat s, ServerPlayerEntity p) {
        if (s != null && s.isUser(p)) return true;
        Util.actionBar(p, "§c先に椅子をクリックして座ってください");
        return false;
    }

    // ================================================================ スロット(目押し)
    static final class Slot {
        static final Item[] ICON = {Items.SWEET_BERRIES, Items.EMERALD, Items.BELL, Items.DIAMOND, Items.NETHER_STAR};
        static final String[] NAME = {"ベリー", "エメラルド", "ベル", "ダイヤ", "セブン"};
        /** リールの絵柄の並び(16コマ): 0=ベリー 1=エメラルド 2=ベル 3=ダイヤ 4=セブン */
        static final int[] STRIP = {0, 1, 0, 2, 0, 1, 3, 0, 1, 0, 2, 4, 0, 1, 2, 3};
        static final int[] PAY = {4, 8, 15, 40, 150};     // 3つそろい(ベットの倍数)。ベリー2つは返金
        static final int STEP = 3;                          // 何tickごとに1コマ進むか
        static final double[] ROW_Y = {68.6, 68.0, 67.4};
        static final float[] ROW_S = {0.6f, 0.85f, 0.6f};

        final ServerWorld w;
        final int dir;
        final Ui.Label[][] cell = new Ui.Label[3][3];      // [リール][段(上,中,下)]
        final Ui.Label title;
        Seats.Seat seat;
        int betIdx = 1, bet, step, idle;
        boolean spinning;
        final int[] pos = new int[3];
        final boolean[] stopped = new boolean[3];
        String msg = "§7SPINで回して、STOPで1つずつ止めよう";
        final double cx, cz;

        Slot(ServerWorld w, int dir, int zc) {
            this.w = w; this.dir = dir;
            double rx = Layout.slotReelX(dir);
            cx = rx; cz = zc + 0.5;
            for (int k = 0; k < 3; k++) for (int r = 0; r < 3; r++) {
                cell[k][r] = Ui.itemLabel(w, rx, ROW_Y[r], Layout.slotCol(dir, zc, k) + 0.5, ROW_S[r]);
                cell[k][r].item(ICON[0]);
            }
            int faceX = dir < 0 ? Layout.slotUnitFrontX(dir) + 1 : Layout.slotUnitFrontX(dir);
            title = Ui.label(w, faceX - dir * 0.3, 69.45, zc + 0.5, 0.8f);
            int in = -dir;
            String[] low = {"§cBET −", "§6§lSPIN", "§aBET ＋"};
            for (int k = 0; k < 3; k++) {
                final int kk = k;
                Ui.wallButton(w, Layout.slotRowAX(dir), 65, Layout.slotCol(dir, zc, k), in, 0, 0.92, 0.55f, low[k], p -> {
                    if (!mine(seat, p)) return;
                    if (kk == 1) spin(p); else changeBet(p, kk == 0 ? -1 : 1);
                });
                Ui.wallButton(w, Layout.slotRowBX(dir), 66, Layout.slotCol(dir, zc, k), in, 0, 0.92, 0.55f, "§e§lSTOP", p -> {
                    if (mine(seat, p)) stop(kk, p);
                });
            }
            seat = Seats.add(w, Layout.slotSeatX(dir), 65, zc, Layout.slotYaw(dir), new Seats.Listener() {
                @Override public void onSit(ServerPlayerEntity p) { ensureCoins(p); msg = "§7SPINで回して、STOPで1つずつ止めよう"; render(); }
                @Override public void onLeave(UUID id) { if (spinning) { for (int k = 0; k < 3; k++) if (!stopped[k]) stopped[k] = true; settle(id); } msg = "§7(空席)"; render(); }
            });
            for (int k = 0; k < 3; k++) draw(k);
            render();
        }

        int n() { return STRIP.length; }

        void draw(int k) {
            int p = pos[k], n = n();
            cell[k][0].item(ICON[STRIP[(p + 1) % n]]);
            cell[k][1].item(ICON[STRIP[p]]);
            cell[k][2].item(ICON[STRIP[(p - 1 + n) % n]]);
        }

        void render() {
            title.text("§6§l★ SLOT ★ §7BET §f" + BETS[betIdx] + "\n" + msg);
        }

        void changeBet(ServerPlayerEntity p, int d) {
            if (spinning) { Util.actionBar(p, "§7回転中はベットを変えられません"); return; }
            betIdx = Math.max(0, Math.min(BETS.length - 1, betIdx + d));
            Util.actionBar(p, "§eベット §f" + BETS[betIdx] + " §7/ 所持 " + bal(p));
            render();
        }

        void spin(ServerPlayerEntity p) {
            if (spinning) { Util.actionBar(p, "§eSTOPボタンで1つずつ止めよう"); return; }
            ensureCoins(p);
            bet = BETS[betIdx];
            if (!Coins.take(p.getServer(), p.getUuid(), bet)) { Util.actionBar(p, "§cコインが足りません(所持 " + bal(p) + ")"); return; }
            for (int k = 0; k < 3; k++) { pos[k] = RND.nextInt(n()); stopped[k] = false; }
            spinning = true; step = 0; idle = 0;
            msg = "§eSTOPで止めよう!(ベリー=赤 / セブン=星)";
            sound(w, BlockPos.ofFloored(cx, 67, cz), SoundEvents.BLOCK_LEVER_CLICK, 1f);
            render();
        }

        void stop(int k, ServerPlayerEntity p) {
            if (!spinning) { Util.actionBar(p, "§7先にSPINで回してください"); return; }
            if (stopped[k]) return;
            stopped[k] = true;
            sound(w, BlockPos.ofFloored(cx, 67, cz), SoundEvents.BLOCK_STONE_BUTTON_CLICK_ON, 0.8f + 0.2f * k);
            draw(k);
            if (stopped[0] && stopped[1] && stopped[2]) settle(p.getUuid());
        }

        void settle(UUID who) {
            spinning = false;
            int a = STRIP[pos[0]], b = STRIP[pos[1]], c = STRIP[pos[2]];
            long pay = 0;
            if (a == b && b == c) pay = (long) PAY[a] * bet;
            else {
                int berries = (a == 0 ? 1 : 0) + (b == 0 ? 1 : 0) + (c == 0 ? 1 : 0);
                if (berries == 2) pay = bet;
            }
            MinecraftServer s = w.getServer();
            if (pay > 0) Coins.add(s, who, pay);
            boolean win = pay > bet;
            msg = pay == 0 ? "§cはずれ -" + bet : pay == bet ? "§eベリー2つ 返金" : (a == 4 ? "§6§l★ JACKPOT!! ★ " : "§a§l当たり! ") + "§a+" + (pay - bet);
            ServerPlayerEntity p = s.getPlayerManager().getPlayer(who);
            if (p != null) Util.actionBar(p, msg + " §7/ 所持 §f" + bal(p));
            fx(w, cx, 68, cz, win);
            render();
        }

        void tick() {
            if (!spinning) return;
            if (++idle > 600) {    // 30秒放置したら自動で止める
                for (int k = 0; k < 3; k++) if (!stopped[k]) { stopped[k] = true; draw(k); }
                if (seat.user != null) settle(seat.user);
                return;
            }
            if (++step >= STEP) {
                step = 0;
                for (int k = 0; k < 3; k++) if (!stopped[k]) { pos[k] = (pos[k] + 1) % n(); draw(k); }
            }
        }
    }

    // ================================================================ 共通: 卓の財布・通知
    abstract static class Table {
        final ServerWorld w;
        final UUID[] who;
        final double sx, sy, sz;   // 効果音の位置

        Table(ServerWorld w, int seats, double sx, double sy, double sz) { this.w = w; who = new UUID[seats]; this.sx = sx; this.sy = sy; this.sz = sz; }

        long balOf(int seat) { return who[seat] == null ? 0 : Coins.get(w.getServer(), who[seat]); }
        boolean takeFrom(int seat, long n) { return who[seat] != null && Coins.take(w.getServer(), who[seat], n); }
        void giveTo(int seat, long n) { if (who[seat] != null) Coins.add(w.getServer(), who[seat], n); }

        List<ServerPlayerEntity> players() {
            List<ServerPlayerEntity> l = new ArrayList<>();
            for (UUID id : who) if (id != null) { ServerPlayerEntity p = w.getServer().getPlayerManager().getPlayer(id); if (p != null) l.add(p); }
            return l;
        }

        void say(String s) { for (ServerPlayerEntity p : players()) p.sendMessage(Util.plain(s)); }
        String nameOf(int seat) {
            if (who[seat] == null) return "";
            ServerPlayerEntity p = w.getServer().getPlayerManager().getPlayer(who[seat]);
            return p == null ? "?" : p.getName().getString();
        }
        int seatIndex(UUID id) { for (int i = 0; i < who.length; i++) if (id.equals(who[i])) return i; return -1; }
    }

    // ================================================================ ブラックジャック(3席)
    static final class BjTable extends Table implements BlackjackTable.Env {
        final BlackjackTable t;
        final Seats.Seat[] seat = new Seats.Seat[BlackjackTable.SEATS];
        final Ui.Label[][] hand = new Ui.Label[BlackjackTable.SEATS][7];
        final Ui.Label[] dealerCards = new Ui.Label[8];
        final Ui.Label[] seatL = new Ui.Label[BlackjackTable.SEATS];
        final Ui.Label[] hitL = new Ui.Label[BlackjackTable.SEATS];
        final Ui.Label dealerL, statusL;
        boolean dirty = true;

        BjTable(ServerWorld w) {
            super(w, BlackjackTable.SEATS, 0.5, 66, 35.5);
            t = new BlackjackTable(this, RND);
            final double ny = 66.8, nearZ = 34.9, farZ = 36.6;
            for (int i = 0; i < BlackjackTable.SEATS; i++) {
                final int s = i;
                int sx = Layout.BJ_SEAT_X[i];
                for (int j = 0; j < 7; j++) { hand[i][j] = Ui.cardLabel(w, sx + 0.5 - 0.7 + j * 0.45, ny, nearZ, 0.8f); hand[i][j].card(-1); }
                seatL[i] = Ui.label(w, sx + 0.5, 67.55, nearZ, 0.8f);
                seat[i] = Seats.add(w, sx, 65, Layout.BJ_SEAT_Z, 0f, new Seats.Listener() {
                    @Override public void onSit(ServerPlayerEntity p) { ensureCoins(p); who[s] = p.getUuid(); t.sit(s); }
                    @Override public void onLeave(UUID id) { t.leave(s); who[s] = null; dirty = true; }
                });
                String[] names = {"§cBET −", "§6§lDEAL", "§6§lSTAND", "§d§lDOUBLE", "§aBET ＋"};
                for (int k = 0; k < 5; k++) {
                    final int kk = k;
                    Ui.Label l = Ui.wallButton(w, Layout.btnX(sx, k, 1), 65, Layout.BJ_BTN_Z, 0, -1, 0.92, 0.5f, names[k], p -> {
                        if (!mine(seat[s], p)) return;
                        switch (kk) {
                            case 0 -> t.changeBet(s, -1);
                            case 1 -> { if (t.phase == BlackjackTable.Phase.WAIT) t.dealPress(s); else t.hit(s); }
                            case 2 -> t.stand(s);
                            case 3 -> t.doubleDown(s);
                            default -> t.changeBet(s, 1);
                        }
                    });
                    if (k == 1) hitL[i] = l;
                }
            }
            for (int j = 0; j < 8; j++) { dealerCards[j] = Ui.cardLabel(w, 0.5 - 1.0 + j * 0.5, ny, farZ, 0.8f); dealerCards[j].card(-1); }
            dealerL = Ui.label(w, 0.5, 67.55, farZ, 0.9f);
            statusL = Ui.label(w, 0.5, 68.4, farZ, 1.0f);
            render();
        }

        // ---- 財布・通知
        @Override public long bal(int s) { return balOf(s); }
        @Override public boolean take(int s, long n) { return takeFrom(s, n); }
        @Override public void give(int s, long n) { giveTo(s, n); }
        @Override public void changed() { dirty = true; }
        @Override public void msg(String m) { say("§a[ブラックジャック] " + m); }
        @Override public void sfx(String k) { Casino.sfx(w, sx, sy, sz, k); }

        void tick() {
            t.tick();
            if (dirty || w.getTime() % 20 == 0) { dirty = false; render(); }
        }

        void render() {
            for (int i = 0; i < BlackjackTable.SEATS; i++) {
                List<Integer> h = t.hand.get(i);
                for (int j = 0; j < 7; j++) hand[i][j].card(j < h.size() ? h.get(j) : -1);
                if (!t.seated[i]) { seatL[i].text(""); hitL[i].text("§6§lDEAL"); continue; }
                String nm = nameOf(i);
                if (t.playing[i]) {
                    int v = BlackjackTable.value(h);
                    String tail = !t.outcome[i].isEmpty() ? t.outcome[i] : (t.done[i] ? "§7待機中" : "§eあなたの番");
                    seatL[i].text("§f" + nm + " §b(" + v + (BlackjackTable.soft(h) ? "S" : "") + ") §e" + t.bet[i] + "\n" + tail);
                } else {
                    seatL[i].text("§f" + nm + "\n§7ベット §e" + t.betAmount(i) + (t.ready[i] ? " §a準備OK" : " §7DEALで参加"));
                }
                hitL[i].text(t.phase == BlackjackTable.Phase.WAIT ? (t.ready[i] ? "§a§l準備OK" : "§6§lDEAL") : "§e§lHIT");
            }
            for (int j = 0; j < 8; j++) {
                int c = -1;
                if (j < t.dealer.size()) c = (j == 1 && t.dealerHidden && t.phase != BlackjackTable.Phase.WAIT) ? Cards.BACK : t.dealer.get(j);
                dealerCards[j].card(c);
            }
            if (t.dealer.isEmpty()) dealerL.text("§6§lBLACKJACK §7ディーラーは17でスタンド / BJは3:2");
            else dealerL.text("§6ディーラー " + (t.dealerHidden ? "§7(?)" : "§f(" + BlackjackTable.value(t.dealer) + ")"));
            statusL.text(switch (t.phase) {
                case WAIT -> t.timer > 0 ? "§e開始まで " + Math.max(0, 10 - t.timer / 20) + " 秒 §7(全員DEALで即開始)" : "§7座ってDEALを押すと参加";
                case PLAY -> "§b各自 HIT / STAND / DOUBLE (残り " + Math.max(0, t.timer / 20) + " 秒)";
                case DEALER -> "§eディーラーの番";
                case RESULT -> "§aラウンド終了";
            });
        }
    }

    // ================================================================ ポーカー(テキサスホールデム 4席)
    static final class PokerTable extends Table implements Holdem.Env {
        final Holdem h;
        final Seats.Seat[] seat = new Seats.Seat[Holdem.SEATS];
        final Ui.Label[] board = new Ui.Label[5];
        final Ui.Label[][] hole = new Ui.Label[Holdem.SEATS][2];
        final Ui.Label[] seatL = new Ui.Label[Holdem.SEATS];
        final Ui.Label[] callL = new Ui.Label[Holdem.SEATS], raiseL = new Ui.Label[Holdem.SEATS], amtL = new Ui.Label[Holdem.SEATS];
        final Ui.Label potL, resultL;
        final String[] held = new String[Holdem.SEATS];
        boolean dirty = true;

        PokerTable(ServerWorld w) {
            super(w, Holdem.SEATS, 0.5, 66, 50.0);
            h = new Holdem(this, RND);
            Arrays.fill(held, "");
            for (int j = 0; j < 5; j++) { board[j] = Ui.cardLabel(w, 0.5 + (j - 2) * 1.0, 66.8, 50.0, 0.85f); board[j].card(-1); }
            potL = Ui.label(w, 0.5, 67.75, 50.0, 1.0f);
            resultL = Ui.label(w, 0.5, 68.7, 50.0, 0.85f);
            for (int i = 0; i < Holdem.SEATS; i++) {
                final int s = i;
                int[] st = Layout.PK_SEAT[i];
                double cz = st[2] > 0 ? 48.3 : 51.7;
                for (int j = 0; j < 2; j++) { hole[i][j] = Ui.cardLabel(w, st[0] + 0.5 + (j - 0.5) * 0.55, 66.75, cz, 0.8f); hole[i][j].card(-1); }
                seatL[i] = Ui.label(w, st[0] + 0.5, 67.55, cz, 0.8f);
                float yaw = st[2] > 0 ? 0f : 180f;
                seat[i] = Seats.add(w, st[0], 65, st[1], yaw, new Seats.Listener() {
                    @Override public void onSit(ServerPlayerEntity p) { ensureCoins(p); who[s] = p.getUuid(); h.sit(s); }
                    @Override public void onLeave(UUID id) { h.leave(s); who[s] = null; clearHole(id); held[s] = ""; dirty = true; }
                });
                int bz = st[1] + st[2];
                String[] names = {"§c§lFOLD", "§a§lCHECK", "§6§lRAISE", "§d§lALL-IN", "§b額 ▶"};
                for (int k = 0; k < 5; k++) {
                    final int kk = k;
                    Ui.Label l = Ui.wallButton(w, Layout.btnX(st[0], k, st[2]), 65, bz, 0, -st[2], 0.92, 0.5f, names[k], p -> {
                        if (!mine(seat[s], p)) return;
                        if (kk == 4) { h.cycleRaise(s); return; }
                        if (!h.canAct(s)) { Util.actionBar(p, h.phase == Holdem.Phase.BET ? "§7あなたの番ではありません" : "§7いまは操作できません"); return; }
                        switch (kk) {
                            case 0 -> h.act(s, Holdem.Act.FOLD);
                            case 1 -> h.act(s, Holdem.Act.CALL);
                            case 2 -> h.act(s, Holdem.Act.RAISE);
                            default -> h.act(s, Holdem.Act.ALLIN);
                        }
                    });
                    if (k == 1) callL[i] = l; else if (k == 2) raiseL[i] = l; else if (k == 4) amtL[i] = l;
                }
            }
            render();
        }

        @Override public long bal(int s) { return balOf(s); }
        @Override public boolean take(int s, long n) { return takeFrom(s, n); }
        @Override public void give(int s, long n) { giveTo(s, n); }
        @Override public void changed() { dirty = true; }
        @Override public void msg(String m) { say("§b[ポーカー] " + m); }
        @Override public void sfx(String k) { Casino.sfx(w, sx, sy, sz, k); }

        void tick() {
            h.tick();
            if (dirty || w.getTime() % 20 == 0) { dirty = false; render(); }
        }

        void clearHole(UUID id) {
            ServerPlayerEntity p = id == null ? null : w.getServer().getPlayerManager().getPlayer(id);
            if (p == null) return;
            p.getInventory().setStack(3, ItemStack.EMPTY);
            p.getInventory().setStack(4, ItemStack.EMPTY);
        }

        static ItemStack cardItem(int c) {
            ItemStack st = new ItemStack(Items.PAPER);
            st.getOrCreateNbt().putInt("CustomModelData", Cards.model(c));
            st.setCustomName(Text.literal(Cards.text(c)));
            return st;
        }

        void render() {
            // 場のカード
            boolean hand = h.phase == Holdem.Phase.BET || h.phase == Holdem.Phase.RUNOUT || h.phase == Holdem.Phase.RESULT;
            for (int j = 0; j < 5; j++) board[j].card(j < h.shown ? h.board[j] : (hand ? Cards.BACK : -1));
            // ポット表示
            potL.text(switch (h.phase) {
                case WAIT -> {
                    int n = 0; for (int i = 0; i < Holdem.SEATS; i++) if (h.seated[i]) n++;
                    yield n < 2 ? "§7テキサスホールデム §f(2人以上で開始)\n§7SB " + Holdem.SB + " / BB " + Holdem.BB
                            : "§e開始まで " + Math.max(0, 8 - h.timer / 20) + " 秒";
                }
                default -> "§6POT §f" + h.pot() + "\n§7" + h.street + (h.phase == Holdem.Phase.BET ? " / 現在のベット §f" + h.currentBet : "");
            });
            resultL.text(h.phase == Holdem.Phase.RESULT ? h.result : "");
            for (int i = 0; i < Holdem.SEATS; i++) {
                boolean in = h.inHand[i];
                int c0 = h.hole[i][0], c1 = h.hole[i][1];
                boolean show = in && !h.folded[i] && (h.revealed[i]);
                hole[i][0].card(in && !h.folded[i] ? (show ? c0 : Cards.BACK) : -1);
                hole[i][1].card(in && !h.folded[i] ? (show ? c1 : Cards.BACK) : -1);
                if (!h.seated[i]) { seatL[i].text(""); continue; }
                String tag = !in ? "§7待機" : h.folded[i] ? "§7フォールド" : h.allIn[i] ? "§dオールイン" : (h.turn == i ? "§e§l▶ あなたの番 (" + Math.max(0, h.timer / 20) + ")" : "§bBET " + h.bet[i]);
                seatL[i].text("§f" + nameOf(i) + (h.dealer == i && in ? " §6(D)" : "") + "\n§e" + balOf(i) + " " + tag);
                boolean my = h.canAct(i);
                long tc = h.toCall(i);
                callL[i].text(tc == 0 ? "§a§lCHECK" : "§a§lCALL " + Math.min(tc, balOf(i)));
                raiseL[i].text("§6§lRAISE +" + h.raiseAmount(i));
                amtL[i].text("§b額 ▶ " + h.raiseAmount(i));
                // 自分の手札(持ち札として手元だけに見せる): ホットバー + アクションバー
                String key = in && !h.folded[i] ? c0 + "," + c1 : "";
                if (!key.equals(held[i])) {
                    held[i] = key;
                    ServerPlayerEntity p = who[i] == null ? null : w.getServer().getPlayerManager().getPlayer(who[i]);
                    if (p != null) {
                        if (key.isEmpty()) clearHole(who[i]);
                        else { p.getInventory().setStack(3, cardItem(c0)); p.getInventory().setStack(4, cardItem(c1)); }
                    }
                }
                if (!key.isEmpty() && w.getTime() % 20 == 0) {
                    ServerPlayerEntity p = who[i] == null ? null : w.getServer().getPlayerManager().getPlayer(who[i]);
                    if (p != null) Util.actionBar(p, "§7あなたの手札 " + Cards.text(c0) + " " + Cards.text(c1) + (my ? "  §e§l← あなたの番" : ""));
                }
            }
        }
    }
}
