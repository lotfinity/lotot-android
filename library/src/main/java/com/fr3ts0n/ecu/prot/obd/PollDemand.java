package com.fr3ts0n.ecu.prot.obd;

import java.util.*;

/** Read-only standard Mode 01 demand. No command strings or write services accepted. */
public final class PollDemand {
    public static final long LEASE_MS=30_000;
    public record Measurement(int pid,String label,String mnemonic) {}
    public static final Map<String,Measurement> MEASUREMENTS=Map.of(
        "rpm",new Measurement(0x0C,"Engine RPM","engine_speed"),
        "speed",new Measurement(0x0D,"Vehicle speed","vehicle_speed"),
        "coolant",new Measurement(0x05,"Coolant temperature","engine_coolant_temperature"),
        "map",new Measurement(0x0B,"Intake manifold pressure","intake_manifold_pressure"),
        "maf",new Measurement(0x10,"Mass airflow","mass_airflow"),
        "voltage",new Measurement(0x42,"ECU voltage","ecu_voltage"),
        "fuel_rate",new Measurement(0x5E,"Engine fuel rate","engine_fuel_rate"),
        "load",new Measurement(0x04,"Calculated engine load","engine_load_calculated"),
        "iat",new Measurement(0x0F,"Intake air temperature","intake_air_temperature"),
        "throttle",new Measurement(0x11,"Throttle position","throttle_position_abs"));
    private static final Set<Integer> SAFETY=Set.of(0x01,0x05,0x0C,0x0D,0x42);
    private Set<Integer> view=Set.of(), ai=Set.of();
    private long expiry;
    private long generation;
    private String token="";
    public synchronized long generation(){return generation;}
    public synchronized void reset(){generation++;view=Set.of();revoke();}
    public synchronized void revoke(){ai=Set.of();expiry=0;token="";}
    public synchronized boolean release(String owner,long now){if(!active(owner,now))return false;revoke();return true;}
    public synchronized boolean setView(Set<Integer> ids,Set<Integer> supported){
        if(ids==null||ids.size()>64||!supported.containsAll(ids))return false;
        view=Set.copyOf(ids);return true;
    }
    public synchronized String grant(List<String> ids,Set<Integer> supported,long now){
        if(ids==null||ids.isEmpty()||ids.size()>3||new HashSet<>(ids).size()!=ids.size()||!token.isEmpty()&&now<expiry)return null;
        Set<Integer> p=new HashSet<>();
        for(String id:ids){Measurement m=MEASUREMENTS.get(id);if(m==null||!supported.contains(m.pid()))return null;p.add(m.pid());}
        ai=Set.copyOf(p);expiry=now+LEASE_MS;token=UUID.randomUUID().toString();return token;
    }
    public synchronized boolean active(String id,long now){expire(now);return id!=null&&!token.isEmpty()&&token.equals(id);}
    private void expire(long now){if(!token.isEmpty()&&now>=expiry)revoke();}
    public synchronized Set<Integer> effective(Set<Integer> supported,long now){
        expire(now);
        if(view.isEmpty()&&ai.isEmpty())return Set.copyOf(supported);
        Set<Integer> result=new HashSet<>(SAFETY);result.addAll(view);result.addAll(ai);result.retainAll(supported);return result.isEmpty()?Set.copyOf(supported):Set.copyOf(result);
    }
    public synchronized Set<Integer> priority(long now){expire(now);return ai;}
}
