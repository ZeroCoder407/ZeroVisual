package com.zerovisual.lidar;

import java.util.Arrays;
import static com.zerovisual.lidar.RayProgram.*;

public final class TerrainScan {
    public static final int AIR=0, WALL=1, WATER=2, LAVA=3, FIRE=4, HAZARD=5, UNKNOWN=6, EDGE=7, STEP=8;
    private static final int SIDE=2*RADIUS+1;
    private static final int LIMIT=RADIUS*UNITS;
    private static final int OCTANT=DIRECTIONS/8;

    public interface Blocks {
        int at(int x, int y, int z);
    }

    private final int[] cache=new int[SIDE*SIDE];
    private final int[] kind=new int[DIRECTIONS];
    private final int[] range=new int[DIRECTIONS];
    private final int[] depth=new int[DIRECTIONS];
    private final int[] clearance=new int[DIRECTIONS];
    private Blocks blocks;
    private int heading, motion, warning, alternate;
    private double speed;
    private boolean grounded;

    public void sample(Blocks world, double x, double z, float yaw, double vx, double vz, boolean grounded) {
        this.grounded=grounded;
        heading=wrap((int)Math.round((yaw%360+180)*DIRECTIONS/360.0));
        speed=Math.hypot(vx,vz);
        motion=speed<0.04 ? -1 : bearing(vx,vz);
        Arrays.fill(cache,-1);
        blocks=world;
        try {
            RayProgram.run(this,x,z);
        } finally {
            blocks=null;
        }
    }

    private static int wrap(int index) {
        return Math.floorMod(index,DIRECTIONS);
    }

    private static int bearing(double dx,double dz) {
        return wrap((int)Math.round(Math.atan2(dx,-dz)*DIRECTIONS/(2*Math.PI)));
    }

    private int column(int x,int z) {
        int slot=(z+RADIUS)*SIDE+x+RADIUS;
        if (cache[slot]>=0) return cache[slot];
        int foot=blocks.at(x,0,z);
        if (foot!=AIR) return cache[slot]=foot;
        int head=blocks.at(x,1,z);
        if (head!=AIR) return cache[slot]=head;
        for (int down=1;down<=8;down++) {
            int floor=blocks.at(x,-down,z);
            if (floor==AIR) continue;
            int fall=down-1;
            if (floor==WALL) floor=fall==0 ? AIR : fall>=3 ? EDGE : STEP;
            return cache[slot]=floor | (fall<<8);
        }
        return cache[slot]=EDGE | (8<<8);
    }

    void trace(int ray,int count,long first,long second) {
        int x=0,z=0;
        kind[ray]=AIR;
        depth[ray]=0;
        range[ray]=LIMIT;
        for (int i=0;i<count;i++) {
            int code=(int)((i<8?first:second) >>> ((i&7)*8)) & 255;
            switch (code&3) {
                case 0: x++; break;
                case 1: x--; break;
                case 2: z++; break;
                default: z--;
            }
            int tile=column(x,z);
            if (tile==AIR) continue;
            kind[ray]=tile&255;
            depth[ray]=tile>>>8;
            range[ray]=code>>>2;
            break;
        }
    }

    private static boolean danger(int k) {
        return k==EDGE || k==LAVA || k==FIRE || k==HAZARD;
    }

    private static int separation(int a,int b) {
        int d=Math.abs(a-b);
        return Math.min(d,DIRECTIONS-d);
    }

    void finish() {
        warning=alternate=-1;
        int best=0;
        for (int i=0;i<DIRECTIONS;i++) {
            int k=kind[i], d=range[i];
            int gap=d;

            for (int j=-5;j<=5;j++) gap=Math.min(gap,range[wrap(i+j)]);
            clearance[i]=gap;
            if (!grounded) continue;
            boolean ahead=motion>=0 && separation(i,motion)<=6;
            int horizon=(int)Math.min(5*UNITS,UNITS*(1.25+speed*10));
            if (k==WALL && ahead && d<=UNITS && speed>0.12) {
                if (best<1 || (best==1 && d<range[warning])) { best=1; warning=i; }
            }
            if (!danger(k) || d>(ahead?horizon:2*UNITS)) continue;
            int score=60-d+(ahead?50:0)+(k==LAVA?15:0);
            if (score>best || (score==best && ahead && separation(i,motion)<separation(warning,motion))) {
                best=score;
                warning=i;
            }
        }
        if (warning<0) return;
        best=0;
        for (int oct=0;oct<8;oct++) {
            int ray=wrap(heading+oct*OCTANT);
            if (separation(ray,warning)<OCTANT*2 || clearance[ray]<3*UNITS) continue;

            boolean narrow=false;
            for (int offset=-OCTANT;offset<=OCTANT;offset++) {
                int side=wrap(ray+offset);
                if (range[side]<UNITS && kind[side]!=AIR) { narrow=true; break; }
            }
            if (narrow) continue;
            int score=clearance[ray]*3-separation(ray,heading);
            if (score>best) { best=score; alternate=oct; }
        }
    }

    public int warning() { return warning<0 ? AIR : kind[warning]; }
    public int distance() { return warning<0 ? 0 : Math.max(1,(range[warning]+UNITS-1)/UNITS); }
    public int direction() { return warning<0 ? -1 : wrap(warning-heading+OCTANT/2)/OCTANT; }
    public int alternate() { return alternate; }
    public boolean immediate() {
        return warning>=0 && danger(kind[warning]) && motion>=0 && separation(warning,motion)<=6;
    }

    public int obstacle(double dx,double dz) {
        int i=bearing(dx,dz);
        return grounded && range[i]<=2*UNITS ? kind[i] : AIR;
    }

    public boolean nearby(int type) {
        for (int i=0;i<DIRECTIONS;i++) if (kind[i]==type && range[i]<=2*UNITS) return true;
        return false;
    }

    public int type(int sector) { return kind[sector*OCTANT]; }
    public int drop(int sector) { return depth[sector*OCTANT]; }
    public int wall(int sector) {
        return type(sector)==WALL ? (range[sector*OCTANT]+UNITS/2)/UNITS : 10;
    }
}
