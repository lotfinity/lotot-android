package com.fr3ts0n.ecu.gui.androbd;

import java.util.*;

/** Pure native policy. Active operations are confined to the isolated simulator/replay build. */
final class BetaActionPolicy {
    static final Map<String,String> UNITS=Map.of("rpm","rpm","speed","km/h","coolant","°C","map","kPa","maf","g/s","voltage","V","fuel_rate","L/h","load","%","iat","°C","throttle","%");
    static boolean labSource(String s){return "emulator".equals(s)||"dataset_replay".equals(s);}
    static boolean physicalSource(boolean investor,String medium,String source){
        return investor&&Set.of("classic","ble").contains(medium==null?"":medium)&&Set.of("obd_session","unknown","").contains(source==null?"":source);
    }
    static boolean sourceAllowed(String source){return labSource(source)||"obd_session".equals(source);}
    static boolean actionForSource(String source,String kind,List<String> ids,int seconds){
        return sourceAllowed(source)&&(!"obd_session".equals(source)||"scan".equals(kind))&&action(kind,ids,seconds);
    }
    static boolean action(String kind,List<String> ids,int seconds){
        if("scan".equals(kind))return ids.isEmpty()&&seconds==45;
        return "poll".equals(kind)&&seconds>=2&&seconds<=20&&ids.size()>=1&&ids.size()<=3&&new HashSet<>(ids).size()==ids.size()&&UNITS.keySet().containsAll(ids);
    }
    static boolean valueValid(String id,double v){
        if(!Double.isFinite(v))return false;
        double lo=("coolant".equals(id)||"iat".equals(id))?-40:0;
        double hi=switch(id){case "rpm"->16383.75;case "speed","map"->255;case "coolant","iat"->215;case "maf"->655.35;case "voltage"->65.535;case "fuel_rate"->3276.75;case "load","throttle"->100;default->-1;};
        return v>=lo&&v<=hi;
    }
    static boolean fresh(long now,long t){return t>0&&now-t>=-1000&&now-t<=3000;}
    static boolean stationary(long now,long speedAt,double speed,long rpmAt,double rpm){
        return fresh(now,speedAt)&&fresh(now,rpmAt)&&Math.abs(speedAt-rpmAt)<=2000&&speed==0&&Double.isFinite(rpm)&&rpm>=0&&rpm<=2000;
    }
    static boolean sameGrant(String id,String session,String kind,List<String> ids,int seconds,String source,
                             String gId,String gSession,String gKind,List<String> gIds,int gSeconds,String gSource,
                             String grant,long issued,long expiry,long now){
        return id.matches("[a-f0-9]{32}")&&id.equals(gId)&&session.equals(gSession)&&kind.equals(gKind)&&ids.equals(gIds)&&seconds==gSeconds&&source.equals(gSource)&&actionForSource(source,kind,ids,seconds)&&grant.matches("[A-Za-z0-9_-]{43}")&&issued<=now+1000&&issued>=now-10000&&expiry>now&&expiry-issued==(seconds+10)*1000L;
    }
}
