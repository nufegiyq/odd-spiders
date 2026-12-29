package spiders;
import java.util.*;
import org.geysermc.event.subscribe.Subscribe;
import org.geysermc.geyser.api.entity.custom.CustomEntityDefinition;
import org.geysermc.geyser.api.entity.data.GeyserEntityDataTypes;
import org.geysermc.geyser.api.event.java.ServerSpawnEntityEvent;
import org.geysermc.geyser.api.event.lifecycle.*;
import org.geysermc.geyser.api.extension.Extension;
import org.geysermc.geyser.api.util.Identifier;

/** Shows Bedrock players each new spider's own body, and lets the plugin tell it what has changed. */
public class SpidersExtension implements Extension {
    private static final String[] LOOKS = {"wolf", "mantis"}; private final Map<String, CustomEntityDefinition> bodies = new HashMap<>();
    @Subscribe public void onDefine(GeyserDefineEntitiesEvent e) { for (String k : LOOKS) { var d = CustomEntityDefinition.of(Identifier.of("oddspiders:" + k)); bodies.put(k, d); e.register(d); } logger().info("spider bodies registered"); }
    @Subscribe public void onProperties(GeyserDefineEntityPropertiesEvent e) {
        var p = System.getProperties();
        for (String k : LOOKS) { Identifier id = Identifier.of("oddspiders:" + k); String[] n = {"climb", "wall", "air", "bite"}; int[] most = {1, 4, 1, 1}; for (int i = 0; i < 4; i++) p.put("oddspiders." + k + "." + n[i], e.registerIntegerProperty(id, Identifier.of("spider:" + n[i]), 0, most[i], 0)); }
        logger().info("spider properties registered");
    }
    @Subscribe public void onSpawn(ServerSpawnEntityEvent e) {
        if (System.getProperties().get("oddspiders.ids") instanceof Map<?, ?> ids && ids.get(e.uuid()) instanceof String k && bodies.get(k) != null) {
            e.definition(bodies.get(k)); e.preSpawnConsumer(z -> { z.override(GeyserEntityDataTypes.SCALE, 1f); if (k.equals("mantis")) z.override(GeyserEntityDataTypes.HEIGHT, 2.1f); });          // so his head can be hit
        }
    }
}
