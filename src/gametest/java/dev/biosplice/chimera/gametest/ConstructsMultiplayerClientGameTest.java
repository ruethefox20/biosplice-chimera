package dev.biosplice.chimera.gametest;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.graft.HitEffects;
import dev.biosplice.chimera.graft.MobTraits;
import dev.biosplice.chimera.graft.Stat;
import dev.biosplice.chimera.graft.Trait;
import dev.biosplice.chimera.network.UseAbilityPayload;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.ChimeraState;
import dev.biosplice.chimera.state.GraftEntry;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.level.block.Blocks;

/** Batch 8: constructs and cubes. */
public final class ConstructsMultiplayerClientGameTest extends MultiplayerGameTest {
    @Override
    protected void runChecks(ServerPlayer other) {
        hits();
        explosions();
        snowballs();
        snowTrail();
        heat();
        lightning();
        oxidation();
        bounce();
        grip();
    }

    private void hits() {
        clear();
        facePosition(0.5, 0.5, 0f);
        server.runOnServer(srv -> {
            ServerPlayer p = player(srv);
            for (int arms = 1; arms <= 2; arms++) {
                setGrafts(p, Genome.MAGMA_CUBE, arms == 1 ? new BodySlot[]{BodySlot.LEFT_ARM} : new BodySlot[]{BodySlot.LEFT_ARM, BodySlot.RIGHT_ARM});
                Mob cow = create(srv, EntityTypes.COW, arms * 2.5, 2.5, true);
                p.attack(cow);
                check(cow.getRemainingFireTicks() == arms * HitEffects.IGNITE_TICKS, arms + " Magma Cube Arms set a cow on fire for "
                        + cow.getRemainingFireTicks() + " ticks");
            }
            setGrafts(p, Genome.IRON_GOLEM, BodySlot.LEFT_ARM);
            Mob cow = create(srv, EntityTypes.COW, 7.5, 2.5, false);
            p.attack(cow);
            check(cow.getDeltaMovement().y > 0.4, "Iron Golem Arm throws a cow up");
        });
    }

    private void explosions() {
        clear();
        server.runOnServer(srv -> {
            ServerPlayer p = player(srv);
            check(Math.abs(lost(p, p.damageSources().explosion(null, null), 10f) - 10f) < 0.01f, "an explosion does its normal damage");
            setGrafts(p, Genome.SULFUR_CUBE, BodySlot.TORSO);
            check(Math.abs(lost(p, p.damageSources().explosion(null, null), 10f) - 13f) < 0.01f, "Sulfur Cube Torso: 30% more");
            p.setHealth(p.getMaxHealth());
        });
        graft(Genome.SULFUR_CUBE, BodySlot.HEAD);
        context.waitTicks(20);
        check(Math.abs(server.computeOnServer(srv -> player(srv).getAttributeValue(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE)) - 0.5) < 0.001,
                "Sulfur Cube Head: half the knockback from explosions");
    }

    private void snowballs() {
        clear();
        server.runOnServer(srv -> player(srv).teleportTo(srv.overworld(), 0.5, floor, 0.5, java.util.Set.of(), 0f, -45f, true));
        context.waitTicks(3);
        graft(Genome.SNOW_GOLEM, BodySlot.RIGHT_ARM);
        for (int i = 0; i < 3; i++) {
            context.runOnClient(mc -> ClientPlayNetworking.send(new UseAbilityPayload(Trait.SNOWBALLS)));
        }
        context.waitTicks(4);
        check(snowballsInAir() == 1, "Snow Golem Arm throws one snowball per request the cooldown allows");
        context.waitTicks(10);
        pressAbility();
        context.waitTicks(3);
        check(snowballsInAir() == 2, "and the next half a second later");
    }

    private int snowballsInAir() {
        return server.computeOnServer(srv -> player(srv).level().getEntitiesOfClass(Snowball.class,
                player(srv).getBoundingBox().inflate(60)).size());
    }

    private void snowTrail() {
        clear();
        facePosition(0.5, 0.5, 0f);
        server.runCommand("gamerule mob_griefing false");
        graft(Genome.SNOW_GOLEM, BodySlot.TORSO);
        walk();
        check(snow() == 0, "Snow Golem Torso: no trail where mobs may not change blocks");
        server.runCommand("gamerule mob_griefing true");
        facePosition(0.5, 0.5, 0f);
        walk();
        context.takeScreenshot("multiplayer_snow_trail");
        check(snow() >= 3, "a trail of snow otherwise (" + snow() + " blocks)");
        check(health() == maxHealth(), "a temperate biome doesn't hurt");
        server.runOnServer(srv -> player(srv).setAttached(ChimeraRegistries.CHIMERA_STATE, ChimeraState.EMPTY));
        server.runCommand("fill -3 " + floor + " -3 3 " + floor + " 20 minecraft:air");
    }

    private void walk() {
        context.getInput().holdKeyFor(options -> options.keyUp, 25);
        context.waitTicks(3);
    }

    private int snow() {
        return server.computeOnServer(srv -> (int) BlockPos.betweenClosedStream(-3, floor, -3, 3, floor, 20)
                .filter(pos -> srv.overworld().getBlockState(pos).is(Blocks.SNOW)).count());
    }

    private void heat() {
        clear();
        facePosition(0.5, 0.5, 0f);
        server.runCommand("fillbiome -4 " + (floor - 4) + " -4 4 " + (floor + 4) + " 4 minecraft:desert");
        context.waitTicks(50);
        check(health() == maxHealth(), "a desert doesn't hurt an ordinary player");
        graft(Genome.SNOW_GOLEM, BodySlot.HEAD);
        context.waitTicks(MobTraits.HEAT_INTERVAL_TICKS * 2 + 5);
        float hurt = maxHealth() - health();
        check(hurt >= 2f && hurt <= 3f, "Snow Golem Head: it does now (" + hurt + ")");
        server.runCommand("effect give @a minecraft:fire_resistance 30");
        context.waitTicks(3);
        float before = health();
        context.waitTicks(MobTraits.HEAT_INTERVAL_TICKS + 5);
        check(health() == before, "Fire Resistance prevents it");
        server.runCommand("fillbiome -4 " + (floor - 4) + " -4 4 " + (floor + 4) + " 4 minecraft:plains");
    }

    private void lightning() {
        clear();
        facePosition(0.5, 0.5, 0f);
        server.runOnServer(srv -> {
            ServerPlayer p = player(srv);
            BlockPos strike = new BlockPos(20, floor, 20);
            check(MobTraits.lightningTarget(p.level(), strike) == null, "lightning ignores an ordinary player");
            setGrafts(p, Genome.COPPER_GOLEM, BodySlot.HEAD);
            check(p.blockPosition().equals(MobTraits.lightningTarget(p.level(), strike)), "Copper Golem Head: lightning nearby comes to the player");
            check(MobTraits.lightningTarget(p.level(), new BlockPos(60, floor, 0)) == null, "but not from 60 blocks away");
        });
        server.runCommand("setblock 0 " + (floor + 5) + " 0 minecraft:stone");
        context.waitTicks(20); // sky light is updated on another thread
        check(server.computeOnServer(srv -> MobTraits.lightningTarget(srv.overworld(), new BlockPos(20, floor, 20)) == null), "nor under a roof");
        server.runCommand("setblock 0 " + (floor + 5) + " 0 minecraft:air");
    }

    private void oxidation() {
        clear();
        double normal = speed();
        for (int day = 0; day <= 4; day++) {
            int age = day;
            server.runOnServer(srv -> {
                ServerPlayer p = player(srv);
                long graftedAt = p.level().getGameTime() - age * Stat.OXIDATION_TICKS / 3;
                p.setAttached(ChimeraRegistries.CHIMERA_STATE, ChimeraState.EMPTY.withGraft(BodySlot.TORSO,
                        new GraftEntry(Genome.COPPER_GOLEM, graftedAt, GraftEntry.MAX_POTENCY)));
            });
            context.waitTicks(20);
            double loss = 1 - speed() / normal;
            check(Math.abs(loss - 0.03 * Math.min(3, day)) < 0.001, String.format("Copper Golem Torso after %d days: %.0f%% slower", day, loss * 100));
        }
    }

    private double speed() {
        return server.computeOnServer(srv -> player(srv).getAttributeValue(Attributes.MOVEMENT_SPEED));
    }

    private void bounce() {
        clear();
        double plain = heightAfterLanding();
        graft(Genome.SULFUR_CUBE, BodySlot.TORSO);
        context.waitTicks(20);
        double bounced = heightAfterLanding();
        check(plain < 0.05 && bounced > 0.5, String.format("Sulfur Cube Torso bounces %.1f blocks high after a fall from 3 (normally %.1f)", bounced, plain));
        server.runOnServer(srv -> player(srv).setHealth(player(srv).getMaxHealth()));
    }

    private double heightAfterLanding() {
        server.runOnServer(srv -> player(srv).teleportTo(srv.overworld(), 0.5, floor + 3, 0.5, java.util.Set.of(), 0f, 0f, true));
        boolean landed = false;
        double top = 0;
        for (int i = 0; i < 40; i++) {
            context.waitTick();
            double y = context.computeOnClient(mc -> mc.player.getY()) - floor;
            landed |= y < 0.3;
            top = landed ? Math.max(top, y < 0.3 && top == 0 ? 0 : y) : 0;
        }
        return top;
    }

    private void grip() {
        clear();
        facePosition(0.5, 0.5, 0f);
        double plain = slide();
        graft(Genome.SULFUR_CUBE, BodySlot.LEFT_LEG, BodySlot.RIGHT_LEG);
        context.waitTicks(20);
        facePosition(0.5, 0.5, 0f);
        double slippery = slide();
        check(slippery > plain * 1.3, String.format("two Sulfur Cube Legs slide on after a run (%.2f blocks, normally %.2f)", slippery, plain));
    }

    private double slide() {
        context.getInput().holdKeyFor(options -> options.keyUp, 20);
        double z = context.computeOnClient(mc -> mc.player.getZ());
        context.waitTicks(20);
        return context.computeOnClient(mc -> mc.player.getZ()) - z;
    }
}
