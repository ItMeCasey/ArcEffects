package com.itmecasey.arceffects.mixin.script;

import com.itmecasey.arceffects.server.script.Triggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The item_use, block_click and block_break triggers. */
// core-bypass: Barely Core has no event for this yet (it has commands, join, start, stop and tick), so this hooks vanilla on every loader
@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeMixin {
    @Shadow
    protected ServerLevel level;

    @Shadow
    @Final
    protected ServerPlayer player;

    @Unique
    private BlockState arceffects$breaking;
    @Unique
    private ItemStack arceffects$tool;

    @Inject(method = "useItem", at = @At("HEAD"))
    private void arceffects$use(ServerPlayer user, Level world, ItemStack stack, InteractionHand hand, CallbackInfoReturnable<InteractionResult> info) {
        Triggers.itemUse(user, stack);
    }

    @Inject(method = "useItemOn", at = @At("HEAD"))
    private void arceffects$useOn(ServerPlayer user, Level world, ItemStack stack, InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<InteractionResult> info) {
        Triggers.itemUse(user, stack);
        if (hand == InteractionHand.MAIN_HAND) {
            Triggers.blockClick(user, stack, hit.getBlockPos(), false);
        }
    }

    /** Called only for a punch, after the game (or Forge, with its reach attribute) has checked that the block is in reach. */
    @Inject(method = "handleBlockBreakAction", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;mayInteract(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/BlockPos;)Z"))
    private void arceffects$punch(BlockPos pos, ServerboundPlayerActionPacket.Action action, Direction face, int maxY, int sequence, CallbackInfo info) {
        Triggers.blockClick(player, player.getMainHandItem(), pos, true);
    }

    @Inject(method = "destroyBlock", at = @At("HEAD"))
    private void arceffects$beforeBreak(BlockPos pos, CallbackInfoReturnable<Boolean> info) {
        arceffects$breaking = level.getBlockState(pos);
        arceffects$tool = player.getMainHandItem().copy();
    }

    @Inject(method = "destroyBlock", at = @At("RETURN"))
    private void arceffects$afterBreak(BlockPos pos, CallbackInfoReturnable<Boolean> info) {
        BlockState was = arceffects$breaking;
        ItemStack tool = arceffects$tool;
        arceffects$breaking = null;
        arceffects$tool = null;
        if (info.getReturnValue() && was != null && !was.isAir()) {
            Triggers.blockBreak(player, tool, pos, was);
        }
    }
}
