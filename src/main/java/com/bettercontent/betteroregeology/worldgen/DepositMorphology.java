package com.bettercontent.betteroregeology.worldgen;

import com.mojang.serialization.Codec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;

/** Regionally coherent strike and seeded local archetype, shared by ordinary and industrial bodies. */
public enum DepositMorphology implements StringRepresentable {
    BROKEN_STRATIFORM_SEAM("broken_stratiform_seam",192,"uneven seam","split benches","fault step","pinch-out"),
    LENTICULAR_OOLITIC_BED("lenticular_oolitic_bed",192,"single lens with satellite","en-echelon pair","shoal chain","offset pods"),
    BRANCHING_STOCKWORK("branching_stockwork",96,"low mesh","inclined crossings","stacked crossings","steep stockwork"),
    STEEP_QUARTZ_LODE("steep_quartz_lode",96,"steep lode","twin lodes","splay","ladder corridor"),
    DENDRITIC_FRACTURE_VEIN("dendritic_fracture_vein",96,"joint fill","fracture feeders","branch fan","replacement tree"),
    STACKED_REPLACEMENT_LENSES("stacked_replacement_lenses",192,"paired lenses","triple lenses","offset lenses","pinched lens"),
    BRECCIA_PIPE_WITH_RADIAL_DIKES("breccia_pipe_with_radial_dikes",48,"crackle pipe","leaning pipe","breccia pods","late fissures"),
    LAMINATED_SHALE_STRINGERS("laminated_shale_stringers",192,"anastomosing films","steep cleavage","folded wisps","compaction drapes"),
    SHORELINE_STRAND_LENSES("shoreline_strand_lenses",96,
            "paired strand lenses","offset swash lenses","broken strand","overlapping drapes");
    public static final Codec<DepositMorphology> CODEC=StringRepresentable.fromEnum(DepositMorphology::values);
    private final String name; private final int provinceScale; private final List<String> archetypes;
    DepositMorphology(String name,int scale,String... archetypes){this.name=name;provinceScale=scale;this.archetypes=List.of(archetypes);}
    @Override public String getSerializedName(){return name;}
    public List<String> archetypes(){return archetypes;}
    private long province(DepositSampleContext c){return mix(c.worldSeed()^((long)ordinal()<<52)^BlockPos.asLong(Math.floorDiv(c.origin().getX(),provinceScale),0,Math.floorDiv(c.origin().getZ(),provinceScale)));}
    private long local(DepositSampleContext c){return mix(province(c)^c.origin().asLong()^c.occurrenceSalt());}
    int structuralStrike(DepositSampleContext c){return Math.floorMod((int)province(c)+(int)Math.floorMod(local(c),3L)-1,32);}
    public int selectArchetype(DepositSampleContext c){
        int[] order={0,1,2,3};var rng=RandomSource.create(province(c));
        for(int i=3;i>0;i--){int j=rng.nextInt(i+1),tmp=order[i];order[i]=order[j];order[j]=tmp;}
        int roll=Math.floorMod(local(c),100);int[] weights=c.depositClass()==DepositClass.HOME?new int[]{40,30,20,10}:new int[]{15,25,30,30};
        for(int i=0;i<4;i++)if((roll-=weights[i])<0)return order[i];throw new AssertionError();
    }
    public List<BlockPos> sample(DepositSampleContext c){return sampleArchetype(c,selectArchetype(c));}
    public List<BlockPos> sampleArchetype(DepositSampleContext c,int type){
        if(type<0||type>=4)throw new IllegalArgumentException("archetype must be in 0..3");
        return OreBody.sample(this,c.blockBudget(),structuralStrike(c),local(c)^mix(type),type);
    }
    private static long mix(long x){x=(x^(x>>>30))*0xbf58476d1ce4e5b9L;x=(x^(x>>>27))*0x94d049bb133111ebL;return x^(x>>>31);}
}
