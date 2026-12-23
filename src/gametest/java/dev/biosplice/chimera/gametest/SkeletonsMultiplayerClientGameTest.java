package dev.biosplice.chimera.gametest;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.graft.ChimeraEffectHandler;
import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.graft.HitEffects;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.ChimeraState;
import dev.tocraft.walkers.api.PlayerShape;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Batch 3: skeletons and undead mounts. */
public final class SkeletonsMultiplayerClientGameTest extends MultiplayerGameTest {
    @Override
    protected void runChecks(ServerPlayer other) {
        projectiles();
        hitEffects(other);
        immunities();
        sporeBurst();
        water();
        speedOnSnowAndSand();
        piglins();
        saddles();
    }

    private static DamageSource arrowFrom(LivingEntity shooter) {
        return shooter.damageSources().arrow(new Arrow(shooter.level(), shooter, new ItemStack(Items.ARROW), null), shooter);
    }

    private void projectiles() {
        clear();
        facePosition(0.5, 0.5, 0f);
        server.runOnServer(srv -> {
            ServerPlayer p = player(srv);
            Mob skeleton = create(srv, EntityTypes.SKELETON, 0.5, 8.5, true);
            check(lost(p, arrowFrom(skeleton), 10f) == 10f, "an arrow does its normal damage to an ordinary player");
            setGrafts(p, Genome.SKELETON, BodySlot.TORSO);
            check(Math.abs(lost(p, arrowFrom(skeleton), 10f) - 8f) < 0.01f, "Skeleton Torso: a fifth less projectile damage");
            check(lost(p, p.damageSources().mobAttack(skeleton), 10f) == 10f, "but melee damage stays the same");

            Mob golem = create(srv, EntityTypes.IRON_GOLEM, 4.5, 8.5, true);
            setGrafts(p, Genome.SKELETON, BodySlot.LEFT_ARM, BodySlot.RIGHT_ARM);
            check(Math.abs(lost(golem, arrowFrom(p), 10f) - 13f) < 0.01f, "two Skeleton Arms: 30% more arrow damage");
            check(lost(golem, p.damageSources().playerAttack(p), 10f) == 10f, "but not more melee damage");
            setGrafts(p, Genome.SKELETON, BodySlot.LEFT_ARM);
            check(Math.abs(lost(golem, arrowFrom(p), 10f) - 11.5f) < 0.01f, "one arm: 15%");
            check(lost(golem, arrowFrom(skeleton), 10f) == 10f, "arrows of others are not affected");
            p.setHealth(p.getMaxHealth());
        });
    }

    private void hitEffects(ServerPlayer other) {
        clear();
        facePosition(0.5, 0.5, 0f);
        server.runOnServer(srv -> {
            checkHit(srv, Genome.STRAY, HitEffects.SLOWNESS, 2.5);
            checkHit(srv, Genome.BOGGED, HitEffects.POISON, 4.5);
            checkHit(srv, Genome.PARCHED, HitEffects.WEAKNESS, 6.5);
            checkHit(srv, Genome.WITHER_SKELETON, HitEffects.WITHER, 8.5);

            ServerPlayer p = player(srv);
            Mob immune = create(srv, EntityTypes.WITHER_SKELETON, 10.5, 2.5, true);
            p.attack(immune);
            check(isHurt(immune) && !immune.hasEffect(MobEffects.WITHER), "Wither Skeletons stay immune to wither");
            other.snapTo(12.5, floor, 2.5);
            srv.getCommands().performPrefixedCommand(srv.createCommandSourceStack(), "gamerule pvp false");
            p.attack(other);
            check(!other.hasEffect(MobEffects.WITHER), "PvP off: no wither on other players");
            srv.getCommands().performPrefixedCommand(srv.createCommandSourceStack(), "gamerule pvp true");
            p.attack(other);
            check(other.hasEffect(MobEffects.WITHER), "PvP on: wither works on other players");
            other.removeAllEffects();
            other.snapTo(30.5, floor, 30.5);

            LivingEntity bat = (LivingEntity) EntityTypes.BAT.create(p.level(), EntitySpawnReason.COMMAND);
            PlayerShape.updateShapes(p, bat);
            Mob spared = create(srv, EntityTypes.COW, 14.5, 2.5, true);
            p.attack(spared);
            check(isHurt(spared) && !spared.hasEffect(MobEffects.WITHER), "no wither while morphed");
            PlayerShape.updateShapes(p, null);
        });
    }

    private void checkHit(net.minecraft.server.MinecraftServer srv, Genome genome, HitEffects.Hit hit, double x) {
        ServerPlayer p = player(srv);
        for (int arms = 1; arms <= 2; arms++) {
            Mob cow = create(srv, EntityTypes.COW, x, 2.5 * arms, true);
            setGrafts(p, genome, arms == 1 ? new BodySlot[]{BodySlot.LEFT_ARM} : new BodySlot[]{BodySlot.LEFT_ARM, BodySlot.RIGHT_ARM});
            p.attack(cow);
            check(isHurt(cow) && ticksLeft(cow, hit.effect()) == arms * hit.ticks(),
                    genome + " arms (" + arms + "): bare-handed hit gives " + hit.trait() + " for " + ticksLeft(cow, hit.effect()) + " ticks");
        }
    }

    private static int ticksLeft(LivingEntity entity, Holder<MobEffect> effect) {
        MobEffectInstance instance = entity.getEffect(effect);
        return instance == null ? 0 : instance.getDuration();
    }

    private void immunities() {
        checkImmunity(Genome.BOGGED, MobEffects.POISON, MobEffects.WITHER);
        checkImmunity(Genome.WITHER_SKELETON, MobEffects.WITHER, MobEffects.POISON);
    }

    private void checkImmunity(Genome genome, Holder<MobEffect> immuneTo, Holder<MobEffect> notImmuneTo) {
        clear();
        server.runOnServer(srv -> check(player(srv).addEffect(new MobEffectInstance(immuneTo, 600)), "an ordinary player can get "
                + immuneTo.getRegisteredName()));
        graft(genome, BodySlot.HEAD);
        server.runOnServer(srv -> {
            ServerPlayer p = player(srv);
            check(!p.hasEffect(immuneTo), genome + " Head ends " + immuneTo.getRegisteredName());
            check(!p.addEffect(new MobEffectInstance(immuneTo, 600)) && !p.hasEffect(immuneTo), "and prevents it");
            check(p.addEffect(new MobEffectInstance(notImmuneTo, 600)), "but not " + notImmuneTo.getRegisteredName());
        });
        context.waitTicks(3);
        check(context.computeOnClient(mc -> !mc.player.hasEffect(immuneTo) && mc.player.hasEffect(notImmuneTo)), "the client agrees");
    }

    private void sporeBurst() {
        clear();
        facePosition(0.5, 0.5, 0f);
        graft(Genome.BOGGED, BodySlot.TORSO);
        server.runOnServer(srv -> {
            ServerPlayer p = player(srv);
            Mob pillager = create(srv, EntityTypes.PILLAGER, 0.5, 2.5, true);
            Mob second = create(srv, EntityTypes.PILLAGER, 2.5, 2.5, true);
            vulnerable(p);
            p.hurtServer(p.level(), p.damageSources().mobAttack(pillager), 2f);
            check(pillager.hasEffect(MobEffects.POISON), "Bogged Torso: spores poison the attacker");
            vulnerable(p);
            p.hurtServer(p.level(), p.damageSources().mobAttack(second), 2f);
            check(!second.hasEffect(MobEffects.POISON), "spores have a cooldown");
        });
    }

    private void water() {
        clear();
        facePosition(0.5, 0.5, 0f);
        server.runCommand("setblock 0 " + floor + " 0 minecraft:water");
        context.waitTicks(50);
        check(health() == maxHealth(), "water doesn't hurt an ordinary player");
        graft(Genome.PARCHED, BodySlot.TORSO);
        context.waitTicks(50);
        float hurt = maxHealth() - health();
        check(hurt >= 2f && hurt <= 3f, "Parched Torso: water hurts about once a second (" + hurt + " in 2.5 s)");
        server.runCommand("setblock 0 " + floor + " 0 minecraft:air");
        context.waitTicks(60); // until the water has run off
        float dry = health();
        context.waitTicks(40);
        check(health() == dry, "and stops when dry");
    }

    private void speedOnSnowAndSand() {
        clear();
        facePosition(0.5, 0.5, 0f);
        checkGroundSpeed(Genome.STRAY, "snow_block", 0.04, 0.08);
        checkGroundSpeed(Genome.PARCHED, "sand", 0.0, 0.04);
        server.runCommand("setblock 0 " + (floor - 1) + " 0 minecraft:grass_block");
    }

    private void checkGroundSpeed(Genome genome, String block, double elsewhere, double on) {
        graft(genome, BodySlot.LEFT_LEG);
        server.runCommand("setblock 0 " + (floor - 1) + " 0 minecraft:grass_block");
        context.waitTicks(20);
        double grass = speedBonus();
        server.runCommand("setblock 0 " + (floor - 1) + " 0 minecraft:" + block);
        context.waitTicks(20);
        double ground = speedBonus();
        check(Math.abs(grass - elsewhere) < 1e-6 && Math.abs(ground - on) < 1e-6,
                String.format("%s Leg: %+.0f%% speed on grass, %+.0f%% on %s", genome, grass * 100, ground * 100, block));
    }

    private double speedBonus() {
        return server.computeOnServer(srv -> player(srv).getAttributeValue(Attributes.MOVEMENT_SPEED)
                / player(srv).getAttributeBaseValue(Attributes.MOVEMENT_SPEED) - 1.0);
    }

    private void piglins() {
        clear();
        facePosition(0.5, 0.5, 0f);
        server.runCommand("item replace entity @a armor.head with minecraft:golden_helmet");
        Piglin piglin = (Piglin) spawn(EntityTypes.PIGLIN, 0.5, 8.5, false);
        server.runOnServer(srv -> piglin.setImmuneToZombification(true));
        rooted(piglin);
        context.waitTicks(60);
        check(server.computeOnServer(srv -> piglin.getTarget() == null), "a Piglin leaves a player with gold armor alone");
        graft(Genome.WITHER_SKELETON, BodySlot.HEAD);
        context.waitTicks(60);
        check(targets(piglin, null), "Wither Skeleton Head: it attacks despite the gold armor");
    }

    private void saddles() {
        clear();
        for (Genome genome : new Genome[]{Genome.SKELETON_HORSE, Genome.ZOMBIE_HORSE, Genome.CAMEL_HUSK}) {
            graft(genome, BodySlot.TORSO);
            server.runOnServer(srv -> {
                ServerPlayer p = player(srv);
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SADDLE));
                ChimeraEffectHandler.handleSaddleEquip(p, p.getMainHandItem());
                check(ChimeraRegistries.getState(p).equipped().isPresent(), genome + " Torso accepts a Saddle");
                p.setAttached(ChimeraRegistries.CHIMERA_STATE, ChimeraState.EMPTY);
            });
        }
    }
}
