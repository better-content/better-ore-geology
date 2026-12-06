package com.bettercontent.betteroregeology.mixin;

import com.bettercontent.betteroregeology.block.GeologicalOreBlock;
import com.mojang.datafixers.util.Pair;
import dev.lukebemish.excavatedvariants.impl.data.BaseOre;
import dev.lukebemish.excavatedvariants.impl.data.BaseStone;
import dev.lukebemish.excavatedvariants.impl.worldgen.OreFound;
import java.util.HashSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Native stone and deepslate are final hosts too. EV's neighbor heuristic would replace a
 * native ore near a rock boundary using the neighboring rock's (role-less) state. Do not
 * change the registry metadata: skip just that second placement, only for our native ores. */
@Pseudo
@Mixin(targets="dev.lukebemish.excavatedvariants.impl.worldgen.OreReplacer",remap=false)
public abstract class ResolvedHostMixin {
    @Redirect(method="modifyChunk",at=@At(value="INVOKE",target="Ldev/lukebemish/excavatedvariants/impl/worldgen/OreFound;excavated_variants$getPair()Lcom/mojang/datafixers/util/Pair;"),require=1,expect=1,allow=1,remap=false)
    private Pair<BaseOre,HashSet<BaseStone>> betterOre$skipAlreadyResolvedHost(OreFound block) {
        return block instanceof GeologicalOreBlock ? null : block.excavated_variants$getPair();
    }
}
