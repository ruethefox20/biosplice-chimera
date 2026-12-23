package dev.biosplice.chimera.gametest;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.graft.Surroundings;
import dev.biosplice.chimera.item.FilledGraftNeedleItem;
import dev.biosplice.chimera.menu.ChimeraStationMenu;
import dev.biosplice.chimera.recipe.NeedleFillRecipe;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.ChimeraState;
import dev.biosplice.chimera.state.GraftEntry;
import dev.biosplice.dna.DnaVialComponent;
import dev.biosplice.registry.BioSpliceRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

/** Creeper, Creaking, Shulker, Warden and Wither. */
public final class BossesMultiplayerClientGameTest extends MultiplayerGameTest {
    @Override
    protected void runChecks(ServerPlayer other) {
        creeperTruce();
        catFear();
        blast(other);
        creaking();
        shulker();
        sonicBoom(other);
        witherSkull();
        witherTorso();
        undeadHunt();
        potency();
        darkness();
    }

    private void creeperTruce() {
        clear();
        facePosition(0.5, 0.5, 0f);
        graft(Genome.CREEPER, BodySlot.HEAD);
        Mob creeper = spawn(EntityTypes.CREEPER, 0.5, 8.5, false);
        rooted(creeper);
        context.waitTicks(50);
        check(!targets(creeper, null), "Creeper Head: Creepers leave the player alone");
        graft(Genome.CREEPER, BodySlot.LEFT_LEG);
        context.waitTicks(50);
        check(targets(creeper, null), "without the Head they attack as usual");
    }

    private void catFear() {
        clear();
        graft(Genome.CREEPER, BodySlot.HEAD);
        Mob far = spawn(EntityTypes.CAT, 0.5, 14.5, true);
        context.waitTicks(30);
        check(!slow(), "Creeper Head: a cat 14 blocks away is no trouble");
        Mob near = spawn(EntityTypes.CAT, 3.5, 0.5, true);
        context.waitTicks(30);
        check(slow(), "one close by slows");
        server.runOnServer(srv -> {
            near.discard();
            far.discard();
        });
        context.waitTicks(70);
        check(!slow(), "and no longer once it is gone");
    }

    private boolean slow() {
        return server.computeOnServer(srv -> player(srv).hasEffect(MobEffects.SLOWNESS));
    }

    private void blast(ServerPlayer other) {
        clear();
        facePosition(0.5, 0.5, 0f);
        graft(Genome.CREEPER, BodySlot.TORSO);
        server.runCommand("gamerule pvp false");
        server.runCommand("setblock 2 " + floor + " 0 minecraft:glass");
        Mob golem = spawn(EntityTypes.IRON_GOLEM, 0.5, 2.5, true);
        ItemEntity item = server.computeOnServer(srv -> {
            other.snapTo(-1.5, floor, 0.5);
            other.setHealth(other.getMaxHealth());
            vulnerable(other);
            ItemEntity dropped = new ItemEntity(srv.overworld(), 0.5, floor + 0.2, -1.5, new ItemStack(Items.DIRT));
            dropped.setPickUpDelay(200);
            srv.overworld().addFreshEntity(dropped);
            player(srv).setHealth(8.0f);
            return dropped;
        });
        context.waitTicks(3);
        pressAbility();
        context.waitTicks(5);
        check(health() == 8.0f && !server.computeOnServer(srv -> isHurt(golem)), "Creeper Torso: no Blast with only 4 hearts");
        server.runOnServer(srv -> player(srv).setHealth(20.0f));
        context.waitTicks(3);
        pressAbility();
        context.waitTicks(2);
        context.takeScreenshot("multiplayer_creeper_blast");
        context.waitTicks(3);
        check(health() == 12.0f, "the Blast costs 4 hearts and nothing else");
        check(server.computeOnServer(srv -> isHurt(golem)), "it hurts mobs");
        check(!server.computeOnServer(srv -> isHurt(other)), "PvP off: but not other players");
        check(server.computeOnServer(srv -> item.isAlive()
                && srv.overworld().getBlockState(new BlockPos(2, floor, 0)).is(Blocks.GLASS)
                && !srv.overworld().getBlockState(new BlockPos(0, floor - 1, 0)).isAir()), "and leaves blocks and items alone");
        pressAbility();
        context.waitTicks(5);
        check(health() == 12.0f, "then a cooldown");
        server.runCommand("gamerule pvp true");
        server.runCommand("setblock 2 " + floor + " 0 minecraft:air");
        server.runOnServer(srv -> other.snapTo(30.5, floor, 30.5));
    }

    private double attribute(Holder<Attribute> attribute) {
        return server.computeOnServer(srv -> player(srv).getAttributeValue(attribute));
    }

    private float genericDamage() {
        return server.computeOnServer(srv -> lost(player(srv), player(srv).damageSources().generic(), 10.0f));
    }

    private void creaking() {
        clear();
        facePosition(0.5, 0.5, 0f);
        context.waitTicks(20);
        double attack = attribute(Attributes.ATTACK_SPEED);
        double speed = attribute(Attributes.MOVEMENT_SPEED);
        graft(Genome.CREAKING, BodySlot.HEAD);
        context.waitTicks(20);
        check(attribute(Attributes.ATTACK_SPEED) == attack && near(attribute(Attributes.MOVEMENT_SPEED), speed * 0.92),
                "Creaking Head: 8% slower in daylight, attacks as usual");
        server.runCommand("time set midnight");
        context.waitTicks(30);
        check(near(attribute(Attributes.ATTACK_SPEED), attack * 1.1) && near(attribute(Attributes.MOVEMENT_SPEED), speed),
                "at night 10% faster attacks and normal speed");
        server.runCommand("time set noon");
        graft(Genome.CREAKING, BodySlot.TORSO);
        context.waitTicks(20);
        float still = genericDamage();
        check(near(still, 8.0), String.format("Creaking Torso: 20%% less damage while standing still (%.1f of 10)", still));
        context.getInput().holdKey(options -> options.keyUp);
        context.waitTicks(8);
        float moving = genericDamage();
        context.getInput().releaseKey(options -> options.keyUp);
        check(near(moving, 10.0), String.format("but not while walking (%.1f of 10)", moving));
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 0.001;
    }

    private void shulker() {
        clear();
        facePosition(0.5, 0.5, 0f);
        graft(Genome.SHULKER, BodySlot.HEAD);
        pressAbility();
        context.waitTicks(5);
        check(server.computeOnServer(srv -> srv.overworld().getEntitiesOfClass(ShulkerBullet.class,
                player(srv).getBoundingBox().inflate(20)).isEmpty()), "Shulker Head: no bolt without a target");
        Mob golem = spawn(EntityTypes.IRON_GOLEM, 0.5, 8.5, true);
        Mob behind = spawn(EntityTypes.IRON_GOLEM, 0.5, -4.5, true);
        context.waitTicks(3);
        pressAbility();
        context.waitTicks(4);
        context.takeScreenshot("multiplayer_shulker_bolt");
        boolean lifted = false;
        for (int i = 0; i < 20 && !lifted; i++) {
            context.waitTicks(5);
            lifted = server.computeOnServer(srv -> golem.hasEffect(MobEffects.LEVITATION));
        }
        check(lifted && !server.computeOnServer(srv -> behind.hasEffect(MobEffects.LEVITATION)), "the bolt lifts the mob looked at");
        clear();
        graft(Genome.SHULKER, BodySlot.TORSO);
        context.waitTicks(20);
        double standing = attribute(Attributes.ARMOR);
        context.getInput().holdKey(options -> options.keyShift);
        context.waitTicks(20);
        double sneaking = attribute(Attributes.ARMOR);
        context.getInput().releaseKey(options -> options.keyShift);
        context.waitTicks(20);
        check(sneaking == standing + 6 && attribute(Attributes.ARMOR) == standing, "Shulker Torso: 6 armor, only while sneaking");
    }

    private void sonicBoom(ServerPlayer other) {
        clear();
        facePosition(0.5, 0.5, 0f);
        graft(Genome.WARDEN, BodySlot.HEAD);
        server.runCommand("gamerule pvp false");
        server.runOnServer(srv -> {
            other.snapTo(0.5, floor, 5.5);
            other.setHealth(other.getMaxHealth());
            vulnerable(other);
        });
        context.waitTicks(3);
        pressAbility();
        context.waitTicks(5);
        check(!server.computeOnServer(srv -> isHurt(other)), "PvP off: no Sonic Boom at other players");
        server.runCommand("gamerule pvp true");
        server.runOnServer(srv -> other.snapTo(30.5, floor, 30.5));
        Mob golem = spawn(EntityTypes.IRON_GOLEM, 0.5, 8.5, true);
        server.runOnServer(srv -> golem.getAttribute(Attributes.ARMOR).setBaseValue(20));
        context.waitTicks(3);
        pressAbility();
        context.waitTicks(3);
        context.takeScreenshot("multiplayer_warden_boom");
        float dealt = server.computeOnServer(srv -> golem.getMaxHealth() - golem.getHealth());
        check(near(dealt, 10.0), String.format("Warden Head: the Sonic Boom deals 10 damage through armor (%.1f)", dealt));
        context.waitTicks(20);
        pressAbility();
        context.waitTicks(3);
        check(near(server.computeOnServer(srv -> golem.getMaxHealth() - golem.getHealth()), 10.0), "then a long cooldown");
    }

    private void witherSkull() {
        clear();
        facePosition(0.5, 0.5, 0f);
        for (int potency : new int[]{100, 50}) {
            server.runOnServer(srv -> player(srv).setAttached(ChimeraRegistries.CHIMERA_STATE,
                    ChimeraState.EMPTY.withGraft(BodySlot.HEAD, new GraftEntry(Genome.WITHER, 0L, potency))));
            Mob golem = spawn(EntityTypes.IRON_GOLEM, 0.5, 6.5, true);
            context.waitTicks(45);
            pressAbility();
            float dealt = 0;
            for (int i = 0; i < 60 && dealt == 0; i++) {
                context.waitTick();
                if (i == 4 && potency == 100) {
                    context.takeScreenshot("multiplayer_wither_skull");
                }
                dealt = server.computeOnServer(srv -> golem.getMaxHealth() - golem.getHealth());
            }
            check(near(dealt, 8.0 * potency / 100), String.format("Wither Head at %d%% potency: the skull deals %.1f damage", potency, dealt));
            check(server.computeOnServer(srv -> golem.hasEffect(MobEffects.WITHER)), "and withers");
            server.runOnServer(srv -> golem.discard());
        }
        server.runCommand("fill -2 " + floor + " 5 2 " + (floor + 3) + " 5 minecraft:glass");
        context.waitTicks(45);
        pressAbility();
        context.waitTicks(40);
        int glass = server.computeOnServer(srv -> (int) BlockPos.betweenClosedStream(-2, floor, 5, 2, floor + 3, 5)
                .filter(pos -> srv.overworld().getBlockState(pos).is(Blocks.GLASS)).count());
        check(glass == 20, "the skull breaks no blocks (" + glass + " of 20 glass left)");
        server.runCommand("fill -2 " + floor + " 5 2 " + (floor + 3) + " 5 minecraft:air");
    }

    private void witherTorso() {
        clear();
        facePosition(0.5, 0.5, 0f);
        float normal = healedIn(60);
        graft(Genome.WITHER, BodySlot.TORSO);
        float halved = healedIn(60);
        check(normal > 2.0f && Math.abs(halved / normal - 0.5) < 0.15,
                String.format("Wither Torso: natural healing halved (%.1f, normally %.1f)", halved, normal));
        check(server.computeOnServer(srv -> !player(srv).addEffect(new MobEffectInstance(MobEffects.WITHER, 100))
                && !player(srv).hasEffect(MobEffects.WITHER)), "and no withering");
        check(server.computeOnServer(srv -> {
            player(srv).setHealth(5.0f);
            player(srv).heal(4.0f);
            return player(srv).getHealth() == 9.0f;
        }), "other healing works in full");
    }

    private float healedIn(int ticks) {
        server.runOnServer(srv -> {
            player(srv).getFoodData().setFoodLevel(20);
            player(srv).getFoodData().setSaturation(20.0f);
            player(srv).setHealth(5.0f);
        });
        server.runCommand("gamerule natural_health_regeneration true");
        context.waitTicks(ticks);
        server.runCommand("gamerule natural_health_regeneration false");
        return health() - 5.0f;
    }

    private void undeadHunt() {
        clear();
        facePosition(0.5, 0.5, 180f);
        // Beyond a Husk's 35 blocks, away from the second player
        Mob husk = spawn(EntityTypes.HUSK, 0.5, -39.5, false);
        rooted(husk);
        context.waitTicks(60);
        check(!targets(husk, null), "a Husk doesn't notice an ordinary player 40 blocks away");
        graft(Genome.WITHER, BodySlot.HEAD);
        context.waitTicks(60);
        check(targets(husk, null), "Wither Head: it does");
        clear();
    }

    private static ItemStack vial(String mob, int purity) {
        ItemStack vial = new ItemStack(BioSpliceRegistries.DNA_VIAL);
        vial.set(BioSpliceRegistries.DNA_VIAL_COMPONENT, DnaVialComponent.CODEC.parse(JsonOps.INSTANCE,
                JsonParser.parseString("{\"mob_id\":\"minecraft:" + mob + "\",\"sample_units\":20.0,\"purity\":" + purity + "}")).getOrThrow());
        return vial;
    }

    private void potency() {
        clear();
        facePosition(0.5, 0.5, 0f);
        server.runCommand("setblock 1 " + floor + " 0 biosplice_chimera:chimera_station");
        context.waitTicks(3);
        int[] station = server.computeOnServer(srv -> new int[]{
                grafted(player(srv), "wither", 60), grafted(player(srv), "warden", 10), grafted(player(srv), "zombie", 60)});
        check(station[0] == 60 && station[1] == GraftEntry.MIN_POTENCY, "Station: Wither and Warden are as potent as the vial is pure, at least 25%");
        check(station[2] == 100, "all others always 100%");
        int[] needle = server.computeOnServer(srv -> new int[]{
                filled(player(srv), "wither", 60), filled(player(srv), "zombie", 60)});
        check(needle[0] == 60 && needle[1] == 100, "the same with a Graft Needle");
        server.runCommand("setblock 1 " + floor + " 0 minecraft:air");
    }

    private int grafted(ServerPlayer p, String mob, int purity) {
        p.openMenu(new SimpleMenuProvider((id, inv, who) -> new ChimeraStationMenu(id, inv,
                ContainerLevelAccess.create(p.level(), new BlockPos(1, floor, 0))), Component.literal("Station")));
        ChimeraStationMenu menu = (ChimeraStationMenu) p.containerMenu;
        menu.getInputContainer().setItem(0, vial(mob, purity));
        menu.handleGraftRequest(p, BodySlot.TORSO);
        p.closeContainer();
        return ChimeraRegistries.getState(p).get(BodySlot.TORSO).potency();
    }

    private static int filled(ServerPlayer p, String mob, int purity) {
        ItemStack needle = NeedleFillRecipe.INSTANCE.assemble(CraftingInput.of(2, 1,
                List.of(new ItemStack(ChimeraRegistries.GRAFT_NEEDLE), vial(mob, purity))));
        return FilledGraftNeedleItem.potencyOf(needle, p.level().getGameTime());
    }

    private void darkness() {
        clear();
        graft(Genome.WARDEN, BodySlot.HEAD);
        boolean dark = false;
        for (int i = 0; i <= Surroundings.DARKNESS_INTERVAL_TICKS && !dark; i += 10) {
            context.waitTicks(10);
            dark = server.computeOnServer(srv -> player(srv).hasEffect(MobEffects.DARKNESS));
        }
        check(dark, "Warden Head: darkness now and then");
        context.waitTicks(130);
        check(!server.computeOnServer(srv -> player(srv).hasEffect(MobEffects.DARKNESS)), "which passes");
    }
}
