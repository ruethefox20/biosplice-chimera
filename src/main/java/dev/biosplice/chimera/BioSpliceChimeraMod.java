package dev.biosplice.chimera;

import dev.biosplice.chimera.compat.ChimeraGuard;
import dev.biosplice.chimera.graft.ChimeraEffectHandler;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class BioSpliceChimeraMod implements ModInitializer {
    public static final String MOD_ID = "biosplice_chimera";
    public static final Logger LOGGER = LoggerFactory.getLogger("BioSpliceChimera");

    @Override
    public void onInitialize() {
        ChimeraConfig.load();
        ChimeraRegistries.init();
        ChimeraEffectHandler.init();
        ChimeraGuard.init();
        LOGGER.info("BioSplice Chimera prototype initialized (Injection Chimera Vial flow).");
    }
}
