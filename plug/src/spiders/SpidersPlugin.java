package spiders;
import com.sun.net.httpserver.HttpServer;
import java.io.*;
import java.net.InetSocketAddress;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import io.papermc.paper.event.player.*;
import net.kyori.adventure.util.TriState;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.*;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.craftbukkit.entity.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.*;
import org.bukkit.util.Vector;
import org.geysermc.geyser.api.GeyserApi;
import org.geysermc.geyser.api.entity.data.GeyserEntityDataTypes;
import org.geysermc.geyser.api.entity.property.type.*;

/** New looks for spiders. Underneath is always a real spider, made invisible; the game decides how it moves, climbs, leaps, bites and dies. */
public class SpidersPlugin extends JavaPlugin implements Listener {
    private static final UUID PACK = UUID.fromString("7c2e51b8-0a94-4d3f-b6e7-19d8f5a03c46");
    private static final int PORT = Integer.getInteger("oddspiders.port", 8789);          // only reachable from this computer
    private static final String TAG = "oddspider";
    private static final class One { Spider mob; Body body; String look; boolean wild; byte flags; int state = -1; final Map<UUID, Integer> plain = new HashMap<>(); }
    private final Map<UUID, One> all = new LinkedHashMap<>(); private final List<Body> dead = new ArrayList<>(); private final Map<UUID, String> ids = new ConcurrentHashMap<>();      // the Geyser extension reads this
    private final Set<UUID> hasPack = new HashSet<>(); private final Random r = new Random(); private Map<String, Rig> rigs; private NamespacedKey key; private HttpServer web; private byte[] pack, hash; private volatile String packUrl; private EntityDataAccessor<Byte> flagSlot; private boolean natural;

    @Override public void onEnable() {
        saveDefaultConfig(); key = new NamespacedKey(this, "look"); natural = getConfig().getBoolean("natural", false);
        try (var in = new BufferedReader(new InputStreamReader(getResource("rig.txt"))); var z = getResource("oddspiders-java.zip")) {
            rigs = Rig.read(in.lines().toList()); pack = z.readAllBytes(); hash = MessageDigest.getInstance("SHA-1").digest(pack);
            var f = net.minecraft.world.entity.Entity.class.getDeclaredField("DATA_SHARED_FLAGS_ID"); f.setAccessible(true);
            @SuppressWarnings("unchecked") var slot = (EntityDataAccessor<Byte>) f.get(null); flagSlot = slot;
        } catch (Exception e) { throw new IllegalStateException(e); }
        System.getProperties().put("oddspiders.ids", ids); getServer().getPluginManager().registerEvents(this, this);
        for (World w : getServer().getWorlds()) back(w.getEntities());
        getServer().getScheduler().runTaskTimer(this, this::tick, 1, 1); checkPack();
    }
    /** Wild ones stay in the world and are ordinary spiders again without this plugin. */
    @Override public void onDisable() { if (web != null) web.stop(0); for (One g : List.copyOf(all.values())) { if (g.body != null) g.body.remove(); if (g.wild) bare(g.mob); else g.mob.remove(); } all.clear(); ids.clear(); dead.forEach(Body::remove); System.getProperties().remove("oddspiders.ids"); }

    /** Invisible only for now: the game does not save this, so without the plugin he is an ordinary spider again, wherever he was saved. */
    private static void hide(Spider z) { z.setInvisible(false); ((CraftSpider) z).getHandle().setInvisible(true); }
    private static void bare(Spider z) { ((CraftSpider) z).getHandle().setInvisible(false); z.setInvisible(false); }
    private One dress(Spider z, String look, boolean wild) { One g = new One(); g.look = look; g.mob = z; g.wild = wild; hide(z); ids.put(z.getUniqueId(), look); all.put(z.getUniqueId(), g); return g; }
    private void body(One g) { g.body = new Body(this, g.mob, rigs.get(g.look)); for (Player p : g.mob.getWorld().getPlayers()) if (pieces(p)) g.body.show(p); }
    private One make(Location at, String look) {
        One[] o = new One[1];
        Spider z = at.getWorld().spawn(at, Spider.class, s -> { s.setPersistent(false); s.addScoreboardTag(TAG); s.setDespawnInPeacefulOverride(TriState.FALSE); s.setRemoveWhenFarAway(false); o[0] = dress(s, look != null ? look : List.copyOf(rigs.keySet()).get(r.nextInt(rigs.size())), false); });
        if (!z.isValid()) { forget(o[0]); return null; }
        body(o[0]); return o[0];
    }
    private void forget(One g) { all.remove(g.mob.getUniqueId()); ids.remove(g.mob.getUniqueId()); }

    // ---- the game's own spiders, when that is switched on
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void onSpawn(CreatureSpawnEvent e) {
        if (!natural || e.getEntityType() != EntityType.SPIDER || e.getSpawnReason() != CreatureSpawnEvent.SpawnReason.NATURAL || !(e.getEntity() instanceof Spider z) || z.hasPotionEffect(PotionEffectType.INVISIBILITY)) return;
        String k = Where.look(e.getLocation(), r, rigs.keySet());
        if (System.getProperty("oddspiders.trace") != null) getLogger().info("wild " + (k == null ? "ordinary" : k) + " " + e.getLocation().getX() + " " + e.getLocation().getY() + " " + e.getLocation().getZ() + " " + Where.biome(e.getLocation()));          // private tests only
        if (k == null) return;
        if (k.equals("mantis") && !z.getPassengers().isEmpty()) k = "wolf";
        z.getPersistentDataContainer().set(key, PersistentDataType.STRING, k); dress(z, k, true);          // his body comes in the next tick, when he is in the world
    }
    private void back(Collection<? extends Entity> l) {
        for (Entity e : l) {
            if (e.getScoreboardTags().contains(Body.TAG) || e.getScoreboardTags().contains(TAG)) { if (!all.containsKey(e.getUniqueId())) e.remove(); }
            else if (e instanceof Spider z && !all.containsKey(z.getUniqueId()) && z.getPersistentDataContainer().get(key, PersistentDataType.STRING) instanceof String k) { if (rigs.containsKey(k)) dress(z, k, true); else z.setInvisible(false); }
        }
    }
    @EventHandler public void onLoad(EntitiesLoadEvent e) { back(e.getEntities()); }

    private void tick() {
        dead.removeIf(b -> !b.tick());
        for (One g : List.copyOf(all.values())) {
            if (!g.mob.isValid()) { if (all.containsKey(g.mob.getUniqueId()) && (g.body != null || !g.mob.isInWorld())) { if (g.body != null) g.body.remove(); forget(g); } continue; }
            if (g.body == null) body(g);
            if (!g.mob.isInvisible()) hide(g.mob);
            g.body.tick(); if (g.body.tall() > 0) arrows(g);
            byte f = flags(g.mob); int s = (g.body.climbing() ? 1 : 0) | g.body.wall() << 1 | (g.body.flying() ? 16 : 0) | (g.body.biting() ? 32 : 0); boolean news = f != g.flags || s != g.state; g.flags = f; g.state = s;
            for (var it = g.plain.entrySet().iterator(); it.hasNext(); ) {                      // players without the pieces are told he is not invisible
                var e = it.next(); Player p = Bukkit.getPlayer(e.getKey()); if (p == null) { it.remove(); continue; }
                int wait = e.getValue(); if (wait > 0) e.setValue(wait - 1);
                if (news || wait == 9 || wait == 5 || wait == 1) tell(g, p);
            }
        }
    }
    private byte flags(Entity e) { return ((CraftEntity) e).getHandle().getEntityData().get(flagSlot); }
    private void flag(One g, Player p, byte b) { ((CraftPlayer) p).getHandle().connection.send(new ClientboundSetEntityDataPacket(g.mob.getEntityId(), List.of(SynchedEntityData.DataValue.create(flagSlot, b)))); }
    private void tell(One g, Player p) { flag(g, p, (byte) (g.flags & ~0x20)); if (bedrock(p)) Phone.tell(p, g); }
    private static boolean bedrock(Player p) { return Bukkit.getPluginManager().isPluginEnabled("Geyser-Spigot") && Phone.uses(p); }
    private static final class Phone {
        static boolean uses(Player p) { return GeyserApi.api().connectionByUuid(p.getUniqueId()) != null; }
        static void tell(Player p, One g) {
            var c = GeyserApi.api().connectionByUuid(p.getUniqueId()); if (c == null) return; var z = c.entities().byJavaId(g.mob.getEntityId()); if (z == null) return; var q = System.getProperties(); int s = Math.max(0, g.state);
            z.updatePropertiesBatched(u -> { int[] v = {s & 1, s >> 1 & 7, s >> 4 & 1, s >> 5 & 1}; String[] n = {"climb", "wall", "air", "bite"}; for (int i = 0; i < 4; i++) if (q.get("oddspiders." + g.look + "." + n[i]) instanceof GeyserIntEntityProperty k) u.update(k, v[i]); });
            z.override(GeyserEntityDataTypes.SCALE, 1f); if (g.look.equals("mantis")) z.override(GeyserEntityDataTypes.HEIGHT, 2.1f);
        }
    }
    private boolean pieces(Player p) { return hasPack.contains(p.getUniqueId()) && !bedrock(p); }
    @EventHandler public void onTrack(PlayerTrackEntityEvent e) { One g = all.get(e.getEntity().getUniqueId()); if (g != null && !pieces(e.getPlayer())) g.plain.put(e.getPlayer().getUniqueId(), 10); }
    @EventHandler public void onUntrack(PlayerUntrackEntityEvent e) { One g = all.get(e.getEntity().getUniqueId()); if (g != null) g.plain.remove(e.getPlayer().getUniqueId()); }
    @EventHandler public void onJoin(PlayerJoinEvent e) { Player p = e.getPlayer(); hasPack.remove(p.getUniqueId()); offerPack(p); }
    private void offerPack(Player p) { String url = packUrl; if (url != null && !bedrock(p)) p.addResourcePack(PACK, url, hash, "This lets you see the new spiders properly.", false); }
    /** Only offers the address in config.yml if it really holds the pack this plugin was built with. */
    private void checkPack() {
        String set = getConfig().getString("java-pack-url"), url = set == null ? "" : set.trim(); packUrl = null;
        if (web != null) { web.stop(0); web = null; }
        if (url.isEmpty()) { getLogger().info("No java-pack-url, so Java players see ordinary spiders"); return; }
        if (url.equals("local")) try {
            web = HttpServer.create(new InetSocketAddress("127.0.0.1", PORT), 0);
            web.createContext("/oddspiders.zip", x -> { x.getResponseHeaders().set("Content-Type", "application/zip"); x.sendResponseHeaders(200, pack.length); try (OutputStream o = x.getResponseBody()) { o.write(pack); } }); web.start();
            url = "http://127.0.0.1:" + PORT + "/oddspiders.zip";
        } catch (IOException e) { getLogger().warning("Could not serve the Java pack: " + e.getMessage()); return; }
        String at = url;
        getServer().getScheduler().runTaskAsynchronously(this, () -> {
            String wrong;
            try (var http = java.net.http.HttpClient.newBuilder().followRedirects(java.net.http.HttpClient.Redirect.NORMAL).connectTimeout(java.time.Duration.ofSeconds(15)).build()) {
                var got = http.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(at)).timeout(java.time.Duration.ofSeconds(30)).build(), java.net.http.HttpResponse.BodyHandlers.ofByteArray());
                wrong = got.statusCode() != 200 ? "it answered " + got.statusCode() : Arrays.equals(got.body(), pack) ? null : "it holds a different file";
            } catch (Exception e) { wrong = e.getClass().getSimpleName() + " " + e.getMessage(); }
            String why = wrong; if (!isEnabled()) return;
            getServer().getScheduler().runTask(this, () -> {
                if (why == null) { packUrl = at; getLogger().info("Java pack checked and ready"); Bukkit.getOnlinePlayers().stream().filter(p -> !hasPack.contains(p.getUniqueId())).forEach(this::offerPack); }
                else getLogger().warning("Java pack not used: " + why + ". Java players see ordinary spiders. Fix it, then type: spiders pack");
            });
        });
    }
    @EventHandler public void onPack(PlayerResourcePackStatusEvent e) {
        if (!PACK.equals(e.getID())) return;
        Player p = e.getPlayer(); getLogger().info("Java pack: " + e.getStatus());
        if (e.getStatus() != PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED) return;
        hasPack.add(p.getUniqueId()); for (One g : all.values()) { if (g.plain.remove(p.getUniqueId()) != null) flag(g, p, flags(g.mob)); if (g.body != null) g.body.show(p); }
    }
    @EventHandler public void onQuit(PlayerQuitEvent e) { UUID u = e.getPlayer().getUniqueId(); hasPack.remove(u); for (One g : all.values()) { g.plain.remove(u); if (g.body != null) g.body.hide(e.getPlayer()); } }

    // ---- fighting: the game itself decides hits and damage
    @EventHandler public void onSwing(PrePlayerAttackEntityEvent e) {            // a hit on the mantis's chest or head counts as a hit on him
        if (e.getAttacked() instanceof Interaction) for (One g : all.values()) if (g.body != null && g.body.is(e.getAttacked())) { e.setCancelled(true); e.getPlayer().attack(g.mob); return; }
    }
    /** Arrows that would fly through the part of him that is taller than a spider. */
    private void arrows(One g) {
        Location l = g.mob.getLocation(); BoundingBox b = new BoundingBox(l.getX() - .42, l.getY() + .85, l.getZ() - .42, l.getX() + .42, l.getY() + g.body.tall(), l.getZ() + .42);
        for (Entity e : l.getWorld().getNearbyEntities(b.clone().expand(3.5), x -> x instanceof Projectile)) {
            Projectile p = (Projectile) e; if (g.mob.equals(p.getShooter()) || p instanceof AbstractArrow a && a.isInBlock() || !p.canHitEntity(g.mob)) continue; Vector from = p.getLocation().toVector(), v = p.getVelocity(); double far = v.length(); if (far < .05) continue;
            var hit = b.rayTrace(from, v, far); if (hit == null || l.getWorld().rayTraceBlocks(p.getLocation(), v, hit.getHitPosition().distance(from), FluidCollisionMode.NEVER, true) != null) continue;
            p.hitEntity(g.mob, hit.getHitPosition()); return;
        }
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void onHurt(EntityDamageEvent e) { One g = all.get(e.getEntity().getUniqueId()); if (g != null && g.body != null) g.body.hurt(); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void onBite(EntityDamageByEntityEvent e) { One g = all.get(e.getDamager().getUniqueId()); if (g != null && g.body != null) g.body.bite(); }
    @EventHandler(priority = EventPriority.MONITOR) public void onDeath(EntityDeathEvent e) {
        One g = all.get(e.getEntity().getUniqueId()); if (g == null || e.isCancelled()) return;
        forget(g); if (g.body != null) { g.body.die(); dead.add(g.body); }
        for (UUID u : g.plain.keySet()) if (Bukkit.getPlayer(u) instanceof Player p) { g.flags = flags(g.mob); tell(g, p); }
    }

    // ---- for operators
    @Override public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        String w = a.length == 0 ? "come" : a[0].toLowerCase(Locale.ROOT), look = null; int n = 1; Player p = s instanceof Player q ? q : null;
        if (w.equals("natural")) { if (a.length > 1) { natural = a[1].equalsIgnoreCase("on"); getConfig().set("natural", natural); saveConfig(); } s.sendMessage(natural ? "New spiders now take the place of ordinary ones where they belong." : "Ordinary spiders stay ordinary."); return true; }
        if (w.equals("pack")) { reloadConfig(); natural = getConfig().getBoolean("natural", false); checkPack(); s.sendMessage("Checking the Java pack. The answer is in the console."); return true; }
        for (int i = 1; i < a.length; i++) { String x = a[i].toLowerCase(Locale.ROOT); if (rigs.containsKey(x)) look = x; else if (x.matches("\\d{1,2}")) n = Integer.parseInt(x); else if (Bukkit.getPlayerExact(a[i]) instanceof Player q) p = q; else { s.sendMessage("I don't know \"" + a[i] + "\". There is: " + String.join(", ", rigs.keySet()) + "."); return true; } }
        switch (w) {
            case "come", "crowd", "show" -> {
                if (p == null) { s.sendMessage("Say who for: spiders crowd 1 NAME"); return true; }
                boolean show = w.equals("show"); List<String> kinds = List.copyOf(rigs.keySet()); n = w.equals("come") ? 1 : show ? kinds.size() : Math.clamp(n, 1, 30); int made = 0; Location l = p.getLocation(); double yaw = Math.toRadians(l.getYaw()); One one = null;
                for (int i = 0; i < n && all.size() < 60; i++) {
                    double side = n == 1 ? 0 : show ? (i - (n - 1) / 2.0) * 3.4 : (i % 7 - 3) * 2.2, far = show ? 5 : 8 + (n == 1 ? 0 : i / 7 * 2.2); Location ok = ground(l.clone().add(-Math.sin(yaw) * far - Math.cos(yaw) * side, 0, Math.cos(yaw) * far - Math.sin(yaw) * side));
                    if (ok == null) continue; ok.setYaw(l.getYaw() + 180); ok.setPitch(0); One g = make(ok, show ? kinds.get(i) : look); if (g != null) { made++; one = g; if (show) g.mob.setAware(false); }
                }
                s.sendMessage(made == 0 ? "No room here. Try somewhere more open." : show ? "One of each, standing still. /spiders walk lets them go." : made == 1 ? "One " + (one.look.equals("wolf") ? "wolf spider" : "praying mantis") + "." : made + " of them.");
                if (made > 0 && p.getWorld().getDifficulty() == Difficulty.PEACEFUL) s.sendMessage("It is peaceful, so they can't hurt anyone.");
                else if (made > 0 && p.getGameMode() == GameMode.CREATIVE) s.sendMessage("They ignore you in creative, and in daylight until you hit them. For a fight: /gamemode survival");
            }
            case "stay", "walk" -> { boolean go = w.equals("walk"); for (One g : all.values()) if (!g.wild) { g.mob.setAware(go); if (!go) { g.mob.getPathfinder().stopPathfinding(); var h = ((CraftSpider) g.mob).getHandle(); h.xxa = 0; h.zza = 0; } } s.sendMessage(go ? "Off they go." : "Standing still."); }
            case "remove" -> { int k = 0; for (One g : List.copyOf(all.values())) if (!g.wild) { if (g.body != null) g.body.remove(); g.mob.remove(); forget(g); k++; } s.sendMessage("Removed " + k + "."); }
            default -> { return false; }
        }
        return true;
    }
    @Override public List<String> onTabComplete(CommandSender s, Command c, String label, String[] a) {
        List<String> o = new ArrayList<>(a.length < 2 ? List.of("come", "crowd", "show", "stay", "walk", "remove", "natural", "pack") : a[0].equals("natural") ? List.of("on", "off") : rigs.keySet()); o.removeIf(x -> !x.startsWith(a[a.length - 1].toLowerCase(Locale.ROOT))); return o;
    }
    private static Location ground(Location at) {
        for (int d : new int[]{0, 1, -1, 2, -2, 3, -3}) { Location q = at.clone().add(0, d, 0); if (q.getBlock().isPassable() && !q.getBlock().isLiquid() && q.clone().add(0, 1, 0).getBlock().isPassable() && q.clone().add(0, -1, 0).getBlock().isSolid()) { q.setY(q.getBlockY()); return q; } }
        return null;
    }
}
