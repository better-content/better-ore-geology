package com.bettercontent.betteroregeology.mixin;

import com.bettercontent.betteroregeology.block.GeologicalOreBlock;
import com.bettercontent.betteroregeology.worldgen.*;
import com.endertech.minecraft.mods.adlods.deposit.Deposit;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Replace only the ore chain. ADLODS still owns occurrence, dimensions, height, indicators and accounting. */
@Pseudo
@Mixin(targets="com.endertech.minecraft.mods.adlods.deposit.Deposit",remap=false)
public abstract class AdlodsBodyMixin {
    @Inject(method="generate(Lnet/minecraft/world/level/WorldGenLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;IZLjava/util/Random;I)I",at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private void betterOre$generate(WorldGenLevel level, BlockPos origin, BlockPos start, int size, boolean forced,
                                    java.util.Random random, int depth, CallbackInfoReturnable<Integer> callback) {
        Deposit deposit=(Deposit)(Object)this;
        String family=null;
        for(var block:deposit.getPlacements().getOreBlocks()) {
            if(!(block instanceof GeologicalOreBlock ore) || (family!=null && !family.equals(ore.family()))) return;
            family=ore.family();
        }
        if(family==null) return;
        var kind=switch(family){
            case "coal_measures" -> DepositMorphology.BROKEN_STRATIFORM_SEAM;
            case "ironstone" -> DepositMorphology.LENTICULAR_OOLITIC_BED;
            case "copper_bloom" -> DepositMorphology.BRANCHING_STOCKWORK;
            case "tin_quartz" -> DepositMorphology.STEEP_QUARTZ_LODE;
            case "brassroot" -> DepositMorphology.DENDRITIC_FRACTURE_VEIN;
            case "evaporite_beds" -> DepositMorphology.STACKED_EVAPORITE_BEDS;
            case "hotstone" -> DepositMorphology.BRECCIA_PIPE_WITH_RADIAL_DIKES;
            case "black_shale" -> DepositMorphology.LAMINATED_SHALE_STRINGERS;
            default -> throw new IllegalStateException("No deposit morphology: "+family);
        };
        if(size<=0){callback.setReturnValue(0);return;}
        var context=new DepositSampleContext(level.getSeed(),start,random.nextLong(),Math.min(16384,size),
                deposit.getName().endsWith("_echo")?DepositClass.ECHO:DepositClass.HOME);
        var result=HostedBodyPlacement.place(level,start,kind.sample(context),family,(p,rock)->
                deposit.isValidPosition(level,p,origin,start,forced) && deposit.canBeReplaced(level,p,origin,start,forced) && !rock.isAir());
        callback.setReturnValue(result.changed());
    }
}
