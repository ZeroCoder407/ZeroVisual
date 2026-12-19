package com.zerovisual.lidar;

import static com.zerovisual.lidar.TerrainScan.*;

public class TerrainScanTest {
    private static void check(boolean value, String description) {
        if (!value) throw new AssertionError(description);
    }

    public static void main(String[] args) {
        TerrainScan scan = new TerrainScan();
        int[] reads = {0};
        Blocks plain = (x,y,z) -> {
            reads[0]++;
            return y < 0 ? WALL : AIR;
        };
        int peak = 0;
        for (int x=-8; x<0; x++) for (int z=-8; z<0; z++) {
            reads[0]=0;
            scan.sample(plain,(x+.5)/8,(z+.5)/8,0,0,.3,true);
            check(scan.warning()==AIR,"flat ground");
            peak=Math.max(peak,reads[0]);
            check(reads[0]<=288*3,"cache bound");
        }
        Blocks lava = (x,y,z)->z==2 && x==0 && y==0 ? LAVA : plain.at(x,y,z);
        for(int yaw=0;yaw<360;yaw+=45) {
            scan.sample(lava,.5,.5,yaw,0,.25,true);
            check(scan.warning()==LAVA && scan.immediate(),"lava");
            check(scan.distance()==2 && scan.direction()==(8-yaw/45)%8,"bearing "+yaw+" got "+scan.direction());
            check(scan.alternate()>=0,"alternate route");
        }
        scan.sample((x,y,z)->z==1 && y==1 ? WALL : lava.at(x,y,z),.5,.5,0,0,0,true);
        check(!scan.nearby(LAVA) && scan.type(4)==WALL,"occlusion at head");
        scan.sample((x,y,z)->z==1 ? UNKNOWN : lava.at(x,y,z),.5,.5,0,0,.3,true);
        check(scan.warning()==AIR && scan.type(4)==UNKNOWN,"unloaded");
        Blocks cliff=(x,y,z)->z>=2 ? AIR : plain.at(x,y,z);
        scan.sample(cliff,.5,.5,0,0,.25,true);
        check(scan.immediate() && scan.warning()==EDGE && scan.drop(4)==8,"fall");
        scan.sample(cliff,.5,.5,0,0,.25,false);
        check(scan.warning()==AIR,"airborne");
        scan.sample((x,y,z)->z==1 && y==-1 ? AIR : plain.at(x,y,z),.5,.5,0,0,.25,true);
        check(scan.warning()==AIR && scan.drop(4)==1,"step");
        scan.sample((x,y,z)->z==1 && y==-1 ? WATER : plain.at(x,y,z),.5,.5,0,0,.25,true);
        check(scan.type(4)==WATER && scan.warning()==AIR,"water");
        scan.sample((x,y,z)->z==1 ? FIRE : WALL,.5,.5,0,0,.25,true);
        check(scan.warning()==FIRE && scan.alternate()==-1,"trapped");
        scan.sample((x,y,z)->x<0 && y==-1 ? HAZARD : plain.at(x,y,z),.5,.5,0,-.3,0,true);
        check(scan.warning()==HAZARD && scan.direction()==2,"west");
        System.out.println("All checks passed. Peak flat-world block reads: "+peak);
    }
}
