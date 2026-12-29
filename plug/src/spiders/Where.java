package spiders;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;

/** Which look a spider gets, by where the game put him. Names without a body yet (widow, cricket and so on) stay ordinary spiders. */
final class Where {
    static final Set<String> FIELDS = Set.of("plains", "sunflower_plains", "meadow"), DRY = Set.of("desert", "badlands", "eroded_badlands", "wooded_badlands"), HOT = Set.of("jungle", "sparse_jungle", "bamboo_jungle", "savanna", "savanna_plateau", "windswept_savanna"),
        SNOW = Set.of("snowy_plains", "ice_spikes", "snowy_taiga", "snowy_slopes", "grove", "frozen_peaks", "jagged_peaks", "snowy_beach", "frozen_river");
    static final double STRAY = .1, BUG = .2;
    /** null: leave him an ordinary spider. */
    static String look(Location l, Random r, Set<String> built) {
        String w = pick(l, r); if (r.nextDouble() < STRAY && !under(l)) { var any = built.stream().filter(x -> !x.equals("mantis")).toList(); w = any.get(r.nextInt(any.size())); } return built.contains(w) ? w : null;
    }
    static boolean under(Location l) { return l.getWorld().getHighestBlockYAt(l, HeightMap.MOTION_BLOCKING_NO_LEAVES) > l.getY() + 3 && l.getBlock().getLightFromSky() < 8; }
    /** Open grass with nothing overhead, not even leaves. */
    static boolean field(Location l) { Block b = l.clone().add(0, -.5, 0).getBlock(); return b.getType() == Material.GRASS_BLOCK && l.getWorld().getHighestBlockYAt(l, HeightMap.MOTION_BLOCKING) <= b.getY() && FIELDS.contains(biome(l)); }
    static String biome(Location l) { return l.getBlock().getBiome().getKey().getKey(); }
    private static String pick(Location l, Random r) {
        String b = biome(l); boolean bug = r.nextDouble() < BUG;
        if (under(l)) return l.getY() < 40 ? bug ? "cricket" : "daddy" : "recluse";
        if (FIELDS.contains(b)) return bug && field(l) ? "mantis" : r.nextBoolean() ? "wolf" : "jumping";
        if (DRY.contains(b)) return bug ? "scorpion" : "widow"; if (HOT.contains(b)) return "huntsman"; if (SNOW.contains(b)) return "wolf";
        if (b.contains("forest") || b.contains("taiga") || b.equals("cherry_grove") || b.equals("pale_garden")) return bug ? "beetle" : "recluse";
        return "wolf";
    }
}
