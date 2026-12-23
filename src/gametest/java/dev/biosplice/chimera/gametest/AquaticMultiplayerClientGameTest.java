package dev.biosplice.chimera.gametest;

import dev.biosplice.chimera.client.ClientAbilities;
import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.graft.Surroundings;
import dev.biosplice.chimera.graft.Trait;
import dev.biosplice.chimera.state.BodySlot;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;

/** Batch 5: aquatic genomes. */
public final class AquaticMultiplayerClientGameTest extends MultiplayerGameTest {
    @Override
    protected void runChecks(ServerPlayer other) {
        size();
        dash();
        coral();
        dryingOut();
    }

    private void size() {
        clear();
        facePosition(0.5, 0.5, 0f);
        double normal = server.computeOnServer(srv -> (double) player(srv).getBbHeight());
        graft(Genome.TADPOLE, BodySlot.TORSO);
        context.waitTicks(20);
        double small = server.computeOnServer(srv -> (double) player(srv).getBbHeight());
        double client = context.computeOnClient(mc -> (double) mc.player.getBbHeight());
        check(Math.abs(small / normal - 0.8) < 0.01, String.format("Tadpole Torso: a fifth smaller (%.2f to %.2f blocks)", normal, small));
        check(Math.abs(client - small) < 0.01, "the client agrees");
        context.takeScreenshot("multiplayer_tadpole_size");
        clear();
        context.waitTicks(20);
        check(server.computeOnServer(srv -> (double) player(srv).getBbHeight()) == normal, "normal size again without the graft");
    }

    /** A pool dug into the floor, so that the water stays where it is. */
    private void pool(int from, int to) {
        server.runCommand("fill " + (from - 1) + " " + (floor - 5) + " " + (from - 1) + " " + (to + 1) + " " + (floor - 1) + " " + (to + 1) + " minecraft:stone");
        server.runCommand("fill " + from + " " + (floor - 4) + " " + from + " " + to + " " + (floor - 1) + " " + to + " minecraft:water");
        context.waitTicks(5);
    }

    private void inPool(double x, double z) {
        server.runOnServer(srv -> {
            ServerPlayer p = player(srv);
            p.teleportTo(srv.overworld(), x, floor - 3, z, java.util.Set.of(), 0f, 0f, true);
            p.setDeltaMovement(Vec3.ZERO);
        });
        context.waitTicks(5);
    }

    private void dash() {
        clear();
        facePosition(0.5, 0.5, 0f);
        graft(Genome.NAUTILUS, BodySlot.TORSO);
        pressAbility();
        context.waitTicks(10);
        check(server.computeOnServer(srv -> Math.abs(player(srv).getZ() - 0.5) < 0.1), "Nautilus Torso: no dash on land");
        check(context.computeOnClient(mc -> ClientAbilities.ticksRemaining(mc, Trait.UNDERWATER_DASH)) == 0, "and no cooldown for it");
        pool(40, 56);
        inPool(48.5, 41.5);
        double z = server.computeOnServer(srv -> player(srv).getZ());
        pressAbility();
        context.waitTicks(4);
        context.takeScreenshot("multiplayer_nautilus_dash");
        context.waitTicks(16);
        double dashed = server.computeOnServer(srv -> player(srv).getZ()) - z;
        check(dashed > 3.0, String.format("underwater it dashes ahead (%.1f blocks)", dashed));
        check(context.computeOnClient(mc -> ClientAbilities.ticksRemaining(mc, Trait.UNDERWATER_DASH)) > 0, "with a cooldown");
    }

    private void coral() {
        clear();
        graft(Genome.TROPICAL_FISH, BodySlot.TORSO);
        inPool(48.5, 48.5);
        context.waitTicks(30);
        check(!hasGrace(), "Tropical Fish Torso: nothing in open water");
        server.runCommand("setblock 51 " + (floor - 4) + " 48 minecraft:brain_coral_block");
        context.waitTicks(30);
        check(hasGrace(), "Dolphin's Grace near coral");
        facePosition(0.5, 0.5, 0f);
        context.waitTicks(60);
        check(!hasGrace(), "and it ends soon after leaving");
    }

    private boolean hasGrace() {
        return server.computeOnServer(srv -> player(srv).hasEffect(MobEffects.DOLPHINS_GRACE));
    }

    private void dryingOut() {
        clear();
        facePosition(0.5, 0.5, 0f);
        graft(Genome.COD, BodySlot.HEAD);
        context.waitTicks(Surroundings.DRY_OUT_TICKS - 60);
        check(!isSlow(), "Cod Head: fine for most of a minute on land");
        context.waitTicks(100);
        check(isSlow(), "then it dries out");
        inPool(48.5, 45.5);
        context.waitTicks(70);
        check(!isSlow(), "water helps");
        facePosition(0.5, 0.5, 0f);
        context.waitTicks(100);
        check(!isSlow(), "and the minute starts over");
        check(server.computeOnServer(srv -> player(srv).getAirSupply() == player(srv).getMaxAirSupply()), "with air to spare");
    }

    private boolean isSlow() {
        return server.computeOnServer(srv -> player(srv).hasEffect(MobEffects.SLOWNESS));
    }
}
