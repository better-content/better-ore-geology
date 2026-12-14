package com.bettercontent.betteroregeology.salience;

import net.minecraft.resources.ResourceLocation;

import java.util.Arrays;
import java.util.Optional;

/** Nine deposit families retain distinct extraction episodes and familiarity keys. */
public enum DepositIdentity {
    GHOSTPITCH("ghostpitch", SalienceAspect.POWER, "GHOSTPITCH"),
    EMBERCROWN("embercrown", SalienceAspect.POWER, "EMBERCROWN"),
    COPPER_BLOOM("copper_bloom", SalienceAspect.MOTION, "TEMPO"),
    TIN_QUARTZ("tin_quartz", SalienceAspect.POWER, "WORK"),
    BRASSROOT("brassroot", SalienceAspect.MOTION, "MOBILITY"),
    COAL_MEASURES("coal_measures", SalienceAspect.ENDURANCE, "ENDURANCE"),
    IRONSTONE("ironstone", SalienceAspect.ENDURANCE, "ROBUSTNESS"),
    HIGHLAND_SKARN("highland_skarn", SalienceAspect.ENDURANCE, "HIGHLAND_SKARN"),
    BLACK_SHALE("black_shale", SalienceAspect.CONTROL, "CONTROL");

    private final String family;
    private final SalienceAspect aspect;
    private final String familiarityKey;

    DepositIdentity(String family, SalienceAspect aspect, String familiarityKey) {
        this.family = family;
        this.aspect = aspect;
        this.familiarityKey = familiarityKey;
    }

    public String family() { return family; }
    public SalienceAspect aspect() { return aspect; }
    /** Per-deposit cooldown key in player data; independent of the shared aspect. */
    public String familiarityKey() { return familiarityKey; }

    public static Optional<DepositIdentity> fromBlockId(ResourceLocation id) {
        String path = id.getPath();
        return Arrays.stream(values()).filter(identity -> {
            if (id.getNamespace().equals("better_ore_geology")) {
                return path.equals(identity.family) || path.equals("deepslate_" + identity.family)
                        || path.equals("core_" + identity.family);
            }
            return id.getNamespace().equals("excavated_variants") && path.endsWith("_" + identity.family);
        }).findFirst();
    }
}
