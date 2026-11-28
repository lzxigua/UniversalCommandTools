package com.lzxigua.uct.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Vanilla {@link AnvilMenu#onTake} clears the whole left input slot, which is fine for
 * vanilla anvil outputs (they keep the full stack size) but not for this mod: the
 * conversion produces a single command item, so a stackable input would lose its
 * remainder. Capture the stack before the take and put {@code count - 1} back
 * afterwards. Restoring the slot also makes the anvil recompute the result, so the
 * next item in the stack can be converted with another book.
 *
 * <p>The check is based on the input slots, not on the {@code result} argument: a
 * shift-click goes through {@code quickMoveStack}, which moves the result into the
 * inventory and then calls {@code onTake} with an empty stack. A plain item stack
 * plus the command book is exactly the conversion case, and an already-tagged stack
 * is excluded so renaming a stack of command items cannot duplicate it.</p>
 */
@Mixin(AnvilMenu.class)
public abstract class AnvilMenuMixin {
    private static final String COMMAND_BOOK_ID = "witherstormmod:command_block_book";

    @Unique
    private ItemStack uct$savedInput;

    @Inject(
            method = "onTake(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;)V",
            at = @At("HEAD"))
    private void uct$captureInput(Player player, ItemStack result, CallbackInfo ci) {
        this.uct$savedInput = null;
        AnvilMenu menu = (AnvilMenu) (Object) this;
        ItemStack left = menu.getSlot(0).getItem();
        if (left.getCount() <= 1) {
            return;
        }
        // A rename of a command-item stack already returns the whole stack; restoring
        // the remainder would duplicate it.
        if (left.hasTag() && left.getTag().getBoolean("IsCommandItem")) {
            return;
        }
        ItemStack right = menu.getSlot(1).getItem();
        ResourceLocation rightId = ForgeRegistries.ITEMS.getKey(right.getItem());
        if (rightId != null && COMMAND_BOOK_ID.equals(rightId.toString())) {
            this.uct$savedInput = left.copy();
        }
    }

    @Inject(
            method = "onTake(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;)V",
            at = @At("RETURN"))
    private void uct$restoreRemainder(Player player, ItemStack result, CallbackInfo ci) {
        if (this.uct$savedInput != null) {
            ItemStack remainder = this.uct$savedInput.copy();
            remainder.setCount(this.uct$savedInput.getCount() - 1);
            ((AnvilMenu) (Object) this).getSlot(0).set(remainder);
            this.uct$savedInput = null;
        }
    }
}
