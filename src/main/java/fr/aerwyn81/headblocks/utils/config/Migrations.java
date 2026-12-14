package fr.aerwyn81.headblocks.utils.config;

import fr.aerwyn81.headblocks.utils.internal.LogUtil;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.List;

public final class Migrations {
    private static final String FILE = ".migrations";

    private final File file;

    public Migrations(File dataFolder) {
        this.file = new File(dataFolder, FILE);
    }

    public boolean isDone(String id) {
        if (!file.isFile()) {
            return false;
        }

        try {
            return Files.readAllLines(file.toPath(), StandardCharsets.UTF_8).contains(id);
        } catch (IOException e) {
            LogUtil.error("Cannot read {0}: {1}", file.getName(), e.getMessage());
            return true;
        }
    }

    public void markDone(String id) {
        try {
            Files.write(file.toPath(), List.of(id), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            LogUtil.error("Cannot write {0}: {1}", file.getName(), e.getMessage());
        }
    }
}
