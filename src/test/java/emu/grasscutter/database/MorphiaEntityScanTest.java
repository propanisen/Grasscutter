package emu.grasscutter.database;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.morphia.annotations.Entity;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Comparator;
import org.junit.jupiter.api.Test;
import org.reflections.Reflections;

/**
 * Morphia instantiates every persisted entity through a no-args constructor (any visibility).
 * Without one, loading a saved document fails with "No suitable constructor found" and the
 * player is refused at login. The hand-written lists in {@link MorphiaEntityConstructorTest}
 * missed several types, so this test checks every {@code @Entity} in the code base.
 */
class MorphiaEntityScanTest {
    @Test
    void everyEntityHasANoArgConstructor() {
        var entities =
                new Reflections("emu.grasscutter")
                        .getTypesAnnotatedWith(Entity.class).stream()
                                // @Entity is @Inherited; only check types that declare it, not
                                // test doubles that merely extend an entity.
                                .filter(type -> type.getDeclaredAnnotation(Entity.class) != null)
                                .filter(type -> !type.isInterface())
                                .filter(type -> !Modifier.isAbstract(type.getModifiers()))
                                .sorted(Comparator.comparing(Class::getName))
                                .toList();
        assertFalse(entities.isEmpty(), "no @Entity classes found; is the scan package right?");

        var missing = new ArrayList<String>();
        for (var type : entities) {
            try {
                type.getDeclaredConstructor();
            } catch (NoSuchMethodException e) {
                missing.add(type.getName());
            }
        }
        assertTrue(
                missing.isEmpty(),
                "@Entity classes without a no-args constructor (Morphia cannot load them): "
                        + missing);
    }
}
