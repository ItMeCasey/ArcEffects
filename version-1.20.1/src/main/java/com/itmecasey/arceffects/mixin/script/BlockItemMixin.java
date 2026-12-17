package com.itmecasey.arceffects.mixin.script;

import com.itmecasey.arceffects.server.script.Triggers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The block_place trigger. */
// core-bypass: Barely Core has no event for this yet (it has commands, join, start, stop and tick), so this hooks vanilla on every loader
@Mixin(BlockItem.class)
public abstract class BlockItemMixin {
    /** The stack as it was: placing the last one empties it. Only touched on the server thread. */
    @Unique
    private ItemStack arceffects$placing;

    @Inject(method = "place", at = @At("HEAD"))
    private void arceffects$before(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> info) {
        if (context.getLevel() instanceof ServerLevel) {
            arceffects$placing = context.getItemInHand().copy();
        }
    }

    @Inject(method = "place", at = @At("RETURN"))
    private void arceffects$after(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> info) {
        if (context.getLevel() instanceof ServerLevel level) {
            ItemStack stack = arceffects$placing;
            arceffects$placing = null;
            if (stack != null && info.getReturnValue().consumesAction()) {
                Triggers.blockPlace(level, context.getPlayer(), stack, context.getClickedPos());
            }
        }
    }
}
