package com.fr3ts0n.ecu.prot.obd;
import java.util.*;

/** Conversation-only, one-use authorization. Permission is never a command. */
public final class PollAuthorization {
 public record Proposal(String surface,List<String> ids,long generation,long expires) {}
 public record Grant(String token,List<String> ids,long generation,long expires) {}
 private Proposal proposal;
 private Grant grant;
 public synchronized boolean offer(String surface,List<String> ids,long generation,long now){
  clear();
  if(surface==null||!surface.matches("[A-Za-z0-9_-]{1,100}")||!valid(ids))return false;
  proposal=new Proposal(surface,List.copyOf(ids),generation,now+120000);return true;
 }
 public static boolean valid(List<String> ids){
  return ids!=null&&!ids.isEmpty()&&ids.size()<=3&&new HashSet<>(ids).size()==ids.size()&&ids.stream().allMatch(PollDemand.MEASUREMENTS::containsKey);
 }
 public synchronized Proposal proposal(String surface,long generation,long now){
  return proposal!=null&&proposal.surface().equals(surface)&&proposal.generation()==generation&&now<proposal.expires()?proposal:null;
 }
 public synchronized Grant approve(Proposal p,long generation,long now){
  if(p==null||!p.equals(proposal)||p.generation()!=generation||now>=p.expires())return null;
  proposal=null;grant=new Grant(UUID.randomUUID().toString(),p.ids(),generation,now+150000);return grant;
 }
 public synchronized Grant claim(String token,List<String> ids,long generation,long now){
  if(grant==null||!grant.token().equals(token)||!grant.ids().equals(ids)||grant.generation()!=generation||now>=grant.expires())return null;
  Grant g=grant;grant=null;return g;
 }
 public synchronized void clear(){proposal=null;grant=null;}
}
