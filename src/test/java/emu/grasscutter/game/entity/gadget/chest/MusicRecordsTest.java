package emu.grasscutter.game.entity.gadget.chest;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class MusicRecordsTest {
    @Test
    void aPlaceWithoutADropGivesTheNextMissingRecord() {
        var records = new TreeSet<>(List.of(141233, 141231, 141232));
        assertEquals(141231, MusicRecords.next(records, id -> false));
        assertEquals(141233, MusicRecords.next(records, Set.of(141231, 141232)::contains));
        assertEquals(0, MusicRecords.next(records, id -> true));
    }

    @Test
    void recordsAreToldApartFromSearchPoints() {
        assertTrue(MusicRecords.isRecord("SceneObj_Area_Common_Property_Ani_Prop_BGM_01"));
        assertTrue(MusicRecords.isRecord("SceneObj_Area_Common_Property_Ani_Prop_BGM_UW_01"));
        assertFalse(
                MusicRecords.isRecord("SceneObj_Area_Common_Property_Ani_Prop_SearchPoint_UW_01"));
        assertFalse(MusicRecords.isRecord(null));
        assertTrue(MusicRecords.isRecordDrop(21920015));
        assertFalse(MusicRecords.isRecordDrop(0));
    }
}
