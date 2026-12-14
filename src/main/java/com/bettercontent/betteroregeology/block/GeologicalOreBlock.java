package com.bettercontent.betteroregeology.block;

import org.jetbrains.annotations.Nullable;
import com.bettercontent.betteroregeology.visual.ExposureState;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
    private final @Nullable Block substrate;
    public GeologicalOreBlock(String family, @Nullable Block substrate, Properties properties) {
        super(properties);
        this.family = family;
        this.substrate = substrate;
        registerDefaultState(defaultBlockState().setValue(ExposureState.STYLE, 0));
    }
    public final String family() { return family; }

    public final boolean isCore() { return substrate == null; }
    public final @Nullable Block substrate() { return substrate; }

    @Override public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return dropsWithHost(state, params, substrate);
    }

    /** The native loot table decides whether the ore stays intact. Only a harvested chunk releases its host. */
    public final List<ItemStack> dropsWithHost(BlockState state, LootParams.Builder params, @Nullable Block host) {
        var drops = super.getDrops(state, params);
        if (!isCore() && host != null && drops.size() == 1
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
