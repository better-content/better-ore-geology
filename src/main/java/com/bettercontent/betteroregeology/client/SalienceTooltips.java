package com.bettercontent.betteroregeology.client;

import com.bettercontent.betteroregeology.RealisticOresMod;
import com.bettercontent.betteroregeology.salience.SalienceAspect;
import com.bettercontent.betteroregeology.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Arrays;

@Mod.EventBusSubscriber(modid = RealisticOresMod.MOD_ID, value = Dist.CLIENT)
public final class SalienceTooltips {
    private static final ResourceLocation ASPECT_FONT = new ResourceLocation(RealisticOresMod.MOD_ID, "aspects");
    private static final ResourceLocation DEFAULT_FONT = new ResourceLocation("minecraft", "default");
    private SalienceTooltips() {}

    @SubscribeEvent
    public static void append(ItemTooltipEvent event) {
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(event.getItemStack().getItem());
        if (id == null || !id.getNamespace().equals(RealisticOresMod.MOD_ID)) return;
        Identity identity = Identity.fromItemPath(id.getPath());
        if (identity == null) return;

        event.getToolTip().add(Component.literal(identity.badge()).withStyle(style -> style.withFont(ASPECT_FONT))
                .append(Component.literal(" ").withStyle(style -> style.withFont(DEFAULT_FONT)))
                .append(Component.literal(identity.aspect.glyph() + " " + identity.aspect.label())
                        .withStyle(style -> style.withFont(DEFAULT_FONT).withColor(identity.aspect.color()))));
        event.getToolTip().add(Component.literal(identity.promise).withStyle(ChatFormatting.GRAY));
        if (Screen.hasShiftDown()) {
            if (ModItems.usesPackNuggets()) {
                event.getToolTip().add(Component.literal("Sifting: ").withStyle(ChatFormatting.WHITE)
                        .append(Component.literal(identity.packProducts()).withStyle(ChatFormatting.GRAY)));
                return;
            }
            event.getToolTip().add(Component.literal("Immediate: ").withStyle(ChatFormatting.WHITE)
                    .append(Component.literal(identity.immediate).withStyle(ChatFormatting.GRAY)));
            event.getToolTip().add(Component.literal("Refines: ").withStyle(ChatFormatting.WHITE)
                    .append(Component.literal(identity.refines).withStyle(ChatFormatting.GRAY)));
        } else {
            event.getToolTip().add(Component.literal("Hold Shift for assay summary").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    enum Identity {
        GHOSTPITCH(SalienceAspect.POWER, "ghostpitch", "Violent heat and heavy power.",
                "hot to step on.", "uranium fuel."),
        EMBERCROWN(SalienceAspect.POWER, "embercrown", "Violent heat and heavy power.",
                "hot to step on and yields magma.", "thorium fuel and structural metals."),
        COPPER_BLOOM(SalienceAspect.MOTION, "copper_bloom", "Responsive metal for fast mechanisms.",
                "copper.", "sulfur, iron, and traces of gold."),
        TIN_QUARTZ(SalienceAspect.POWER, "tin_quartz", "Toolmaking crystal rock for productive industry.",
                "tin and quartz.", "specialized routes reveal gems and aluminum."),
        BRASSROOT(SalienceAspect.MOTION, "brassroot", "Brasswork for moving machines and transport.",
                "zinc for brass.", "lead, cadmium, and traces of silver."),
        COAL_MEASURES(SalienceAspect.ENDURANCE, "coal_measures", "Stored fuel for long-running work.",
                "combustible coal chunks.", "clean coal with traces of iron."),
        IRONSTONE(SalienceAspect.ENDURANCE, "ironstone", "Dense metal for durable tools and structures.",
                "iron.", "nickel-bearing iron concentrate."),
        HIGHLAND_SKARN(SalienceAspect.ENDURANCE, "highland_skarn", "High mountain ore for wear-resistant tooling and alloys.",
                "tungsten concentrate from dry sifting.", "molybdenum concentrate from wet andesite sifting or pressure separation."),
        BLACK_SHALE(SalienceAspect.CONTROL, "black_shale", "Carbon-rich shale carrying redstone and soul minerals.",
                "redstone from dry sifting.", "soul sand and traces of copper, sulfur, iron, and gold.");

        final SalienceAspect aspect;
        final String family;
        final String promise;
        final String immediate;
        final String refines;

        Identity(SalienceAspect aspect, String family, String promise, String immediate, String refines) {
            this.aspect = aspect;
            this.family = family;
            this.promise = promise;
            this.immediate = immediate;
            this.refines = refines;
        }

        String badge() { return Character.toString(0xE100 + aspect.badgeSlot()); }

        String packProducts() {
            return switch (this) {
                case COAL_MEASURES -> "Coal + sulfur with wet Andesite.";
                case IRONSTONE -> "Iron nugget + nickel nugget with dry Brass.";
                case COPPER_BLOOM -> "Copper nugget + aluminum with dry Zinc or gold with wet Andesite.";
                case TIN_QUARTZ -> "Tin nugget + quartz with wet Andesite. Wet Brass can also roll a diamond chip (5%).";
                case BRASSROOT -> "Zinc nugget + lead with dry Zinc or silver with wet Andesite.";
                case HIGHLAND_SKARN -> "Tungsten nugget + molybdenum nugget with wet Andesite.";
                case GHOSTPITCH -> "Uranium nugget + lead nugget with wet Brass.";
                case EMBERCROWN -> "Thorium nugget + cobalt nugget with wet Andesite.";
                case BLACK_SHALE -> "Redstone + sand pile with wet Andesite. Haunt sand over soul fire for soul sand.";
            };
        }

        static Identity fromItemPath(String path) {
            return Arrays.stream(values()).filter(identity ->
                    path.equals(identity.family)
                            || path.equals("deepslate_" + identity.family)
                            || path.equals("core_" + identity.family)
                            || path.equals("ore_chunk_" + identity.family)
                            || path.equals("small_ore_chunk_" + identity.family)
                            || path.equals("crushed_" + identity.family)).findFirst().orElse(null);
        }
    }
}
