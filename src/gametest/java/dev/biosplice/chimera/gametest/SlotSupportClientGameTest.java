package dev.biosplice.chimera.gametest;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.client.ChimeraNeedleScreen;
import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.graft.GenomeDefinition;
import dev.biosplice.chimera.graft.GenomeDefinitions;
import dev.biosplice.chimera.graft.NeedleInjection;
import dev.biosplice.chimera.item.FilledGraftNeedleItem;
import dev.biosplice.chimera.menu.ChimeraStationMenu;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.ChimeraState;
import dev.biosplice.dna.DnaVialComponent;
import dev.biosplice.registry.BioSpliceRegistries;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.EnumMap;
import java.util.Map;

/**
 * A slot the mob has no part for is refused by the server (Station and Graft Needle) without using anything up.
 * Checked with a Zombie, which has no Tail, and with a Wolf whose Tail the test takes away for the full round trip.
 */
public final class SlotSupportClientGameTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        GenomeDefinition original = GenomeDefinitions.get(Genome.WOLF);
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            replaceWolf(withoutTail(original));
            world.getConnection().waitForChunksRender();
            var server = world.getServer();
            server.runCommand("gamemode survival @a");
            server.runCommand("execute at @p run setblock ~1 ~ ~ biosplice_chimera:chimera_station");
            context.waitTicks(3);

            server.runOnServer(srv -> {
                ServerPlayer p = player(srv);
                p.setItemInHand(InteractionHand.MAIN_HAND, FilledGraftNeedleItem.create(Genome.ZOMBIE, (Long) null));
                NeedleInjection.handle(p, InteractionHand.MAIN_HAND, BodySlot.TAIL);
                check(state(p).isEmpty() && FilledGraftNeedleItem.genomeOf(p.getMainHandItem()) == Genome.ZOMBIE,
                        "needle: a Zombie has no Tail to graft");
                p.setItemInHand(InteractionHand.MAIN_HAND, FilledGraftNeedleItem.create(Genome.WOLF, (Long) null));
                NeedleInjection.handle(p, InteractionHand.MAIN_HAND, BodySlot.TAIL);
                check(state(p).isEmpty() && FilledGraftNeedleItem.genomeOf(p.getMainHandItem()) == Genome.WOLF,
                        "needle: Tail refused, needle still loaded");
            });
            context.waitTicks(3);
            context.setScreen(() -> new ChimeraNeedleScreen(InteractionHand.MAIN_HAND));
            context.waitTicks(3);
            context.takeScreenshot("ui_needle_tail_not_offered");
            context.setScreen(() -> null);

            server.runOnServer(srv -> {
                ServerPlayer p = player(srv);
                NeedleInjection.handle(p, InteractionHand.MAIN_HAND, BodySlot.HEAD);
                check(state(p).get(BodySlot.HEAD).genome() == Genome.WOLF && p.getMainHandItem().is(ChimeraRegistries.GRAFT_NEEDLE),
                        "needle: Head still works and returns the empty needle");
                p.setAttached(ChimeraRegistries.CHIMERA_STATE, ChimeraState.EMPTY);
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);

                var pos = p.blockPosition().east();
                p.openMenu(new SimpleMenuProvider((id, inv, who) ->
                        new ChimeraStationMenu(id, inv, ContainerLevelAccess.create(p.level(), pos)), Component.literal("Station")));
                ChimeraStationMenu menu = (ChimeraStationMenu) p.containerMenu;
                check(menu.stillValid(p), "station menu is valid");
                menu.getInputContainer().setItem(0, wolfVial());
                menu.handleGraftRequest(p, BodySlot.TAIL);
                check(state(p).isEmpty() && menu.getVialStack().is(BioSpliceRegistries.DNA_VIAL),
                        "station: Tail refused, vial not used");
            });
            context.waitTicks(5);
            context.takeScreenshot("ui_station_tail_not_offered");
            server.runOnServer(srv -> {
                ServerPlayer p = player(srv);
                ChimeraStationMenu menu = (ChimeraStationMenu) p.containerMenu;
                menu.handleGraftRequest(p, BodySlot.TORSO);
                check(state(p).get(BodySlot.TORSO).genome() == Genome.WOLF && menu.getVialStack().is(BioSpliceRegistries.DIRTY_VIAL),
                        "station: Torso still works and leaves a Dirty Vial");
                p.closeContainer();
            });
            context.waitTicks(3);
        } finally {
            replaceWolf(original);
        }
    }

    private static ServerPlayer player(net.minecraft.server.MinecraftServer srv) {
        return srv.getPlayerList().getPlayers().get(0);
    }

    private static ChimeraState state(ServerPlayer p) {
        return ChimeraRegistries.getState(p);
    }

    private static ItemStack wolfVial() {
        ItemStack vial = new ItemStack(BioSpliceRegistries.DNA_VIAL);
        vial.set(BioSpliceRegistries.DNA_VIAL_COMPONENT, DnaVialComponent.CODEC.parse(JsonOps.INSTANCE,
                JsonParser.parseString("{\"mob_id\":\"minecraft:wolf\",\"sample_units\":20.0,\"purity\":100}")).getOrThrow());
        return vial;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static GenomeDefinition withoutTail(GenomeDefinition source) {
        try {
            Field parts = GenomeDefinition.class.getDeclaredField("parts");
            parts.setAccessible(true);
            Map<GenomeDefinition.Row, Object> copy = new EnumMap<>((Map) parts.get(source));
            copy.remove(GenomeDefinition.Row.TAIL);
            Constructor<GenomeDefinition> make = GenomeDefinition.class.getDeclaredConstructor(int.class, Map.class);
            make.setAccessible(true);
            return make.newInstance(source.accent(), copy);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @SuppressWarnings("unchecked")
    private static void replaceWolf(GenomeDefinition definition) {
        try {
            Field map = GenomeDefinitions.class.getDeclaredField("BY_GENOME");
            map.setAccessible(true);
            ((Map<Genome, GenomeDefinition>) map.get(null)).put(Genome.WOLF, definition);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static void check(boolean ok, String what) {
        if (!ok) {
            throw new AssertionError("FAILED: " + what);
        }
        System.out.println("[SlotSupportTest] PASS: " + what);
    }
}
