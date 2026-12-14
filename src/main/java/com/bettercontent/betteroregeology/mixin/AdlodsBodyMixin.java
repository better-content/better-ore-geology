package com.bettercontent.betteroregeology.mixin;

import com.bettercontent.betteroregeology.block.GeologicalOreBlock;
import com.bettercontent.betteroregeology.worldgen.*;
import com.endertech.minecraft.mods.adlods.deposit.Deposit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.WorldGenLevel;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Replace the ore chain and return its actual write count for ADLODS accounting and indicators. */
@Pseudo
@Mixin(targets="com.endertech.minecraft.mods.adlods.deposit.Deposit",remap=false)
public abstract class AdlodsBodyMixin {
    // Do not broaden the pack's shared ADLODS tag (also used by oil and vanilla gems).
    @Unique private static final TagKey<Block> betterOre$surfaceHosts = TagKey.create(Registries.BLOCK,
            new ResourceLocation("better_ore_geology", "surface_margin_hosts"));

    @Inject(method="generate(Lnet/minecraft/world/level/WorldGenLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;IZLjava/util/Random;I)I",at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private void betterOre$generate(WorldGenLevel level, BlockPos origin, BlockPos start, int size, boolean forced,
                                    java.util.Random random, int depth, CallbackInfoReturnable<Integer> callback) {
        Deposit deposit=(Deposit)(Object)this;
        String family=null;
        boolean mixed = false;
        boolean ghostpitch = false;
        for(var block:deposit.getPlacements().getOreBlocks()) {
            if (!(block instanceof GeologicalOreBlock ore)) {
                mixed = true;
                continue;
            }
            if (ore.family().equals("embercrown")) {
                callback.setReturnValue(0);
                return;
            }
            ghostpitch |= ore.family().equals("ghostpitch");
            mixed |= family != null && !family.equals(ore.family());
            family = ore.family();
        }
        if (mixed && ghostpitch) callback.setReturnValue(0);
        if (mixed) return;
        if(family==null) return;
        var kind=switch(family){
            case "coal_measures" -> DepositMorphology.BROKEN_STRATIFORM_SEAM;
            case "ironstone" -> DepositMorphology.LENTICULAR_OOLITIC_BED;
            case "copper_bloom" -> DepositMorphology.BRANCHING_STOCKWORK;
            case "tin_quartz" -> DepositMorphology.STEEP_QUARTZ_LODE;
            case "brassroot" -> DepositMorphology.DENDRITIC_FRACTURE_VEIN;
            case "highland_skarn" -> DepositMorphology.STACKED_REPLACEMENT_LENSES;
            case "ghostpitch" -> DepositMorphology.BRECCIA_PIPE_WITH_RADIAL_DIKES;
            case "black_shale" -> DepositMorphology.LAMINATED_SHALE_STRINGERS;
            default -> throw new IllegalStateException("No deposit morphology: "+family);
        };
        if(size<=0){callback.setReturnValue(0);return;}
        var context=new DepositSampleContext(level.getSeed(),start,random.nextLong(),Math.min(16384,size),
                deposit.getName().endsWith("_echo")?DepositClass.ECHO:DepositClass.HOME);
        var result=HostedBodyPlacement.place(level,context,kind,family,(p,rock)->
                deposit.isValidPosition(level,p,origin,start,forced) && !rock.isAir()
                        && (deposit.canBeReplaced(level,p,origin,start,forced) || rock.is(betterOre$surfaceHosts)));
        callback.setReturnValue(result.changed());
    }
}
