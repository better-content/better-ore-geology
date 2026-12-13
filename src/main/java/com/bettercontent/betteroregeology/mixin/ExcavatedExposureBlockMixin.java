package com.bettercontent.betteroregeology.mixin;

import com.bettercontent.betteroregeology.block.HeatedOreBlock;
import com.bettercontent.betteroregeology.visual.ExposureState;
import dev.lukebemish.excavatedvariants.impl.data.BaseOre;
import dev.lukebemish.excavatedvariants.impl.data.BaseStone;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraftforge.registries.ForgeRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Adds the shared property before EV constructs its state definition; other ores are untouched. */
// Reviewed upstream source: ExcavatedVariants c9b3ac5c61b1defaf7485b91828dc954c4a0dfe0 (3.0.9).
@Pseudo
@Mixin(targets = "dev.lukebemish.excavatedvariants.impl.ModifiedOreBlock", remap = false)
public abstract class ExcavatedExposureBlockMixin implements com.bettercontent.betteroregeology.compat.ExcavatedBlockMarker {
    @Shadow(remap = false) private static Property<?>[] staticProps;
    @Shadow(remap = false) protected Block target;
    @Shadow(remap = false) protected Block stoneTarget;

    @Inject(method = "setupStaticWrapper(Ldev/lukebemish/excavatedvariants/impl/data/BaseOre;Ldev/lukebemish/excavatedvariants/impl/data/BaseStone;)V",
            at = @At("TAIL"), require = 1, expect = 1, allow = 1, remap = false)
    private static void better_ore_geology$appendExposureProperty(BaseOre ore, BaseStone stone, CallbackInfo callback) {
        Block nativeOre = ForgeRegistries.BLOCKS.getValue(ore.blockId.get(0));
        if (nativeOre == null || ExposureState.family(nativeOre) == null) return;
        if (staticProps == null) throw new IllegalStateException("EV did not initialize native ore properties");
        if (Arrays.asList(staticProps).contains(ExposureState.STYLE)) return;
        Property<?>[] expanded = Arrays.copyOf(staticProps, staticProps.length + 1);
        expanded[staticProps.length] = ExposureState.STYLE;
        staticProps = expanded;
    }

    @Inject(method = {
            "stepOn(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/entity/Entity;)V",
            "m_141947_(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/entity/Entity;)V"},
            at = @At("TAIL"), require = 1, expect = 1, allow = 1, remap = false)
    private void betterOre$hostedHeat(Level level, BlockPos pos, BlockState state, Entity entity, CallbackInfo callback) {
        if (target instanceof HeatedOreBlock ore) {
            ore.stepOn(level, pos, ore.withPropertiesOf(state), entity);
        }
    }

    // EV normally delegates loot with the native ore's *default* state, losing the core distinction.
    @Inject(method={"getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/storage/loot/LootParams$Builder;)Ljava/util/List;",
            "m_49635_(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/storage/loot/LootParams$Builder;)Ljava/util/List;"},
            at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private void betterOre$hostedDrops(BlockState state, net.minecraft.world.level.storage.loot.LootParams.Builder params,
            CallbackInfoReturnable<java.util.List<net.minecraft.world.item.ItemStack>> callback) {
        if (!(target instanceof com.bettercontent.betteroregeology.block.GeologicalOreBlock ore)) return;
        var nativeState=target.withPropertiesOf(state);
        var drops=ore.dropsWithHost(nativeState,params,stoneTarget);
        callback.setReturnValue(drops.stream().map(stack -> {
            if (!stack.is(target.asItem())) return stack;
            var hosted=new net.minecraft.world.item.ItemStack(state.getBlock(),stack.getCount());
            if(stack.hasTag()) hosted.setTag(stack.getTag().copy());
            return hosted;
        }).toList());
    }

    // Explicit development and production selectors: this optional pseudo target has no refmap.
    @Inject(method = {
            "getStateForPlacement(Lnet/minecraft/world/item/context/BlockPlaceContext;)Lnet/minecraft/world/level/block/state/BlockState;",
            "m_5573_(Lnet/minecraft/world/item/context/BlockPlaceContext;)Lnet/minecraft/world/level/block/state/BlockState;"},
            at = @At("RETURN"), cancellable = true, require = 1, expect = 1, allow = 1, remap = false)
    private void better_ore_geology$placeExposure(BlockPlaceContext context, CallbackInfoReturnable<BlockState> callback) {
        String family = target == null ? null : ExposureState.family(target);
        BlockState placed = callback.getReturnValue();
        if (family != null && placed != null && placed.hasProperty(ExposureState.STYLE)) {
            callback.setReturnValue(placed.setValue(ExposureState.STYLE,
                    ExposureState.placedStyle(family, context.getClickedPos())));
        }
    }
}
