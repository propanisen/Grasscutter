package emu.grasscutter.game.beyond;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.ServerResourceFixture;
import emu.grasscutter.net.proto.BeyondGachaBriefInfoNotify._BeyondGachaBriefInfoNotify;
import emu.grasscutter.server.packet.send.PacketBeyondGachaBriefInfoNotify;
import java.util.HashSet;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(ServerResourceFixture.class)
final class BeyondGachaCatalogTest {
    @Test
    @Tag("integration") // Needs the resource pack, not the empty startup fixture.
    void everyBannerUsesARealPreviewAndBothCategoriesHaveTheirResourceTicket() throws Exception {
        var info = BeyondGachaCatalog.info(275386, true);
        assertEquals(0, info.getRetcode());
        assertEquals(11, info.getBeyondGachaInfoListCount());
        var schedules = new HashSet<Integer>();
        var tabs = new java.util.TreeMap<Integer, java.util.Set<Integer>>();
        for (var banner : info.getBeyondGachaInfoListList()) {
            assertTrue(schedules.add(banner.getScheduleId()));
            assertEquals(banner.getScheduleId(), banner.getPreviewId());
            assertTrue(banner.getBeginTime() < System.currentTimeMillis() / 1000);
            assertTrue(banner.getEndTime() > System.currentTimeMillis() / 1000);
            if (banner.getScheduleId() == 1) {
                assertEquals(1000, banner.getBeyondGachaType());
                assertEquals(233, banner.getCostItemId());
                assertEquals(12, banner.getUpInfoList(0).getItemIdListCount());
                assertEquals(275386, banner.getWishInfo().getWishItemId());
            } else {
                assertTrue(banner.getScheduleId() >= 101 && banner.getScheduleId() <= 120);
                assertEquals(2000, banner.getBeyondGachaType());
                assertEquals(232, banner.getCostItemId());
            }
            // One tab for each wish, the standard wish at the end.
            tabs.computeIfAbsent(banner.getTabId(), key -> new HashSet<>()).add(banner.getScheduleId());
            assertEquals(banner.getTabId(), banner.getSortId());
        }
        assertEquals(java.util.Set.of(1), tabs.remove(tabs.firstKey()));
        assertEquals(10, tabs.size());
        assertTrue(tabs.values().stream().allMatch(tab -> tab.size() == 1));
        assertEquals(java.util.Set.of(119), tabs.get(tabs.lastKey()));
        var brief = new PacketBeyondGachaBriefInfoNotify();
        assertEquals(emu.grasscutter.net.packet.PacketOpcodes._BeyondGachaBriefInfoNotify, brief.getOpcode());
        var previews = _BeyondGachaBriefInfoNotify.parseFrom(brief.getData());
        // The short list at login is for both figures.
        assertEquals(21, previews.getBriefInfoListCount());
        assertTrue(
                previews.getBriefInfoListList().stream()
                        .map(p -> p.getScheduleId())
                        .toList()
                        .containsAll(schedules));
    }
}
