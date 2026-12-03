package fr.aerwyn81.headblocks.services;

import fr.aerwyn81.headblocks.utils.internal.LogUtil;

import java.io.File;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

class HuntFileWriter {
    private final Function<String, File> fileOf;
    private final Map<String, Long> revisions = new ConcurrentHashMap<>();
    private final Map<String, Long> writtenRevisions = new ConcurrentHashMap<>();
    private final Object lock = new Object();

    HuntFileWriter(Function<String, File> fileOf) {
        this.fileOf = fileOf;
    }

    long markChanged(String huntId) {
        return revisions.merge(huntId, 1L, Long::sum);
    }

    long revisionOf(String huntId) {
        return revisions.getOrDefault(huntId, 0L);
    }

    boolean hasUnsavedChanges(String huntId) {
        return revisionOf(huntId) > writtenRevision(huntId);
    }

    void write(String huntId, String content, long revision) {
        synchronized (lock) {
            if (revision <= writtenRevision(huntId)) {
                return;
            }

            if (writeAtomically(fileOf.apply(huntId), content)) {
                writtenRevisions.put(huntId, revision);
            }
        }
    }

    void forget(String huntId) {
        synchronized (lock) {
            revisions.remove(huntId);
            writtenRevisions.remove(huntId);
        }
    }

    private long writtenRevision(String huntId) {
        return writtenRevisions.getOrDefault(huntId, 0L);
    }

    private static boolean writeAtomically(File file, String content) {
        Path target = file.toPath();
        Path temp = null;

        try {
            temp = Files.createTempFile(target.getParent(), file.getName(), ".tmp");
            Files.writeString(temp, content);
            moveReplacing(temp, target);
            return true;
        } catch (Exception e) {
            LogUtil.error("Cannot save hunt file {0}: {1}", file.getName(), e.getMessage());
            deleteQuietly(temp);
            return false;
        }
    }

    private static void moveReplacing(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException ex) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void deleteQuietly(Path path) {
        if (path == null) {
            return;
        }

        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // ignored: best effort cleanup of a temporary file
        }
    }
}
