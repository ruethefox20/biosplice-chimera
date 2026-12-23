package dev.biosplice.chimera.gametest;

import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.graft.HitEffects;
import dev.biosplice.chimera.graft.MobTraits;
import dev.biosplice.chimera.state.BodySlot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Batch 7: flyers. */
public final class FlyersMultiplayerClientGameTest extends MultiplayerGameTest {
    @Override
    protected void runChecks(ServerPlayer other) {
        sting();
        deflection();
        crops();
        glide();
        sneakFloat();
        windBurst();
        fireball(other);
    }

    private void sting() {
        clear();
        facePosition(0.5, 0.5, 0f);
        graft(Genome.BEE, BodySlot.TAIL);
        server.runOnServer(srv -> {
            ServerPlayer p = player(srv);
            Mob cow = create(srv, EntityTypes.COW, 0.5, 2.5, true);
            vulnerable(p);
            p.attack(cow);
            check(cow.hasEffect(MobEffects.POISON), "Bee Tail: a hit poisons");
            check(p.getHealth() == p.getMaxHealth() - HitEffects.STING_COST, "and costs half a heart");
            Mob second = create(srv, EntityTypes.COW, 2.5, 2.5, true);
            p.setHealth(1f);
            vulnerable(p);
            p.attack(second);
            check(p.isAlive() && p.getHealth() == 1f, "but never the last one");
        });
    }

    private void deflection() {
        clear();
        facePosition(0.5, 0.5, 0f);
        graft(Genome.BREEZE, BodySlot.HEAD);
        server.runOnServer(srv -> {
            ServerPlayer p = player(srv);
            Mob skeleton = create(srv, EntityTypes.SKELETON, 0.5, 8.5, true);
            Arrow theirs = new Arrow(p.level(), skeleton, new ItemStack(Items.ARROW), null);
            Arrow own = new Arrow(p.level(), p, new ItemStack(Items.ARROW), null);
            int deflected = 0;
            int ownDeflected = 0;
            for (int i = 0; i < 1000; i++) {
                deflected += p.deflection(theirs) == ProjectileDeflection.NONE ? 0 : 1;
                ownDeflected += p.deflection(own) == ProjectileDeflection.NONE ? 0 : 1;
            }
            // 5 standard deviations either way
            check(Math.abs(deflected - 1000 * MobTraits.DEFLECT_CHANCE) < 73, "Breeze Head deflects about 30% (" + deflected + " of 1000)");
            check(ownDeflected == 0, "but not the player's own projectiles");
        });
    }

    private void crops() {
        clear();
        server.runCommand("gamerule random_tick_speed 0");
        server.runCommand("fill -4 " + (floor - 1) + " -4 4 " + (floor - 1) + " 4 minecraft:farmland[moisture=7]");
        server.runCommand("fill -4 " + floor + " -4 4 " + floor + " 4 minecraft:wheat");
        facePosition(0.5, 0.5, 0f);
        context.waitTicks(110);
        check(growth() == 0, "crops don't grow by themselves in this test");
        graft(Genome.BEE, BodySlot.HEAD);
        context.waitTicks(310);
        int growth = growth();
        check(growth >= 2 && growth <= 4, "Bee Head: about one stage every 5 seconds (" + growth + " in 15 s)");
        server.runCommand("fill -4 " + floor + " -4 4 " + floor + " 4 minecraft:air");
        server.runCommand("fill -4 " + (floor - 1) + " -4 4 " + (floor - 1) + " 4 minecraft:grass_block");
    }

    private int growth() {
        return server.computeOnServer(srv -> {
            int sum = 0;
            for (BlockPos pos : BlockPos.betweenClosed(-4, floor, -4, 4, floor, 4)) {
                BlockState state = srv.overworld().getBlockState(pos);
                sum += state.is(Blocks.WHEAT) ? state.getValue(CropBlock.AGE) : 0;
            }
            return sum;
        });
    }

    private void inAir(double z) {
        server.runOnServer(srv -> {
            ServerPlayer p = player(srv);
            p.teleportTo(srv.overworld(), 0.5, floor + 40, z, java.util.Set.of(), 0f, 0f, true);
        });
        context.waitTicks(4);
    }

    private void glide() {
        clear();
        inAir(0.5);
        context.getInput().holdKeyFor(options -> options.keyJump, 2);
        context.waitTicks(5);
        check(!server.computeOnServer(srv -> player(srv).isFallFlying()), "an ordinary player can't glide");
        graft(Genome.PHANTOM, BodySlot.TORSO);
        inAir(0.5);
        context.getInput().holdKeyFor(options -> options.keyJump, 2);
        context.waitTicks(20);
        check(server.computeOnServer(srv -> player(srv).isFallFlying()), "Phantom Torso glides");
        context.takeScreenshot("multiplayer_phantom_glide");
        double[] from = server.computeOnServer(srv -> new double[]{player(srv).getY(), player(srv).getZ()});
        context.waitTicks(40);
        double[] to = server.computeOnServer(srv -> new double[]{player(srv).getY(), player(srv).getZ()});
        double sink = (from[0] - to[0]) / 40;
        double speed = (to[1] - from[1]) / 40;
        check(server.computeOnServer(srv -> player(srv).isFallFlying()), "and stays in the air");
        check(sink >= 0.085 && sink < 0.4, String.format("sinking steadily (%.2f blocks a tick)", sink));
        check(speed > 0.1 && speed <= 0.61, String.format("and moving slowly (%.2f blocks a tick)", speed));
        facePosition(0.5, 0.5, 0f);
        context.getInput().holdKey(options -> options.keyUp);
        context.getInput().holdKey(options -> options.keySprint);
        context.waitTicks(10);
        double top = 0;
        context.getInput().holdKey(options -> options.keyJump);
        for (int i = 0; i < 12; i++) {
            context.waitTick();
            top = Math.max(top, server.computeOnServer(srv -> player(srv).getY() - floor));
        }
        context.getInput().releaseKey(options -> options.keyJump);
        context.getInput().releaseKey(options -> options.keySprint);
        context.getInput().releaseKey(options -> options.keyUp);
        check(top < 1.4, String.format("without the Dragon's takeoff (%.2f blocks)", top));
    }

    private void sneakFloat() {
        clear();
        graft(Genome.HAPPY_GHAST, BodySlot.TORSO);
        inAir(0.5);
        check(!server.computeOnServer(srv -> player(srv).hasEffect(MobEffects.SLOW_FALLING)), "Happy Ghast Torso: falls normally");
        double normal = fallenIn20Ticks();
        context.getInput().holdKey(options -> options.keyShift);
        context.waitTicks(8);
        check(server.computeOnServer(srv -> player(srv).hasEffect(MobEffects.SLOW_FALLING)), "floats while sneaking");
        // From rest: like the potion, it doesn't brake a fall that is already fast
        inAir(0.5);
        double floating = fallenIn20Ticks();
        check(floating < normal / 3, String.format("slowly (%.1f blocks in a second, normally %.1f)", floating, normal));
        context.waitTicks(10);
        float before = health(); // may be below the maximum after the Phantom part
        server.runOnServer(srv -> player(srv).teleportTo(srv.overworld(), 0.5, floor + 6, 0.5, java.util.Set.of(), 0f, 0f, true));
        context.waitTicks(60);
        boolean landed = server.computeOnServer(srv -> player(srv).onGround());
        check(landed && health() == before, String.format("and lands unhurt (landed: %s, health %.1f of %.1f)", landed, health(), before));
        context.getInput().releaseKey(options -> options.keyShift);
        context.waitTicks(3);
    }

    private double fallenIn20Ticks() {
        double y = server.computeOnServer(srv -> player(srv).getY());
        context.waitTicks(20);
        return y - server.computeOnServer(srv -> player(srv).getY());
    }

    private void windBurst() {
        clear();
        graft(Genome.BREEZE, BodySlot.TORSO);
        server.runOnServer(srv -> player(srv).teleportTo(srv.overworld(), 0.5, floor, 0.5, java.util.Set.of(), 0f, 90f, true));
        context.waitTicks(5);
        pressAbility();
        double top = 0;
        for (int i = 0; i < 20; i++) {
            context.waitTick();
            top = Math.max(top, server.computeOnServer(srv -> player(srv).getY() - floor));
        }
        check(top > 1.5, String.format("Breeze Torso: a burst at the ground lifts the player (%.1f blocks)", top));
        context.waitTicks(40);
        check(health() == maxHealth(), "without fall damage");
    }

    private void fireball(ServerPlayer other) {
        clear();
        server.runCommand("fill -2 " + floor + " 12 2 " + (floor + 3) + " 12 minecraft:oak_planks");
        server.runOnServer(srv -> player(srv).teleportTo(srv.overworld(), 0.5, floor, 0.5, java.util.Set.of(), 0f, 0f, true));
        context.waitTicks(5);
        graft(Genome.GHAST, BodySlot.HEAD);
        pressAbility();
        context.waitTicks(3);
        context.takeScreenshot("multiplayer_ghast_fireball");
        context.waitTicks(60);
        int planks = server.computeOnServer(srv -> {
            int count = 0;
            for (BlockPos pos : BlockPos.betweenClosed(-2, floor, 12, 2, floor + 3, 12)) {
                count += srv.overworld().getBlockState(pos).is(Blocks.OAK_PLANKS) ? 1 : 0;
            }
            return count;
        });
        check(planks == 20, "Ghast Head: the fireball leaves a wooden wall whole");
        boolean fire = server.computeOnServer(srv -> BlockPos.betweenClosedStream(-3, floor, 9, 3, floor + 4, 13)
                .anyMatch(pos -> srv.overworld().getBlockState(pos).is(Blocks.FIRE)));
        check(!fire, "and lights no fire");
        server.runCommand("fill -2 " + floor + " 12 2 " + (floor + 3) + " 12 minecraft:air");
        Mob golem = spawn(EntityTypes.IRON_GOLEM, 0.5, 8.5, true);
        context.waitTicks(30);
        pressAbility();
        context.waitTicks(40);
        check(server.computeOnServer(srv -> isHurt(golem)), "it hurts what it hits");
        server.runCommand("kill @e[type=!minecraft:player]");
        server.runCommand("gamerule pvp false");
        server.runOnServer(srv -> {
            other.snapTo(0.5, floor, 8.5);
            other.setHealth(other.getMaxHealth());
        });
        context.waitTicks(50);
        pressAbility();
        context.waitTicks(40);
        check(!server.computeOnServer(srv -> isHurt(other)), "PvP off: other players are spared");
        server.runCommand("gamerule pvp true");
        server.runOnServer(srv -> other.snapTo(30.5, floor, 30.5));
    }
}
