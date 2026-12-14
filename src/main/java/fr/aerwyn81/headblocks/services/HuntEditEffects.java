package fr.aerwyn81.headblocks.services;

import fr.aerwyn81.headblocks.ServiceRegistry;
import fr.aerwyn81.headblocks.data.hunt.HBHunt;
import fr.aerwyn81.headblocks.data.hunt.setting.HuntSetting;

import java.util.Set;

import static fr.aerwyn81.headblocks.data.hunt.setting.HuntConfigKeys.*;

public class HuntEditEffects {
    private static final Set<HuntSetting<?>> HOLOGRAMS = Set.of(HOLOGRAMS_ENABLED, HOLOGRAMS_FOUND_ENABLED,
            HOLOGRAMS_NOT_FOUND_ENABLED, HOLOGRAMS_FOUND_LINES, HOLOGRAMS_NOT_FOUND_LINES, HOLOGRAMS_ADVANCED_LINES,
            HOLOGRAMS_ADVANCED_FOUND, HOLOGRAMS_ADVANCED_NOT_FOUND);
    private static final Set<HuntSetting<?>> LOOK = Set.of(RENDERING_SCALE, RENDERING_GLOW);
    private static final Set<HuntSetting<?>> SPIN = Set.of(SPIN_ENABLED, SPIN_SPEED, SPIN_LINKED);
    private static final Set<HuntSetting<?>> HIDING = Set.of(HIDE_FOUND_HEADS, RENDERING_REVEAL_DISTANCE);

    private final ServiceRegistry registry;

    public HuntEditEffects(ServiceRegistry registry) {
        this.registry = registry;
    }

    public void apply(HBHunt hunt, HuntSetting<?> setting) {
        if (HOLOGRAMS.contains(setting)) {
            registry.getHologramService().unload();
            registry.getHologramService().load();
        }
        if (LOOK.contains(setting)) {
            for (var head : registry.getHeadService().getHeadLocationsForHunt(hunt)) {
                if (registry.getVisualService().isEntityRendered(head)) {
                    registry.getVisualService().respawn(head);
                }
            }
        }
        if (SPIN.contains(setting)) {
            registry.getHeadService().refreshSpin(hunt);
        }
        if (HIDING.contains(setting)) {
            registry.getVisibilityService().refreshHiding();
        }
    }
}
