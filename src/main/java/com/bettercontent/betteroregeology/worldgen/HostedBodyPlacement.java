package com.bettercontent.betteroregeology.worldgen;

import com.bettercontent.betteroregeology.RealisticOresMod;
import com.bettercontent.betteroregeology.compat.ExcavatedVariantSupport;
import com.bettercontent.betteroregeology.registry.ModBlocks;
import com.bettercontent.betteroregeology.visual.ExposureState;
import com.bettercontent.betteroregeology.visual.ExposureField;
import it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Both generators use the same replaceability snapshot. No neighbor chunk is requested or deferred. */
public final class HostedBodyPlacement {
    static final int SKARN_MIN_Y = 121;
    static final int SKARN_MAX_BUDGET = 40;
    private static final TagKey<Block> EMBERCROWN_SEDIMENTS =
            TagKey.create(Registries.BLOCK, new ResourceLocation("better_ore_geology", "embercrown_sediments"));
    private static final Set<String> MISSING = ConcurrentHashMap.newKeySet();
    private HostedBodyPlacement() {}
    public record Result(int candidates,int unavailable,int placements,int changed) {}
    public static Result place(WorldGenLevel level, DepositSampleContext context, DepositMorphology morphology, String family,
                               BiPredicate<BlockPos,BlockState> eligible) {
        BlockPos origin = context.origin();
        boolean skarn = family.equals("highland_skarn");
        var bounds = switch (family) {
            case "ghostpitch" -> DepositPlacementBounds.GHOSTPITCH;
            case "embercrown" -> DepositPlacementBounds.EMBERCROWN;
            default -> null;
        };
        Long2BooleanOpenHashMap columns = null;
        if (bounds != null) {
            if (!bounds.allowsCenter(level, context)
                    || (level instanceof WorldGenRegion region
                        && (region.getCenter().getChessboardDistance(new ChunkPos(origin)) > 1
                            || !level.ensureCanWrite(origin)))) {
                return new Result(0, 0, 0, 0);
            }
            columns = new Long2BooleanOpenHashMap();
            if (!bounds.allowsColumn(level, origin, columns)) return new Result(0, 0, 0, 0);
        }
        if (skarn && (context.depositClass() != DepositClass.HOME || origin.getY() < SKARN_MIN_Y
                || !level.getLevel().dimension().equals(Level.OVERWORLD))) {
            return new Result(0, 0, 0, 0);
        }
        if (skarn && context.blockBudget() > SKARN_MAX_BUDGET) {
            context = new DepositSampleContext(context.worldSeed(), origin, context.occurrenceSalt(),
                    SKARN_MAX_BUDGET, context.depositClass());
        }
        List<BlockPos> offsets = morphology.sample(context);
        Map<BlockPos,BlockState> footprint = new LinkedHashMap<>();
        int unavailable=0;
        // Keep full geometry across internal chunk seams. On a decorating thread, shift an
        // overhanging tip inward by the minimum distance instead of shearing it off at a chunk
        // plane. Never pull a remote origin into this region or request a neighbor chunk.
        BlockPos anchor=origin;
        if (!offsets.isEmpty() && level instanceof WorldGenRegion region) {
            var center=region.getCenter();
            if(center.getChessboardDistance(new ChunkPos(origin))>1)
                return new Result(offsets.size(),offsets.size(),0,0);
            int minX=0,maxX=0,minZ=0,maxZ=0;
            for(var p:offsets){minX=Math.min(minX,p.getX());maxX=Math.max(maxX,p.getX());
                minZ=Math.min(minZ,p.getZ());maxZ=Math.max(maxZ,p.getZ());}
            if(maxX-minX>=48||maxZ-minZ>=48)return new Result(offsets.size(),offsets.size(),0,0);
            anchor=new BlockPos(net.minecraft.util.Mth.clamp(origin.getX(),center.getMinBlockX()-16-minX,center.getMaxBlockX()+16-maxX),origin.getY(),
                    net.minecraft.util.Mth.clamp(origin.getZ(),center.getMinBlockZ()-16-minZ,center.getMaxBlockZ()+16-maxZ));
        }
        for (BlockPos offset : offsets) {
            BlockPos p=anchor.offset(offset);
            if (skarn && p.getY() < SKARN_MIN_Y) continue;
            if (bounds != null && !bounds.allowsBlockY(p.getY())) continue;
            if (level.isOutsideBuildHeight(p) || !level.ensureCanWrite(p)) { unavailable++; continue; }
            if (bounds != null && !bounds.allowsColumn(level, p, columns)) continue;
            BlockState rock=level.getBlockState(p);
            if (!eligible.test(p,rock)) continue;
            BlockState hosted;
            if (rock.is(Blocks.STONE) || rock.is(Blocks.DEEPSLATE)) {
                hosted=ModBlocks.getBlock(family,rock.is(Blocks.STONE)?"stone":"deepslate").get().withPropertiesOf(rock);
            } else {
                var v=ExcavatedVariantSupport.find(family,rock.getBlock().asItem());
                if (v != null && rock.is(v.substrate())) {
                    hosted = v.hostedOre().withPropertiesOf(rock);
                } else if (bounds == DepositPlacementBounds.EMBERCROWN && rock.is(EMBERCROWN_SEDIMENTS)) {
                    hosted = ModBlocks.getBlock(family, "stone").get().defaultBlockState();
                } else {
                    String pair=family+"/"+rock.getBlock();
                    if (MISSING.add(pair)) RealisticOresMod.LOGGER.warn("No hosted ore for {}; leaving substrate unchanged",pair);
                    continue;
                }
            }
            footprint.put(p,hosted);
        }
        int changed=0;
        for (var e:footprint.entrySet()) {
            var p=e.getKey(); int slot=ExposureField.slot(family,p,OreBody.interior(footprint.keySet(),p));
            if(level.setBlock(p,e.getValue().setValue(ExposureState.STYLE,slot),2)) changed++;
        }
        return new Result(offsets.size(),unavailable,footprint.size(),changed);
    }
}
