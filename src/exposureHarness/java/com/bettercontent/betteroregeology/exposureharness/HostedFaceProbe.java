package com.bettercontent.betteroregeology.exposureharness;

import com.bettercontent.betteroregeology.registry.ModBlocks;
import com.bettercontent.betteroregeology.visual.ExposureState;
import com.mojang.blaze3d.platform.NativeImage;
import java.nio.file.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Checks actual baked atlas pixels, without a resource-pack override or substitute models. */
@Mod.EventBusSubscriber(modid="better_ore_exposure_probe", value=Dist.CLIENT)
public final class HostedFaceProbe {
    private static boolean done;
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e) throws Exception {
        var mc=Minecraft.getInstance();String report=System.getProperty("geology.faceReport");
        if(done||report==null||e.phase!=TickEvent.Phase.END||!(mc.screen instanceof TitleScreen)||mc.getOverlay()!=null)return;
        done=true;
        try {
            int count=0;
            int surfaces = 0;
            for (var def : ModBlocks.oreDefinitions()) {
                var core = ModBlocks.core(def.id());
                for (int slot = 0; slot < 3; slot++) {
                    var file = "textures/block/body/core_" + def.id() + "/core_" + slot + ".png";
                    try (var stream = mc.getResourceManager().open(new ResourceLocation("better_ore_geology", file));
                         var image = NativeImage.read(stream)) {
                        var state = core.defaultBlockState().setValue(ExposureState.STYLE, slot);
                        for (var side : Direction.values()) {
                            var actual = sprite(mc, state, side);
                            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
                                int pixel = image.getPixelRGBA(x, y);
                                if (pixel >>> 24 != 255 || actual.getPixelRGBA(0, x, y) != pixel)
                                    throw new AssertionError("Wrong core pixel " + state + ":" + side);
                            }
                            count++;
                        }
                    }
                }
                checkItem(mc, core.defaultBlockState());
                for (var host : ForgeRegistries.BLOCKS.getValues()) {
                    var id = ForgeRegistries.BLOCKS.getKey(host);
                    if (!id.toString().equals("minecraft:grass_block") && !(id.getNamespace().equals("unearthed")
                            && id.getPath().endsWith("_regolith"))) continue;
                    var variant = com.bettercontent.betteroregeology.compat.ExcavatedVariantSupport.find(def.id(), host.asItem());
                    if (variant == null || variant.substrate() != host) throw new AssertionError("Missing " + id + "/" + def.id());
                    var margin = variant.hostedOre().defaultBlockState();
                    checkItem(mc, margin);
                    boolean grassy = id.getPath().contains("grass");
                    for (int slot = 0; slot < 3; slot++) {
                        var file = "textures/block/body/overlays/" + def.id() + "/margin_" + slot + ".png";
                        try (var stream = mc.getResourceManager().open(new ResourceLocation("better_ore_geology", file));
                             var image = NativeImage.read(stream)) {
                            for (var side : Direction.values()) {
                                var base = quads(mc, host.defaultBlockState(), side);
                                var actual = quads(mc, margin.setValue(ExposureState.STYLE, slot), side);
                                if (grassy) {
                                    if (actual.size() != base.size() + 1 || actual.get(base.size()).isTinted())
                                        throw new AssertionError("Expected untinted top mineral layer on " + margin);
                                    for (int i = 0; i < base.size(); i++) {
                                        if (base.get(i).getTintIndex() != actual.get(i).getTintIndex()
                                                || base.get(i).getSprite() != actual.get(i).getSprite())
                                            throw new AssertionError("Grass layer mismatch " + margin + ":" + side);
                                    }
                                } else if (actual.size() != 1) throw new AssertionError("Unexpected plain soil layers " + margin);
                                for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
                                    int pixel = image.getPixelRGBA(x, y);
                                    if (!grassy && pixel >>> 24 == 0) pixel = base.get(0).getSprite().getPixelRGBA(0, x, y);
                                    if (actual.get(actual.size()-1).getSprite().getPixelRGBA(0, x, y) != pixel)
                                        throw new AssertionError("Wrong surface pixel " + margin + ":" + side);
                                }
                            }
                        }
                    }
                    surfaces++;
                }
            }
            if (surfaces != 315) throw new AssertionError("Expected 315 surface margins, got " + surfaces);
            for(var def:ModBlocks.oreDefinitions()) for(String host:new String[]{"stone","andesite","granite","deepslate","podzol"}) {
                if (host.equals("podzol") && !Boolean.getBoolean("geology.checkLayered")) continue; // SubWild-gated host
                String family=def.id(),id=switch(host){case "podzol"->"excavated_variants:minecraft_podzol_"+family;case "stone"->"better_ore_geology:"+family;case "deepslate"->"better_ore_geology:deepslate_"+family;default->"excavated_variants:"+host+"_"+family;};
                var block=ForgeRegistries.BLOCKS.getValue(new ResourceLocation(id));var rock=ForgeRegistries.BLOCKS.getValue(new ResourceLocation("minecraft",host));
                checkItem(mc, block.defaultBlockState());
                for(int slot=0;slot<3;slot++) {
                    String file="textures/block/body/overlays/"+family+"/margin_"+slot+".png";
                    try(var stream=mc.getResourceManager().open(new ResourceLocation("better_ore_geology",file)); NativeImage overlay=NativeImage.read(stream)) {
                        for(Direction d:Direction.values()) {
                            var actual=sprite(mc,block.defaultBlockState().setValue(ExposureState.STYLE,slot),d);var substrate=sprite(mc,rock.defaultBlockState(),d);int hosts=0;
                            for(int y=0;y<16;y++)for(int x=0;x<16;x++) {int pixel=overlay.getPixelRGBA(x,y);if(pixel>>>24==0){pixel=substrate.getPixelRGBA(0,x,y);hosts++;}
                                if(actual.getPixelRGBA(0,x,y)!=pixel)throw new AssertionError(id+" slot="+slot+" face="+d+" pixel="+x+","+y+" sprite="+actual.contents().name());}
                            if(hosts==0 || hosts==256)throw new AssertionError("margin coverage "+hosts);count++;
                        }
                    }
                }
            }
            int layered=0;
            if (Boolean.getBoolean("geology.checkLayered")) for(var def:ModBlocks.oreDefinitions())for(String host:java.util.List.of("andesite","basalt","blackstone","diorite","granite","obsidian","red_sandstone","sandstone","smooth_red_sandstone","smooth_sandstone","stone")){
                String family=def.id();var rock=ForgeRegistries.BLOCKS.getValue(new ResourceLocation("subwild:molten_"+host));
                var block=ForgeRegistries.BLOCKS.getValue(new ResourceLocation("excavated_variants:subwild_molten_"+host+"_"+family));
                for(int slot=0;slot<3;slot++)try(var stream=mc.getResourceManager().open(new ResourceLocation("better_ore_geology","textures/block/body/overlays/"+family+"/margin_"+slot+".png"));NativeImage overlay=NativeImage.read(stream)){
                    for(var d:Direction.values()){
                        var expected=quads(mc,rock.defaultBlockState(),d);var ore=quads(mc,block.defaultBlockState().setValue(ExposureState.STYLE,slot),d);
                        if(expected.size()!=2 || ore.size()!=2)throw new AssertionError(family+" layered host faces "+expected.size()+"/"+ore.size());
                        for(int frame=0;frame<3;frame++)for(int x=0;x<16;x++)for(int y=0;y<16;y++){
                            int local=overlay.getPixelRGBA(x,y);if(local>>>24==0)local=over(expected,frame,x,y);
                            if(over(ore,frame,x,y)!=local){
                                var id=new ResourceLocation("excavated_variants","models/block/subwild_molten_"+host+"_"+family+"_0.json");
                                var model=mc.getResourceManager().getResource(id);if(model.isPresent())try(var stream2=model.get().open()){Files.write(Path.of(report+".json"),stream2.readAllBytes());}
                                throw new AssertionError(family+" "+host+" frame="+frame+" layered host mismatch: slot="+slot+" "+d+" pixel="+x+","+y+" actual="+Integer.toHexString(over(ore,frame,x,y))+" expected="+Integer.toHexString(local)+" ore="+describe(ore,x,y)+" host="+describe(expected,x,y));
                            }
                        }layered++;
                    }
                }
            }
            Files.writeString(Path.of(report),"PASS: "+count+" baked faces, every base-mip pixel checked against mineral overlay and real host. Layered SubWild faces checked: "+layered+". Surface pairs: "+surfaces+".\n");
        } catch(Throwable t){Files.writeString(Path.of(report),"FAIL: "+t+"\n");throw t;}finally{mc.stop();}
    }
    private static void checkItem(Minecraft mc, BlockState state) {
        var stack = new net.minecraft.world.item.ItemStack(state.getBlock());
        var model = mc.getItemRenderer().getModel(stack, null, null, 0);
        for (Direction side : Direction.values()) {
            var item = model.getQuads(null, side, RandomSource.create(0), ModelData.EMPTY, null);
            var block = quads(mc, state.setValue(ExposureState.STYLE, 0), side);
            if (item.isEmpty() || item.size() != block.size()) throw new AssertionError("Wrong inventory layers " + state);
            for (int i = 0; i < item.size(); i++) {
                if (item.get(i).getSprite() != block.get(i).getSprite() || item.get(i).isTinted() != block.get(i).isTinted())
                    throw new AssertionError("Wrong inventory sprite " + state + ":" + side);
            }
        }
    }
    private static java.util.List<net.minecraft.client.renderer.block.model.BakedQuad> quads(Minecraft mc,BlockState state,Direction side){return mc.getBlockRenderer().getBlockModel(state).getQuads(state,side,RandomSource.create(0),ModelData.EMPTY,null);}
    private static String describe(java.util.List<net.minecraft.client.renderer.block.model.BakedQuad> q,int x,int y){return q.stream().map(v->v.getSprite().contents().name()+"="+Integer.toHexString(v.getSprite().getPixelRGBA(0,x,y))).toList().toString();}
    private static int over(java.util.List<net.minecraft.client.renderer.block.model.BakedQuad> layers,int frame,int x,int y){
        return com.bettercontent.betteroregeology.compat.exposure.ExposureComposite.over(layers.get(0).getSprite().getPixelRGBA(frame,x,y),layers.get(1).getSprite().getPixelRGBA(frame,x,y));
    }
    private static TextureAtlasSprite sprite(Minecraft mc,BlockState state,Direction side){
        var quads=quads(mc,state,side);
        if(quads.size()!=1)throw new AssertionError(state+" has "+quads.size()+" face quads");return quads.get(0).getSprite();
    }
}
