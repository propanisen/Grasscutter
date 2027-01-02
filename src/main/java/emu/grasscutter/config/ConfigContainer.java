package emu.grasscutter.config;

import static emu.grasscutter.Grasscutter.*;

import ch.qos.logback.classic.Level;
import com.google.gson.JsonObject;
import com.google.gson.annotations.SerializedName;
import emu.grasscutter.Grasscutter;
import emu.grasscutter.utils.*;
import emu.grasscutter.utils.logging.SilentErrors;
import java.io.IOException;
import java.nio.file.StandardCopyOption;
import java.util.*;
import lombok.NoArgsConstructor;

/** *when your JVM fails* */
public class ConfigContainer {
    /*
     * Configuration changes:
     * Version  5 - 'questing' has been changed from a boolean
     *              to a container of options ('questOptions').
     *              This field will be removed in future versions.
     * Version  6 - 'questing' has been fully replaced with 'questOptions'.
     *              The field for 'legacyResources' has been removed.
     * Version  7 - 'regionKey' is being added for authentication
     *              with the new dispatch server.
     * Version  8 - 'server' is being added for enforcing handbook server
     *              addresses.
     * Version  9 - 'limits' was added for handbook requests.
     * Version 10 - 'trialCostumes' was added for enabling costumes
     *              on trial avatars.
     * Version 11 - 'server.fastRequire' was added for disabling the new
     *              Lua script require system if performance is a concern.
     * Version 12 - 'http.startImmediately' was added to control whether the
     *              HTTP server should start immediately.
     * Version 13 - 'game.useUniquePacketKey' was added to control whether the
     *              encryption key used for packets is a constant or randomly generated.
     * Version 14 - 'server.threadPools' was added for managed thread-pool sizing.
     * Version 15 - 'server.watchdog' was added for the database monitor and timed restart.
     * Version 16 - 'server.http.webConsole' was added for the password-protected web console.
     * Version 17 - 'gameOptions.unlockAllOpenStatesOnLogin' controls optional login feature unlock.
     * Version 18 - 'gameOptions.mapFogEnabled' controls exploration fog (enabled by default).
     * Version 19 - 'server.logging' chooses the log mode and areas at startup.
     * Version 20 - 'gameOptions.storyKeys' keeps every player's Story Keys filled up.
     * Version 21 - 'bannerRotation.hours', 'tower.resetUnit', 'resetInterval' and 'resetStart'.
     */
    static int version() {
        return 21;
    }

    /**
     * Folds any pools the running config already names into the current default set.
     *
     * <p>A plain field copy would carry the old map over wholesale, so a pool added in a later
     * version would never appear in config.json and could not be tuned. Taking the defaults first
     * and overlaying the existing entries adds the new names while keeping every value the server
     * owner has set.
     */
    private static ThreadPoolOptions mergeThreadPoolDefaults(ThreadPoolOptions existing) {
        var merged = new ThreadPoolOptions();
        Map<String, ThreadPoolDefinition> pools = new LinkedHashMap<>(merged.pools);
        if (existing != null && existing.pools != null) pools.putAll(existing.pools);
        merged.enabled = existing == null || existing.enabled;
        merged.pools = pools;
        return merged;
    }

    /**
     * Replaces the welcome texts of an older release by the current ones. config.json keeps every
     * default it was created with, so a server updated since then still greets with the old game
     * version. Texts the server owner changed stay.
     */
    static boolean refreshDefaultTexts(ConfigContainer config) {
        var game = config.server.game;
        var fresh = new JoinOptions();
        boolean changed = false;
        var join = game.joinOptions;
        if (join != null) {
            if (isOlder(join.welcomeMessage, fresh.welcomeMessage)) {
                join.welcomeMessage = fresh.welcomeMessage;
                changed = true;
            }
            var mail = join.welcomeMail;
            if (mail != null && isOlder(mail.title, fresh.welcomeMail.title)) {
                mail.title = fresh.welcomeMail.title;
                changed = true;
            }
            if (mail != null && isOlderMail(mail.content, fresh.welcomeMail.content)) {
                mail.content = fresh.welcomeMail.content;
                changed = true;
            }
        }
        var signature = new ConsoleAccount().signature;
        if (game.serverAccount != null && isOlder(game.serverAccount.signature, signature)) {
            game.serverAccount.signature = signature;
            changed = true;
        }
        return changed;
    }

    /** The same text with another version number. */
    private static boolean isOlder(String text, String fresh) {
        return text != null
                && !text.equals(fresh)
                && withoutVersion(text).equals(withoutVersion(fresh));
    }

    /** The first paragraph of the mail changed between releases, the rest did not. */
    private static boolean isOlderMail(String text, String fresh) {
        if (text == null || text.equals(fresh)) return false;
        String opening = "Hi Traveler!\n\nWelcome to Grasscutter ";
        int rest = fresh.indexOf("Found something broken?");
        return text.startsWith(opening)
                && text.contains("a free and open-source server for ")
                && text.endsWith(fresh.substring(rest));
    }

    private static String withoutVersion(String text) {
        return text.replaceAll("Grasscutter \\d+\\.\\d+\\.\\d+", "Grasscutter");
    }

    /** Attempts to update the server's existing configuration. */
    public static void updateConfig() {
        try { // Check if the server is using a legacy config.
            var configObject =
                    JsonUtils.loadToClass(Grasscutter.configFile.toPath(), JsonObject.class);
            if (!configObject.has("version")) {
                Grasscutter.getLogger().info("Updating legacy config...");
                Grasscutter.saveConfig(null);
            }
        } catch (Exception ignored) {
            SilentErrors.note(ignored);
        }

        boolean oldTexts = refreshDefaultTexts(config);
        var existing = config.version;
        var latest = version();

        if (existing == latest && !oldTexts) return;

        try { // The file is written anew below: keep the one before.
            var file = Grasscutter.configFile.toPath().toAbsolutePath();
            java.nio.file.Files.copy(
                    file, file.resolveSibling("config.json.old"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            Grasscutter.getLogger().warn("No copy of config.json was made, it is not updated.", exception);
            return;
        }

        // Create a new configuration instance.
        var updated = new ConfigContainer();
        // Update all configuration fields.
        var fields = ConfigContainer.class.getDeclaredFields();
        Arrays.stream(fields)
                .forEach(field -> {
                    try {
                        field.set(updated, field.get(config));
                    } catch (Exception exception) {
                        Grasscutter.getLogger()
                                .error("Failed to update a configuration field.", exception);
                    }
                });

        updated.server.threadPools = mergeThreadPoolDefaults(updated.server.threadPools);
        updated.version = version();

        try { // Save configuration and reload.
            Grasscutter.saveConfig(updated);
            Grasscutter.loadConfig();
        } catch (Exception exception) {
            Grasscutter.getLogger().warn("Failed to save the updated configuration.", exception);
        }
    }

    public Structure folderStructure = new Structure();
    public Database databaseInfo = new Database();
    public Language language = new Language();
    public Account account = new Account();
    public Server server = new Server();

    // DO NOT. TOUCH. THE VERSION NUMBER.
    public int version = version();

    /* Option containers. */

    public static class Database {
        public DataStore server = new DataStore();
        public DataStore game = new DataStore();

        public static class DataStore {
            public String connectionUri = "mongodb://localhost:27017";
            public String collection = "grasscutter";
        }
    }

    public static class Structure {
        public String resources = "./resources/";
        public String data = "./data/";
        public String packets = "./packets/";
        public String scripts = "resources:Scripts/";
        public String plugins = "./plugins/";
        public String cache = "./cache/";

        // UNUSED (potentially added later?)
        // public String dumps = "./dumps/";
    }

    public static class Server {
        public volatile Set<Integer> debugWhitelist = Set.of();
        public volatile Set<Integer> debugBlacklist = Set.of();
        public ServerRunMode runMode = ServerRunMode.HYBRID;
        public boolean logCommands = false;

        /**
         * If enabled, the 'require' Lua function will load the script's compiled varient into the
         * context. (faster; doesn't work as well) If disabled, all 'require' calls will be replaced
         * with the referenced script's source. (slower; works better)
         */
        public boolean fastRequire = true;

        public HTTP http = new HTTP();
        public Game game = new Game();
        public ThreadPoolOptions threadPools = new ThreadPoolOptions();

        public Dispatch dispatch = new Dispatch();
        public DebugMode debugMode = new DebugMode();
        public Logging logging = new Logging();
    }

    /** What the server writes to its log after a start. The 'log' command changes it at runtime. */
    public static class Logging {
        /* "normal": info, warnings and errors. "dev": development messages as well. */
        public String mode = "normal";

        /* Areas whose development messages are written in normal mode too, e.g. ["quest"]. */
        public List<String> areas = List.of();
    }

    /** Automated maintenance checks. See ServerWatchdog. */
    public static class WatchdogOptions {
        /**
         * Ping the database on an interval, and hold the game tick while it is unreachable.
         *
         * <p>Ticking on regardless means play continues against a database that cannot record any
         * of it, and every save queued in the meantime piles up behind a connection that is not
         * coming back.
         */
        public boolean enableDatabaseMonitor = true;

        public int databaseCheckIntervalSeconds = 10;

        /**
         * Exit the process on an interval, after saving everyone, so a supervisor restarts it.
         *
         * <p>Off by default, unlike upstream. It is a plain System.exit: with no process manager
         * configured to bring the server back, turning this on simply stops the server every
         * autoRestartIntervalHours.
         */
        public boolean enableAutoRestart = false;

        public int autoRestartIntervalHours = 24;
    }

    /** Per-pool sizing overrides. Disabling this leaves every pool at its built-in sizing. */
    public static class ThreadPoolOptions {
        public boolean enabled = true;

        /**
         * Keyed by the pool name each pool registers under. Every entry ships as -1 across the
         * board, which means "leave this pool alone": the file lists the tunable pools without
         * changing any of them until someone edits a value.
         */
        public Map<String, ThreadPoolDefinition> pools =
                Map.ofEntries(
                        Map.entry("DATABASE_DEFAULT", new ThreadPoolDefinition()),
                        Map.entry("DATABASE_ACCOUNT", new ThreadPoolDefinition()),
                        Map.entry("DATABASE_ITEM", new ThreadPoolDefinition()),
                        Map.entry("DATABASE_GROUP", new ThreadPoolDefinition()));
    }

    @NoArgsConstructor
    public static class ThreadPoolDefinition {
        /** Negative means "keep the pool's built-in value". */
        public int coreThreads = -1;

        public int maxThreads = -1;
        public int queueCapacity = -1;
        public long keepAliveSeconds = -1;

        public ThreadPoolDefinition(
                int coreThreads, int maxThreads, int queueCapacity, long keepAliveSeconds) {
            this.coreThreads = coreThreads;
            this.maxThreads = maxThreads;
            this.queueCapacity = queueCapacity;
            this.keepAliveSeconds = keepAliveSeconds;
        }
    }

    public static class Language {
        public Locale language = Locale.getDefault();
        public Locale fallback = Locale.US;
        public String document = "EN";
    }

    public static class Account {
        public boolean autoCreate = false;
        public boolean EXPERIMENTAL_RealPassword = false;

        /**
         * Take the account and the password from the username box together, as {@code
         * account&&password}, and ignore the password box.
         *
         * <p>The launcher's password box is not always usable, so this puts both halves somewhere
         * the player can definitely type them. It also turns autoCreate off for this path: a typo
         * in the combined string would otherwise create a brand new account rather than fail the
         * login.
         */
        public boolean useIntegrationPassword = false;

        /**
         * Lets players create an account and change its password on the page /account, so nobody
         * needs the server console for it.
         */
        public boolean webRegistration = true;

        public String[] defaultPermissions = {};
        public int maxPlayer = -1;
    }

    /* Server options. */

    public static class HTTP {
        /* This starts the HTTP server before the game server. */
        public boolean startImmediately = false;

        public String bindAddress = "0.0.0.0";
        public int bindPort = 8088;

        /* This is the address used in URLs. */
        public String accessAddress = "127.0.0.1";
        /* This is the port used in URLs. */
        public int accessPort = 0;

        /* Folder of the Android download mirror, served at /mirror. Empty turns it off. */
        public String mirrorPath = "";

        public Encryption encryption = new Encryption();
        public Policies policies = new Policies();
        public Files files = new Files();
        public WebConsole webConsole = new WebConsole();
    }

    /** The browser console at /console: server status, live log and console commands. */
    public static class WebConsole {
        // Remote command execution is opt-in. A missing password never enables it.
        public boolean enabled = false;
        /* Configure explicitly in config.json; no built-in credentials are accepted. */
        public String password = null;
        /* How long a login stays valid. */
        public int sessionHours = 12;

        public String effectivePassword() {
            return password == null || password.isBlank() ? null : password;
        }
    }

    public static class Game {
        public WatchdogOptions watchdog = new WatchdogOptions();

        public String bindAddress = "0.0.0.0";
        public int bindPort = 22101;

        /* This is the address used in the default region. */
        public String accessAddress = "127.0.0.1";
        /* This is the port used in the default region. */
        public int accessPort = 0;

        /* Enabling this will generate a unique packet encryption key for each player. */
        public boolean useUniquePacketKey = true;

        public boolean useXorEncryption = true;

        /* Entities within a certain range will be loaded for the player */
        public int loadEntitiesForPlayerRange = 300;
        /* Start in 'unstable-quests', Lua scripts will be enabled by default. */
        public boolean enableScriptInBigWorld = true;
        public boolean enableConsole = true;

        /**
         * Runs the database half of logins off the thread that handles every player's packets, so
         * one slow login does not stall everyone. Turn off to go back to the old inline login.
         */
        public boolean asyncLogin = true;

        /*
         * How often the world is ticked, in milliseconds.
         *
         * This is the resolution of everything the server drives itself: region triggers, challenge
         * and domain timers, respawns, script waits. At 1000 a domain timer can be a whole second
         * out and walking into a trigger volume takes up to a second to register. Lower is closer
         * to the real thing; the tick is cheap, but every scene with players in it runs on it.
         */
        public int tickRateMs = 200;

        /* Kcp internal work interval (milliseconds) */
        public int kcpInterval = 20;
        /* Controls whether packets should be logged in console or not */
        public volatile ServerDebugMode logPackets = ServerDebugMode.NONE;
        /* Show packet payload in console or no (in any case the payload is shown in encrypted view) */
        public volatile boolean isShowPacketPayload = false;
        /* Show schema-independent protobuf wire fields alongside decoded packet payloads */
        public volatile boolean isShowPacketRawFields = false;
        /* Show annoying loop packets or no */
        public volatile boolean isShowLoopPackets = false;

        public boolean cacheSceneEntitiesEveryRun = false;

        public GameOptions gameOptions = new GameOptions();
        public JoinOptions joinOptions = new JoinOptions();
        public ConsoleAccount serverAccount = new ConsoleAccount();

        /** Appearance of the DPS commander account in the friend list. */
        public ConsoleAccount dpsAccount = defaultDpsAccount();

        public VisionOptions[] visionOptions =
                new VisionOptions[] {
                    new VisionOptions("VISION_LEVEL_NORMAL", 80, 20),
                    new VisionOptions("VISION_LEVEL_LITTLE_REMOTE", 16, 40),
                    new VisionOptions("VISION_LEVEL_REMOTE", 1000, 250),
                    new VisionOptions("VISION_LEVEL_SUPER", 4000, 1000),
                    new VisionOptions("VISION_LEVEL_NEARBY", 40, 20),
                    new VisionOptions("VISION_LEVEL_SUPER_NEARBY", 20, 20)
                };
    }

    /* Data containers. */

    public static class Dispatch {
        /* An array of servers. */
        public List<Region> regions = List.of();

        /* The URL used to make HTTP requests to the dispatch server. */
        public String dispatchUrl = "ws://127.0.0.1:1111";
        /* A unique key used for encryption. */
        public byte[] encryptionKey = Crypto.createSessionKey(32);
        /* A unique key used for authentication. */
        public String dispatchKey = Utils.base64Encode(Crypto.createSessionKey(32));

        public String defaultName = "Grasscutter";

        /* Paimon menu icons the client hides ("coverSwitch" in the region config). Read on every
         * region request, so `reload config` applies it at the next login. */
        public int[] hiddenMenuIcons = {40, 41, 42};

        /* The page the client opens for feedback, e.g. "Leave a comment" in the rating prompt.
         * Empty serves this server's own page at /feedback, which points players to the project
         * on GitHub; "official" keeps the page of a downloaded region file. */
        public String feedbackUrl = "";

        /* The page the community (HoYoLAB) button opens in the player's browser. "official"
         * keeps the page of a downloaded region file. */
        public String communityUrl = "https://github.com/propanisen/Grasscutter";

        /* Controls whether http requests should be logged in console or not */
        public ServerDebugMode logRequests = ServerDebugMode.NONE;
    }

    /* Debug options container, used when jar launch argument is -debug | -debugall and override default values
     *  (see StartupArguments.enableDebug) */
    public static class DebugMode {
        /* Log level of the main server code (works only with -debug arg) */
        public Level serverLoggerLevel = Level.DEBUG;

        /* Log level of the third-party services (works only with -debug arg):
        javalin, quartz, reflections, jetty, mongodb.driver */
        public Level servicesLoggersLevel = Level.INFO;

        /* Controls whether packets should be logged in console or not */
        public ServerDebugMode logPackets = ServerDebugMode.ALL;

        /* Show packet payload in console or no (in any case the payload is shown in encrypted view) */
        public boolean isShowPacketPayload = false;

        /* Show schema-independent protobuf wire fields alongside decoded packet payloads */
        public boolean isShowPacketRawFields = false;

        /* Show annoying loop packets or no */
        public boolean isShowLoopPackets = false;

        /* Controls whether http requests should be logged in console or not */
        public ServerDebugMode logRequests = ServerDebugMode.ALL;
    }

    public static class Encryption {
        public boolean useEncryption = false;
        /* Should 'https' be appended to URLs? */
        public boolean useInRouting = false;
        public String keystore = "./keystore.p12";
        public String keystorePassword = "123456";
    }

    public static class Policies {
        public Policies.CORS cors = new Policies.CORS();

        public static class CORS {
            public boolean enabled = true;
            public String[] allowedOrigins = new String[] {"*"};
        }
    }

    public static class GameOptions {
        public InventoryLimits inventoryLimits = new InventoryLimits();
        public AvatarLimits avatarLimits = new AvatarLimits();
        public int sceneEntityLimit = 1000; // Entities per scene that /spawn may place.
        public IceCreatureOptions iceCreature = new IceCreatureOptions();

        /**
         * Caps entity loading to 500m around the player, in both the group grid and the spawn
         * blocks.
         *
         * <p>Without it a coarse grid cell - some are 1000m wide - hands back everything it holds,
         * so walking into a new block can burst thousands of distant entities at the client in one
         * scene sync. That is the shape of the (1,1,2) disconnect. Turn it off to get the stock
         * behaviour back.
         */
        public boolean isPreventEntityError = true;

        public boolean watchGachaConfig = false;
        public boolean enableShopItems = false;

        /**
         * Every player has the paid Battle Pass track without buying it. This server has no real
         * shop, so otherwise the paid track can only be unlocked with the {@code battlepass}
         * command.
         */
        public boolean battlePassPaidForAll = false;

        /**
         * Shows the Battle Pass in the Paimon menu. {@code false} keeps its open states locked, so
         * the client hides the entry; the 7.2 Battle Pass window cannot be closed again.
         */
        public boolean battlePassEnabled = true;

        /**
         * Story Keys every player always has at least; used ones are refilled at once. They open
         * Story Quests and Hangout Events. 0 leaves the count as it is.
         */
        public int storyKeys = 8;

        /**
         * Time zone of the server's day, such as "UTC+1", "UTC-5" or "Europe/Berlin". Daily,
         * weekly and monthly changes (commissions, shops, bosses, Spiral Abyss, theater, card game,
         * teapot) all happen at 4:00 there.
         */
        public String serverTimeZone = "Asia/Shanghai";

        /** Sandbox-only: unlock all supported OpenStates on login. Disabled by default. */
        public boolean unlockAllOpenStatesOnLogin = false;

        /** Show unexplored map fog until the corresponding Statue of the Seven unlocks an area. */
        public boolean mapFogEnabled = true;

        public ArtifactShopOptions artifactShop = new ArtifactShopOptions();
        public GiftShopOptions giftShop = new GiftShopOptions();
        public boolean staminaUsage = true;
        public boolean energyUsage = true;
        public boolean fishhookTeleport = true;
        public boolean trialCostumes = false;

        /** Cutscene played once, the first time an account reaches a scene. 0 disables it. */
        public int firstLoginCutscene = 0;

        /**
         * Stops the server sending any cutscene at all - the login one and the ones scene scripts
         * ask for alike. The /cutscene command still works, since that is asked for explicitly.
         *
         * <p>The client also plays cutscenes off its own quest state, which no server setting can
         * reach. This only guarantees none of them came from here.
         */
        public boolean disableCutscenes = false;

        public static class IceCreatureOptions {
            /**
             * Positive values override each type's area cap, up to Integer.MAX_VALUE; 0 uses the
             * tables.
             */
            public int areaLimitOverride = 0;

            /** Keep build material full instead of reserving it for standing creatures. */
            public boolean unlimitedMaterial = false;
        }

        /** What the shop in the Paimon menu sells beyond the original goods. */
        public static class GiftShopOptions {
            /** Rare items for Primogems (Server/gift_shop.json) and the Blessing for Mora. */
            public boolean enabled = true;

            /** Sells the six packs of Genesis Crystals under "Crystal Top-Up". */
            public boolean crystals = true;

            /** Mora for the packs of 60, 300, 980, 1980, 3280 and 6480 crystals. 0 is free. */
            public int[] crystalCostMora = {2000, 10000, 30000, 60000, 100000, 200000};

            /** Primogems for one rare item, when the list names no other price. */
            public int pricePrimogems = 1000;

            public int blessingCostMora = 10000;

            /** Primogems on each of the 30 days. The original game gives 90. */
            public int blessingDailyPrimogems = 90;
        }

        /**
         * Lists every official 5-star artifact piece in a shop. Buying one rolls it the way an
         * artifact domain would - a main stat out of the slot's real pool and substats out of the
         * excel affix table - only with the odds leaning towards crit and damage.
         */
        public static class ArtifactShopOptions {
            public boolean enabled = true;

            /**
             * Where the pieces are listed. 1004 is the general goods store - Blanche's Second Life,
             * in Mondstadt - which is where this server already keeps its custom goods. 1001 is
             * Paimon's Bargains, reachable from the shop menu without walking anywhere.
             */
            public int shopId = 1004;

            public int costMora = 20000;
            public int costPrimogems = 0;

            /**
             * An item to charge on top of the currencies above, e.g. 220007 for Sanctifying
             * Unction.
             */
            public int costItemId = 0;

            public int costItemCount = 0;

            /** How many of each piece one player may buy. 0 for unlimited. */
            public int buyLimit = 0;

            /** The upgrade level the piece arrives at, 0 to 20. 20 is a fully levelled artifact. */
            public int artifactLevel = 20;

            /** Weight multiplier for CRIT Rate and CRIT DMG. 1 rolls them as the game does. */
            public double critWeight = 8;

            /** Weight multiplier for ATK%, Elemental Mastery and the DMG bonuses. */
            public double damageWeight = 3;

            /**
             * How hard each stat leans towards the top of its four possible values. 0 picks between
             * them evenly, the way the game does.
             */
            public double highRollBias = 3;
        }

        public NewAccountIntro newAccountIntro = new NewAccountIntro();

        /**
         * Hands a brand new account to the client's own character creation - the twin stars, the
         * fight, and the choice of Traveler - instead of silently making one Lumine.
         *
         * <p>Enabled by default for accounts without avatars. Existing accounts keep their chosen
         * Traveler. Zero CmdId overrides use the built-in 7.1 protocol IDs; setting enabled to
         * false retains automatic Traveler creation.
         */
        public static class NewAccountIntro {
            public boolean enabled = true;
            public int doSetPlayerBornDataNotify = 0;
            public int setPlayerBornDataRsp = 0;

            /** Legacy config compatibility only; no timer automatically chooses a Traveler. */
            public int fallbackSeconds = 0;
        }

        @SerializedName(value = "questing", alternate = "questOptions")
        public Questing questing = new Questing();

        public ResinOptions resinOptions = new ResinOptions();
        public Rates rates = new Rates();
        public TowerOptions tower = new TowerOptions();
        public TheaterOptions theater = new TheaterOptions();

        public HandbookOptions handbook = new HandbookOptions();
        public BirthdayMailOptions birthdayMail = new BirthdayMailOptions();
        public WatermarkOptions watermark = new WatermarkOptions();
        public BannerRotationOptions bannerRotation = new BannerRotationOptions();

        /** Event (activity) ids the server leaves out, for example ones that do not work yet. */
        public int[] disabledActivities = {};

        /**
         * How much of each Miliastra currency every player gets once by mail (new and existing
         * accounts), for the wishes and the merchant. 0 turns it off.
         */
        public int miliastraStartCurrency = 1_000_000;

        public static class InventoryLimits {
            public int weapons = Integer.MAX_VALUE;
            public int relics = Integer.MAX_VALUE;
            public int materials = Integer.MAX_VALUE;
            public int furniture = Integer.MAX_VALUE;
            public int tpsWeapons = Integer.MAX_VALUE;
            public int all = Integer.MAX_VALUE;

            /**
             * Zero keeps resource limits. A positive value raises stored-item stack capacity,
             * including native single-count materials, without changing their use semantics.
             */
            public int stackableItems = Integer.MAX_VALUE;

            public int stackLimit(int resourceLimit) {
                return stackableItems > 0 ? Math.max(resourceLimit, stackableItems) : resourceLimit;
            }
        }

        public static class AvatarLimits {
            public int singlePlayerTeam = 4;
            public int multiplayerTeam = 4;
        }

        public static class Rates {
            public float adventureExp = 1.0f;
            public float mora = 1.0f;

            /**
             * Multiplies rewards from quests, chests, drops, achievements, Adventure Rank and other
             * reward sources, e.g. 4 or 8. Only Mora, Primogems, experience and plain materials
             * grow; quest items, keys, characters and equipment keep their count.
             */
            public float rewards = 1.0f;

            /** Battle Pass rewards of the free track, e.g. 4; 0 uses {@code rewards}. */
            public float battlePassFree = 0f;

            /** Battle Pass rewards of the paid track, e.g. 8; 0 uses {@code rewards}. */
            public float battlePassPaid = 0f;
        }

        /** Spiral Abyss. */
        /** Imaginarium Theater. */
        public static class TheaterOptions {
            /**
             * The season that stays on stage, as year and month: "2024-07" to "2026-12". Empty
             * rotates through all of them, starting with July 2024.
             */
            public String season = "";

            /** Change the season on the first of the month instead of every Monday. */
            public boolean monthly = false;
        }

        public static class TowerOptions {
            /**
             * Which rotation to serve, or 0 for automatic selection.
             *
             * <p>Only rotations this server can actually build are ever chosen: a rotation whose
             * floors point at dungeon scenes with no group scripts would open onto empty rooms, so
             * those are skipped. Setting an id here serves it whether or not it passes that check.
             */
            public int scheduleId = 0;

            /**
             * Cycle through rotations at each reset instead of always serving the newest.
             *
             * <p>Off by default: the newest rotation this server can build is the closest it gets
             * to the live game, and rotating only ever moves backwards from it.
             */
            public boolean rotate = false;

            /** Reset unit: "months", "weeks", "hours", or empty for the native cadence. */
            public String resetUnit = "";

            /** Number of reset units in each period. */
            public int resetInterval = 1;

            /** First reset in serverTimeZone (ISO local date and time); empty uses a fixed anchor. */
            public String resetStart = "";

            /** How many of the newest playable rotations to cycle through. 0 uses every one. */
            public int rotationPool = 12;

            /**
             * Hand floors 1-8 over already cleared. Off (the default) plays the corridor for real,
             * as on the live game.
             */
            public boolean skipEntranceFloors = false;
        }

        public static class ResinOptions {
            public boolean resinUsage = false;
            /* Natural recharge stops at this value (was 200 official). */
            public int cap = 1600;
            /* Seconds per +1 resin (180 = 3 minutes). */
            public int rechargeTime = 180;
        }

        public static class Questing {
            /* Should questing behavior be used? */
            public boolean enabled = true;

            /**
             * Sweep every quest's begin condition at login and start the ones that already qualify.
             *
             * <p>Off by default. The sweep fires QUEST_COND_NONE and a level-1 check, which between
             * them start every quest that has no real prerequisite - so a fresh player arrives to a
             * quest log already full of them.
             *
             * <p>Turning it off does not stop questing: a quest changing state still triggers
             * whatever was waiting on it, so chains advance from whatever the player actually
             * begins. It only stops the bulk fill at login.
             */
            public boolean triggerAllOnLogin = false;

            /**
             * Metres around a running quest step in which open-world monsters that do not belong to
             * a quest are not spawned. 0 turns it off. See QuestAreaMonsterFilter.
             */
            public int monsterFreeRadius = 100;
        }

        /** How the login Lua shell watermark is sent; its text is the built-in LuaShell chunk. */
        public static class WatermarkOptions {
            /* CmdId to send the wind seed notify under. 0 (recommended) uses
             * PacketOpcodes.WindSeedType1Notify, 21002 in 7.2 (29056 in 7.1). Set to -1 to send nothing at all.
             *
             * If the client ever starts crashing a second or two after login, set this to -1 first:
             * this is the one packet whose payload the client EXECUTES as Lua, so a payload it does
             * not accept takes the game down instead of being ignored. It did exactly that once,
             * when area_notify was sent with its two uint32s left at zero. */
            public int cmdId = 0;
            /* Protobuf field number the Lua payload is written to, flat at the top level.
             * 0 (recommended) uses `payload` on WindSeedType1Notify, 5 in 7.1 (7.0 had 6). */
            public int payloadField = 0;
        }

        public static class BirthdayMailOptions {
            /* Should players receive a mail with a gift on their in-game birthday? */
            public boolean enabled = true;
            /* How many days the birthday mail stays claimable before it expires. */
            public int expireDays = 7;
            /* Should characters send their birthday letters (data/BirthdayLetters.json)? */
            public boolean characterLetters = true;
            /* The items attached to the birthday mail. Defaults to Mora and Primogems. */
            public GiftItem[] gifts =
                    new GiftItem[] {
                        new GiftItem(202, 10000000), // Mora
                        new GiftItem(201, 600000) // Primogem
                    };

            public static class GiftItem {
                public int itemId;
                public int count;

                public GiftItem() {
                    this(202, 1);
                }

                public GiftItem(int itemId, int count) {
                    this.itemId = itemId;
                    this.count = count;
                }
            }
        }

        public static class HandbookOptions {
            public boolean enable = false;
            public boolean allowCommands = true;

            public Limits limits = new Limits();
            public Server server = new Server();

            public static class Limits {
                /* Are rate limits checked? */
                public boolean enabled = false;
                /* The time for limits to expire. */
                public int interval = 3;

                /* The maximum amount of normal requests. */
                public int maxRequests = 10;
                /* The maximum amount of entities to be spawned in one request. */
                public int maxEntities = 25;
            }

            public static class Server {
                /* Are the server settings sent to the handbook? */
                public boolean enforced = false;
                /* The default server address for the handbook's authentication. */
                public String address = "127.0.0.1";
                /* The default server port for the handbook's authentication. */
                public int port = 443;
                /* Should the defaults be enforced? */
                public boolean canChange = true;
            }
        }
    }

    public static class VisionOptions {
        public String name;
        public int visionRange;
        public int gridWidth;

        public VisionOptions(String name, int visionRange, int gridWidth) {
            this.name = name;
            this.visionRange = visionRange;
            this.gridWidth = gridWidth;
        }
    }

    /** Event banners one after another, see {@code GachaRotation}. */
    public static class BannerRotationOptions {
        /** Off shows each banner between its own beginTime and endTime. */
        public boolean enabled = false;

        /**
         * When the first banner starts, as an ISO time such as 2026-12-02T04:00:00Z. Empty: the
         * first server start with the rotation on, which is then written here.
         */
        public String start = "";

        /** Whole weeks of each phase. If neither weeks nor hours is positive, use one week. */
        public int weeks = 0;

        /** Additional hours of each phase (may also be used without weeks). */
        public int hours = 0;

        /** Start over after the last banner; off stays on the last one. */
        public boolean loop = true;

        /**
         * Also offer the Chronicle banner of Banners.json (choose any 5-star), between the rotating
         * banners and the standard banner.
         */
        public boolean chronicle = true;

        /** Also rotate the event weapon banners; off shows only the event character banners. */
        public boolean weaponBanners = false;
    }

    public static class JoinOptions {
        public int[] welcomeEmotes = {2007, 1002, 4010};
        public String welcomeMessage =
                "Welcome to Grasscutter 7.3.0! Type /gm help here to see what you can do.";
        public JoinOptions.Mail welcomeMail = new JoinOptions.Mail();

        /** More mails a new player gets after the welcome mail, each on its own. */
        public JoinOptions.Mail[] extraWelcomeMails = {genesisCrystalMail()};

        /**
         * The mail with the Miliastra currencies, once for every account. Its attachments come from
         * {@link GameOptions#miliastraStartCurrency}, not from here.
         */
        public JoinOptions.Mail wonderlandMail = wonderlandMail();

        static JoinOptions.Mail wonderlandMail() {
            var mail = new JoinOptions.Mail();
            mail.title = "The Wonderland is open!";
            mail.sender = "Paimon";
            mail.content =
                    """
                    Hey Traveler!

                    Paimon has news worth celebrating: Miliastra Wonderland is open! Make your own \
                    figure, dress it up and make a wish for new outfits.

                    To mark the day, Paimon wants to give you a little something. It is attached to \
                    this mail, and no, Paimon did not eat any of it!

                    See you in the Wonderland!
                    Paimon\
                    """;
            mail.items = new emu.grasscutter.game.mail.Mail.MailItem[0];
            return mail;
        }

        /** Genesis Crystals buy outfits in the shop, which has no way to pay for them here. */
        static JoinOptions.Mail genesisCrystalMail() {
            var mail = new JoinOptions.Mail();
            mail.title = "Genesis Crystals for the shop";
            mail.content =
                    """
                    Hi Traveler!

                    Genesis Crystals buy character outfits in the shop, and this server has no way \
                    to buy them with money. 100,000 of them are attached, so you can try the shop.

                    propani\
                    """;
            mail.items =
                    new emu.grasscutter.game.mail.Mail.MailItem[] {
                        new emu.grasscutter.game.mail.Mail.MailItem(203, 100_000) // Genesis Crystal
                    };
            return mail;
        }

        public static class Mail {
            public String title = "Welcome to Grasscutter 7.3.0";
            public String content =
                    """
                    Hi Traveler!

                    Welcome to Grasscutter 7.3.0, a free and open-source server for the anime game \
                    with the emergency food, made by propani. It is built for playing the story: Archon and Story Quests \
                    get fixed one at a time.

                    Found something broken? Open an issue on GitHub, a screenshot helps a lot. Every \
                    update arrives as a mail like this one, telling you what changed.

                    A small gift to start with is attached: 1,000,000 Primogems and 10,000,000 Mora.

                    Type /gm help in the chat with the server to see what you can do here, for \
                    example collecting all oculi of a region with /gm oculus collect.

                    Have fun!
                    propani\
                    """;
            public String sender = "propani";
            public emu.grasscutter.game.mail.Mail.MailItem[] items = {
                new emu.grasscutter.game.mail.Mail.MailItem(201, 1_000_000), // Primogem
                new emu.grasscutter.game.mail.Mail.MailItem(202, 10_000_000) // Mora
            };
        }
    }

    public static class ConsoleAccount {
        // Keqing and her name card.
        public int avatarId = 10000042;
        public int nameCardId = 210020;
        public int adventureRank = 1;
        public int worldLevel = 0;

        public String nickName = "Grasscutter";
        public String signature = "Welcome to Grasscutter 7.3.0";
    }

    private static ConsoleAccount defaultDpsAccount() {
        ConsoleAccount account = new ConsoleAccount();
        account.avatarId = 10000007;
        account.nameCardId = 210001;
        account.nickName = "DPS";
        account.signature = "Send dps30 to start, dpsstop to end early";
        account.adventureRank = 60;
        return account;
    }

    public static class Files {
        public String indexFile = "./index.html";
    }

    /* Objects. */

    @NoArgsConstructor
    public static class Region {
        public String Name = "os_usa";
        public String Title = "Grasscutter";
        public String Ip = "127.0.0.1";
        public int Port = 22102;

        public Region(String name, String title, String address, int port) {
            this.Name = name;
            this.Title = title;
            this.Ip = address;
            this.Port = port;
        }
    }
}
