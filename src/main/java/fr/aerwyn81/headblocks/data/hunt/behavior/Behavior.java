package fr.aerwyn81.headblocks.data.hunt.behavior;

import fr.aerwyn81.headblocks.ServiceRegistry;
import fr.aerwyn81.headblocks.data.HeadLocation;
import fr.aerwyn81.headblocks.data.hunt.HBHunt;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.OptionalInt;
import java.util.UUID;

@SuppressWarnings("unused")
public interface Behavior {

    String getId();

    BehaviorResult canPlayerClick(Player player, HeadLocation head, HBHunt hunt);

    void onHeadFound(Player player, HeadLocation head, HBHunt hunt);

    String getDisplayInfo(Player player, HBHunt hunt);

    default boolean isAccessGate() {
        return false;
    }

    default OptionalInt targetCount(HBHunt hunt) {
        return OptionalInt.empty();
    }

    default boolean assigns(UUID playerUuid, UUID headUuid, HBHunt hunt) {
        return true;
    }

    default boolean hidesFoundHeads() {
        return false;
    }

    default void forget(UUID playerUuid) {
    }

    default BehaviorResult tryCommit(Player player, HeadLocation head, HBHunt hunt) {
        return BehaviorResult.allow();
    }

    default void saveTo(ConfigurationSection section) {
    }

    static Behavior fromConfig(String type, ServiceRegistry registry, ConfigurationSection section) {
        return switch (type.toLowerCase()) {
            case "ordered" -> OrderedBehavior.fromConfig(registry);
            case "scheduled" -> ScheduledBehavior.fromConfig(registry, section);
            case "timed" -> TimedBehavior.fromConfig(registry, section);
            case SpawnBehavior.ID -> SpawnBehavior.fromConfig(registry, section);
            default -> new FreeBehavior();
        };
    }
}
