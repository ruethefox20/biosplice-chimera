package dev.biosplice.chimera;

import dev.biosplice.chimera.client.FiguraCompat;
import net.fabricmc.loader.api.FabricLoader;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Figura is optional: without it the check answers "no" and touches none of its classes. */
class FiguraCompatTest {
    @Test
    void headIsNotHiddenWithoutFigura() {
        assertFalse(FabricLoader.getInstance().isModLoaded("figura"));
        assertThrows(ClassNotFoundException.class, () -> Class.forName("org.figuramc.figura.avatar.Avatar"));
        assertFalse(FiguraCompat.isHeadHiddenByFigura(null));
    }
}
