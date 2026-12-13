package fr.aerwyn81.headblocks.data.hunt.behavior.spawn;

import fr.aerwyn81.headblocks.data.hunt.behavior.SpawnBehavior;

import java.util.Collection;
import java.util.List;

public record SpawnSettings(SpawnBehavior.Placement placement, List<SpawnPoint> points, AreaOptions area,
                            int active, int goal, int maxTotalSpawns, SpawnCompletion completion, AfterGoal afterGoal,
                            RespawnPolicy respawn, SpawnOptions options, Collection<SpawnTemplate> templates,
                            boolean perPlayer, int pool) {

    public static final SpawnSettings DEFAULT = new SpawnSettings(SpawnBehavior.Placement.POINTS, List.of(),
            AreaOptions.DEFAULT, 1, 1, -1, SpawnCompletion.PER_PLAYER, AfterGoal.DENY, RespawnPolicy.DEFAULT,
            SpawnOptions.DEFAULT, List.of(), false, 0);
}
