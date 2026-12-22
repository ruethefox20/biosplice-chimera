package dev.biosplice.chimera.compat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.UUID;

/**
 * Version-tolerant "is this player in a finished BioSplice morph?" check.
 *
 * <p>BioSplice builds expose this two ways, and we don't control which build is installed:
 * <ul>
 *   <li><b>New</b> (upstream commit 70aa1bd onward): {@code static ActiveMorph activeMorph(UUID)}, where
 *       {@code ActiveMorph} is a sealed interface with a default {@code boolean isMorphed()}.</li>
 *   <li><b>Old</b> (our current horizon-mods and Lunar jars): {@code static Identifier activeMorphId(UUID)},
 *       non-null while morphed.</li>
 * </ul>
 * Both mean the same thing (session phase {@code MORPHED} with a non-human target). The shape is resolved
 * once via reflection; nothing here links against either signature, so no {@code NoSuchMethodError} can occur.
 *
 * <p>Deliberately free of Minecraft types so the resolution logic can be exercised against stub classes.
 */
public final class MorphStateProbe {
    public enum Api { NEW_ACTIVE_MORPH, OLD_ACTIVE_MORPH_ID, NONE }

    private final Api api;
    /** NEW: (UUID)Object -> activeMorph; OLD: (UUID)Object -> activeMorphId. */
    private final MethodHandle lookup;
    /** NEW only: (Object)boolean -> ActiveMorph.isMorphed(). */
    private final MethodHandle isMorphed;

    private MorphStateProbe(Api api, MethodHandle lookup, MethodHandle isMorphed) {
        this.api = api;
        this.lookup = lookup;
        this.isMorphed = isMorphed;
    }

    /** Resolves against {@code managerClass} (BioSplice's {@code MorphManager}), preferring the new API. */
    public static MorphStateProbe resolve(Class<?> managerClass) {
        MethodHandles.Lookup publicLookup = MethodHandles.publicLookup();
        try {
            Method activeMorph = findStatic(managerClass, "activeMorph");
            if (activeMorph != null && activeMorph.getReturnType() != void.class) {
                Method isMorphedMethod = activeMorph.getReturnType().getMethod("isMorphed");
                if (isMorphedMethod.getReturnType() == boolean.class) {
                    return new MorphStateProbe(Api.NEW_ACTIVE_MORPH,
                            publicLookup.unreflect(activeMorph).asType(MethodType.methodType(Object.class, UUID.class)),
                            publicLookup.unreflect(isMorphedMethod).asType(MethodType.methodType(boolean.class, Object.class)));
                }
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // fall through to the old API
        }
        try {
            Method activeMorphId = findStatic(managerClass, "activeMorphId");
            if (activeMorphId != null && !activeMorphId.getReturnType().isPrimitive()) {
                return new MorphStateProbe(Api.OLD_ACTIVE_MORPH_ID,
                        publicLookup.unreflect(activeMorphId).asType(MethodType.methodType(Object.class, UUID.class)),
                        null);
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // fall through to NONE
        }
        return new MorphStateProbe(Api.NONE, null, null);
    }

    private static Method findStatic(Class<?> owner, String name) {
        try {
            Method m = owner.getMethod(name, UUID.class);
            return Modifier.isStatic(m.getModifiers()) ? m : null;
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    public Api api() {
        return api;
    }

    /** {@code true} if the player is in a completed morph; {@code false} if not, or if neither API is available. */
    public boolean isMorphed(UUID playerId) {
        try {
            return switch (api) {
                case NEW_ACTIVE_MORPH -> {
                    Object active = lookup.invokeExact(playerId);
                    yield active != null && (boolean) isMorphed.invokeExact(active);
                }
                case OLD_ACTIVE_MORPH_ID -> {
                    Object id = lookup.invokeExact(playerId);
                    yield id != null;
                }
                case NONE -> false;
            };
        } catch (Throwable t) {
            return false;
        }
    }
}
