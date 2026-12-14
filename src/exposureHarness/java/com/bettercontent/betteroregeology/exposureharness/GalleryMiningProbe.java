package com.bettercontent.betteroregeology.exposureharness;

import com.bettercontent.betteroregeology.visual.ExposureState;
import com.google.gson.*;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import java.nio.file.*;
import java.util.*;

/** Test-only fixed transect: 16 concurrent 60-second trials, each starting at first contact.
 * Only launch on a disposable copy of the two-host gallery; the test consumes the ore it measures.
 * A two-high drift advances straight through the clue. No search time or omniscient vein chasing.
 */
@Mod.EventBusSubscriber(modid=ExposureServerProbe.MOD_ID)
public final class GalleryMiningProbe {
    private static final List<Trial> trials=new ArrayList<>();
    private static int ticks;
    private static long start;
    private static class Trial {
        final String family, route;
        final FakePlayer player;
        final ServerLevel level;
        final int zEnd;
        BlockPos feet,target;
        int wait,stone,cores,margins,advances;
        float progress;
        Trial(ServerLevel level,JsonObject row,int index) {
            this.level=level;family=row.get("family").getAsString();route=row.get("route").getAsString();
            var c=row.getAsJsonArray("center");int x=c.get(0).getAsInt(),y=c.get(1).getAsInt(),z=c.get(2).getAsInt();zEnd=z+15;
            BlockPos first=null;
            // Select the central approach through the first real ore, moving parallel to +Z.
            for(int k=z-16;k<=zEnd;k++){var p=new BlockPos(x,y,k);if(isOre(p)){first=p;break;}}
            if(first==null)throw new IllegalStateException("No central clue in "+row);
            feet=first.north();level.setBlockAndUpdate(feet,Blocks.AIR.defaultBlockState());level.setBlockAndUpdate(feet.above(),Blocks.AIR.defaultBlockState());
            var profile=new GameProfile(UUID.nameUUIDFromBytes((family+route).getBytes(java.nio.charset.StandardCharsets.UTF_8)),"Gallery"+index);
            player=FakePlayerFactory.get(level,profile);player.setGameMode(GameType.SURVIVAL);player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_PICKAXE));
        }
        boolean isOre(BlockPos p){var b=level.getBlockState(p).getBlock();var key=ForgeRegistries.BLOCKS.getKey(b);return key!=null&&(key.getPath().equals(family)||key.getPath().endsWith("_"+family))&&level.getBlockState(p).hasProperty(ExposureState.STYLE);}
        void tick(){
            if(wait-->0||feet.getZ()>=zEnd)return;
            player.setPos(feet.getX()+.5,feet.getY(),feet.getZ()+.5);player.setOnGround(true);
            if(target==null){target=feet.south();if(level.isEmptyBlock(target))target=target.above();if(level.isEmptyBlock(target)){feet=feet.south();advances++;target=null;wait=4;return;}}
            var state=level.getBlockState(target);progress+=state.getDestroyProgress(player,level,target);if(progress<1)return;
            var bounds=new AABB(target).inflate(1);level.getEntitiesOfClass(ItemEntity.class,bounds).forEach(ItemEntity::discard);
            boolean ore=isOre(target),core=ore&&state.is(com.bettercontent.betteroregeology.registry.ModBlocks.core(family));
            if(!player.gameMode.destroyBlock(target))throw new IllegalStateException("Could not mine "+target);
            if(ore){var expected=ForgeRegistries.ITEMS.getValue(new ResourceLocation("better_ore_geology","ore_chunk_"+family));int drops=level.getEntitiesOfClass(ItemEntity.class,bounds).stream().map(ItemEntity::getItem).filter(s->s.is(expected)).mapToInt(ItemStack::getCount).sum();if(core ? drops < 2 || drops > 4 : drops != 1)throw new IllegalStateException("Unexpected yield at "+target+" from "+state+", tool="+player.getMainHandItem()+", correct="+player.hasCorrectToolForDrops(state)+", ticking="+level.isPositionEntityTicking(target)+", actual="+level.getEntitiesOfClass(ItemEntity.class,bounds).stream().map(ItemEntity::getItem).toList()+", expected="+expected);if(core)cores++;else margins++;}else stone++;
            level.getEntitiesOfClass(ItemEntity.class,bounds).forEach(ItemEntity::discard);target=null;progress=0;wait=5;
        }
        JsonObject report(){var r=new JsonObject();r.addProperty("family",family);r.addProperty("route",route);r.addProperty("core_drops",cores);r.addProperty("margin_drops",margins);r.addProperty("waste_rock_mined",stone);r.addProperty("meters_advanced",advances);return r;}
    }
    @SubscribeEvent public static void start(ServerStartedEvent e) throws Exception {
        if(!Boolean.getBoolean("geology.disposableMiningTrial"))return;
        var rows=JsonParser.parseString(Files.readString(Path.of("COPIED-GALLERY.json"))).getAsJsonArray();if(rows.size()!=16)throw new IllegalArgumentException("Expected 16 fresh gallery bodies");
        for(var r:rows)trials.add(new Trial(e.getServer().overworld(),r.getAsJsonObject(),trials.size()));
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e) throws Exception {
        if(trials.isEmpty()||e.phase!=TickEvent.Phase.END)return;
        // Spawn tickets settle before the far gallery rows become entity-ticking. Mining a
        // merely loaded chunk would test entity admission instead of block drops.
        if(ticks==0){
            for(var trial:trials) for(int z=trial.feet.getZ();z<=trial.zEnd;z++){
                BlockPos p=new BlockPos(trial.feet.getX(),trial.feet.getY(),z);
                if(!trial.level.isPositionEntityTicking(p)||!trial.level.areEntitiesLoaded(new net.minecraft.world.level.ChunkPos(p).toLong()))return;
            }
            start=System.nanoTime();
        }
        for(var trial:trials)trial.tick();if(++ticks!=1200)return;
        JsonObject result=new JsonObject();result.addProperty("ticks",ticks);result.addProperty("elapsed_seconds",(System.nanoTime()-start)/1e9);JsonArray records=new JsonArray();trials.forEach(t->records.add(t.report()));result.add("trials",records);Files.writeString(Path.of("timed-yields.json"),new GsonBuilder().setPrettyPrinting().create().toJson(result));trials.clear();e.getServer().halt(false);
    }
}
