package fr.aerwyn81.headblocks.data.hunt.behavior;

import java.util.Collection;
import java.util.Comparator;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public final class PlayerDraw {

    private PlayerDraw() {
    }

    public static Set<UUID> draw(UUID playerUuid, Collection<UUID> heads, int count) {
        if (heads.size() <= count) {
            return Set.copyOf(heads);
        }

        Comparator<UUID> byRank = (first, second) -> {
            int byScore = Long.compareUnsigned(score(playerUuid, first), score(playerUuid, second));
            return byScore == 0 ? first.compareTo(second) : byScore;
        };
        return heads.stream().sorted(byRank).limit(Math.max(0, count)).collect(Collectors.toUnmodifiableSet());
    }

    static long score(UUID playerUuid, UUID headUuid) {
        long seed = mix(playerUuid.getMostSignificantBits() ^ Long.rotateLeft(playerUuid.getLeastSignificantBits(), 32));
        return mix(seed ^ mix(headUuid.getMostSignificantBits()) ^ headUuid.getLeastSignificantBits());
    }

    private static long mix(long value) {
        value = (value ^ (value >>> 33)) * 0xff51afd7ed558ccdL;
        value = (value ^ (value >>> 33)) * 0xc4ceb9fe1a85ec53L;
        return value ^ (value >>> 33);
    }
}
