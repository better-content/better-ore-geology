package com.bettercontent.betteroregeology.worldgen;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** A union of tapered, oriented solids. Size is an occupied-volume budget, not a random-walk length. */
public final class OreBody {
    private OreBody() {}

    public static boolean interior(Set<BlockPos> rock, BlockPos p) {
        for (Direction d : Direction.values()) if (!rock.contains(p.relative(d))) return false;
        return true;
    }

    public static List<BlockPos> sample(DepositMorphology kind, int budget, int strike, long seed, int type) {
        if (budget < 1 || budget > 16384) throw new IllegalArgumentException("Invalid ore-body budget: " + budget);
        Shape s = new Shape(budget, strike, seed);
        Random r = new Random(seed);
        double drift = r.nextDouble() * 1.6 - .8, bend = r.nextBoolean() ? 1 : -1;
        switch (kind) {
            case BROKEN_STRATIFORM_SEAM -> {
                for (int i=-3;i<=3;i++) {
                    double y=.6*Math.sin(i+drift)+(type==2 && i>0 ? 1.5 : 0);
                    s.lens(i*2,y,i*drift,3.5,1.45+.55*Math.cos(i),3.6-Math.abs(i)*.35);
                    if(type==1 && i>0) s.lens(i*2,y+2.9,i*drift,3,.9,2.5);
                }
            }
            case LENTICULAR_OOLITIC_BED -> {
                s.lens(0,0,0,5,2.7,3.5);
                for(int i=1;i<=type+1;i++) {int sign=i%2==1?1:-1;
                    s.lens(sign*(4+i),drift*i,bend*i,3.8,1.8+r.nextDouble(),2.6);}
            }
            case BRANCHING_STOCKWORK -> {
                // Two crossings and two independent runs between them (a loop, not a tree).
                for(int sign:new int[]{-1,1}) {
                    double z=sign*(3+r.nextDouble()*2), y=sign*(type+1)*.7;
                    s.run(-5,0,0,0,y,z,1.55,1.25,1.4);
                    s.run(0,y,z,5,drift,0,1.5,1.25,1.4);
                    s.run(0,y,z,sign*3,y+bend*2,z*1.6,1.1,1.05,1.05);
                }
                s.run(-8,-2,-1,8,2,1,1.7,1.6,1.5);
            }
            case STEEP_QUARTZ_LODE -> {
                s.run(-2,-8,-1,2,8,1,3.5,2,1.5);
                s.run(0,0,0,4+type,5,3+drift,1.7,1.6,1.2);
                if(type!=0) s.run(-4,-5,-3,-2,6,-2,1.8,1.5,1.1);
            }
            case DENDRITIC_FRACTURE_VEIN -> {
                s.run(-6,-3,0,6,3,0,1.9,1.8,1.8);
                for(int i=0;i<3+type;i++) {double x=-4+i*1.6,z=(i%2==0?1:-1)*(3+r.nextDouble()*2);
                    s.run(x,x*.5,0,x+2,x*.5+bend,z,1.35,1.35,1.35);
                    s.run(x+2,x*.5+bend,z,x+4,x*.5+2*bend,z*1.2,.9,.9,.9);}
            }
            case STACKED_REPLACEMENT_LENSES -> {
                for(int layer=0;layer<(type==1?3:2);layer++) for(int i=-2;i<=2;i++)
                    s.lens(i*2,layer*3.9+.6*Math.sin(i+drift),layer*bend,3.5,1.3+.4*Math.cos(i),3.2);
            }
            case BRECCIA_PIPE_WITH_RADIAL_DIKES -> {
                s.run(-drift*2,-8,-1,drift*2,8,1,2.3,2.3,2.3);
                for(int i=0;i<3+type;i++) {double a=i*2.4+drift,y=r.nextDouble()*8-4;
                    s.run(0,y,0,6*Math.cos(a),y+bend,6*Math.sin(a),1.3,1,1.3);}
            }
            case LAMINATED_SHALE_STRINGERS -> {
                for(int film=-1;film<=1;film++) for(int i=-3;i<3;i++) {
                    double y=type==1?i*3.5:.9*Math.sin(i+drift), next=type==1?(i+1)*3.5:.9*Math.sin(i+1+drift);
                    s.run(i*2,y+film*.9,film*(1.8+Math.sin(i)),(i+1)*2,next+film*.9,film*(1.8+Math.sin(i+1)),1.7,1.15,1.35);}
            }
            case SHORELINE_STRAND_LENSES -> {
                double thickness = 1.1 + Math.min(1.0, budget / 160.0);
                s.lens(-2, 0, drift, 6.5, thickness, 2.6);
                s.lens(12 + type, (type - 1) * .7, bend * (1.5 + type), 5.2, thickness, 2.3);
                if (type >= 2) s.lens(-13, bend, 2 * drift, 4.1, thickness, 2);
            }
        }
        // Industrial volumes buy additional geological structure, not a magnified small vein.
        // Keep new runs attached to the original graph or bedding plane. Allow only modest
        // isotropic growth after the ordinary-scale template is full.
        for (int i=0, extra=Math.min(8,(budget-1)/300); i<extra; i++) {
            int sign=(i&1)==0?1:-1;
            double side=sign*(3+i/2), x=sign*(4+i/2*2), y=drift*sign;
            switch(kind) {
                case BROKEN_STRATIFORM_SEAM -> s.lens(x,y,side,5,1.35,3.6);
                case LENTICULAR_OOLITIC_BED -> s.lens(x,y,side,5,2.2,3.3);
                case BRANCHING_STOCKWORK -> {
                    s.run(-4,y,side,-1,y+sign,side*2,1.5,1.4,1.6);
                    s.run(-1,y+sign,side*2,4,y,side,1.5,1.4,1.6);
                }
                case STEEP_QUARTZ_LODE -> s.run(x-2,-7,y,x+2,8,2+y,2.3,1.8,1.35);
                case DENDRITIC_FRACTURE_VEIN -> {
                    s.run(x,x*.5,0,x-1,x*.5+2,side*1.8,1.55,1.5,1.55);
                    s.run(x-1,x*.5+2,side*1.8,x+2,x*.5+3,side*2.35,1.1,1.05,1.1);
                }
                case STACKED_REPLACEMENT_LENSES -> s.lens(x,y+3.9*(i%2),side,5,1.45,3.7);
                case BRECCIA_PIPE_WITH_RADIAL_DIKES -> s.run(0,sign*6,sign,drift*3,sign*(12+i),sign*2,2.5,2.3,2.4);
                case LAMINATED_SHALE_STRINGERS -> s.run(-5,y,side,5,y+sign,side*.7,2,1.15,1.4);
                case SHORELINE_STRAND_LENSES -> s.lens(x, y, side, 5, 1.3, 2.9);
            }
        }
        // At ordinary scale a long thin trace can consume the entire budget without a
        // recognizable interior. Give some archetypes a denser local lens/junction in the
        // same continuous density field; don't assign core to any chosen block. A cave can
        // still cut it open and pinnacles / thin end members remain all margin.
        if (budget >= 12 && budget <= 96 && type != 1) {
            s.junctionRadius = kind == DepositMorphology.SHORELINE_STRAND_LENSES ? 1.2 : 1.4 + .16 * s.stretch;
        }
        return s.finish();
    }

    private record Segment(double x,double y,double z,double dx,double dy,double dz,double rx,double ry,double rz) {}
    private static final class Shape {
        final int n; final double scale,cos,sin,stretch,lift,tilt; final long salt;
        final List<Segment> parts=new ArrayList<>();
        double junctionRadius;
        Shape(int n,int strike,long salt){this.n=n;scale=Math.cbrt(n/280.0/(1+.26*Math.min(8,(n-1)/300)));double a=strike*Math.PI/16;
            cos=Math.cos(a);sin=Math.sin(a);this.salt=salt; Random jitter=new Random(~salt);
            stretch=.88+.24*jitter.nextDouble();lift=.9+.22*jitter.nextDouble();tilt=.32*(jitter.nextDouble()-.5);}
        void lens(double x,double y,double z,double rx,double ry,double rz){run(x,y,z,x,y,z,rx,ry,rz);}
        void run(double x,double y,double z,double u,double v,double w,double rx,double ry,double rz){parts.add(new Segment(x*stretch,y*lift+x*tilt,z,(u-x)*stretch,(v-y)*lift+(u-x)*tilt,w-z,rx,ry,rz));}
        List<BlockPos> finish(){
            // Rank by normalized distance to the union. Expand the sampled isosurface until
            // there are enough points; no priority-by-distance-to-origin clipping or random filler.
            Map<BlockPos,Double> ranks=new HashMap<>();
            for(double band=1.3;ranks.size()<n;band*=1.45){
                for(Segment p:parts){
                    double x=(p.x*cos-p.z*sin)*scale,z=(p.x*sin+p.z*cos)*scale,y=p.y*scale;
                    double dx=(p.dx*cos-p.dz*sin)*scale,dz=(p.dx*sin+p.dz*cos)*scale,dy=p.dy*scale;
                    double rx=band*scale*Math.hypot(p.rx*cos,p.rz*sin), rz=band*scale*Math.hypot(p.rx*sin,p.rz*cos), ry=band*scale*p.ry;
                    double u=p.dx/p.rx,v=p.dy/p.ry,w=p.dz/p.rz,den=u*u+v*v+w*w;
                    for(int i=(int)Math.ceil(Math.min(x,x+dx)-rx);i<=Math.max(x,x+dx)+rx;i++)
                        for(int k=(int)Math.ceil(Math.min(z,z+dz)-rz);k<=Math.max(z,z+dz)+rz;k++){
                            double a=((i-x)*cos+(k-z)*sin)/(scale*p.rx),c=(-(i-x)*sin+(k-z)*cos)/(scale*p.rz);
                            for(int j=(int)Math.ceil(Math.min(y,y+dy)-ry);j<=Math.max(y,y+dy)+ry;j++){
                                double b=(j-y)/(scale*p.ry),t=den==0?0:Math.max(0,Math.min(1,(a*u+b*v+c*w)/den));
                                double ex=a-u*t,ey=b-v*t,ez=c-w*t,d=ex*ex+ey*ey+ez*ez;
                                if(d<=band*band) ranks.merge(new BlockPos(i,j,k),d,Math::min);
                            }
                        }
                }
            }
            if(junctionRadius>0){
                for(int i=-2;i<=2;i++)for(int j=-2;j<=2;j++)for(int k=-2;k<=2;k++){
                    double u=i*cos+k*sin,v=-i*sin+k*cos;
                    double density=(u*u/1.3+j*j+v*v)/(junctionRadius*junctionRadius);
                    if(density<=1)ranks.merge(new BlockPos(i,j,k),density-.59,Math::min);
                }
            }
            ranks.put(BlockPos.ZERO,-1.0);
            return ranks.entrySet().stream().sorted(Map.Entry.<BlockPos,Double>comparingByValue().thenComparingLong(e->e.getKey().asLong()^salt)).limit(n).map(Map.Entry::getKey).toList();
        }
    }
}
