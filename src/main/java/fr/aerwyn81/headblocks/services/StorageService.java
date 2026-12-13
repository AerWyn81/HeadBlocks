package fr.aerwyn81.headblocks.services;

import fr.aerwyn81.headblocks.HeadBlocks;
import fr.aerwyn81.headblocks.data.PlayerProfileLight;
import fr.aerwyn81.headblocks.databases.Database;
import fr.aerwyn81.headblocks.databases.EnumTypeDatabase;
import fr.aerwyn81.headblocks.databases.Requests;
import fr.aerwyn81.headblocks.databases.types.MySQL;
import fr.aerwyn81.headblocks.databases.types.SQLite;
import fr.aerwyn81.headblocks.storages.Storage;
import fr.aerwyn81.headblocks.storages.types.Memory;
import fr.aerwyn81.headblocks.storages.types.Redis;
import fr.aerwyn81.headblocks.utils.internal.InternalException;
import fr.aerwyn81.headblocks.utils.internal.LogUtil;
import fr.aerwyn81.headblocks.utils.runnables.BukkitFutureResult;
import fr.aerwyn81.headblocks.utils.runnables.CompletableBukkitFuture;
import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.FileWriter;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;

public class StorageService {
    private static final String INSERT_INTO = "INSERT INTO ";
    private static final String DROP_TABLE_IF_EXISTS = "DROP TABLE IF EXISTS ";

    private final ConfigService configService;
    private final File dataFolder;

    private static final long SCORE_CACHE_MILLIS = 30_000L;

    private record CachedScores(long at, LinkedHashMap<PlayerProfileLight, Double> scores) {
    }

    private final Map<String, CachedScores> scoreCache = new ConcurrentHashMap<>();
    private Storage storage;
    private Database database;
    private volatile boolean storageError;
    private String serverIdentifier = "";
    private final Map<UUID, String> pendingHeads = new ConcurrentHashMap<>();
    private final Object pendingHeadsLock = new Object();
    private ExecutorService headsWriter;
    private volatile boolean headsWriterOpen = true;

    // --- Constructor ---

    public StorageService(ConfigService configService, File dataFolder) {
        this.configService = configService;
        this.dataFolder = dataFolder;

        initialize();
    }

    StorageService(ConfigService configService, Storage storage, Database database) {
        this.configService = configService;
        this.dataFolder = null;
        this.storage = storage;
        this.database = database;
        this.storageError = false;
    }

    // --- Instance methods ---

    public void initialize() {
        storageError = false;

        if (configService.redisEnabled() && !configService.databaseEnabled()) {
            LogUtil.error("Error you can't use Redis without setting up an SQL database");
            storageError = true;
            return;
        }

        storage = createStorage();

        var databasePath = dataFolder.toPath().resolve("headblocks.db");
        var isFileExist = Files.exists(databasePath);
        database = createDatabase(databasePath.toString());

        try {
            storage.init();

            if (configService.redisEnabled()) {
                LogUtil.success("Redis cache properly connected!");
            }
        } catch (InternalException ex) {
            LogUtil.error("Error while trying to initialize the storage: {0}", ex.getMessage());
            storageError = true;
            return;
        }

        try {
            database.open();

            if (database instanceof MySQL || isFileExist) {
                verifyDatabaseMigration();
            }

            database.load();
        } catch (InternalException ex) {
            LogUtil.error("Error while trying to connect to the {0} database: {1}", configService.databaseType(), ex.getMessage());
            storageError = true;
        }

        if (!storageError) {
            if (configService.databaseEnabled()) {
                LogUtil.success("{0} storage properly connected!", configService.databaseType());
            } else {
                LogUtil.success("SQLite storage properly connected!");
            }
        }

        headsWriterOpen = true;
        if (!pendingHeads.isEmpty()) {
            headsWriter().execute(this::flushPendingHeads);
        }
    }

    private Storage createStorage() {
        if (!configService.redisEnabled()) {
            return new Memory();
        }

        return new Redis(
                configService.redisHostname(),
                configService.redisPassword(),
                configService.redisPort(),
                configService.redisDatabase());
    }

    private Database createDatabase(String sqlitePath) {
        if (!configService.databaseEnabled()) {
            return new SQLite(sqlitePath);
        }

        generateServerIdentifier();
        return new MySQL(
                configService.databaseUsername(),
                configService.databasePassword(),
                configService.databaseHostname(),
                configService.databasePort(),
                configService.databaseName(),
                configService.databaseSsl(),
                configService);
    }

    private void generateServerIdentifier() {
        var file = dataFolder.toPath().resolve("server.identifier").toFile();
        if (configService.databaseEnabled() && file.exists()) {
            try {
                serverIdentifier = Files.readAllLines(file.toPath()).get(0);
            } catch (Exception ex) {
                storageError = true;
                LogUtil.error("Error reading server identifier file. Storage disabled. {0}", ex.getMessage());
            }

            return;
        }

        try (var writer = new FileWriter(file)) {
            serverIdentifier = UUID.randomUUID().toString().split("-")[0];
            writer.write(serverIdentifier);
        } catch (Exception ex) {
            storageError = true;
            LogUtil.error("Error generating server identifier file. Storage disabled. {0}", ex.getMessage());
        }
    }

    public boolean isStorageError() {
        return storageError;
    }

    public String selectedStorageType() {
        if (!configService.databaseEnabled()) {
            return "SQLite";
        }

        return configService.databaseType().name();
    }

    private void verifyDatabaseMigration() throws InternalException {
        if (!database.isDefaultTablesExist()) {
            return;
        }

        int dbVersion = database.checkVersion();

        if (dbVersion == Database.VERSION) {
            return;
        }

        int initialVersion = dbVersion;

        if (database instanceof SQLite) {
            var backup = backupDatabase("save-") != null;
            if (!backup) {
                storageError = true;
            }
        }

        if (dbVersion == -1) {
            database.migrate();
            dbVersion = 5;
        }

        if (dbVersion == 0) {
            database.insertVersion();
            database.addColumnHeadTexture();
            database.addColumnDisplayName();
            database.addColumnServerIdentifier();
            dbVersion = 4;
        }

        if (dbVersion == 1) {
            database.addColumnHeadTexture();
            dbVersion = 2;
        }

        if (dbVersion == 2) {
            database.addColumnDisplayName();
            dbVersion = 3;
        }

        if (dbVersion == 3) {
            database.addColumnServerIdentifier();
            dbVersion = 4;
        }

        if (dbVersion == 4) {
            LogUtil.info("Migrating database from v4 to v5 (multi-hunt support)...");
            try {
                database.migrateToV5();
            } catch (InternalException ex) {
                LogUtil.error("CRITICAL: Database migration from v4 to v5 FAILED: {0}", ex.getMessage());
                LogUtil.error("The plugin storage is disabled to prevent data corruption. Please restore from backup and try again.");
                throw ex;
            }
            dbVersion = 5;
            LogUtil.success("Database migration to v5 completed successfully.");
        }

        if (dbVersion == 5) {
            database.addColumnHeadSpawn();
            dbVersion = 6;
        }

        if (dbVersion == 6) {
            database.addColumnHeadPoints();
            dbVersion = 7;
        }

        if (dbVersion != initialVersion) {
            database.upsertTableVersion(initialVersion);
        }
    }

    public String backupDatabase(String suffix) {
        var databasePath = dataFolder.toPath().resolve("headblocks.db");

        if (!Files.exists(databasePath)) {
            return null;
        }

        var backupFileName = "headblocks.db." + suffix + LocalDateTime.now(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("yyyy-MM-dd-HH-mm"));
        var backupPath = dataFolder.toPath().resolve(backupFileName);
        try {
            Files.copy(databasePath, backupPath);
        } catch (Exception e) {
            LogUtil.error("Error backing up database: {0}", e.getMessage());
            return null;
        }

        return backupFileName;
    }

    public void loadPlayers(Player... players) {
        var profiles = new ArrayList<PlayerProfileLight>();
        for (var player : players) {
            profiles.add(new PlayerProfileLight(player.getUniqueId(), player.getName(), getCustomDisplay(player)));
        }

        CompletableBukkitFuture.runAsync(HeadBlocks.getInstance(), () -> {
            for (var playerProfile : profiles) {
                loadPlayer(playerProfile);
            }
        });
    }

    private void loadPlayer(PlayerProfileLight playerProfile) {
        UUID pUuid = playerProfile.uuid();
        String playerName = playerProfile.name();

        try {
            boolean isExist = containsPlayer(pUuid);

            var playerHeads = new HashSet<UUID>();

            if (isExist) {
                boolean hasRenamed = hasPlayerRenamed(playerProfile);

                if (hasRenamed) {
                    updatePlayerName(playerProfile);
                }

                for (UUID hUuid : database.getHeadsPlayer(pUuid)) {
                    storage.addHead(pUuid, hUuid);
                    playerHeads.add(hUuid);
                }
            } else {
                updatePlayerName(playerProfile);
            }

            storage.setCachedPlayerHeads(pUuid, playerHeads);
        } catch (InternalException ex) {
            storageError = true;
            LogUtil.error("Error while trying to load player {0} from SQL database: {1}", playerName, ex.getMessage());
        } catch (Exception ex) {
            LogUtil.error("Unexpected error while loading player {0}: {1}", playerName, ex.toString());
        }
    }

    private String getCustomDisplay(Player player) {
        var customName = player.getName();

        try {
            if (configService.placeholdersLeaderboardUseNickname()) {
                customName = player.getDisplayName();
            }

            if (HeadBlocks.isPlaceholderApiActive) {
                var prefix = configService.placeholdersLeaderboardPrefix();
                if (!prefix.isEmpty()) {
                    customName = PlaceholderAPI.setPlaceholders(player, prefix) + customName;
                }

                var suffix = configService.placeholdersLeaderboardSuffix();
                if (!suffix.isEmpty()) {
                    customName = customName + PlaceholderAPI.setPlaceholders(player, suffix);
                }
            }
        } catch (Exception ex) {
            LogUtil.error("Error while resolving the leaderboard name of {0}: {1}", player.getName(), ex.toString());
            return player.getName();
        }

        return customName;
    }

    public void unloadPlayer(Player player) {
        UUID uuid = player.getUniqueId();
        String playerName = player.getName();

        try {
            storage.removeCachedPlayerHeads(uuid);
        } catch (InternalException ex) {
            storageError = true;
            LogUtil.error("Error while trying to clear player cache: {0}", ex.getMessage());
        }

        try {
            storage.clearAllCachedHuntDataForPlayer(uuid);
        } catch (InternalException ex) {
            LogUtil.error("Error while trying to clear hunt cache for player {0}: {1}", playerName, ex.getMessage());
        }

        try {
            boolean isExist = containsPlayer(uuid);

            if (isExist) {
                storage.resetPlayer(uuid);
            }
        } catch (InternalException ex) {
            storageError = true;
            LogUtil.error("Error while trying to unload player {0} from SQL database: {1}", playerName, ex.getMessage());
        }
    }

    public void close() {
        stopHeadsWriter();
        flushPendingHeads();

        try {
            if (storage != null) {
                storage.close();
            }
        } catch (InternalException ex) {
            storageError = true;
            LogUtil.error("Error while trying to close the REDIS connection : {0}", ex.getMessage());
        }

        try {
            if (database != null) {
                database.close();
            }
        } catch (InternalException ex) {
            storageError = true;
            LogUtil.error("Error while trying to close the SQL connection : {0}", ex.getMessage());
        }
    }

    public boolean hasHead(UUID playerUuid, UUID headUuid) throws InternalException {
        Set<UUID> cachedHeads = storage.getCachedPlayerHeads(playerUuid);
        if (cachedHeads != null) {
            return cachedHeads.contains(headUuid);
        }

        return storage.hasHead(playerUuid, headUuid);
    }

    public void addHead(UUID playerUuid, UUID headUuid) throws InternalException {
        flushPendingHead(headUuid);
        storage.addHead(playerUuid, headUuid);
        database.addHead(playerUuid, headUuid);

        storage.addCachedPlayerHead(playerUuid, headUuid);

        storage.clearCachedTopPlayers();
    }

    public boolean containsPlayer(UUID playerUuid) throws InternalException {
        return storage.containsPlayer(playerUuid) || database.containsPlayer(playerUuid);
    }

    public BukkitFutureResult<Set<UUID>> getHeadsPlayer(UUID playerUuid) {
        try {
            Set<UUID> cachedHeads = storage.getCachedPlayerHeads(playerUuid);
            if (cachedHeads != null) {
                return BukkitFutureResult.of(HeadBlocks.getInstance(), CompletableFuture.completedFuture(cachedHeads));
            }
        } catch (InternalException ex) {
            LogUtil.error("Error while trying to get cached heads for {0}: {1}", playerUuid, ex.getMessage());
        }

        return CompletableBukkitFuture.supplyAsync(HeadBlocks.getInstance(), () -> {
            try {
                var headsUuid = database.getHeadsPlayer(playerUuid);

                Set<UUID> playerHeads = storage.getCachedPlayerHeads(playerUuid);
                if (playerHeads == null) {
                    playerHeads = new HashSet<>();
                }
                playerHeads.addAll(headsUuid);
                storage.setCachedPlayerHeads(playerUuid, playerHeads);

                return playerHeads;
            } catch (Exception ex) {
                LogUtil.error("Error while trying to get heads for {0}: {1}", playerUuid, ex.getMessage());
                return new HashSet<>();
            }
        });
    }

    public void resetPlayer(UUID playerUuid) throws InternalException {
        scoreCache.clear();
        storage.resetPlayer(playerUuid);
        database.resetPlayer(playerUuid);

        invalidateCachePlayer(playerUuid);
        storage.clearAllCachedHuntDataForPlayer(playerUuid);
        storage.clearAllCachedTopPlayersForHunt();
    }

    public void resetPlayerHead(UUID playerUuid, UUID headUuid) throws InternalException {
        scoreCache.clear();
        storage.resetPlayerHead(playerUuid, headUuid);
        database.resetPlayerHead(playerUuid, headUuid);

        try {
            Set<UUID> cachedHeads = storage.getCachedPlayerHeads(playerUuid);
            if (cachedHeads != null) {
                cachedHeads.remove(headUuid);
                storage.setCachedPlayerHeads(playerUuid, cachedHeads);
            }

            storage.clearCachedTopPlayers();
            storage.clearAllCachedHuntDataForPlayer(playerUuid);
            storage.clearAllCachedTopPlayersForHunt();
        } catch (InternalException ex) {
            LogUtil.error("Error while invalidating cache for player {0} and head {1}: {2}", playerUuid, headUuid, ex.getMessage());
        }
    }

    public void removeHead(UUID headUuid, boolean withDelete) throws InternalException {
        flushPendingHead(headUuid);
        scoreCache.clear();
        storage.removeHead(headUuid);
        database.removeHead(headUuid, withDelete);
        storage.removeCachedHead(headUuid);
    }

    public List<UUID> getAllPlayers() throws InternalException {
        return database.getAllPlayers();
    }

    public Map<PlayerProfileLight, Integer> getTopPlayers() throws InternalException {
        LinkedHashMap<PlayerProfileLight, Integer> cached = storage.getCachedTopPlayers();

        if (!cached.isEmpty()) {
            return cached.entrySet().stream()
                    .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (x, y) -> y, LinkedHashMap::new));
        }

        LinkedHashMap<PlayerProfileLight, Integer> topPlayers = database.getTopPlayers();
        storage.setCachedTopPlayers(topPlayers);

        return topPlayers;
    }

    public void updatePlayerName(PlayerProfileLight profile) throws InternalException {
        database.updatePlayerInfo(profile);
    }

    public boolean hasPlayerRenamed(PlayerProfileLight profile) throws InternalException {
        return database.hasPlayerRenamed(profile);
    }

    public void createOrUpdateHead(UUID headUuid, String texture) throws InternalException {
        database.createNewHead(headUuid, texture, serverIdentifier);

        if (!storage.getCachedHeads().isEmpty()) {
            storage.addCachedHead(headUuid);
        }
    }

    public void createOrUpdateHeadLater(UUID headUuid, String texture) throws InternalException {
        pendingHeads.put(headUuid, texture);
        if (!storage.getCachedHeads().isEmpty()) {
            storage.addCachedHead(headUuid);
        }
        if (headsWriterOpen) {
            headsWriter().execute(this::flushPendingHeads);
        }
    }

    public void flushPendingHeads() {
        synchronized (pendingHeadsLock) {
            if (pendingHeads.isEmpty()) {
                return;
            }

            var batch = new HashMap<>(pendingHeads);
            try {
                database.createNewHeads(batch, serverIdentifier);
                batch.forEach(pendingHeads::remove);
            } catch (InternalException ex) {
                LogUtil.error("Error while saving {0} new head(s) in the database: {1}", batch.size(), ex.getMessage());
            }
        }
    }

    private void stopHeadsWriter() {
        headsWriterOpen = false;
        ExecutorService writer;
        synchronized (this) {
            writer = headsWriter;
            headsWriter = null;
        }
        if (writer == null) {
            return;
        }

        writer.shutdown();
        try {
            if (!writer.awaitTermination(10, TimeUnit.SECONDS)) {
                LogUtil.warning("The heads writer did not stop in time, the remaining heads are saved now.");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    private synchronized ExecutorService headsWriter() {
        if (headsWriter == null) {
            headsWriter = Executors.newSingleThreadExecutor(task -> {
                var thread = new Thread(task, "HeadBlocks heads writer");
                thread.setDaemon(true);
                return thread;
            });
        }
        return headsWriter;
    }

    private void flushPendingHead(UUID headUuid) {
        if (pendingHeads.containsKey(headUuid)) {
            flushPendingHeads();
        }
    }

    public void createSpawnHead(UUID headUuid, String texture, double points) throws InternalException {
        database.createSpawnHead(headUuid, texture, points, serverIdentifier);
    }

    public Map<PlayerProfileLight, Double> getTopScoresForHunt(String huntId) throws InternalException {
        var cached = scoreCache.get(huntId);
        if (cached != null && System.currentTimeMillis() - cached.at() < SCORE_CACHE_MILLIS) {
            return new LinkedHashMap<>(cached.scores());
        }

        var scores = database.getTopScoresForHunt(huntId);
        scoreCache.put(huntId, new CachedScores(System.currentTimeMillis(), scores));
        return new LinkedHashMap<>(scores);
    }

    public double getScoreForHunt(UUID playerUuid, String huntId) throws InternalException {
        return getTopScoresForHunt(huntId).entrySet().stream()
                .filter(entry -> entry.getKey().uuid().equals(playerUuid))
                .mapToDouble(Map.Entry::getValue)
                .findFirst()
                .orElse(0);
    }

    public int purgeOrphanSpawnHeads() throws InternalException {
        return database.deleteOrphanSpawnHeads(serverIdentifier);
    }

    public boolean isHeadExist(UUID headUuid) throws InternalException {
        return database.isHeadExist(headUuid);
    }

    public List<String> getInstructionsExport(EnumTypeDatabase type) throws InternalException {
        ArrayList<String> instructions = new ArrayList<>();

        instructions.add(DROP_TABLE_IF_EXISTS + configService.databasePrefix() + "hb_heads;");

        if (type == EnumTypeDatabase.MySQL) {
            instructions.add(Requests.createTableHeadsMySQL() + ";");
        } else if (type == EnumTypeDatabase.SQLite) {
            instructions.add(Requests.createTableHeads() + ";");
        }

        ArrayList<Database.HeadExportRow> heads = database.getTableHeads();
        for (Database.HeadExportRow head : heads) {
            instructions.add(INSERT_INTO + configService.databasePrefix() + "hb_heads (hUUID, hExist, hTexture, serverId, hSpawn) VALUES ('" + escapeSql(head.uuid()) +
                    "', " + (head.exists() ? 1 : 0) + ", '', '" + escapeSql(serverIdentifier) + "', " + (head.spawn() ? 1 : 0) + ");");
        }

        instructions.add("");

        instructions.add(DROP_TABLE_IF_EXISTS + configService.databasePrefix() + "hb_playerHeads;");

        if (type == EnumTypeDatabase.MySQL) {
            instructions.add(Requests.createTablePlayerHeadsMySQL() + ";");
        } else if (type == EnumTypeDatabase.SQLite) {
            instructions.add(Requests.createTablePlayerHeads() + ";");
        }

        ArrayList<Database.PlayerHeadExportRow> playerHeads = database.getTablePlayerHeads();
        for (Database.PlayerHeadExportRow pHead : playerHeads) {
            instructions.add(INSERT_INTO + configService.databasePrefix() + "hb_playerHeads (pUUID, hUUID) VALUES ('" + escapeSql(pHead.playerUuid()) +
                    "', '" + escapeSql(pHead.headUuid()) + "');");
        }

        instructions.add("");

        instructions.add(DROP_TABLE_IF_EXISTS + configService.databasePrefix() + "hb_players;");

        if (type == EnumTypeDatabase.MySQL) {
            instructions.add(Requests.createTablePlayersMySQL() + ";");
        } else if (type == EnumTypeDatabase.SQLite) {
            instructions.add(Requests.createTablePlayers() + ";");
        }

        ArrayList<Database.PlayerExportRow> players = database.getTablePlayers();
        for (Database.PlayerExportRow player : players) {
            instructions.add(INSERT_INTO + configService.databasePrefix() + "hb_players (pUUID, pName, pDisplayName) VALUES ('" + escapeSql(player.uuid()) + "', '" + escapeSql(player.name()) + "', '');");
        }

        instructions.add("");

        instructions.add(DROP_TABLE_IF_EXISTS + configService.databasePrefix() + "hb_version;");
        instructions.add(Requests.createTableVersion() + ";");
        instructions.add(Requests.upsertVersion().replace("?", String.valueOf(Database.VERSION)) + ";");

        return instructions;
    }

    private static String escapeSql(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("'", "''");
    }

    public String getHeadTexture(UUID headUuid) throws InternalException {
        return database.getHeadTexture(headUuid);
    }

    public List<UUID> getPlayers(UUID headUuid) throws InternalException {
        return database.getPlayers(headUuid);
    }

    public PlayerProfileLight getPlayerByName(String pName) throws InternalException {
        return database.getPlayerByName(pName);
    }

    public void invalidateCachePlayer(UUID playerUuid) {
        try {
            // Rebuild cache from DB instead of just removing it.
            // If we only remove, hasHead() falls through to storage.hasHead() which reads stale headsFound.
            var dbHeads = database.getHeadsPlayer(playerUuid);
            storage.setCachedPlayerHeads(playerUuid, new HashSet<>(dbHeads));
            storage.clearCachedTopPlayers();
        } catch (InternalException ex) {
            LogUtil.error("Error while invalidating cache for player {0}: {1}", playerUuid, ex.getMessage());
        }
    }

    public List<UUID> getHeads() throws InternalException {
        Set<UUID> cachedHeads = storage.getCachedHeads();
        if (!cachedHeads.isEmpty()) {
            return new ArrayList<>(cachedHeads);
        }

        var heads = database.getHeads();
        for (UUID head : heads) {
            storage.addCachedHead(head);
        }
        return heads;
    }

    public List<UUID> getHeadsByServerId() throws InternalException {
        return database.getHeads(serverIdentifier);
    }

    public List<String> getDistinctServerIds() throws InternalException {
        return database.getDistinctServerIds();
    }

    // --- Hunt-aware player progression ---

    public void addHeadForHunt(UUID playerUuid, UUID headUuid, String huntId) throws InternalException {
        flushPendingHead(headUuid);
        storage.addHead(playerUuid, headUuid);
        database.addHeadForHunt(playerUuid, headUuid, huntId);

        storage.addCachedPlayerHead(playerUuid, headUuid);
        storage.clearCachedTopPlayers();

        storage.addCachedPlayerHeadForHunt(playerUuid, huntId, headUuid);
        storage.clearCachedTopPlayersForHunt(huntId);
        scoreCache.remove(huntId);
    }

    public List<UUID> getHeadsPlayerForHunt(UUID playerUuid, String huntId) throws InternalException {
        Set<UUID> cached = storage.getCachedPlayerHeadsForHunt(playerUuid, huntId);
        if (cached != null) {
            return new ArrayList<>(cached);
        }

        ArrayList<UUID> fromDb = database.getHeadsPlayerForHunt(playerUuid, huntId);
        storage.setCachedPlayerHeadsForHunt(playerUuid, huntId, new HashSet<>(fromDb));
        return fromDb;
    }

    public Map<PlayerProfileLight, Integer> getTopPlayersForHunt(String huntId) throws InternalException {
        LinkedHashMap<PlayerProfileLight, Integer> cached = storage.getCachedTopPlayersForHunt(huntId);
        if (cached != null) {
            return cached.entrySet().stream()
                    .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (x, y) -> y, LinkedHashMap::new));
        }

        LinkedHashMap<PlayerProfileLight, Integer> topPlayers = database.getTopPlayersForHunt(huntId);
        storage.setCachedTopPlayersForHunt(huntId, topPlayers);
        return topPlayers;
    }

    public void resetPlayerHunt(UUID playerUuid, String huntId) throws InternalException {
        database.resetPlayerHunt(playerUuid, huntId);

        // Rebuild global cache from DB instead of just removing it.
        // If we only remove, hasHead() falls through to storage.hasHead() which reads stale headsFound.
        var dbHeads = database.getHeadsPlayer(playerUuid);
        storage.setCachedPlayerHeads(playerUuid, new HashSet<>(dbHeads));
        storage.clearCachedTopPlayers();

        storage.removeCachedPlayerHeadsForHunt(playerUuid, huntId);
        storage.clearCachedTopPlayersForHunt(huntId);
        scoreCache.remove(huntId);
    }

    // --- Hunt DB access ---

    public List<String[]> getHuntsFromDb() throws InternalException {
        return database.getHunts();
    }

    public void createHuntInDb(String huntId, String name, String state) throws InternalException {
        database.createHunt(huntId, name, state);
    }

    public void updateHuntStateInDb(String huntId, String state) throws InternalException {
        database.updateHuntState(huntId, state);
    }

    public void updateHuntNameInDb(String huntId, String name) throws InternalException {
        database.updateHuntName(huntId, name);
    }

    public void deleteHuntFromDb(String huntId) throws InternalException {
        database.deleteHunt(huntId);
    }

    public void resetAllPlayersForHunt(String huntId) throws InternalException {
        for (UUID playerUuid : database.getAllPlayers()) {
            database.resetPlayerHunt(playerUuid, huntId);
        }

        storage.clearCachedPlayerHeadsForHunt(huntId);
        storage.clearCachedTopPlayersForHunt(huntId);
        scoreCache.remove(huntId);
    }

    public void transferPlayerProgress(String fromHuntId, String toHuntId) throws InternalException {
        database.transferPlayerProgress(fromHuntId, toHuntId);

        storage.clearCachedPlayerHeadsForHunt(fromHuntId);
        storage.clearCachedTopPlayersForHunt(fromHuntId);
        scoreCache.remove(fromHuntId);
        storage.clearCachedPlayerHeadsForHunt(toHuntId);
        storage.clearCachedTopPlayersForHunt(toHuntId);
        scoreCache.remove(toHuntId);
    }

    public void deletePlayerProgressForHunt(String huntId) throws InternalException {
        database.deletePlayerProgressForHunt(huntId);

        storage.clearCachedPlayerHeadsForHunt(huntId);
        storage.clearCachedTopPlayersForHunt(huntId);
        scoreCache.remove(huntId);
    }

    // --- Timed runs ---

    public void saveTimedRun(UUID playerUuid, String huntId, long timeMs) throws InternalException {
        database.saveTimedRun(playerUuid, huntId, timeMs);

        storage.clearCachedTimedLeaderboard(huntId);
        storage.clearCachedBestTime(playerUuid, huntId);
        storage.clearCachedTimedRunCount(playerUuid, huntId);
    }

    public Map<PlayerProfileLight, Long> getTimedLeaderboard(String huntId, int limit) throws InternalException {
        LinkedHashMap<PlayerProfileLight, Long> cached = storage.getCachedTimedLeaderboard(huntId);
        if (cached != null) {
            return cached.entrySet().stream()
                    .limit(limit)
                    .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (x, y) -> y, LinkedHashMap::new));
        }

        LinkedHashMap<PlayerProfileLight, Long> fromDb = database.getTimedLeaderboard(huntId, limit);
        storage.setCachedTimedLeaderboard(huntId, fromDb);
        return fromDb;
    }

    public Long getBestTime(UUID playerUuid, String huntId) throws InternalException {
        Long cached = storage.getCachedBestTime(playerUuid, huntId);
        if (cached != null) {
            return cached == -1L ? null : cached;
        }

        Long fromDb = database.getBestTime(playerUuid, huntId);
        storage.setCachedBestTime(playerUuid, huntId, fromDb != null ? fromDb : -1L);
        return fromDb;
    }

    public int getTimedRunCount(UUID playerUuid, String huntId) throws InternalException {
        Integer cached = storage.getCachedTimedRunCount(playerUuid, huntId);
        if (cached != null) {
            return cached;
        }

        int fromDb = database.getTimedRunCount(playerUuid, huntId);
        storage.setCachedTimedRunCount(playerUuid, huntId, fromDb);
        return fromDb;
    }

    public String getServerIdentifier() {
        return serverIdentifier;
    }

    // --- Hunt sync version ---

    public long getHuntVersion() {
        try {
            return storage.getHuntVersion();
        } catch (InternalException e) {
            return 0;
        }
    }

    public void incrementHuntVersion() {
        try {
            storage.incrementHuntVersion();
        } catch (InternalException e) {
            LogUtil.error("Failed to increment hunt version: {0}", e.getMessage());
        }
    }

}
