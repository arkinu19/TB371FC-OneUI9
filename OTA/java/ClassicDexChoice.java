package com.idm.fotaagent.enabler.ui.userinit;

final class ClassicDexChoice {
    static final String KEY="tb371fc_classic_dex";
    static final int BAR=0, ICON=1, TEXT=2, STEP=5;
    // The taskbar can only shrink. Its full size is the default.
    private static final int[][] RANGE={{50,100},{60,120},{60,120}};
    final boolean on;
    private final int[] size;
    private ClassicDexChoice(boolean on,int[] size){this.on=on;this.size=size;}

    static ClassicDexChoice read(String s){
        int[] v={100,100,100};
        if(s==null||!s.matches("[01](,[0-9]{2,3}){3}"))return new ClassicDexChoice(false,v);
        String[] p=s.split(",");
        for(int i=0;i<v.length;i++)v[i]=limit(i,Integer.parseInt(p[i+1]));
        return new ClassicDexChoice("1".equals(p[0]),v);
    }
    private static int limit(int which,int n){return Math.max(RANGE[which][0],Math.min(RANGE[which][1],n));}
    int size(int which){return size[which];}
    ClassicDexChoice turn(boolean next){return new ClassicDexChoice(next,size);}
    ClassicDexChoice resize(int which,int percent){
        int[] v=size.clone();v[which]=limit(which,percent);
        return new ClassicDexChoice(on,v);
    }
    String text(){return (on?1:0)+","+size[BAR]+","+size[ICON]+","+size[TEXT];}

    static int steps(int which){return (RANGE[which][1]-RANGE[which][0])/STEP;}
    static int percent(int which,int step){return RANGE[which][0]+step*STEP;}
    static int step(int which,int percent){return Math.round((limit(which,percent)-RANGE[which][0])/(float)STEP);}
}
