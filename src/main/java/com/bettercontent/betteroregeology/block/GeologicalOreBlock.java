package com.bettercontent.betteroregeology.block;

import com.bettercontent.betteroregeology.registry.ModBlocks;
import com.bettercontent.betteroregeology.visual.ExposureState;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/** Ordinary ore mechanics with a compact, automatically persisted visual style. */
public class GeologicalOreBlock extends Block {
    private final String family;
    public GeologicalOreBlock(String family, Properties properties) {
        super(properties);
        this.family = family;
        registerDefaultState(defaultBlockState().setValue(ExposureState.STYLE, 0));
    }
    public final String family() { return family; }

    @Override public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        Block host = this == ModBlocks.getBlock(family, "deepslate").get() ? Blocks.DEEPSLATE : Blocks.STONE;
        return dropsWithHost(state, params, host);
    }

    /** The native loot table decides whether the ore stays intact. Only a harvested chunk releases its host. */
    public final List<ItemStack> dropsWithHost(BlockState state, LootParams.Builder params, Block host) {
        var drops = super.getDrops(state, params);
        if (host != null && state.getValue(ExposureState.STYLE) < 3 && drops.size() == 1
                && params.getOptionalParameter(LootContextParams.THIS_ENTITY) instanceof Player
                && drops.get(0).is(ForgeRegistries.ITEMS.getValue(ResourceLocation.fromNamespaceAndPath(
                        "better_ore_geology", "ore_chunk_" + family)))) {
            return List.of(drops.get(0), new ItemStack(host));
        }
        return drops;
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ExposureState.STYLE);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(ExposureState.STYLE, ExposureState.placedStyle(family, context.getClickedPos()));
    }
}
