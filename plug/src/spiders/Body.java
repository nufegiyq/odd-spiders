package spiders;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.craftbukkit.entity.CraftSpider;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.*;
import org.joml.*;
import java.lang.Math;

/** What Java players see: small pieces riding one invisible anchor that follows the real, invisible spider. Grown out of the odd skeletons' Body.java. */
public class Body {
    static final String TAG = "oddspider_part", NS = "oddspiders";
    /** Private tests only (-Doddspiders.trace=FILE): writes down every pose sent to players, for the one tagged "trace". */
    private static final String FILE = System.getProperty("oddspiders.trace"); private static final Map<String, java.io.PrintStream> FILES = new HashMap<>(); private java.io.PrintStream trace() { return FILE == null || !mob.getScoreboardTags().contains("trace") ? null : FILES.computeIfAbsent(rig.name, k -> open(FILE + "." + k)); }
    private static java.io.PrintStream open(String f) { try { return f == null ? null : new java.io.PrintStream(new java.io.FileOutputStream(f), true); } catch (java.io.IOException e) { return null; } }
    private final Rig rig; private final Spider mob; private final ItemDisplay anchor; private final Interaction touch; private final Plugin plugin;
    private final Map<String, ItemDisplay> parts = new LinkedHashMap<>(); private final Map<String, String> items = new HashMap<>(); private final Set<UUID> viewers = new HashSet<>(); private final java.util.Random r = new java.util.Random();
    private final double[] ground = new double[8], fx = new double[8], fy = new double[8], fz = new double[8], lx = new double[8], lz = new double[8]; private final boolean[] swing = new boolean[8]; private boolean stepping; private Location last, shown; private double step = r.nextDouble(), go, avg, body, spin, headYaw, headPitch, climb, air, bite, vx, vz; private int age = r.nextInt(400) * 2, red, dead = -1, chomp, aloft, off, wall; private boolean walking, up;

    public Body(Plugin plugin, Spider mob, Rig rig) {
        this.plugin = plugin; this.mob = mob; this.rig = rig; last = mob.getLocation(); body = mob.getBodyYaw(); Location at = flat(last); shown = at.clone();
        anchor = at.getWorld().spawn(at, ItemDisplay.class, d -> { base(d); d.setShadowRadius(.8f); d.setShadowStrength(1); });
        for (Rig.Bone b : rig.bones) if (b.item() != null) {
            items.put(b.name(), b.item()); ItemDisplay part = at.getWorld().spawn(at, ItemDisplay.class, d -> { base(d); d.setItemStack(item(b.name(), false)); d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE); });
            parts.put(b.name(), part); anchor.addPassenger(part);
        }
        // a tall creature on a spider's low body: hits on the rest of him are passed on
        touch = rig.n("tall") == 0 ? null : at.getWorld().spawn(at, Interaction.class, i -> { i.setVisibleByDefault(false); i.setPersistent(false); i.setInteractionWidth(.95f); i.setInteractionHeight((float) rig.n("tall") / 16); i.setResponsive(true); i.addScoreboardTag(TAG); });
        if (touch != null) anchor.addPassenger(touch);
        pose(0);
    }
    private ItemStack item(String n, boolean red) {
        ItemStack i = new ItemStack(Material.PAPER);
        i.editMeta(m -> { m.setItemModel(new NamespacedKey(NS, rig.name + "_" + items.get(n))); if (red) { var c = m.getCustomModelDataComponent(); c.setColors(List.of(Color.fromRGB(255, 110, 100))); m.setCustomModelDataComponent(c); } });
        return i;
    }
    private static void base(ItemDisplay d) { d.setVisibleByDefault(false); d.setPersistent(false); d.setTeleportDuration(2); d.setInterpolationDuration(2); d.setViewRange(.9f); d.addScoreboardTag(TAG); }
    private static Location flat(Location l) { l = l.clone(); l.setYaw(0); l.setPitch(0); return l; }
    private static double wrap(double d) { return ((d % 360) + 540) % 360 - 180; }
    public boolean is(Entity e) { return e.equals(touch); }
    public String look() { return rig.name; }
    public double tall() { return rig.n("tall") / 16; }
    public boolean climbing() { return up; }
    /** The wall he is on: 1 south, 2 west, 3 north, 4 east (the way he faces, in quarter turns). */
    public int wall() { return up ? wall : 0; }
    public boolean flying() { return aloft > 2; }
    public boolean biting() { return chomp > 0; }

    public void show(Player p) { if (viewers.add(p.getUniqueId())) { p.showEntity(plugin, anchor); parts.values().forEach(d -> p.showEntity(plugin, d)); if (touch != null && dead < 0) p.showEntity(plugin, touch); } }
    public void hide(Player p) { if (viewers.remove(p.getUniqueId())) { if (touch != null) p.hideEntity(plugin, touch); parts.values().forEach(d -> p.hideEntity(plugin, d)); p.hideEntity(plugin, anchor); } }
    public void remove() { if (touch != null) touch.remove(); parts.values().forEach(Entity::remove); parts.clear(); anchor.remove(); }
    public void hurt() { if (red == 0) parts.forEach((n, d) -> d.setItemStack(item(n, true))); red = 10; }
    public void bite() { chomp = 5; }
    /** Over he goes, legs in the air, for as long as the game keeps a dead spider. */
    public void die() { dead = 0; if (touch != null) touch.remove(); }
    private static void move(ItemDisplay d, Vector3f p, Quaternionf q, float size, int ticks) { d.setInterpolationDuration(ticks); d.setInterpolationDelay(0); d.setTransformation(new Transformation(p, q, new Vector3f(size), new Quaternionf())); }

    /** Returns false once he is gone. */
    public boolean tick() {
        age++; if (red > 0 && --red == 0) parts.forEach((n, d) -> d.setItemStack(item(n, false)));
        if (dead >= 0) { if (++dead > 20) { remove(); return false; } ease(0, 0); go *= .6; for (int i = 0; i < 8; i++) { fx[i] *= .6; fy[i] *= .6; fz[i] *= .6; } climb *= .6; air *= .6; pose(2); return true; }
        var h = ((CraftSpider) mob).getHandle(); Location now = mob.getLocation(); double dx = now.getX() - last.getX(), dy = now.getY() - last.getY(), dz = now.getZ() - last.getZ();
        aloft = mob.isOnGround() || mob.isInWater() || mob.isInsideVehicle() ? 0 : aloft + 1;
        int w = h.isClimbing() && aloft > 1 ? wallAt(now) : 0; if (w > 0) { wall = w; up = true; off = 0; } else if (up && (++off > 3 || aloft == 0)) up = false;
        // Only movement that gets somewhere counts as walking, or his legs would tremble (learned on the zombies, 0.3.3).
        vx += (dx - vx) * .3; vz += (dz - vz) * .3; double speed = Math.hypot(vx, vz); walking = speed > (walking ? .018 : .03);
        double was = body, to = up ? (wall - 1) * 90 : mob.getBodyYaw(); body = wrap(body + Math.clamp(wrap(to - body) * .5, -15, 15));          // never faster than his legs can follow
        double ox = now.getX() - shown.getX(), oz = now.getZ() - shown.getZ(), far = Math.hypot(ox, oz), gx = 0, gz = 0; boolean moved = false;
        if (far > 2 || !now.getWorld().equals(shown.getWorld())) { shown = flat(now); moved = true; }
        else if (far > .001 && (walking || up || far > .15)) { gx = ox * .5; gz = oz * .5; shown.add(gx, 0, gz); moved = true; }
        if (now.getY() != shown.getY()) { shown.setY(now.getY()); moved = true; }
        if (moved) anchor.teleport(shown);
        spin = wrap(body - was); stride(gx, gz, up ? dy : 0, spin);
        ease(up ? 1 : 0, aloft > 2 && !up ? 1 : 0);
        double look = rig.n("look"); headYaw += (Math.clamp(wrap(now.getYaw() - body), -look, look) * (1 - climb) - headYaw) * .4; headPitch += (Math.clamp(now.getPitch(), -40, 40) * (1 - climb) - headPitch) * .4;
        if (age % 2 == 0) feel(now);
        last = now; if (trace() != null) trace().println(Bukkit.getCurrentTick() + " anchor 2 " + shown.getX() + " " + shown.getY() + " " + shown.getZ() + " " + go + " " + avg + " " + spin + " " + climb + " " + air + " " + bite + " " + body + " " + step);
        boolean busy = stepping || go > 0 || climb > 0 || air > 0 || bite > 0;    // busy: a fresh pose every tick, each eased over two, so a late message doesn't show
        if (!viewers.isEmpty() && (busy || age % 4 == 0)) pose(busy ? 2 : 4);
        return true;
    }
    private void ease(double c, double a) {
        climb += (c - climb) * .3; if (climb < .01) climb = 0; if (climb > .99) climb = 1; air += (a - air) * .35; if (air < .01) air = 0; if (air > .99) air = 1;
        if (chomp > 0) chomp--; bite += ((chomp > 1 ? 1 : 0) - bite) * (chomp > 1 ? .55 : .3); if (bite < .01) bite = 0;
    }
    /** Every foot has a spot of its own: it stays exactly there while he moves over it, then swings to where it will be needed next. */
    private void stride(double gx, double gz, double rise, double deg) {
        double y = Math.toRadians(body), ahead = (-Math.sin(y) * gx + Math.cos(y) * gz) * 16 * (1 - climb) + Math.abs(rise) * 16 * climb, right = (-Math.cos(y) * gx - Math.sin(y) * gz) * 16, w = -Math.toRadians(deg) * (1 - climb), s = Math.hypot(ahead, right) + Math.abs(w) * 19;
        int n = rig.legs(); go += (Math.min(1, s / 1.6) - go) * .3; if (go < .02) go = 0;
        if (air > .5 && climb == 0) { for (int i = 0; i < n; i++) { fx[i] *= .6; fz[i] *= .6; fy[i] *= .5; swing[i] = false; } return; }
        double rate = 0; boolean out = false; for (int i = 0; i < n; i++) out |= swing[i] || Math.hypot(fx[i], fz[i]) > 1.2;
        avg += (s - avg) * .5; if (s > .12) rate = Math.clamp(avg * Rig.DOWN / (2 * Math.clamp(3 + avg * 1.1, 3, 7.5)), .03, .2); else if (out) rate = .09;
        double old = step; step += rate; step -= Math.floor(step); double k = rate > 0 && s > .12 ? Rig.DOWN / (2 * rate) : 0;
        for (int i = 0; i < n; i++) {
            double[] f = rig.foot(i); double px = f[0] + fx[i], pz = f[1] + fz[i], mx = right + w * pz, mz = -ahead - w * px, q = rig.phase(step, i);
            if (rate == 0) { fy[i] = 0; continue; }
            if (!swing[i]) { fx[i] -= mx; fz[i] -= mz; if (q >= Rig.DOWN && (s > .12 || Math.hypot(fx[i], fz[i]) > 1.2)) { swing[i] = true; lx[i] = fx[i]; lz[i] = fz[i]; } }
            if (swing[i]) {
                double tx = (right + w * f[1]) * k, tz = (-ahead - w * f[0]) * k, over = Math.max(1, Math.hypot(tx, tz) / 9); tx /= over; tz /= over;
                if (q < Rig.DOWN) { swing[i] = false; double late = q / Math.max(rate, .001); fx[i] = tx - mx * late; fz[i] = tz - mz * late; fy[i] = 0; }
                else { double g = (q - Rig.DOWN) / (1 - Rig.DOWN), e = (1 - Math.cos(g * Math.PI)) / 2; fx[i] = lx[i] + (tx - lx[i]) * e; fz[i] = lz[i] + (tz - lz[i]) * e; fy[i] = rig.n("lift") * Math.max(.45, go) * Math.sin(g * Math.PI); }
            } else fy[i] = 0;
            double r = Math.hypot(fx[i], fz[i]); if (r > 12) { fx[i] *= 12 / r; fz[i] *= 12 / r; }          // out of reach: pushed or turned faster than he can step
        }
        stepping = rate > 0;
    }
    private int wallAt(Location l) {
        int best = 0; double least = 999; double[][] d = {{0, 1}, {-1, 0}, {0, -1}, {1, 0}};
        for (int i = 0; i < 4; i++) for (double y : new double[]{.1, .8, -.4}) {
            Location q = l.clone().add(d[i][0] * .85, y, d[i][1] * .85); if (!q.isChunkLoaded() || q.getBlock().isPassable()) continue;
            double off = Math.abs(wrap(i * 90 - mob.getYaw())); if (off < least) { least = off; best = i + 1; }
        }
        return best;
    }
    /** How high the ground is under each foot, so his feet rest on steps and slopes and don't sink into them. */
    private void feel(Location l) {
        double y = Math.toRadians(body), c = Math.cos(y), s = Math.sin(y);
        for (int i = 0; i < rig.legs(); i++) {
            double want = 0;
            if (climb == 0 && aloft == 0) {
                double[] f = rig.foot(i); double right = f[0] / 16, ahead = -f[1] / 16; Location q = l.clone().add(-c * right - s * ahead, 0, -s * right + c * ahead); double top = top(q, l.getY()); want = Double.isNaN(top) ? 0 : (top - l.getY()) * 16;
            }
            ground[i] += (want - ground[i]) * .4; if (Math.abs(want - ground[i]) < .1) ground[i] = want;
        }
    }
    private static double top(Location q, double y) {
        if (!q.isChunkLoaded()) return Double.NaN;
        for (int k = 1; k >= -1; k--) {
            Block b = q.getWorld().getBlockAt(q.getBlockX(), (int) Math.floor(y + .01) + k, q.getBlockZ()); if (b.isPassable()) continue;
            double t = b.getY() + b.getCollisionShape().getBoundingBoxes().stream().mapToDouble(BoundingBox::getMaxY).max().orElse(0);
            return t > y + 1.01 ? Double.NaN : t < y - .7 ? y - .7 : t;                             // a wall: leave the foot where it is
        }
        return y - .7;
    }
    /** The game replays a piece's last move if it is sent the same pose twice, so still legs would jiggle. Found by the zombies session. */
    private final Map<String, Rig.Pose> sent = new HashMap<>();
    private void pose(int ticks) {
        double d = dead < 0 ? 0 : Math.min(1, dead / 7.0), t = age / 20.0; d = d * d * (3 - 2 * d);
        var p = rig.pose(new Rig.State(t, step, go, fx, fy, fz, body, headYaw, headPitch, climb, air, bite, d, ground));
        for (var e : parts.entrySet()) { Rig.Pose q = p.get(e.getKey()); if (q.equals(sent.put(e.getKey(), q))) continue; move(e.getValue(), q.pos(), q.rot(), 1, ticks); if (trace() != null) trace().println(Bukkit.getCurrentTick() + " " + e.getKey() + " " + ticks + " " + q.pos().x + " " + q.pos().y + " " + q.pos().z + " " + q.rot().x + " " + q.rot().y + " " + q.rot().z + " " + q.rot().w); }
    }
}
