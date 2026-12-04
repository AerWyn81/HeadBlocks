package fr.aerwyn81.headblocks.utils.runnables;

import fr.aerwyn81.headblocks.HeadBlocks;
import fr.aerwyn81.headblocks.utils.scheduler.SchedulerAdapter;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import java.util.logging.Logger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class BukkitFutureResultTest {

    private MockedStatic<HeadBlocks> headBlocks;
    private SchedulerAdapter scheduler;
    private Plugin plugin;
    private Logger logger;

    @BeforeEach
    void setUp() {
        scheduler = mock(SchedulerAdapter.class);
        doAnswer(invocation -> {
            ((Runnable) invocation.getArgument(0)).run();
            return null;
        }).when(scheduler).runTask(any(Runnable.class));
        doAnswer(invocation -> {
            ((Runnable) invocation.getArgument(1)).run();
            return null;
        }).when(scheduler).runTask(any(Entity.class), any(Runnable.class));

        headBlocks = mockStatic(HeadBlocks.class);
        headBlocks.when(HeadBlocks::getScheduler).thenReturn(scheduler);

        plugin = mock(Plugin.class);
        logger = mock(Logger.class);
        when(plugin.getLogger()).thenReturn(logger);
    }

    @AfterEach
    void tearDown() {
        headBlocks.close();
    }

    @Test
    void whenComplete_runsTheCallbackOnTheScheduler() {
        var received = new AtomicReference<String>();

        BukkitFutureResult.of(plugin, CompletableFuture.completedFuture("done")).whenComplete(received::set);

        assertThat(received).hasValue("done");
        verify(scheduler).runTask(any(Runnable.class));
    }

    @Test
    void whenComplete_logsAFailureWithThePluginLogger() {
        var failure = new IllegalStateException("boom");

        BukkitFutureResult.of(plugin, CompletableFuture.<String>failedFuture(failure)).whenComplete(_ -> {
        });

        verify(logger).log(eq(Level.SEVERE), eq("Exception in Future Result"), any(Throwable.class));
    }

    @Test
    void whenComplete_onAnEntity_runsOnItsRegionAndLogsItsFailure() {
        var entity = mock(Entity.class);
        var received = new AtomicReference<String>();

        BukkitFutureResult.of(plugin, CompletableFuture.completedFuture("done")).whenComplete(entity, received::set);
        BukkitFutureResult.of(plugin, CompletableFuture.<String>failedFuture(new IllegalStateException())).whenComplete(entity, _ -> {
        });

        assertThat(received).hasValue("done");
        verify(scheduler).runTask(eq(entity), any(Runnable.class));
        verify(logger).log(eq(Level.SEVERE), eq("Exception in Future Result"), any(Throwable.class));
    }

    @Test
    void join_andAsFuture_exposeTheResult() {
        var result = BukkitFutureResult.of(plugin, CompletableFuture.completedFuture("done"));

        assertThat(result.join()).isEqualTo("done");
        assertThat(result.asFuture()).isCompletedWithValue("done");
    }
}
