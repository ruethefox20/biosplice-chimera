package dev.biosplice.chimera.gametest;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.client.ClientAbilities;
import dev.biosplice.chimera.graft.ActiveAbilities;
import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.graft.HurtBursts;
import dev.biosplice.chimera.graft.Trait;
import dev.biosplice.chimera.network.UseAbilityPayload;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.ChimeraState;
import dev.biosplice.chimera.state.GraftEntry;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import java.util.List;

/** Batch 4: villagers and illagers, and the ability key shared by all active grafts. */
public final class VillagersMultiplayerClientGameTest extends MultiplayerGameTest {
    @Override
    protected void runChecks(ServerPlayer other) {
        trades(other);
        magicDamage();
        regeneration();
        nightCloak();
        truces();
        golems();
        hunters();
        potions();
        fangs(other);
        vanish();
        blinding();
        severalAbilities();
    }

    private void trades(ServerPlayer other) {
        clear();
        facePosition(0.5, 0.5, 0f);
        Villager villager = (Villager) spawn(EntityTypes.VILLAGER, 0.5, 2.5, true);
        server.runOnServer(srv -> {
            MerchantOffers offers = new MerchantOffers();
            offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 10), new ItemStack(Items.BREAD), 16, 1, 0.05f));
            offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 1), new ItemStack(Items.APPLE), 16, 1, 0.05f));
            villager.setOffers(offers);
        });
        check(pricesSeenByClient(villager).equals(List.of(10, 1)), "an ordinary player pays the normal price");
        graft(Genome.VILLAGER, BodySlot.HEAD);
        List<Integer> lowered = pricesSeenByClient(villager);
        check(lowered.equals(List.of(8, 1)), "Villager Head: a fifth less, never below one item " + lowered);
        check(pricesSeenByClient(villager).equals(lowered), "and the discount does not add up over visits");

        // A real right-click by the client
        for (Genome genome : new Genome[]{null, Genome.PILLAGER, Genome.VINDICATOR, Genome.EVOKER}) {
            clearGrafts();
            if (genome != null) {
                graft(genome, BodySlot.TORSO);
            }
            facePosition(0.5, 0.5, 0f);
            context.getInput().pressKey(options -> options.keyUse);
            context.waitTicks(5);
            boolean open = server.computeOnServer(srv -> player(srv).hasContainerOpen());
            check(open == (genome == null), genome == null ? "right-click opens the trades" : genome + " Torso: Villagers refuse to trade");
            if (genome != null) {
                check(server.computeOnServer(srv -> villager.getUnhappyCounter()) > 0, "and shake their head");
            }
            context.setScreen(() -> null);
            server.runOnServer(srv -> player(srv).closeContainer());
            context.waitTicks(3);
        }
        server.runOnServer(srv -> {
            other.snapTo(1.5, floor, 2.5);
            villager.mobInteract(other, InteractionHand.MAIN_HAND);
            check(other.hasContainerOpen() && villager.getOffers().getFirst().getCostA().getCount() == 10,
                    "other players trade as usual at the normal price");
            other.closeContainer();
            other.snapTo(30.5, floor, 30.5);
        });
    }

    private void clearGrafts() {
        server.runOnServer(srv -> player(srv).setAttached(ChimeraRegistries.CHIMERA_STATE, ChimeraState.EMPTY));
        context.waitTicks(3);
    }

    private void magicDamage() {
        clear();
        facePosition(0.5, 0.5, 0f);
        server.runOnServer(srv -> {
            ServerPlayer p = player(srv);
            check(lost(p, p.damageSources().magic(), 10f) == 10f, "magic does its normal damage to an ordinary player");
            setGrafts(p, Genome.EVOKER, BodySlot.TORSO);
            check(Math.abs(lost(p, p.damageSources().magic(), 10f) - 7f) < 0.01f, "Evoker Torso: 30% less magic damage");
            setGrafts(p, Genome.WITCH, BodySlot.HEAD);
            check(Math.abs(lost(p, p.damageSources().magic(), 10f) - 5f) < 0.01f, "Witch Head: half the magic damage");
            check(lost(p, p.damageSources().generic(), 10f) == 10f, "but all of any other damage");
            p.setHealth(p.getMaxHealth());
        });
    }

    private void regeneration() {
        clear();
        graft(Genome.WITCH, BodySlot.TORSO);
        server.runOnServer(srv -> {
            ServerPlayer p = player(srv);
            check(!p.hasEffect(MobEffects.REGENERATION), "Witch Torso: no regeneration without damage");
            lost(p, p.damageSources().generic(), 4f);
            check(p.hasEffect(MobEffects.REGENERATION), "regeneration when hurt, whatever the source");
            p.removeAllEffects();
            lost(p, p.damageSources().generic(), 4f);
            check(!p.hasEffect(MobEffects.REGENERATION), "with a cooldown");
        });
    }

    private void nightCloak() {
        clear();
        graft(Genome.WANDERING_TRADER, BodySlot.HEAD);
        context.getInput().holdKey(options -> options.keyShift);
        context.waitTicks(25);
        check(!server.computeOnServer(srv -> player(srv).isInvisible()), "Wandering Trader Head: sneaking by day hides nobody");
        server.runCommand("time set midnight");
        context.waitTicks(25);
        check(server.computeOnServer(srv -> player(srv).isInvisible()), "sneaking at night makes invisible");
        check(context.computeOnClient(mc -> mc.player.isInvisible()), "the client agrees");
        context.getInput().releaseKey(options -> options.keyShift);
        context.waitTicks(35);
        check(!server.computeOnServer(srv -> player(srv).isInvisible()), "and it ends after standing up");
        server.runCommand("time set noon");
    }

    private void truces() {
        checkTruce(Genome.PILLAGER, BodySlot.HEAD, EntityTypes.VINDICATOR);
        checkTruce(Genome.PILLAGER, BodySlot.HEAD, EntityTypes.WITCH);
        checkTruce(Genome.WANDERING_TRADER, BodySlot.TORSO, EntityTypes.LLAMA);
    }

    private void checkTruce(Genome genome, BodySlot slot, net.minecraft.world.entity.EntityType<? extends Mob> type) {
        clear();
        facePosition(0.5, 0.5, 0f);
        server.runOnServer(srv -> {
            ServerPlayer p = player(srv);
            Mob mob = create(srv, type, 0.5, 6.5, true);
            check(mob.canAttack(p), type.toShortString() + " may attack an ordinary player");
            setGrafts(p, genome, slot);
            check(!mob.canAttack(p), genome + " " + slot + ": " + type.toShortString() + " ignores the player");
        });
    }

    private void golems() {
        clear();
        facePosition(0.5, 0.5, 0f);
        Mob golem = spawn(EntityTypes.IRON_GOLEM, 0.5, 10.5, false);
        Mob built = spawn(EntityTypes.IRON_GOLEM, 5.5, 10.5, false);
        rooted(golem, built);
        server.runOnServer(srv -> ((net.minecraft.world.entity.animal.golem.IronGolem) built).setPlayerCreated(true));
        context.waitTicks(50);
        check(targets(golem, null) == false, "an Iron Golem leaves an ordinary player alone");
        graft(Genome.VINDICATOR, BodySlot.HEAD);
        context.waitTicks(50);
        check(targets(golem, null), "Vindicator Head: the Iron Golem attacks");
        check(!targets(built, null), "but not one that a player built");
        clearGrafts();
        context.waitTicks(50);
        check(!targets(golem, null), "and it stops once the graft is gone");
    }

    private void hunters() {
        clear();
        server.runCommand("time set midnight");
        facePosition(0.5, 0.5, 0f);
        // Well away from the second player, who would be the nearer target
        Mob husk = spawn(EntityTypes.HUSK, -20.5, 40.5, false);
        Mob pillager = spawn(EntityTypes.PILLAGER, -16.5, 37.5, false);
        rooted(husk, pillager);
        context.waitTicks(50);
        check(!targets(husk, null) && !targets(pillager, null), "from afar they ignore an ordinary player");
        graft(Genome.VILLAGER, BodySlot.HEAD);
        context.waitTicks(90);
        check(targets(husk, null), "Villager Head: zombies notice the player from 45 blocks");
        check(targets(pillager, null), "and Pillagers from 40");
        clearGrafts();
        context.waitTicks(50);
        check(!targets(husk, null) && !targets(pillager, null), "both lose interest once the graft is gone");
        server.runCommand("time set noon");
    }

    private void potions() {
        clear();
        facePosition(0.5, 0.5, 0f);
        context.runOnClient(mc -> ClientPlayNetworking.send(new UseAbilityPayload(Trait.POTION_THROW)));
        context.waitTicks(3);
        check(potionsInAir() == 0, "request without a Witch Arm is ignored by the server");
        graft(Genome.WITCH, BodySlot.LEFT_ARM);
        for (int i = 0; i < 4; i++) {
            context.runOnClient(mc -> ClientPlayNetworking.send(new UseAbilityPayload(Trait.POTION_THROW)));
        }
        context.waitTicks(3);
        check(potionsInAir() == 1, "Witch Arm throws one splash potion, however often the client asks (" + potionsInAir() + ")");
        long remaining = context.computeOnClient(mc -> ClientAbilities.ticksRemaining(mc, Trait.POTION_THROW));
        check(remaining > 0 && remaining <= ActiveAbilities.cooldownTicks(Trait.POTION_THROW), "cooldown reached the client");
        // Nobody but the target near where it lands
        context.waitTicks(40);
        check(potionsInAir() == 0, "it lands");
    }

    private int potionsInAir() {
        return server.computeOnServer(srv -> player(srv).level().getEntitiesOfClass(ThrownSplashPotion.class,
                player(srv).getBoundingBox().inflate(30)).size());
    }

    private void fangs(ServerPlayer other) {
        clear();
        facePosition(0.5, 0.5, 0f);
        Mob near = spawn(EntityTypes.COW, 0.5, 4.25, true);
        Mob aside = spawn(EntityTypes.COW, 5.5, 4.25, true);
        server.runCommand("gamerule pvp false");
        server.runOnServer(srv -> {
            other.snapTo(0.5, floor, 8.0);
            other.setHealth(other.getMaxHealth());
        });
        graft(Genome.EVOKER, BodySlot.HEAD);
        pressAbility();
        context.waitTicks(4);
        int fangs = server.computeOnServer(srv -> player(srv).level().getEntitiesOfClass(EvokerFangs.class,
                player(srv).getBoundingBox().inflate(20)).size());
        check(fangs == 8, "Evoker Head: a line of " + fangs + " fangs");
        context.waitTicks(6);
        context.takeScreenshot("multiplayer_evoker_fangs");
        context.waitTicks(25);
        check(server.computeOnServer(srv -> isHurt(near)), "fangs hurt what stands in the line");
        check(!server.computeOnServer(srv -> isHurt(aside)), "and nothing beside it");
        check(!server.computeOnServer(srv -> isHurt(other)), "PvP off: other players are spared");
        check(!server.computeOnServer(srv -> isHurt(player(srv))), "and so is the one who cast them");
        server.runCommand("gamerule pvp true");
        context.waitTicks(ActiveAbilities.cooldownTicks(Trait.FANG_ATTACK));
        pressAbility();
        context.waitTicks(35);
        check(server.computeOnServer(srv -> isHurt(other)), "PvP on: they are hurt");
        server.runOnServer(srv -> {
            other.setHealth(other.getMaxHealth());
            other.snapTo(30.5, floor, 30.5);
        });
    }

    private void vanish() {
        clear();
        server.runCommand("time set midnight");
        facePosition(0.5, 0.5, 0f);
        Mob husk = spawn(EntityTypes.HUSK, 0.5, 8.5, false);
        rooted(husk);
        graft(Genome.ILLUSIONER, BodySlot.HEAD);
        context.waitTicks(40);
        check(targets(husk, null), "a husk is after the player");
        pressAbility();
        context.waitTicks(4);
        check(server.computeOnServer(srv -> player(srv).isInvisible()), "Illusioner Head: invisible");
        check(!targets(husk, null), "and the husk has lost track");
        context.waitTicks(40);
        check(!targets(husk, null), "it stays that way for a moment");
        context.waitTicks(130);
        check(targets(husk, null), "but not for good");
        server.runCommand("time set noon");
    }

    private void blinding() {
        clear();
        server.runCommand("time set midnight");
        facePosition(0.5, 0.5, 0f);
        Mob husk = spawn(EntityTypes.HUSK, 0.5, 6.5, false);
        rooted(husk);
        graft(Genome.ILLUSIONER, BodySlot.TORSO);
        context.waitTicks(40);
        check(targets(husk, null), "a husk is after the player");
        server.runOnServer(srv -> {
            ServerPlayer p = player(srv);
            vulnerable(p);
            p.hurtServer(p.level(), p.damageSources().mobAttack(husk), 1f);
            check(husk.hasEffect(MobEffects.BLINDNESS), "Illusioner Torso: the attacker is blinded");
            check(husk.getTarget() == null, "and drops the player");
        });
        context.waitTicks(HurtBursts.BLIND_TICKS / 2);
        check(!targets(husk, null), "as long as the blindness lasts");
        context.waitTicks(HurtBursts.BLIND_TICKS / 2 + 40);
        check(targets(husk, null), "then it comes back");
        server.runCommand("time set noon");
    }

    /** One key for all: sneaking picks the next ability, the HUD shows a bar for each. */
    private void severalAbilities() {
        clear();
        facePosition(0.5, 0.5, 0f);
        server.runOnServer(srv -> player(srv).setAttached(ChimeraRegistries.CHIMERA_STATE, ChimeraState.EMPTY
                .withGraft(BodySlot.HEAD, new GraftEntry(Genome.GOAT, 0L, GraftEntry.MAX_POTENCY))
                .withGraft(BodySlot.LEFT_ARM, new GraftEntry(Genome.WITCH, 0L, GraftEntry.MAX_POTENCY))
                .withGraft(BodySlot.RIGHT_ARM, new GraftEntry(Genome.WITCH, 0L, GraftEntry.MAX_POTENCY))));
        context.waitTicks(5);
        check(context.computeOnClient(mc -> ActiveAbilities.of(mc.player)).equals(List.of(Trait.RAM_CHARGE, Trait.POTION_THROW)),
                "two Witch Arms count as one ability");
        check(context.computeOnClient(mc -> ClientAbilities.current(mc.player)) == Trait.RAM_CHARGE, "the Head comes first");
        context.getInput().holdKey(options -> options.keyShift);
        context.waitTicks(3);
        pressAbility();
        context.waitTicks(3);
        check(context.computeOnClient(mc -> ClientAbilities.current(mc.player)) == Trait.POTION_THROW, "sneak + key picks the next one");
        check(potionsInAir() == 0, "without using it");
        context.takeScreenshot("multiplayer_two_abilities");
        context.getInput().releaseKey(options -> options.keyShift);
        context.waitTicks(3);
        pressAbility();
        context.waitTicks(3);
        check(potionsInAir() == 1, "the key now throws a potion");
        graft(Genome.GOAT, BodySlot.HEAD);
        check(context.computeOnClient(mc -> ClientAbilities.current(mc.player)) == Trait.RAM_CHARGE,
                "after losing the selected graft the key falls back to the one left");
    }
}
