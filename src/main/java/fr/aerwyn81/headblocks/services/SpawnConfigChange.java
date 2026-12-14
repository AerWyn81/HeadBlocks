package fr.aerwyn81.headblocks.services;

import fr.aerwyn81.headblocks.ServiceRegistry;
import fr.aerwyn81.headblocks.data.hunt.HBHunt;
import fr.aerwyn81.headblocks.data.hunt.behavior.SpawnBehavior;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;

public final class SpawnConfigChange {

    private SpawnConfigChange() {
    }

    public static boolean settingsChanged(SpawnBehavior first, SpawnBehavior second) {
        var a = new YamlConfiguration();
        var b = new YamlConfiguration();
        first.saveTo(a.createSection("spawn"));
        second.saveTo(b.createSection("spawn"));
        return !a.saveToString().equals(b.saveToString());
    }

    public static boolean redrawsPool(SpawnBehavior current, SpawnBehavior updated) {
        return current.perPlayer() && settingsChanged(current, updated);
    }

    public static boolean apply(ServiceRegistry registry, HBHunt hunt, SpawnBehavior current, SpawnBehavior updated) {
        var behaviors = new ArrayList<>(hunt.getBehaviors());
        behaviors.replaceAll(behavior -> behavior == current ? updated : behavior);
        hunt.setBehaviors(behaviors);

        registry.getHuntConfigService().saveHunt(hunt);
        registry.getStorageService().incrementHuntVersion();
        registry.getAreaEnforcementService().sanitizeAreaHunts();

        boolean replacesPool = current.perPlayer() && updated.perPlayer() && settingsChanged(current, updated);
        if (current.perPlayer() && !updated.perPlayer()) {
            registry.getSpawnService().pool().clear(hunt);
        }
        if (replacesPool) {
            registry.getSpawnService().pool().reroll(hunt, placed -> {
            });
        } else {
            registry.getSpawnService().reconfigure(hunt);
        }
        return replacesPool;
    }
}
