package com.idm.fotaagent.enabler.ui.userinit;

final class EdgePolicy {
    enum Feed { IGNORE, BASELINE, NEW, READ }

    static Feed feed(boolean viewed,boolean populated,int started,int latest,
                     String baseline,String current,String incoming){
        if(started!=latest)return Feed.IGNORE;
        if(viewed&&populated)return Feed.READ;
        if(!baseline.equals(current))return Feed.IGNORE;
        if(current.isEmpty()||!populated)return Feed.BASELINE;
        return current.equals(incoming)?Feed.IGNORE:Feed.NEW;
    }

    static int noticeRevision(String raw,boolean mixed){
        return !mixed&&raw!=null&&raw.matches("[1-9][0-9]{0,8}")?Integer.parseInt(raw):0;
    }

    static boolean rom(int installed,int verified,int notified,int checked,boolean official){
        int code=official&&notified!=checked?Math.max(verified,notified):verified;
        return installed>0&&code>installed;
    }
}
