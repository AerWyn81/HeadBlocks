package fr.aerwyn81.headblocks.hooks.visual;

import fr.aerwyn81.headblocks.data.head.visual.HeadContent;
import fr.aerwyn81.headblocks.visual.RenderSettings;
import io.lumine.mythiccrucible.api.FurniturePlacementResult;
import io.lumine.mythiccrucible.api.MythicCrucibleAPI;
import io.lumine.mythiccrucible.api.MythicCrucibleProvider;
import io.lumine.mythiccrucible.api.furniture.Furniture;
import io.lumine.mythiccrucible.api.furniture.FurnitureItemContext;
import io.lumine.mythiccrucible.api.items.CrucibleItem;
import io.lumine.mythiccrucible.events.MythicCrucibleLoadedEvent;
import io.lumine.mythiccrucible.events.MythicCrucibleReloadedEvent;
import io.lumine.mythiccrucible.events.MythicFurnitureRemoveEvent;
import io.lumine.mythiccrucible.events.MythicFurnitureRotateEvent;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class MythicCrucibleHookTest {

    private final MythicCrucibleAPI api = mock(MythicCrucibleAPI.class);
    private final World world = mock(World.class);
    private final Block block = mock(Block.class);
    private final Location anchor = new Location(world, 1, 2, 3);
    private final Interaction base = mock(Interaction.class);
    private final Entity frame = mock(Entity.class);
    private final Furniture handle = mock(Furniture.class);
    private final FurnitureItemContext context = mock(FurnitureItemContext.class);
    private final RenderSettings settings = new RenderSettings(2, true, 90);
    private final HeadContent content = HeadContent.external("mythiccrucible", "Chair", Map.of("width", "2", "height", "3"));
    private final MythicCrucibleHook hook = new MythicCrucibleHook();

    @BeforeEach
    void setUp() {
        when(world.getBlockAt(anchor)).thenReturn(block);
        when(world.spawn(anchor, Interaction.class)).thenReturn(base);
        when(base.getUniqueId()).thenReturn(UUID.randomUUID());
        when(frame.getUniqueId()).thenReturn(UUID.randomUUID());
        when(handle.getItemFrame()).thenReturn(frame);
        when(handle.getFurnitureData()).thenReturn(context);
        when(api.getItemNames()).thenReturn(java.util.List.of("Chair"));
        when(api.isFurnitureItem("Chair")).thenReturn(true);
        when(api.placeFurnitureResult("Chair", block, 270)).thenReturn(FurniturePlacementResult.SUCCESS);
        when(api.getFurniture(block)).thenReturn(Optional.of(handle));
        when(api.getFurniture(frame)).thenReturn(Optional.of(handle));
    }

    @Test
    void furniture_usesNativePlacementHitboxAndFreshRemovalWithoutDrops() {
        try (var provider = mockStatic(MythicCrucibleProvider.class)) {
            provider.when(MythicCrucibleProvider::get).thenReturn(api);
            var entities = hook.spawn(anchor, content, settings);
            assertThat(entities).containsExactly(base, frame);
            verify(base).setInteractionWidth(2f);
            verify(base).setInteractionHeight(3f);
            verify(frame).setGlowing(true);
            assertThat(hook.height(content, settings, entities)).isEqualTo(3);
            hook.spin(entities, 20, settings, 1);
            verify(frame, never()).setRotation(anyFloat(), anyFloat());

            // A reload replaces handles while keeping the frame alive.
            var reloaded = mock(Furniture.class);
            var reloadedContext = mock(FurnitureItemContext.class);
            when(reloaded.getFurnitureData()).thenReturn(reloadedContext);
            when(api.getFurniture(frame)).thenReturn(Optional.of(reloaded));
            hook.despawn(entities);
            verify(reloadedContext).remove(reloaded, null, false, false);
            verify(context, never()).remove(any(), any(), anyBoolean(), anyBoolean());
            verify(base).remove();
            verify(frame).remove();
        }
    }

    @Test
    void rejectedPlacement_removesItsInteractionAndReportsTheReason() {
        when(api.placeFurnitureResult("Chair", block, 270)).thenReturn(FurniturePlacementResult.OBSTRUCTED);
        try (var provider = mockStatic(MythicCrucibleProvider.class)) {
            provider.when(MythicCrucibleProvider::get).thenReturn(api);
            assertThatThrownBy(() -> hook.spawn(anchor, content, settings))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("OBSTRUCTED");
            verify(base).remove();
            verifyNoInteractions(context);
        }
    }

    @ParameterizedTest
    @CsvSource({"0, 180", "90, 270", "180, 0", "270, 90", "337.5, 157.5", "-90, 90", "450, 270"})
    void furniture_convertsHeadBlocksFacingToCruciblePlacementYaw(float headYaw, float placementYaw) {
        when(api.placeFurnitureResult("Chair", block, placementYaw)).thenReturn(FurniturePlacementResult.SUCCESS);
        try (var provider = mockStatic(MythicCrucibleProvider.class)) {
            provider.when(MythicCrucibleProvider::get).thenReturn(api);
            hook.spawn(anchor, content, new RenderSettings(2, true, headYaw));
            verify(api).placeFurnitureResult("Chair", block, placementYaw);
        }
    }

    @Test
    void readinessAndCatalog_followThePublicProvider() {
        try (var provider = mockStatic(MythicCrucibleProvider.class)) {
            provider.when(MythicCrucibleProvider::get).thenThrow(new IllegalStateException("not enabled"));
            assertThat(hook.isReady()).isFalse();
            provider.when(MythicCrucibleProvider::get).thenReturn(api);
            when(api.getItem("Chair")).thenReturn(Optional.of(mock(CrucibleItem.class)));
            assertThat(hook.isReady()).isTrue();
            assertThat(hook.exists("Chair")).isTrue();
            assertThat(hook.exists("Unknown")).isFalse();
        }
    }

    @Test
    void interactions_protectFurnitureAndAllowHeadBlocksCleanup() throws Exception {
        var manager = mock(PluginManager.class);
        var plugin = mock(Plugin.class);
        var interactions = mock(HeadEntityInteractions.class);
        var player = mock(Player.class);
        when(interactions.isHead(frame)).thenReturn(true);
        try (var provider = mockStatic(MythicCrucibleProvider.class);
             var bukkit = mockStatic(Bukkit.class)) {
            provider.when(MythicCrucibleProvider::get).thenReturn(api);
            bukkit.when(Bukkit::getPluginManager).thenReturn(manager);
            hook.listenInteractions(plugin, interactions);
            var captured = ArgumentCaptor.forClass(Listener.class);
            verify(manager).registerEvents(captured.capture(), eq(plugin));
            var listener = captured.getValue();

            var rightClick = new PlayerInteractEntityEvent(player, frame, EquipmentSlot.HAND);
            dispatch(listener, "onInteractEntity", rightClick);
            assertThat(rightClick.isCancelled()).isTrue();
            verify(interactions, never()).use(any(), any()); // generic entity listener handles this click

            var preciseClick = new PlayerInteractAtEntityEvent(player, frame, new Vector(), EquipmentSlot.HAND);
            dispatch(listener, "onInteractAtEntity", preciseClick);
            assertThat(preciseClick.isCancelled()).isTrue();
            verify(interactions).use(player, frame);
            clearInvocations(interactions);

            var blockClick = mock(PlayerInteractEvent.class);
            when(blockClick.getClickedBlock()).thenReturn(block);
            when(blockClick.getHand()).thenReturn(EquipmentSlot.HAND);
            when(blockClick.getAction()).thenReturn(Action.RIGHT_CLICK_BLOCK);
            when(blockClick.getPlayer()).thenReturn(player);
            dispatch(listener, "onInteractBlock", blockClick);
            verify(blockClick).setCancelled(true);
            verify(interactions).use(player, frame);

            clearInvocations(interactions, blockClick);
            when(blockClick.getHand()).thenReturn(EquipmentSlot.OFF_HAND);
            dispatch(listener, "onInteractBlock", blockClick);
            verify(blockClick).setCancelled(true);
            verify(interactions, never()).use(any(), any());
            verify(interactions, never()).attack(any(), any());

            when(blockClick.getHand()).thenReturn(EquipmentSlot.HAND);
            when(blockClick.getAction()).thenReturn(Action.LEFT_CLICK_BLOCK);
            dispatch(listener, "onInteractBlock", blockClick);
            verify(interactions).attack(player, frame);
            clearInvocations(interactions);

            var rotate = new MythicFurnitureRotateEvent(player, context, handle);
            dispatch(listener, "onRotate", rotate);
            assertThat(rotate.isCancelled()).isTrue();

            var remove = new MythicFurnitureRemoveEvent(player, context, handle);
            dispatch(listener, "onRemove", remove);
            assertThat(remove.isCancelled()).isTrue();
            verify(interactions).attack(player, frame);

            var environmental = new MythicFurnitureRemoveEvent(null, context, handle);
            dispatch(listener, "onRemove", environmental);
            assertThat(environmental.isCancelled()).isTrue();

            var entities = hook.spawn(anchor, content, settings);
            when(context.remove(handle, null, false, false)).thenAnswer(invocation -> {
                var cleanup = new MythicFurnitureRemoveEvent(null, context, handle);
                dispatch(listener, "onRemove", cleanup);
                assertThat(cleanup.isCancelled()).isFalse();
                return true;
            });
            hook.despawn(entities);
            verify(context).remove(handle, null, false, false);
        }
    }

    @Test
    void readiness_waitsForTheItemsToBeLoaded() throws Exception {
        var manager = mock(PluginManager.class);
        var plugin = mock(Plugin.class);
        var reload = mock(Runnable.class);
        when(api.getItemNames()).thenReturn(java.util.List.of());
        try (var provider = mockStatic(MythicCrucibleProvider.class);
             var bukkit = mockStatic(Bukkit.class)) {
            provider.when(MythicCrucibleProvider::get).thenReturn(api);
            bukkit.when(Bukkit::getPluginManager).thenReturn(manager);
            assertThat(hook.isReady()).isFalse();

            hook.register(plugin, reload);
            var captured = ArgumentCaptor.forClass(Listener.class);
            verify(manager).registerEvents(captured.capture(), eq(plugin));
            dispatch(captured.getValue(), "onLoaded", new MythicCrucibleLoadedEvent(plugin));

            verify(reload).run();
            assertThat(hook.isReady()).isTrue();
        }
    }

    @Test
    void interactions_areIgnoredUntilCrucibleIsReady() throws Exception {
        var manager = mock(PluginManager.class);
        var plugin = mock(Plugin.class);
        var interactions = mock(HeadEntityInteractions.class);
        try (var provider = mockStatic(MythicCrucibleProvider.class);
             var bukkit = mockStatic(Bukkit.class)) {
            provider.when(MythicCrucibleProvider::get).thenThrow(new IllegalStateException("not enabled"));
            bukkit.when(Bukkit::getPluginManager).thenReturn(manager);
            hook.listenInteractions(plugin, interactions);
            var captured = ArgumentCaptor.forClass(Listener.class);
            verify(manager).registerEvents(captured.capture(), eq(plugin));

            var click = new PlayerInteractEntityEvent(mock(Player.class), frame, EquipmentSlot.HAND);
            assertThatNoException().isThrownBy(() -> dispatch(captured.getValue(), "onInteractEntity", click));
            assertThat(click.isCancelled()).isFalse();

            var blockClick = mock(PlayerInteractEvent.class);
            when(blockClick.getClickedBlock()).thenReturn(block);
            assertThatNoException().isThrownBy(() -> dispatch(captured.getValue(), "onInteractBlock", blockClick));
            verify(blockClick, never()).setCancelled(anyBoolean());
        }
    }

    @Test
    void furniture_leftOverAtTheSpot_isRemovedBeforePlacingAgain() {
        var leftover = mock(Furniture.class);
        var leftoverContext = mock(FurnitureItemContext.class);
        var leftoverFrame = mock(Entity.class);
        when(leftoverFrame.getUniqueId()).thenReturn(UUID.randomUUID());
        when(leftover.getItemFrame()).thenReturn(leftoverFrame);
        when(leftover.getFurnitureData()).thenReturn(leftoverContext);
        when(api.getFurnitureItemId(block)).thenReturn(Optional.of("Chair"));
        when(api.getFurniture(block)).thenReturn(Optional.of(leftover), Optional.of(handle));
        try (var provider = mockStatic(MythicCrucibleProvider.class)) {
            provider.when(MythicCrucibleProvider::get).thenReturn(api);

            hook.spawn(anchor, content, settings);

            var order = inOrder(leftoverContext, api);
            order.verify(leftoverContext).remove(leftover, null, false, false);
            order.verify(api).placeFurnitureResult("Chair", block, 270);
        }
    }

    @Test
    void furniture_untrackedLeftover_isRemovedByBlock() {
        when(api.getFurnitureItemId(block)).thenReturn(Optional.of("Chair"));
        when(api.getFurniture(block)).thenReturn(Optional.empty(), Optional.of(handle));
        try (var provider = mockStatic(MythicCrucibleProvider.class)) {
            provider.when(MythicCrucibleProvider::get).thenReturn(api);

            hook.spawn(anchor, content, settings);

            verify(api).removeFurniture(block, null, false, false);
        }
    }

    @Test
    void furniture_otherFurnitureAtTheSpot_isKept() {
        when(api.getFurnitureItemId(block)).thenReturn(Optional.of("Table"));
        try (var provider = mockStatic(MythicCrucibleProvider.class)) {
            provider.when(MythicCrucibleProvider::get).thenReturn(api);

            hook.spawn(anchor, content, settings);

            verify(api, never()).removeFurniture(any(), any(), anyBoolean(), anyBoolean());
            verify(context, never()).remove(any(), any(), anyBoolean(), anyBoolean());
        }
    }

    @Test
    void chunkUnload_removesTheFurnitureOfItsHeadsOnly() throws Exception {
        var manager = mock(PluginManager.class);
        var plugin = mock(Plugin.class);
        var interactions = mock(HeadEntityInteractions.class);
        when(interactions.isHead(frame)).thenReturn(true);
        when(block.getWorld()).thenReturn(world);
        when(block.getX()).thenReturn(1);
        when(block.getZ()).thenReturn(3);
        var chunk = mock(Chunk.class);
        when(chunk.getWorld()).thenReturn(world);
        var otherChunk = mock(Chunk.class);
        when(otherChunk.getWorld()).thenReturn(world);
        when(otherChunk.getX()).thenReturn(5);
        try (var provider = mockStatic(MythicCrucibleProvider.class);
             var bukkit = mockStatic(Bukkit.class)) {
            provider.when(MythicCrucibleProvider::get).thenReturn(api);
            bukkit.when(Bukkit::getPluginManager).thenReturn(manager);
            hook.listenInteractions(plugin, interactions);
            var captured = ArgumentCaptor.forClass(Listener.class);
            verify(manager).registerEvents(captured.capture(), eq(plugin));
            var listener = captured.getValue();

            hook.spawn(anchor, content, settings);
            when(context.remove(handle, null, false, false)).thenAnswer(invocation -> {
                var cleanup = new MythicFurnitureRemoveEvent(null, context, handle);
                dispatch(listener, "onRemove", cleanup);
                assertThat(cleanup.isCancelled()).isFalse();
                return true;
            });

            dispatch(listener, "onChunkUnload", new ChunkUnloadEvent(otherChunk));
            verify(context, never()).remove(any(), any(), anyBoolean(), anyBoolean());

            dispatch(listener, "onChunkUnload", new ChunkUnloadEvent(chunk));
            verify(context).remove(handle, null, false, false);

            dispatch(listener, "onChunkUnload", new ChunkUnloadEvent(chunk));
            verify(context, times(1)).remove(any(), any(), anyBoolean(), anyBoolean());
        }
    }

    @Test
    void reload_refreshesTheCatalog() throws Exception {
        var manager = mock(PluginManager.class);
        var plugin = mock(Plugin.class);
        var reload = mock(Runnable.class);
        try (var bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getPluginManager).thenReturn(manager);
            hook.register(plugin, reload);
            var captured = ArgumentCaptor.forClass(Listener.class);
            verify(manager).registerEvents(captured.capture(), eq(plugin));
            dispatch(captured.getValue(), "onReloaded", new MythicCrucibleReloadedEvent(plugin));
            verify(reload).run();
        }
    }

    private static void dispatch(Listener listener, String name, Object event) throws Exception {
        Method method = listener.getClass().getDeclaredMethod(name, event.getClass());
        method.setAccessible(true);
        method.invoke(listener, event);
    }
}
