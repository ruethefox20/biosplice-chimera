package dev.biosplice.chimera.item;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.dna.DnaVialComponent;
import dev.biosplice.dna.SplicedVialComponent;
import dev.biosplice.item.DecayableVial;
import dev.biosplice.registry.BioSpliceRegistries;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/**
 * Decay-slowing rules for the Portable Bio Bag.
 *
 * <p>While the bag has coolant, every second ({@link #STEP_TICKS}) it moves each decaying vial's decay clock forward
 * by {@link #SHIFT_PER_STEP} ticks, so samples age at 25% speed (75% slower). Unlike BioSplice's stationary Cryo
 * Freezer (which resets the clock to "now" and so fully halts, even reverses, decay), the bag never moves a clock past
 * the current time and never restores purity already lost.
 *
 * <p>No parallel decay system: BioSplice vials are slowed by rewriting BioSplice's own timestamps through its public
 * {@code DnaVialComponent.refreshed(long)} / {@code SplicedVialComponent} record, only for stacks BioSplice itself
 * reports as decaying ({@link DecayableVial#isPreserved} == false; today that is human-blood samples). Our own
 * custom decay (Dragon Egg Vial, and Ender Dragon needles filled from one) is slowed the same way via
 * {@code extracted_tick}.
 */
public final class BioBagLogic {
    public static final int VIAL_SLOTS = 10;
    public static final int COOLANT_SLOT = 10;
    public static final int SIZE = 11;

    /** Coolant tank cap: 100 minutes (half the Cryo Freezer's 200). */
    public static final int MAX_COOLANT = 120_000;
    public static final long STEP_TICKS = 20L;
    /** Clock shift per {@link #STEP_TICKS}: 15/20 = 75% slower decay. */
    public static final long SHIFT_PER_STEP = 15L;
    public static final int SLOWDOWN_PERCENT = (int) (100L * SHIFT_PER_STEP / STEP_TICKS);

    public static final TagKey<Item> STORABLE = TagKey.create(Registries.ITEM, ChimeraRegistries.id("bio_bag_storable"));

    private BioBagLogic() {
    }

    /** Coolant ticks one item adds (about half of what the Cryo Freezer gets from the same item); 0 if not coolant. */
    public static int coolantValue(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        if (stack.is(Items.SNOWBALL)) {
            return 1_200;
        }
        if (stack.is(Items.ICE)) {
            return 6_000;
        }
        if (stack.is(Items.PACKED_ICE)) {
            return 30_000;
        }
        if (stack.is(Items.BLUE_ICE)) {
            return 120_000;
        }
        return 0;
    }

    public static boolean isStorable(ItemStack stack) {
        return !stack.isEmpty() && !(stack.getItem() instanceof BioBagItem) && stack.is(STORABLE);
    }

    /** Whether this stack is currently subject to any decay the bag can slow. */
    public static boolean isDecaying(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (stack.getItem() instanceof DecayableVial decayable) {
            return !decayable.isPreserved(stack);
        }
        if (stack.is(ChimeraRegistries.DRAGON_EGG_VIAL)) {
            Long t = stack.get(ChimeraRegistries.EXTRACTED_TICK);
            return t != null && t > 0L;
        }
        return FilledGraftNeedleItem.isDecaying(stack);
    }

    /** Outcome of one bag step: new coolant level and whether the contents or coolant changed. */
    public record StepResult(int coolant, boolean changed) {
    }

    /**
     * Runs one {@link #STEP_TICKS} step over the bag's slots (mutating the stacks in place).
     * Coolant is only drawn while something inside is actually decaying.
     */
    public static StepResult step(List<ItemStack> slots, int coolant, long now) {
        boolean anyDecaying = false;
        for (int i = 0; i < VIAL_SLOTS && i < slots.size(); i++) {
            if (isDecaying(slots.get(i))) {
                anyDecaying = true;
                break;
            }
        }
        if (!anyDecaying) {
            return new StepResult(coolant, false);
        }

        boolean changed = false;
        if (slots.size() > COOLANT_SLOT) {
            ItemStack coolantStack = slots.get(COOLANT_SLOT);
            int value = coolantValue(coolantStack);
            // Top up like the Cryo Freezer: one item per step while it fits (or whenever the tank is dry)
            if (value > 0 && (coolant <= 0 || coolant + value <= MAX_COOLANT)) {
                coolant = Math.min(MAX_COOLANT, coolant + value);
                coolantStack.shrink(1);
                changed = true;
            }
        }
        if (coolant <= 0) {
            return new StepResult(0, changed);
        }

        coolant = (int) Math.max(0L, coolant - STEP_TICKS);
        for (int i = 0; i < VIAL_SLOTS && i < slots.size(); i++) {
            if (shiftClock(slots.get(i), SHIFT_PER_STEP, now)) {
                changed = true;
            }
        }
        return new StepResult(coolant, true);
    }

    /** Moves the stack's decay clock(s) forward by {@code delta}, never past {@code now}. Returns whether it changed. */
    public static boolean shiftClock(ItemStack stack, long delta, long now) {
        if (!isDecaying(stack)) {
            return false;
        }
        if (stack.is(BioSpliceRegistries.DNA_VIAL)) {
            DnaVialComponent comp = stack.get(BioSpliceRegistries.DNA_VIAL_COMPONENT);
            DnaVialComponent shifted = shiftDna(comp, delta, now);
            if (shifted != comp) {
                stack.set(BioSpliceRegistries.DNA_VIAL_COMPONENT, shifted);
                return true;
            }
            return false;
        }
        if (stack.is(BioSpliceRegistries.SPLICED_DNA_VIAL)) {
            SplicedVialComponent comp = stack.get(BioSpliceRegistries.SPLICED_VIAL_COMPONENT);
            if (comp == null) {
                return false;
            }
            DnaVialComponent src = shiftDna(comp.source(), delta, now);
            DnaVialComponent tgt = shiftDna(comp.target(), delta, now);
            long spliced = shiftTick(comp.splicedAtTick(), delta, now);
            if (src == comp.source() && tgt == comp.target() && spliced == comp.splicedAtTick()) {
                return false;
            }
            stack.set(BioSpliceRegistries.SPLICED_VIAL_COMPONENT, new SplicedVialComponent(src, tgt, spliced));
            return true;
        }
        if (stack.is(ChimeraRegistries.DRAGON_EGG_VIAL) || stack.getItem() instanceof FilledGraftNeedleItem) {
            Long t = stack.get(ChimeraRegistries.EXTRACTED_TICK);
            if (t == null) {
                return false;
            }
            long shifted = shiftTick(t, delta, now);
            if (shifted != t) {
                stack.set(ChimeraRegistries.EXTRACTED_TICK, shifted);
                return true;
            }
        }
        // Any other DecayableVial BioSplice may add later keeps decaying normally until we know its clock layout.
        return false;
    }

    private static DnaVialComponent shiftDna(DnaVialComponent comp, long delta, long now) {
        if (comp == null || !comp.isHuman() || comp.extractedAtTick() <= 0L) {
            return comp;
        }
        long shifted = shiftTick(comp.extractedAtTick(), delta, now);
        return shifted == comp.extractedAtTick() ? comp : comp.refreshed(shifted);
    }

    private static long shiftTick(long tick, long delta, long now) {
        if (tick <= 0L || tick >= now) {
            return tick;
        }
        return Math.min(now, tick + delta);
    }
}
