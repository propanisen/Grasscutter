package emu.grasscutter.game.ability.actions;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

final class ActionCreateGadgetTest {
    @ParameterizedTest
    @CsvSource({
        "Avatar_Sayu_ElementalBurst, 41053003",
        "Avatar_Layla_ElementalBurst, 41074011",
        "Avatar_Olorun_ElementalBurst, 41105011",
        "Avatar_Yaoyao_ElementalBurst, 41077009",
        "Avatar_Linette_ElementalBurst_Strike, 41083001",
        "Avatar_Nahida_ExtraAttack_Damage, 41073001",
        "Ability_Fischl_Skill_S_CrowSummon, 41031008",
        "Avatar_MarionetteNew_P1, 41133006",
        "Avatar_SkirkNew_ElementalBurst, 42114003",
        "Avatar_Nefer_PermanentSkill_1_Mushroom_State, 70950229",
        "Weapon_Pole_Arakalari, 40020010",
        "Weapon_Bow_AttractField, 40020002",
    })
    void characterSkillsAreLeftToTheClient(String ability, int gadgetId) {
        assertTrue(ActionCreateGadget.isCharacterSkillObject(ability, gadgetId));
    }

    @ParameterizedTest
    @CsvSource({
        "Avatar_Player_GlidingChallenge_AirDash_Upward, 44000003",
        "Avatar_DiveSkill_Octopus_OnGround, 40034001",
        ", 70950005",
    })
    void otherObjectsStayWithTheServer(String ability, int gadgetId) {
        assertFalse(ActionCreateGadget.isCharacterSkillObject(ability, gadgetId));
    }
}
