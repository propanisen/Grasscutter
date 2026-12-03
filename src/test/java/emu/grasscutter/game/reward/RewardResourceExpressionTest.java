package emu.grasscutter.game.reward;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RewardResourceExpressionTest {
    @Test
    void templateArgumentsDistinguishLiteralsAndVariables() {
        var literal = RewardResourceExpression.parse("grasscutter.loot.gem<anemo>", true);
        assertFalse(literal.hasVariables());
        literal.requireDeclared(Set.of());
        assertEquals(
                List.of("grasscutter.loot.gem<anemo>"), literal.expand(Map.of("anemo", List.of("geo"))));

        var variable = RewardResourceExpression.parse("grasscutter.loot.gem<$element>", true);
        assertTrue(variable.hasVariables());
        variable.requireDeclared(Set.of("element"));
        assertEquals(
                List.of("grasscutter.loot.gem<anemo>"),
                variable.expand(Map.of("element", List.of("anemo"))));
        assertThrows(
                IllegalArgumentException.class,
                () -> variable.expand(Map.of("element", List.of("anemo", "cryo"))));
    }

    @Test
    void pathReferencesExpandOverListBindings() {
        var variable = RewardResourceExpression.parse("genshin.avatar_ascension.$material", false);
        assertEquals(
                List.of(
                        "genshin.avatar_ascension.hurricane_seed",
                        "genshin.avatar_ascension.marionette_core"),
                variable.expand(Map.of("material", List.of("hurricane_seed", "marionette_core"))));
        assertThrows(
                IllegalArgumentException.class, () -> variable.requireDeclared(Set.of("element")));
        var indexed =
                RewardResourceExpression.parse(
                        "genshin.avatar_ascension.$element[1].sliver", false);
        assertEquals(
                List.of("genshin.avatar_ascension.cryo.sliver"),
                indexed.expand(Map.of("element", List.of("anemo", "cryo"))));
    }

    @Test
    void spreadAndIndexYieldTheSameCanonicalTemplate() {
        var spread =
                RewardResourceExpression.parse("grasscutter.loot.world_gem_two<3, ...$element>", true);
        var indexed =
                RewardResourceExpression.parse(
                        "grasscutter.loot.world_gem_two<3, $element[0], $element[1]>", true);
        var bindings = Map.of("element", List.of("anemo", "cryo"));
        assertEquals(List.of("grasscutter.loot.world_gem_two<3,anemo,cryo>"), spread.expand(bindings));
        assertEquals(spread.expand(bindings), indexed.expand(bindings));
    }

    @Test
    void rejectsParenthesesAndMalformedTemplateSyntax() {
        for (String source :
                List.of(
                        "grasscutter.loot.gem(anemo)",
                        "grasscutter.loot.gem<<element>>",
                        "genshin.avatar_ascension.<element>",
                        "grasscutter.loot.gem<...$element[0]>",
                        "grasscutter.loot.gem<3,>",
                        "grasscutter.loot.gem<$element[-1]>",
                        "grasscutter.loot.gem<$element[2147483648]>")) {
            assertThrows(
                    IllegalArgumentException.class,
                    () -> RewardResourceExpression.parse(source, true),
                    source);
        }
    }
}
