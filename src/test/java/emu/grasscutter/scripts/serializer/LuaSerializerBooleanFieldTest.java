package emu.grasscutter.scripts.serializer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import emu.grasscutter.scripts.data.SceneGadget;
import emu.grasscutter.scripts.data.SceneGroup;
import org.junit.jupiter.api.Test;
import org.luaj.vm2.LuaTable;
import org.luaj.vm2.LuaValue;

class LuaSerializerBooleanFieldTest {
    @Test
    void parsesIsPrefixedBooleanAndRegularBooleanFields() {
        var lua = new LuaTable();
        lua.set("is_blossom_chest", LuaValue.TRUE);
        lua.set("is_use_point_array", LuaValue.TRUE);
        lua.set("start_route", LuaValue.FALSE);

        var gadget = new LuaSerializer().toObject(SceneGadget.class, lua);
        assertTrue(gadget.is_blossom_chest);
        assertTrue(gadget.is_use_point_array);
        assertFalse(gadget.start_route);
    }

    /** Without it, no quest group ever took the place of the group it replaces. */
    @Test
    void parsesIsPrefixedObjectField() {
        var replaceable = new LuaTable();
        replaceable.set("value", LuaValue.TRUE);
        replaceable.set("version", LuaValue.valueOf(3));
        replaceable.set("new_bin_only", LuaValue.TRUE);
        var lua = new LuaTable();
        lua.set("id", LuaValue.valueOf(133002059));
        lua.set("is_replaceable", replaceable);

        var group = new LuaSerializer().toObject(SceneGroup.class, lua);
        assertNotNull(group.is_replaceable);
        assertTrue(group.is_replaceable.value);
        assertTrue(group.is_replaceable.new_bin_only);
        assertEquals(3, group.is_replaceable.version);
    }
}
