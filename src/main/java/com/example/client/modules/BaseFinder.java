package com.example.client.modules;

import com.example.client.Module;
import com.example.client.Module.Category;
import com.example.client.Setting;
import net.minecraft.block.entity.*;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.ItemFrameEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.EmptyChunk;
import net.minecraft.world.chunk.WorldChunk;

import java.util.*;

/**
 * Looks through the chunks you have loaded for signs that players built there, scores every
 * chunk, joins neighbouring chunks into areas, and tells you in chat where the likely bases are.
 *
 * Signals and weights (player-made things count a lot, things that spawn naturally count a little):
 *   beacon 10, shulker box 6, ender chest 4, armor stand 3, banner 3, crafter 3, enchanting table 3,
 *   named mob 3, hopper 2, sign 2, brewing stand 2, item frame 2, tamed pet 2, jukebox 2,
 *   furnace/smoker/blast furnace 1.5, dispenser/dropper 1.5, chest/barrel 1, bed 1.
 * Dungeon chests (same chunk as a spawner) and village blocks (same chunk as a bell) are mostly ignored.
 */
public class BaseFinder extends Module {
    private final Setting.Num radius     = add(new Setting.Num("Scan radius (chunks)", 12, 2, 32, 1));
    private final Setting.Num minScore   = add(new Setting.Num("Min score", 15, 4, 60, 1));
    private final Setting.Num interval   = add(new Setting.Num("Rescan seconds", 3, 1, 15, 1));
    private final Setting.Bool entities  = add(new Setting.Bool("Count entities", true));
    private final Setting.Bool chat      = add(new Setting.Bool("Chat alerts", true));
    private final Setting.Bool ignoreVillages = add(new Setting.Bool("Ignore villages", true));

    /** A cluster of touching chunks that together look like a base. */
    public static final class Area {
        public final long key;           // chunk key of the strongest chunk
        public final BlockPos center;    // weighted centre of every signal
        public final double score;
        public final String summary;     // e.g. "8 chests, 2 shulkers, beacon"

        Area(long key, BlockPos center, double score, String summary) {
            this.key = key; this.center = center; this.score = score; this.summary = summary;
        }
    }

    /** Per-chunk tally. */
    private static final class Tally {
        final Map<String, Integer> counts = new LinkedHashMap<>();
        double score, sx, sy, sz, weight;
        boolean spawner, bell;

        void add(String label, double w, BlockPos p) {
            counts.merge(label, 1, Integer::sum);
            score += w;
            sx += p.getX() * w; sy += p.getY() * w; sz += p.getZ() * w; weight += w;
        }
    }

    private List<Area> areas = Collections.emptyList();
    private final Map<Long, Double> alerted = new HashMap<>();
    private int timer = 0;

    public BaseFinder() { super("BaseFinder", Category.CLIENT); }

    /** Latest results, strongest first. Handy for a HUD or ESP later. */
    public List<Area> areas() { return areas; }

    @Override public void onEnable() {
        timer = 0;
        alerted.clear();
        areas = Collections.emptyList();
        say(Formatting.GRAY + "Scanning loaded chunks for bases...");
    }

    @Override public void onDisable() {
        areas = Collections.emptyList();
        alerted.clear();
    }

    @Override public void onTick() {
        if (mc.world == null || mc.player == null) return;
        if (timer-- > 0) return;
        timer = (int) interval.value * 20;
        scan(mc.world);
    }

    // ---------- scanning ----------

    private void scan(ClientWorld world) {
        int pcx = mc.player.getBlockX() >> 4, pcz = mc.player.getBlockZ() >> 4;
        int r = (int) radius.value;
        Map<Long, Tally> tallies = new HashMap<>();

        for (int cx = pcx - r; cx <= pcx + r; cx++) {
            for (int cz = pcz - r; cz <= pcz + r; cz++) {
                WorldChunk wc = world.getChunkManager().getWorldChunk(cx, cz, false);
                if (wc == null || wc instanceof EmptyChunk) continue;
                Tally t = null;
                for (BlockEntity be : wc.getBlockEntities().values()) {
                    if (t == null) t = new Tally();
                    scoreBlockEntity(t, be);
                }
                if (t != null) tallies.put(key(cx, cz), t);
            }
        }

        if (entities.value) {
            for (Entity e : world.getEntities()) {
                if (e instanceof PlayerEntity) continue;
                int cx = e.getBlockX() >> 4, cz = e.getBlockZ() >> 4;
                if (Math.abs(cx - pcx) > r || Math.abs(cz - pcz) > r) continue;
                Tally t = tallies.computeIfAbsent(key(cx, cz), k -> new Tally());
                scoreEntity(t, e);
            }
        }

        for (Tally t : tallies.values()) dampenNatural(t);

        areas = cluster(tallies);
        if (chat.value) alert();
    }

    private static void scoreBlockEntity(Tally t, BlockEntity be) {
        BlockPos p = be.getPos();
        if (be instanceof BeaconBlockEntity)            t.add("beacon", 10, p);
        else if (be instanceof ShulkerBoxBlockEntity)   t.add("shulker", 6, p);
        else if (be instanceof EnderChestBlockEntity)   t.add("ender chest", 4, p);
        else if (be instanceof BannerBlockEntity)       t.add("banner", 3, p);
        else if (be instanceof CrafterBlockEntity)      t.add("crafter", 3, p);
        else if (be instanceof EnchantingTableBlockEntity) t.add("enchanting table", 3, p);
        else if (be instanceof HopperBlockEntity)       t.add("hopper", 2, p);
        else if (be instanceof SignBlockEntity)         t.add("sign", 2, p);
        else if (be instanceof BrewingStandBlockEntity) t.add("brewing stand", 2, p);
        else if (be instanceof JukeboxBlockEntity)      t.add("jukebox", 2, p);
        else if (be instanceof AbstractFurnaceBlockEntity) t.add("furnace", 1.5, p);
        else if (be instanceof DispenserBlockEntity)    t.add("dispenser", 1.5, p);
        else if (be instanceof ChestBlockEntity)        t.add("chest", 1, p);
        else if (be instanceof BarrelBlockEntity)       t.add("barrel", 1, p);
        else if (be instanceof BedBlockEntity)          t.add("bed", 1, p);
        else if (be instanceof MobSpawnerBlockEntity)   t.spawner = true;
        else if (be instanceof BellBlockEntity)         t.bell = true;
    }

    private static void scoreEntity(Tally t, Entity e) {
        BlockPos p = e.getBlockPos();
        if (e instanceof ArmorStandEntity)                       t.add("armor stand", 3, p);
        else if (e instanceof ItemFrameEntity)                   t.add("item frame", 2, p);
        else if (e instanceof TameableEntity te && te.isTamed()) t.add("pet", 2, p);
        else if (e.hasCustomName())                              t.add("named mob", 3, p);
    }

    /** Take the score back off things that are probably from a dungeon or a village. */
    private void dampenNatural(Tally t) {
        if (t.spawner) {
            // dungeons have 1-2 chests next to the spawner
            int chests = Math.min(2, t.counts.getOrDefault("chest", 0));
            t.score -= chests;
        }
        if (t.bell && ignoreVillages.value) {
            for (String villageThing : new String[]{"bed", "barrel", "furnace", "chest", "brewing stand"}) {
                int n = t.counts.getOrDefault(villageThing, 0);
                double w = villageThing.equals("furnace") ? 1.5 : villageThing.equals("brewing stand") ? 2 : 1;
                t.score -= n * w * 0.8;
            }
        }
        // lots of plain chests in one chunk are a storage room, but don't let one chunk run away
        t.score = Math.max(0, Math.min(t.score, 80));
    }

    /** Join touching chunks that each have some signal, then keep the groups over the threshold. */
    private List<Area> cluster(Map<Long, Tally> tallies) {
        double seedMin = Math.max(2, minScore.value / 4);
        Set<Long> seen = new HashSet<>();
        List<Area> out = new ArrayList<>();

        for (Map.Entry<Long, Tally> start : tallies.entrySet()) {
            if (seen.contains(start.getKey()) || start.getValue().score < seedMin) continue;
            Deque<Long> queue = new ArrayDeque<>();
            queue.add(start.getKey());
            seen.add(start.getKey());

            double score = 0, sx = 0, sy = 0, sz = 0, w = 0, best = -1;
            long bestKey = start.getKey();
            Map<String, Integer> counts = new HashMap<>();

            while (!queue.isEmpty()) {
                long k = queue.poll();
                Tally t = tallies.get(k);
                score += t.score;
                sx += t.sx; sy += t.sy; sz += t.sz; w += t.weight;
                t.counts.forEach((label, n) -> counts.merge(label, n, Integer::sum));
                if (t.score > best) { best = t.score; bestKey = k; }

                int cx = (int) (k >> 32), cz = (int) k;
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                    long n = key(cx + dx, cz + dz);
                    Tally nt = tallies.get(n);
                    if (nt != null && nt.score > 0 && seen.add(n)) queue.add(n);
                }
            }

            if (score < minScore.value || w <= 0) continue;
            BlockPos center = BlockPos.ofFloored(sx / w, sy / w, sz / w);
            out.add(new Area(bestKey, center, score, summarize(counts)));
        }

        out.sort((a, b) -> Double.compare(b.score, a.score));
        return out;
    }

    private void alert() {
        for (Area a : areas) {
            Double last = alerted.get(a.key);
            if (last != null && a.score < last * 1.5) continue;  // only re-alert if it grew a lot
            alerted.put(a.key, a.score);

            double dx = a.center.getX() + 0.5 - mc.player.getX();
            double dz = a.center.getZ() + 0.5 - mc.player.getZ();
            int dist = (int) Math.sqrt(dx * dx + dz * dz);
            say(Formatting.AQUA + "Possible base " + Formatting.WHITE + a.center.getX() + " " + a.center.getY() + " "
                    + a.center.getZ() + Formatting.GRAY + " (" + dist + "m " + compass(dx, dz) + ", score "
                    + Math.round(a.score) + ") " + Formatting.WHITE + a.summary);
        }
    }

    // ---------- helpers ----------

    private static long key(int cx, int cz) { return ((long) cx << 32) | (cz & 0xFFFFFFFFL); }

    private static String summarize(Map<String, Integer> counts) {
        List<Map.Entry<String, Integer>> list = new ArrayList<>(counts.entrySet());
        list.sort((a, b) -> b.getValue() - a.getValue());
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(4, list.size()); i++) {
            if (i > 0) sb.append(", ");
            int n = list.get(i).getValue();
            String label = list.get(i).getKey();
            sb.append(n == 1 ? label : n + " " + plural(label));
        }
        return sb.toString();
    }

    private static String plural(String s) {
        if (s.endsWith("ch") || s.endsWith("sh") || s.endsWith("x")) return s + "es";
        return s + "s";
    }

    private static String compass(double dx, double dz) {
        // Minecraft: +X is east, +Z is south
        double deg = Math.toDegrees(Math.atan2(dx, -dz));
        if (deg < 0) deg += 360;
        String[] dirs = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        return dirs[(int) Math.round(deg / 45) % 8];
    }

    private void say(String msg) {
        if (mc.player != null)
            mc.player.sendMessage(Text.literal(Formatting.DARK_AQUA + "[BaseFinder] " + Formatting.RESET + msg), false);
    }
}
