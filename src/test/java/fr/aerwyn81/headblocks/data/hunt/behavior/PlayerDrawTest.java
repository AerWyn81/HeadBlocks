package fr.aerwyn81.headblocks.data.hunt.behavior;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class PlayerDrawTest {

    private final List<UUID> heads = IntStream.range(0, 30).mapToObj(i -> UUID.randomUUID()).toList();

    private Set<UUID> drawOf(UUID player, List<UUID> pool, int count) {
        return PlayerDraw.draw(player, pool, count);
    }

    @Test
    void drawsExactlyTheCountForEachPlayer() {
        for (int i = 0; i < 20; i++) {
            assertThat(drawOf(UUID.randomUUID(), heads, 10)).hasSize(10);
        }
    }

    @Test
    void isStableForTheSamePlayer() {
        var player = UUID.randomUUID();

        assertThat(drawOf(player, heads, 10)).isEqualTo(drawOf(player, heads, 10));
    }

    @Test
    void differsBetweenPlayers() {
        var draws = new HashSet<Set<UUID>>();
        for (int i = 0; i < 10; i++) {
            draws.add(drawOf(UUID.randomUUID(), heads, 10));
        }

        assertThat(draws).hasSizeGreaterThan(1);
    }

    @Test
    void addingAHead_changesAtMostOneHeadOfTheDraw() {
        var player = UUID.randomUUID();
        var before = drawOf(player, heads, 10);
        var more = new java.util.ArrayList<>(heads);
        more.add(UUID.randomUUID());

        var kept = new HashSet<>(before);
        kept.retainAll(drawOf(player, more, 10));

        assertThat(kept).hasSizeGreaterThanOrEqualTo(9);
    }

    @Test
    void poolNotBiggerThanTheCount_drawsEveryHead() {
        assertThat(drawOf(UUID.randomUUID(), heads, 30)).hasSize(30);
    }

    @Test
    void doesNotDependOnThePoolOrder() {
        var player = UUID.randomUUID();
        var reversed = new java.util.ArrayList<>(heads);
        java.util.Collections.reverse(reversed);

        assertThat(drawOf(player, reversed, 10)).isEqualTo(drawOf(player, heads, 10));
    }

    @Test
    void draw_poolNotBiggerThanTheCount_keepsEveryHead() {
        assertThat(PlayerDraw.draw(UUID.randomUUID(), heads, heads.size() + 1)).containsExactlyInAnyOrderElementsOf(heads);
    }
}
