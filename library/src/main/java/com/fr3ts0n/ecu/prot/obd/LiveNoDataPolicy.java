package com.fr3ts0n.ecu.prot.obd;

import java.util.HashMap;
import java.util.Map;
import java.util.Locale;

/** Session-local retry budget for normal Mode01 scalar requests.
 * A valid ELM prompt with NO DATA is not necessarily a lost ECU connection.
 * All clocks here are monotonic; no permanent unsupported classification.
 */
final class LiveNoDataPolicy {
    private static final long LOST_AFTER_MS=5000L, RECOVERY_INTERVAL_MS=10000L;
    private final Map<Integer,Integer> misses=new HashMap<>();
    private final Map<Integer,Long> retryAt=new HashMap<>();
    private long lastPositive=-1L,lastRecovery=-1L,firstMissing=-1L;
    private int consecutive;
    static int pid(String wire){
        if(wire==null||!wire.matches("(?i)01[0-9a-f]{2}1?"))return -1;
        int p=Integer.parseInt(wire.substring(2,4),16);
        return p%32==0?-1:p; // never suppress discovery
    }
    static boolean matchingPositive(String wire,String reply){
        int p=pid(wire);
        return p>=0&&reply!=null&&reply.matches("(?i)41"+String.format(Locale.ROOT,"%02X",p)+"(?:[0-9a-f]{2})+");
    }
    void reset(){misses.clear();retryAt.clear();lastPositive=lastRecovery=firstMissing=-1L;consecutive=0;}
    void positive(int pid,long now){
        if(pid<0)return;
        misses.remove(pid);retryAt.remove(pid);lastPositive=now;consecutive=0;firstMissing=-1L;
    }
    boolean recent(long now){return lastPositive>=0&&now-lastPositive<LOST_AFTER_MS;}
    boolean missing(int pid,long now){
        if(pid<0)return false;
        if(consecutive==0)firstMissing=now;
        consecutive++;
        int n=misses.merge(pid,1,(a,b)->Math.min(4,a+b));
        long[] slow={5000,15000,30000,60000},fast={1000,2000,4000,5000};
        retryAt.put(pid,now+(ObdProt.isRealtimePid(pid)?fast:slow)[n-1]);
        boolean lost=consecutive>=3&&!recent(now)
            && now-(lastPositive>=0?lastPositive:firstMissing)>=LOST_AFTER_MS;
        if(lost&&(lastRecovery<0||now-lastRecovery>=RECOVERY_INTERVAL_MS)){
            lastRecovery=now;return true;
        }
        return false;
    }
    boolean due(int pid,long now){return retryAt.getOrDefault(pid,0L)<=now;}
    long retryAt(int pid){return retryAt.getOrDefault(pid,0L);}
}
