package emu.grasscutter.game.gacha;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import emu.grasscutter.config.ConfigContainer.BannerRotationOptions;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class GachaRotationTest {
    private static final Gson GSON = new Gson();
    private static final long WEEK = 7L * 24 * 3600;
    private static final long START = Instant.parse("2026-12-02T04:00:00Z").getEpochSecond();

    // Two phases dated years apart: the rotation only takes their order from the dates.
    private final GachaBanner venti = banner("CHARACTER", 1000);
    private final GachaBanner ventiWeapons = banner("WEAPON", 1000);
    private final GachaBanner klee = banner("CHARACTER", 900_000_000);
    private final GachaBanner standard = banner("STANDARD", 0);

    @AfterEach
    void forgetPhases() {
        GachaRotation.load(List.of());
    }

    @Test
    void eachPhaseRunsForItsWeeksInOrderAndStartsOver() {
        GachaRotation.load(List.of(klee, venti, ventiWeapons, standard));
        var options = options(true);
        assertEquals(2, GachaRotation.phaseCount());

        assertTrue(GachaRotation.isActive(venti, options, START - 10));
        assertTrue(GachaRotation.isActive(venti, options, START));
        assertTrue(GachaRotation.isActive(ventiWeapons, options, START + WEEK - 1));
        assertFalse(GachaRotation.isActive(klee, options, START + WEEK - 1));
        assertTrue(GachaRotation.isActive(klee, options, START + WEEK));
        assertFalse(GachaRotation.isActive(venti, options, START + WEEK));
        assertTrue(GachaRotation.isActive(venti, options, START + 2 * WEEK));

        assertArrayEquals(
                new int[] {(int) (START + WEEK), (int) (START + 2 * WEEK - 1)},
                GachaRotation.window(options, START + WEEK + 5));
    }

    @Test
    void withoutLoopTheLastPhaseStaysAndNoLongerEnds() {
        GachaRotation.load(List.of(venti, klee));
        var options = options(false);

        assertTrue(GachaRotation.isActive(klee, options, START + 50 * WEEK));
        assertFalse(GachaRotation.isActive(venti, options, START + 50 * WEEK));
        assertEquals(Integer.MAX_VALUE, GachaRotation.window(options, START + 50 * WEEK)[1]);
    }

    @Test
    void durationCanBeWeeksHoursOrBoth() {
        GachaRotation.load(List.of(venti, ventiWeapons, klee));
        assertDuration("{\"weeks\":2}", 2 * WEEK);
        assertDuration("{\"hours\":84}", 84L * 3600);
        assertDuration("{\"weeks\":0,\"hours\":24}", 24L * 3600);
        assertDuration("{\"weeks\":1,\"hours\":24}", WEEK + 24L * 3600);
    }

    @Test
    void missingAndNonPositiveDurationsKeepTheOneWeekDefault() {
        GachaRotation.load(List.of(venti, ventiWeapons, klee));
        assertDuration("{}", WEEK);
        assertDuration("{\"weeks\":0,\"hours\":0}", WEEK);
        assertDuration("{\"weeks\":-1}", WEEK);
        assertDuration("{\"weeks\":1,\"hours\":-24}", WEEK);
        assertDuration("{\"weeks\":-1,\"hours\":84}", 84L * 3600);
    }

    @Test
    void aLargeDurationDoesNotOverflowAnInt() {
        GachaRotation.load(List.of(venti, klee));
        var options = options(true);
        options.weeks = Integer.MAX_VALUE;
        options.hours = Integer.MAX_VALUE;
        assertTrue(GachaRotation.isActive(venti, options, START + WEEK));
        assertEquals(Integer.MAX_VALUE, GachaRotation.window(options, START)[1]);
    }

    private void assertDuration(String json, long duration) {
        var options = GSON.fromJson(json, BannerRotationOptions.class);
        options.enabled = true;
        options.start = Instant.ofEpochSecond(START).toString();
        assertTrue(GachaRotation.isActive(ventiWeapons, options, START + duration - 1));
        assertFalse(GachaRotation.isActive(klee, options, START + duration - 1));
        assertTrue(GachaRotation.isActive(klee, options, START + duration));
        assertFalse(GachaRotation.isActive(venti, options, START + duration));
        assertArrayEquals(
                new int[] {(int) (START + duration), (int) (START + 2 * duration - 1)},
                GachaRotation.window(options, START + duration));
        assertTrue(GachaRotation.isActive(venti, options, START + 2 * duration));
        options.loop = false;
        assertTrue(GachaRotation.isActive(klee, options, START + 2 * duration));
        assertEquals(Integer.MAX_VALUE, GachaRotation.window(options, START + duration)[1]);
    }

    @Test
    void onlyEventBannersWithADateRotateAndOnlyWhenSwitchedOn() {
        assertTrue(GachaRotation.rotates(venti, options(true)));
        assertTrue(GachaRotation.rotates(ventiWeapons, options(true)));
        assertFalse(GachaRotation.rotates(standard, options(true)));
        assertFalse(GachaRotation.rotates(banner("CHARACTER", 0), options(true)));
        assertFalse(GachaRotation.rotates(venti, options(false, false)));
        assertFalse(GachaRotation.rotates(venti, null));
    }

    @Test
    void anEmptyStartBecomesTheFirstServerDay() {
        var options = new BannerRotationOptions();
        options.enabled = true;
        assertEquals("", options.start);
        long now = Instant.parse("2027-05-10T02:30:00Z").getEpochSecond();
        assertTrue(GachaRotation.fixStart(options, now));
        // Before 04:00 UTC the day has not turned over yet.
        assertEquals("2027-05-09T04:00:00Z", options.start);
        assertFalse(GachaRotation.fixStart(options, now + WEEK));
        assertEquals("2027-05-09T04:00:00Z", options.start);

        GachaRotation.load(List.of(venti, klee));
        assertTrue(GachaRotation.isActive(venti, options, now));
    }

    @Test
    void aSwitchedOffRotationKeepsAnEmptyStart() {
        var options = new BannerRotationOptions();
        assertFalse(GachaRotation.fixStart(options, START));
        assertEquals("", options.start);
    }

    @Test
    void theRotationListStartsWithTheFirstVersionAndKeepsTheStandardBanner() throws Exception {
        assertEquals("Banners", GachaSystem.bannerTable(options(false, true)));
        assertEquals("Banners.rotation.json", GachaSystem.bannerTable(options(true)));
        try (var reader =
                new java.io.InputStreamReader(
                        getClass().getResourceAsStream("/defaults/data/Banners.rotation.json"),
                        java.nio.charset.StandardCharsets.UTF_8)) {
            GachaBanner[] banners = GSON.fromJson(reader, GachaBanner[].class);
            GachaRotation.load(List.of(banners));
            assertTrue(GachaRotation.phaseCount() > 100);
            assertTrue(
                    List.of(banners).stream()
                            .anyMatch(b -> b.getBannerType() == GachaBanner.BannerType.STANDARD));
            var first =
                    List.of(banners).stream()
                            .filter(b -> GachaRotation.isActive(b, options(true), START))
                            .toList();
            assertFalse(first.isEmpty());
        }
    }

    @Test
    void theRotationAlsoOffersTheChronicleBannerBeforeTheStandardBanner() {
        assertTrue(GachaSystem.rotationChronicle(options(false, true)).isEmpty());
        var off = options(true);
        off.chronicle = false;
        assertTrue(GachaSystem.rotationChronicle(off).isEmpty());

        var chronicle = GachaSystem.rotationChronicle(options(true));
        assertEquals(1, chronicle.size());
        var banner = chronicle.getFirst();
        assertEquals(GachaBanner.BannerType.CHRONICLE, banner.getBannerType());
        assertFalse(GachaRotation.rotates(banner, options(true)));
        // Beginner 10000 and the event banners (1990 and up) come first, the standard banner (1000)
        // last.
        assertTrue(banner.getTabSortId() > 1000 && banner.getTabSortId() < 1990);
    }

    @Test
    void theRotationLeavesOutTheWeaponBannersUnlessAsked() {
        var weapon = banner("WEAPON", 1796184000);
        var character = banner("CHARACTER", 1796184000);
        var rotation = options(true);
        assertTrue(GachaSystem.skippedInRotation(weapon, rotation));
        assertFalse(GachaSystem.skippedInRotation(character, rotation));
        rotation.weaponBanners = true;
        assertFalse(GachaSystem.skippedInRotation(weapon, rotation));
        assertFalse(GachaSystem.skippedInRotation(weapon, options(false, true)));
    }

    private static BannerRotationOptions options(boolean loop) {
        return options(true, loop);
    }

    private static BannerRotationOptions options(boolean enabled, boolean loop) {
        var options = new BannerRotationOptions();
        options.enabled = enabled;
        options.loop = loop;
        options.start = "2026-12-02T04:00:00Z";
        return options;
    }

    private static GachaBanner banner(String type, int beginTime) {
        return GSON.fromJson(
                """
                {"bannerType":"%s","beginTime":%d,"endTime":%d}
                """
                        .formatted(type, beginTime, beginTime + 100),
                GachaBanner.class);
    }
}
