package com.bettercontent.betteroregeology.worldgen;

import java.util.*;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OreBodyTest {
    @Test void shellUsesOnlyActualFaceNeighborsAcrossChunkEdges(){
        var p=new BlockPos(15,10,-16);var body=new HashSet<BlockPos>();
        for(var d:net.minecraft.core.Direction.values())body.add(p.relative(d));
        body.add(p);assertTrue(OreBody.interior(body,p));
        for(var d:net.minecraft.core.Direction.values()) {body.remove(p.relative(d));assertFalse(OreBody.interior(body,p));body.add(p.relative(d));}
    }
    @Test void allIndustrialSizesHaveAnInteriorAndPreserveTheirVolume(){
        for(var m:DepositMorphology.values()) for(int type=0;type<4;type++) for(int budget:new int[]{160,600,1200}) {
            var c=new DepositSampleContext(831274,new BlockPos(15,32,-16),251L+type,budget,DepositClass.HOME);
            var cells=Set.copyOf(m.sampleArchetype(c,type));assertEquals(budget,cells.size());
            long cores=cells.stream().filter(p->OreBody.interior(cells,p)).count();assertTrue(cores>0 && cores<budget,m+" "+type+" "+budget);
        }
    }
}
