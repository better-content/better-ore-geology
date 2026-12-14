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
                int slot = ExposureField.slot(f,p);
                assertTrue(slot >= 0 && slot < 3);
                assertEquals(slot, ExposureState.placedStyle(f,p));
                assertEquals(slot, ExposureField.slot(f,new BlockPos(x,-7,31-x)));
                slots.add(slot);
            }
            assertEquals(Set.of(0,1,2), slots);
            assertEquals(slots, Set.copyOf(ExposureState.STYLE.getPossibleValues()));
        }
    }
    @Test void bordersNeverDetermineRole(){
        for(int border:List.of(-32,-16,0,16,32))for(String f:ExposureField.FAMILIES){
            var p=new BlockPos(border,1,border);Set<BlockPos> footprint=new HashSet<>();footprint.add(p);
            for(Direction d:Direction.values())footprint.add(p.relative(d));
            assertTrue(OreBody.interior(footprint,p));
            int persisted=ExposureField.slot(f,p);
            for(Direction d:Direction.values()){
                footprint.remove(p.relative(d));assertFalse(OreBody.interior(footprint,p));
                assertEquals(ExposureField.slot(f,p),persisted);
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
