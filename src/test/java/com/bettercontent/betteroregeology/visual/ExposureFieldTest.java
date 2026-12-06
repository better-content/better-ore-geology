package com.bettercontent.betteroregeology.visual;

import com.bettercontent.betteroregeology.worldgen.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

final class ExposureFieldTest {
    @Test void threeStableWholeFaceArrangementsPerRoleAndFamily(){
        for(String f:ExposureField.FAMILIES){
            Set<Integer> slots=new HashSet<>();
            for(int x=-128;x<128;x++){
                BlockPos p=new BlockPos(x,-7,31-x);
                int m=ExposureField.slot(f,p,false), c=ExposureField.slot(f,p,true);
                assertTrue(m>=0&&m<3);assertEquals(m+3,c);assertEquals(c,ExposureState.placedStyle(f,p));
                assertEquals(m,ExposureField.slot(f,new BlockPos(x,-7,31-x),false));slots.add(m);slots.add(c);
            }
            assertEquals(Set.of(0,1,2,3,4,5),slots);
        }
    }
    @Test void bordersNeverDetermineRole(){
        for(int border:List.of(-32,-16,0,16,32))for(String f:ExposureField.FAMILIES){
            var p=new BlockPos(border,1,border);Set<BlockPos> footprint=new HashSet<>();footprint.add(p);
            for(Direction d:Direction.values())footprint.add(p.relative(d));
            assertTrue(OreBody.interior(footprint,p));
            int persisted=ExposureField.slot(f,p,true);
            for(Direction d:Direction.values()){
                footprint.remove(p.relative(d));assertFalse(OreBody.interior(footprint,p));
                assertEquals(ExposureField.slot(f,p,false)+3,persisted);
                footprint.add(p.relative(d));
            }
        }
    }
    @Test void compactJunctionsHaveAttainableInteriorsBeforeTerrainClipping(){
        for(var family:DepositMorphology.values())for(int seed=0;seed<16;seed++){
            var context=new DepositSampleContext(seed,new BlockPos(seed*16,24,-16),seed,18,DepositClass.HOME);
            var body=Set.copyOf(family.sampleArchetype(context,0));assertEquals(18,body.size());
            assertTrue(body.stream().anyMatch(p->OreBody.interior(body,p)),family.toString());
            assertTrue(body.stream().anyMatch(p->!OreBody.interior(body,p)));
        }
    }
}
