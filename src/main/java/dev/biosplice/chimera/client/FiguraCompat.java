package dev.biosplice.chimera.client;

import dev.biosplice.chimera.BioSpliceChimeraMod;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.entity.player.Player;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.UUID;

/**
 * Optional coexistence with Figura / NoFigura (both use the mod id {@code figura}), through reflection only: a Head graft
 * isn't drawn while the player's avatar hides the vanilla head. Purely visual; effects and abilities don't ask this.
 * Checked against NoFigura 0.1.6.14+26.3.
 */
public final class FiguraCompat {
    /** Everything looked up once. {@code null} without Figura or after a failure, which switches the check off for good. */
    private static Handles handles = FabricLoader.getInstance().isModLoaded("figura") ? lookUp() : null;

    private FiguraCompat() {
    }

    /** {@code true} if the player has a working Figura avatar that currently hides the vanilla head. */
    public static boolean isHeadHiddenByFigura(Player player) {
        Handles h = handles;
        if (h == null || player == null) {
            return false;
        }
        try {
            return h.hidesHead(player.getUUID());
        } catch (Throwable t) {
            handles = null;
            warn(t);
            return false;
        }
    }

    private static Handles lookUp() {
        try {
            return Handles.create();
        } catch (Throwable t) {
            warn(t);
            return null;
        }
    }

    private static void warn(Throwable t) {
        BioSpliceChimeraMod.LOGGER.warn("This version of Figura isn't supported; Head grafts stay visible under avatars", t);
    }

    private record Handles(Method getLoadedAvatar, Field loaded, Field scriptError, Field permissions, Method getPermission,
                           Object vanillaModelEdit, Field luaRuntime, Field vanillaModel, Field head, Method checkVisible) {
        static Handles create() throws ReflectiveOperationException {
            Class<?> avatar = Class.forName("org.figuramc.figura.avatar.Avatar");
            Class<?> permission = Class.forName("org.figuramc.figura.permissions.Permissions");
            String vanillaModels = "org.figuramc.figura.lua.api.vanilla_model.";
            return new Handles(
                    Class.forName("org.figuramc.figura.avatar.AvatarManager").getMethod("getLoadedAvatar", UUID.class),
                    avatar.getField("loaded"),
                    avatar.getField("scriptError"),
                    avatar.getField("permissions"),
                    Class.forName("org.figuramc.figura.permissions.PermissionPack").getMethod("get", permission),
                    permission.getField("VANILLA_MODEL_EDIT").get(null),
                    avatar.getField("luaRuntime"),
                    Class.forName("org.figuramc.figura.lua.FiguraLuaRuntime").getField("vanilla_model"),
                    Class.forName(vanillaModels + "VanillaModelAPI").getField("HEAD"),
                    Class.forName(vanillaModels + "VanillaPart").getMethod("checkVisible"));
        }

        boolean hidesHead(UUID player) throws ReflectiveOperationException {
            // null in panic mode, without a level and for players without an avatar
            Object avatar = getLoadedAvatar.invoke(null, player);
            if (avatar == null || !loaded.getBoolean(avatar) || scriptError.getBoolean(avatar)) {
                return false;
            }
            // Without the permission Figura ignores what the script does to the vanilla model
            Object pack = permissions.get(avatar);
            if (pack == null || (int) getPermission.invoke(pack, vanillaModelEdit) != 1) {
                return false;
            }
            Object runtime = luaRuntime.get(avatar);
            Object model = runtime == null ? null : vanillaModel.get(runtime);
            Object headPart = model == null ? null : head.get(model);
            return headPart != null && !(boolean) checkVisible.invoke(headPart);
        }
    }
}
