package dev.biosplice.chimera.gametest;

import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.state.BodySlot;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Batch 6: Nether and heavy beasts. */
public final class BeastsMultiplayerClientGameTest extends MultiplayerGameTest {
    @Override
    protected void runChecks(ServerPlayer other) {
        piglinTruce();
        barter();
        launch();
        neutralMobs();
        fears();
        overworldWeakness();
        lava();
        roar(other);
        sniff();
    }

    private Mob piglin(double x, double z, boolean noAi) {
        Mob piglin = spawn(EntityTypes.PIGLIN, x, z, noAi);
        server.runOnServer(srv -> ((AbstractPiglin) piglin).setImmuneToZombification(true));
        return piglin;
    }

    private void piglinTruce() {
        clear();
        facePosition(0.5, 0.5, 0f);
        graft(Genome.PIGLIN, BodySlot.HEAD);
        Mob piglin = piglin(0.5, 7.5, false);
        rooted(piglin);
        context.waitTicks(60);
        check(!targets(piglin, null), "Piglin Head: Piglins leave the player alone without gold armor");
        graft(Genome.PIGLIN, BodySlot.LEFT_LEG);
        context.waitTicks(60);
        check(targets(piglin, null), "without the Head they attack as usual");
    }

    private void barter() {
        clear();
        facePosition(0.5, 0.5, 0f);
        for (boolean brute : new boolean[]{true, false}) {
            server.runCommand("kill @e[type=!minecraft:player]");
            // Gold boots keep it calm either way
            server.runCommand("item replace entity @a armor.feet with minecraft:golden_boots");
            graft(brute ? Genome.PIGLIN_BRUTE : Genome.PIGLIN, BodySlot.HEAD);
            Mob piglin = piglin(0.5, 2.5, false);
            rooted(piglin);
            server.runCommand("item replace entity @a weapon.mainhand with minecraft:gold_ingot 4");
            context.waitTicks(5);
            context.getInput().pressKey(options -> options.keyUse);
            context.waitTicks(5);
            int left = server.computeOnServer(srv -> player(srv).getMainHandItem().getCount());
            check(left == (brute ? 4 : 3), brute ? "Piglin Brute Head: a Piglin refuses the gold" : "others can barter");
            server.runCommand("kill @e[type=!minecraft:player]");
            Mob second = piglin(0.5, 4.5, false);
            rooted(second);
            ItemEntity thrown = server.computeOnServer(srv -> {
                ServerPlayer p = player(srv);
                ItemEntity item = new ItemEntity(p.level(), 0.5, floor + 0.2, 4.5, new ItemStack(Items.GOLD_INGOT));
                item.setThrower(p);
                item.setDeltaMovement(0, 0, 0);
                p.level().addFreshEntity(item);
                return item;
            });
            context.waitTicks(40);
            check(server.computeOnServer(srv -> thrown.isAlive()) == brute, brute ? "and leaves thrown gold where it is" : "also by throwing gold");
        }
    }

    private void launch() {
        clear();
        facePosition(0.5, 0.5, 0f);
        double plain = launchHeight(2.5);
        graft(Genome.HOGLIN, BodySlot.HEAD);
        double launched = launchHeight(4.5);
        check(launched > plain + 0.8, String.format("Hoglin Head: hits throw the target up (%.1f blocks, normally %.1f)", launched, plain));
        server.runOnServer(srv -> {
            Mob golem = create(srv, EntityTypes.IRON_GOLEM, 8.5, 2.5, true);
            player(srv).attack(golem);
            check(isHurt(golem) && golem.getDeltaMovement().y < 0.05, "but not one that can't be knocked back");
        });
    }

    private double launchHeight(double x) {
        Mob cow = spawn(EntityTypes.COW, x, 2.5, false);
        context.waitTicks(5);
        server.runOnServer(srv -> player(srv).attack(cow));
        double top = 0;
        for (int i = 0; i < 15; i++) {
            context.waitTick();
            top = Math.max(top, server.computeOnServer(srv -> cow.getY() - floor));
        }
        return top;
    }

    private void neutralMobs() {
        clear();
        facePosition(0.5, 0.5, 0f);
        Mob wolf = spawn(EntityTypes.WOLF, 0.5, 8.5, false);
        Mob bear = spawn(EntityTypes.POLAR_BEAR, 4.5, 8.5, false);
        Mob cow = spawn(EntityTypes.COW, -3.5, 8.5, false);
        rooted(wolf, bear, cow);
        context.waitTicks(50);
        check(!targets(wolf, null) && !targets(bear, null), "wolves and polar bears ignore an ordinary player");
        graft(Genome.ZOGLIN, BodySlot.HEAD);
        context.waitTicks(50);
        check(targets(wolf, null) && targets(bear, null), "Zoglin Head: both attack");
        check(!targets(cow, null), "cows don't");
        clear();
    }

    private void fears() {
        checkFear(Genome.PIGLIN, "minecraft:soul_torch");
        checkFear(Genome.HOGLIN, "minecraft:warped_fungus");
        clear();
        graft(Genome.STRIDER, BodySlot.HEAD);
        context.waitTicks(30);
        check(!isSlow(), "Strider Head: no trouble in a warm biome");
        server.runCommand("fillbiome -4 " + (floor - 4) + " -4 4 " + (floor + 4) + " 4 minecraft:snowy_plains");
        context.waitTicks(30);
        check(isSlow(), "slow in a cold one");
        server.runCommand("fillbiome -4 " + (floor - 4) + " -4 4 " + (floor + 4) + " 4 minecraft:plains");
    }

    private void checkFear(Genome genome, String block) {
        clear();
        facePosition(0.5, 0.5, 0f);
        graft(genome, BodySlot.HEAD);
        context.waitTicks(30);
        check(!isSlow(), genome + " Head: normal speed");
        if (block.endsWith("fungus")) {
            server.runCommand("setblock 3 " + (floor - 1) + " 3 minecraft:warped_nylium");
        }
        server.runCommand("setblock 3 " + floor + " 3 " + block);
        context.waitTicks(30);
        check(isSlow(), "slow near " + block);
        server.runCommand("setblock 3 " + floor + " 3 minecraft:air");
        context.waitTicks(70);
        check(!isSlow(), "and fine again once it is gone");
    }

    private boolean isSlow() {
        return server.computeOnServer(srv -> player(srv).hasEffect(MobEffects.SLOWNESS));
    }

    private void overworldWeakness() {
        clear();
        double normal = server.computeOnServer(srv -> player(srv).getAttributeValue(Attributes.ATTACK_DAMAGE));
        graft(Genome.PIGLIN, BodySlot.TORSO);
        context.waitTicks(20);
        double weak = server.computeOnServer(srv -> player(srv).getAttributeValue(Attributes.ATTACK_DAMAGE));
        check(Math.abs(weak / normal - 0.9) < 0.001, "Piglin Torso: 10% less melee damage in the Overworld");
        server.runCommand("execute in minecraft:the_nether run tp @p[name=!second_player] 0 200 0");
        server.runOnServer(srv -> player(srv).setNoGravity(true));
        context.waitTicks(30);
        check(server.computeOnServer(srv -> player(srv).getAttributeValue(Attributes.ATTACK_DAMAGE)) == normal, "but not in the Nether");
        server.runOnServer(srv -> player(srv).setNoGravity(false));
        facePosition(0.5, 0.5, 0f);
        context.waitTicks(40);
    }

    private void lava() {
        clear();
        server.runCommand("fill -4 " + (floor - 2) + " 60 4 " + (floor - 1) + " 74 minecraft:stone");
        server.runCommand("fill -3 " + (floor - 1) + " 62 3 " + (floor - 1) + " 72 minecraft:lava");
        graft(Genome.STRIDER, BodySlot.LEFT_LEG, BodySlot.RIGHT_LEG);
        facePosition(0.5, 61.0, 0f);
        context.getInput().holdKeyFor(options -> options.keyUp, 25);
        context.takeScreenshot("multiplayer_strider_lava");
        double[] at = server.computeOnServer(srv -> new double[]{player(srv).getY() - floor, player(srv).getZ()});
        check(at[1] > 64.0 && at[1] < 72.0, String.format("two Strider Legs walk out on lava (z %.1f)", at[1]));
        check(Math.abs(at[0] + 0.5) < 0.1, String.format("standing on its surface (%.2f)", at[0]));
        context.waitTicks(30);
        check(health() == maxHealth() && !server.computeOnServer(srv -> player(srv).isOnFire()), "without burning");
        check(server.computeOnServer(srv -> player(srv).getZ() - at[1]) < 1.0 && context.computeOnClient(mc -> mc.player.onGround()), "on firm footing");
        // One leg is not enough
        server.runOnServer(srv -> setGrafts(player(srv), Genome.STRIDER, BodySlot.LEFT_LEG));
        context.waitTicks(15);
        check(health() < maxHealth(), "with one leg the player sinks in and burns");
        server.runOnServer(srv -> player(srv).clearFire());
        facePosition(0.5, 0.5, 0f);
        server.runOnServer(srv -> player(srv).clearFire());
        server.runCommand("fill -3 " + (floor - 1) + " 62 3 " + (floor - 1) + " 72 minecraft:stone");
    }

    private void roar(ServerPlayer other) {
        clear();
        facePosition(0.5, 0.5, 0f);
        Mob cow = spawn(EntityTypes.COW, 0.5, 3.5, false);
        Mob far = spawn(EntityTypes.COW, 0.5, 12.5, false);
        rooted(cow, far);
        server.runCommand("gamerule pvp false");
        server.runOnServer(srv -> other.snapTo(3.5, floor, 0.5));
        graft(Genome.RAVAGER, BodySlot.HEAD);
        pressAbility();
        context.waitTicks(3);
        check(server.computeOnServer(srv -> other.getDeltaMovement().horizontalDistance()) < 0.05, "PvP off: other players stay put");
        context.waitTicks(15);
        double[] z = server.computeOnServer(srv -> new double[]{cow.getZ(), far.getZ()});
        check(z[0] > 5.5, String.format("Ravager Head: the roar throws a cow back (%.1f blocks)", z[0] - 3.5));
        check(Math.abs(z[1] - 12.5) < 0.2, "but not one 12 blocks away");
        check(!server.computeOnServer(srv -> isHurt(cow)), "without hurting it");
        server.runCommand("gamerule pvp true");
        server.runOnServer(srv -> other.snapTo(30.5, floor, 30.5));
    }

    private void sniff() {
        clear();
        facePosition(0.5, 0.5, 0f);
        server.runCommand("setblock 0 " + (floor - 1) + " 0 minecraft:stone");
        graft(Genome.SNIFFER, BodySlot.HEAD);
        context.waitTicks(5);
        pressAbility();
        context.waitTicks(5);
        check(seeds() == 0, "Sniffer Head: nothing to dig up in stone");
        server.runCommand("setblock 0 " + (floor - 1) + " 0 minecraft:grass_block");
        context.waitTicks(5);
        pressAbility();
        context.waitTicks(5);
        check(seeds() == 1, "a seed from grass");
        pressAbility();
        context.waitTicks(5);
        check(seeds() == 1, "then a long cooldown");
    }

    /** On the ground or already picked up. */
    private int seeds() {
        return server.computeOnServer(srv -> {
            ServerPlayer p = player(srv);
            int count = p.getInventory().countItem(Items.TORCHFLOWER_SEEDS) + p.getInventory().countItem(Items.PITCHER_POD);
            for (ItemEntity item : p.level().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(6))) {
                if (item.getItem().is(Items.TORCHFLOWER_SEEDS) || item.getItem().is(Items.PITCHER_POD)) {
                    count += item.getItem().getCount();
                }
            }
            return count;
        });
    }
}
