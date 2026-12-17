package com.fr3ts0n.ecu.prot.obd;
import java.util.*;
import java.util.function.LongSupplier;

/** A short-lived overlay, separate from the user-selected profile. Never sends commands. */
final class EnhancedDemand {
 static final long MAX_MS=20000;
 private final LongSupplier clock;
 private Set<String> keys=Set.of();
 private String token="";
 private long expires;
 EnhancedDemand(){this(()->System.nanoTime()/1_000_000L);}
 EnhancedDemand(LongSupplier clock){this.clock=clock;}
 synchronized String grant(Collection<String> requested, Set<String> allowed, long duration){
  expire();
  if(!token.isEmpty()||requested==null||requested.isEmpty()||requested.size()>3||
    new HashSet<>(requested).size()!=requested.size()||!allowed.containsAll(requested)||duration<2000||duration>MAX_MS)return null;
  keys=Set.copyOf(requested);token=UUID.randomUUID().toString();expires=clock.getAsLong()+duration;return token;
 }
 synchronized boolean active(String t){expire();return t!=null&&!token.isEmpty()&&token.equals(t);}
 synchronized Set<String> keys(){expire();return keys;}
 synchronized boolean release(String t){if(!active(t))return false;clear();return true;}
 synchronized void clear(){keys=Set.of();token="";expires=0;}
 private void expire(){if(!token.isEmpty()&&clock.getAsLong()>=expires)clear();}
}
