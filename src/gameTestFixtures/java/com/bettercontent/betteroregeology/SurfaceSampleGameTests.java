package com.bettercontent.betteroregeology;

import com.bettercontent.betteroregeology.api.event.DepositSurveyEvent;
import com.bettercontent.betteroregeology.block.SurfaceSampleBlock;
import com.bettercontent.betteroregeology.registry.ModBlocks;
import com.bettercontent.betteroregeology.worldgen.DepositClass;
import com.bettercontent.betteroregeology.worldgen.DepositMorphology;
import com.bettercontent.betteroregeology.worldgen.DepositSampleContext;
import com.bettercontent.betteroregeology.worldgen.HostedBodyPlacement;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;

@GameTestHolder("better_ore_geology")
@PrefixGameTestTemplate(false)
public final class SurfaceSampleGameTests {
    public static final class Recorder {
        final ArrayList<DepositSurveyEvent> events = new ArrayList<>();
        @SubscribeEvent public void survey(DepositSurveyEvent event) { events.add(event); }
    }

    @GameTest(templateNamespace = "better_ore_geology", template = "sample", timeoutTicks = 40)
    public static void highlandSkarnClipsTheActualBodyFloor(GameTestHelper helper) {
        var level = helper.getLevel();
        var fixture = helper.absolutePos(new BlockPos(1, 0, 1));
        var origin = new BlockPos(fixture.getX(), 121, fixture.getZ());
        var morphology = DepositMorphology.STACKED_REPLACEMENT_LENSES;
        long salt = 0;
        List<BlockPos> offsets;
        do {
            offsets = morphology.sample(new DepositSampleContext(level.getSeed(), origin, salt++, 40, DepositClass.HOME));
        } while (salt < 64 && offsets.stream().noneMatch(offset -> offset.getY() < 0));
        helper.assertTrue(offsets.stream().anyMatch(offset -> offset.getY() < 0), "fixture must cross the placement floor");
        long occurrenceSalt = salt - 1;
        var stone = Blocks.STONE.defaultBlockState();
        var skarn = ModBlocks.getBlock("highland_skarn", "stone").get();
        var originals = new LinkedHashMap<BlockPos, BlockState>();
        try {
            for (var offset : offsets) {
                var pos = origin.offset(offset);
                originals.put(pos, level.getBlockState(pos));
                level.setBlock(pos, stone, 2);
            }
            var home = new DepositSampleContext(level.getSeed(), origin, occurrenceSalt, 120, DepositClass.HOME);
            var echo = new DepositSampleContext(level.getSeed(), origin, occurrenceSalt, 40, DepositClass.ECHO);
            var below = new DepositSampleContext(level.getSeed(), origin.below(), occurrenceSalt, 40, DepositClass.HOME);
            var wrongDimension = level.getServer().getLevel(Level.NETHER);
            helper.assertTrue(wrongDimension != null, "fixture must have a non-Overworld dimension");
            helper.assertTrue(HostedBodyPlacement.place(wrongDimension, home, morphology, "highland_skarn",
                    (pos, rock) -> rock.is(Blocks.STONE)).candidates() == 0, "Skarn must reject the Nether");
            helper.assertTrue(HostedBodyPlacement.place(level, echo, morphology, "highland_skarn",
                    (pos, rock) -> rock.is(Blocks.STONE)).candidates() == 0, "Skarn must reject echo bodies");
            helper.assertTrue(HostedBodyPlacement.place(level, below, morphology, "highland_skarn",
                    (pos, rock) -> rock.is(Blocks.STONE)).candidates() == 0, "Skarn must reject centers at Y120");
            var result = HostedBodyPlacement.place(level, home, morphology, "highland_skarn",
                    (pos, rock) -> rock.is(Blocks.STONE));
            helper.assertTrue(result.candidates() == 40, "Skarn budget must be capped before sampling");
            helper.assertTrue(result.changed() == offsets.stream().filter(offset -> offset.getY() >= 0).count(),
                    "all eligible blocks above the floor must change");
            var eligible = originals.keySet().stream().filter(p -> p.getY() > 120).collect(java.util.stream.Collectors.toSet());
            for (var pos : originals.keySet()) {
                var expected = com.bettercontent.betteroregeology.worldgen.OreBody.interior(eligible, pos)
                        ? ModBlocks.core("highland_skarn") : skarn;
                helper.assertTrue(level.getBlockState(pos).is(pos.getY() > 120 ? expected : Blocks.STONE),
                        "unexpected Skarn floor result at " + pos);
            }
            helper.succeed();
        } finally {
            originals.forEach((pos, state) -> level.setBlock(pos, state, 2));
        }
    }

    @GameTest(templateNamespace = "better_ore_geology", template = "sample", timeoutTicks = 40)
    public static void collectionHonorsPermissionAndDoesNotLoadChunks(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "sample-reader"));
        var pos = helper.absolutePos(new BlockPos(1, 2, 1));
        player.setPos(pos.getX(), pos.getY(), pos.getZ());
        var recorder = new Recorder();
        MinecraftForge.EVENT_BUS.register(recorder);
        try {
            // Exercise each registered family, not just the first definition. The resource
            // contract separately asserts that the definition set contains exactly nine families.
            helper.assertTrue(ModBlocks.oreDefinitions().size() == 9, "native sample fixture expects nine registered families");
            for (var definition : ModBlocks.oreDefinitions()) {
                var sample = ModBlocks.surfaceSampleEntries().stream()
                        .filter(e -> e.getKey().equals(definition.surfaceSampleBlockId()))
                        .findFirst().orElseThrow().getValue().get();
                var expectedItem = ForgeRegistries.ITEMS.getValue(
                        new ResourceLocation("better_ore_geology", definition.smallOreChunkItemId()));
                for (boolean wet : new boolean[]{false, true}) {
                    var state = sample.defaultBlockState().setValue(SurfaceSampleBlock.WATERLOGGED, wet);
                    level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
                    level.setBlockAndUpdate(pos, state);
                    var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
                    player.getAbilities().mayBuild = false;
                    helper.assertTrue(sample.use(state, level, pos, player, InteractionHand.MAIN_HAND, hit) == InteractionResult.PASS,
                            "without build permission collection must pass");
                    helper.assertTrue(level.getBlockState(pos).equals(state) && recorder.events.isEmpty(), "denied use must preserve sample and emit no event");
                    player.getAbilities().mayBuild = true;
                    var beforeChunks = level.getChunkSource().getLoadedChunksCount();
                    helper.assertTrue(sample.use(state, level, pos, player, InteractionHand.MAIN_HAND, hit) == InteractionResult.CONSUME, "authorized collection consumes interaction");
                    helper.assertTrue(level.getBlockState(pos).is(wet ? Blocks.WATER : Blocks.AIR), "sample must become water or air");
                    var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2));
                    helper.assertTrue(drops.size() == 1 && drops.get(0).getItem().is(expectedItem) && drops.get(0).getItem().getCount() == 1,
                            "one matching small ore chunk must pop into the world");
                    drops.forEach(ItemEntity::discard);
                    helper.assertTrue(player.getInventory().isEmpty(), "collection does not silently fill inventory");
                    helper.assertTrue(level.getChunkSource().getLoadedChunksCount() == beforeChunks, "collection must not load chunks to search for a deposit");
                    helper.assertTrue(recorder.events.size() == 1 && recorder.events.get(0).player() == player
                            && recorder.events.get(0).kind() == DepositSurveyEvent.Kind.SAMPLE_READ
                            && recorder.events.get(0).family().equals(definition.id()), "collection only reports the sampled family, not deposit extraction");
                    recorder.events.clear();
                    player.getPersistentData().remove(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
                }
            }
            helper.succeed();
        } finally {
            MinecraftForge.EVENT_BUS.unregister(recorder);
        }
    }
}
