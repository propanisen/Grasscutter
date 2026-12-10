package emu.grasscutter.server.http.handlers;

import static emu.grasscutter.config.Configuration.ACCOUNT;

import at.favre.lib.crypto.bcrypt.BCrypt;
import emu.grasscutter.Grasscutter;
import emu.grasscutter.database.DatabaseHelper;
import emu.grasscutter.game.Account;
import emu.grasscutter.game.AccountUsernamePolicy;
import emu.grasscutter.server.http.Router;
import emu.grasscutter.utils.Utils;
import io.javalin.config.RoutesConfig;
import io.javalin.http.Context;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/**
 * A page in the browser to create an account and to change its password, so players do not need the
 * server console. Works the same for PC and Android players: it only needs a browser that can reach
 * the server.
 */
public final class AccountPageHandler implements Router {
    public static final String PATH = "/account";

    /** The page the Android login window opens for "Register now" and "Forgot password". */
    static final String ANDROID_LOGIN_PLATFORM = "/login-platform/mobile.html";

    /**
     * The same for the PC login window. Its browser reaches the server only when GCLauncher routes
     * it here; otherwise it loads HoYoverse's page.
     */
    static final String PC_LOGIN_PLATFORM = "/login-platform/index.html";

    static final int MIN_PASSWORD = 6;

    /** BCrypt reads at most 72 bytes; longer passwords would be cut without telling anyone. */
    static final int MAX_PASSWORD = 64;

    static final int MAX_NAME = 32;

    /** Accounts one address may create per hour, against scripted sign-ups. */
    static final int CREATIONS_PER_HOUR = 3;

    private static final long HOUR_MS = 3_600_000L;
    private static final Map<String, Deque<Long>> creations = new HashMap<>();

    /** Result codes the page turns into text in the player's language. */
    enum Result {
        OK,
        DISABLED,
        BAD_NAME,
        NAME_TAKEN,
        SHORT_PASSWORD,
        LONG_PASSWORD,
        MISMATCH,
        TOO_MANY,
        UNKNOWN_ACCOUNT,
        WRONG_PASSWORD,
        FAILED
    }

    @Override
    public void applyRoutes(RoutesConfig routes) {
        routes.get(PATH, AccountPageHandler::page);
        routes.get(ANDROID_LOGIN_PLATFORM, AccountPageHandler::page);
        routes.get(PC_LOGIN_PLATFORM, AccountPageHandler::page);
        routes.post(PATH + "/register", AccountPageHandler::register);
        routes.post(PATH + "/password", AccountPageHandler::changePassword);
    }

    private static void page(Context ctx) {
        ctx.contentType("text/html; charset=UTF-8");
        ctx.result(AccountPage.HTML);
    }

    private static void register(Context ctx) {
        String address = Utils.address(ctx);
        Result result =
                register(
                        ctx.formParam("username"),
                        ctx.formParam("password"),
                        ctx.formParam("repeat"),
                        address,
                        System.currentTimeMillis());
        Grasscutter.getLogger().info("[Account page] Sign-up from {}: {}", address, result);
        ctx.json(Map.of("result", result.name()));
    }

    private static void changePassword(Context ctx) {
        String address = Utils.address(ctx);
        Result result =
                changePassword(
                        ctx.formParam("username"),
                        ctx.formParam("old"),
                        ctx.formParam("password"),
                        ctx.formParam("repeat"));
        Grasscutter.getLogger().info("[Account page] Password change from {}: {}", address, result);
        ctx.json(Map.of("result", result.name()));
    }

    static Result register(
            String username, String password, String repeat, String address, long now) {
        if (!ACCOUNT.webRegistration) return Result.DISABLED;
        username = username == null ? "" : username.trim();
        if (username.length() > MAX_NAME || !AccountUsernamePolicy.isValid(username)) {
            return Result.BAD_NAME;
        }
        Result check = checkNewPassword(password, repeat);
        if (check != Result.OK) return check;
        if (DatabaseHelper.getAccountByName(username) != null) return Result.NAME_TAKEN;
        if (!allowCreation(address, now)) return Result.TOO_MANY;
        Account account = DatabaseHelper.createAccountWithHashedPassword(username, password, null);
        return account == null ? Result.NAME_TAKEN : Result.OK;
    }

    static Result changePassword(String username, String old, String password, String repeat) {
        username = username == null ? "" : username.trim();
        Result check = checkNewPassword(password, repeat);
        if (check != Result.OK) return check;
        Account account = DatabaseHelper.getAccountByName(username);
        if (account == null) return Result.UNKNOWN_ACCOUNT;
        // An account without a password takes any old password, the same as the login does.
        boolean hasPassword = account.getPassword() != null && !account.getPassword().isEmpty();
        if (hasPassword) {
            try {
                if (old == null || !account.verifyPassword(old)) return Result.WRONG_PASSWORD;
            } catch (IllegalArgumentException tooLong) {
                return Result.WRONG_PASSWORD;
            }
        }
        account.setPassword(BCrypt.withDefaults().hashToString(12, password.toCharArray()));
        account.save();
        return Result.OK;
    }

    static Result checkNewPassword(String password, String repeat) {
        if (password == null || password.length() < MIN_PASSWORD) return Result.SHORT_PASSWORD;
        if (password.length() > MAX_PASSWORD) return Result.LONG_PASSWORD;
        if (!password.equals(repeat)) return Result.MISMATCH;
        return Result.OK;
    }

    /** Counts a creation for this address unless it already made the hourly maximum. */
    static synchronized boolean allowCreation(String address, long now) {
        Deque<Long> times = creations.computeIfAbsent(address, a -> new ArrayDeque<>());
        while (!times.isEmpty() && now - times.peekFirst() >= HOUR_MS) times.pollFirst();
        if (times.size() >= CREATIONS_PER_HOUR) return false;
        times.addLast(now);
        return true;
    }

    static synchronized void resetLimits() {
        creations.clear();
    }
}
