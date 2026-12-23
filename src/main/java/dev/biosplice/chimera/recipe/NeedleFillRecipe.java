package dev.biosplice.chimera.recipe;

import com.mojang.serialization.MapCodec;
import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.item.DragonVialItem;
import dev.biosplice.chimera.item.FilledGraftNeedleItem;
import dev.biosplice.dna.DnaVialComponent;
import dev.biosplice.registry.BioSpliceRegistries;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Shapeless special recipe: empty {@code graft_needle} + one graftable vial -> {@code filled_graft_needle}.
 * <ul>
 *   <li>{@code biosplice:dna_vial}: any genome the Chimera Station accepts ({@link Genome#fromDnaVial}); human
 *       blood and unsupported mobs don't match, exactly as the Station rejects them.</li>
 *   <li>{@code dragon_egg_vial}: Ender Dragon, carrying the vial's extraction tick (keeps decaying).</li>
 *   <li>{@code dragon_breath_vial}: Ender Dragon, stabilized at 100%.</li>
 * </ul>
 * The vial's slot is left holding a {@code biosplice:dirty_vial}, matching the Station.
 */
public final class NeedleFillRecipe extends CustomRecipe {
    public static final NeedleFillRecipe INSTANCE = new NeedleFillRecipe();
    public static final MapCodec<NeedleFillRecipe> MAP_CODEC = MapCodec.unit(INSTANCE);
    public static final StreamCodec<RegistryFriendlyByteBuf, NeedleFillRecipe> STREAM_CODEC = StreamCodec.unit(INSTANCE);
    public static final RecipeSerializer<NeedleFillRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

    private NeedleFillRecipe() {
    }

    /** Genome a vial would load into a needle, or {@code null} if it can't fill one. */
    public static Genome genomeForVial(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        if (stack.getItem() instanceof DragonVialItem) {
            return Genome.ENDER_DRAGON;
        }
        if (stack.is(BioSpliceRegistries.DNA_VIAL)) {
            DnaVialComponent vial = stack.get(BioSpliceRegistries.DNA_VIAL_COMPONENT);
            return Genome.fromDnaVial(vial);
        }
        return null;
    }

    /** Returns {@code {needleIndex, vialIndex}} when the grid holds exactly one empty needle and one fillable vial. */
    private static int[] find(CraftingInput input) {
        int needle = -1;
        int vial = -1;
        for (int i = 0; i < input.size(); i++) {
            ItemStack s = input.getItem(i);
            if (s.isEmpty()) {
                continue;
            }
            if (s.is(ChimeraRegistries.GRAFT_NEEDLE) && needle < 0) {
                needle = i;
            } else if (vial < 0 && genomeForVial(s) != null) {
                vial = i;
            } else {
                return null;
            }
        }
        return (needle >= 0 && vial >= 0) ? new int[]{needle, vial} : null;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return input.ingredientCount() == 2 && find(input) != null;
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        int[] idx = find(input);
        if (idx == null) {
            return ItemStack.EMPTY;
        }
        ItemStack vial = input.getItem(idx[1]);
        Genome genome = genomeForVial(vial);
        if (genome == null) {
            return ItemStack.EMPTY;
        }
        if (genome != Genome.ENDER_DRAGON) {
            return FilledGraftNeedleItem.create(genome, vial.get(BioSpliceRegistries.DNA_VIAL_COMPONENT));
        }
        Long extracted = vial.is(ChimeraRegistries.DRAGON_EGG_VIAL) ? vial.get(ChimeraRegistries.EXTRACTED_TICK) : null;
        return FilledGraftNeedleItem.create(genome, extracted);
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> remaining = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        int[] idx = find(input);
        if (idx != null) {
            remaining.set(idx[1], new ItemStack(BioSpliceRegistries.DIRTY_VIAL));
        }
        return remaining;
    }

    @Override
    public RecipeSerializer<NeedleFillRecipe> getSerializer() {
        return SERIALIZER;
    }
}
