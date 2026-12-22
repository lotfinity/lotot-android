package com.fr3ts0n.ecu.gui.androbd;
import java.net.URI;
final class PilotInvitation {
    static boolean valid(String s){return s!=null&&s.matches("[A-Za-z0-9_-]{43}");}
    static String parse(String value){
        if(value==null||value.length()>256)return null;
        try{
            URI u=new URI(value);
            if(!"https".equals(u.getScheme())||!"lototi.lotfinity.tech".equals(u.getRawAuthority())||
                !"/beta/activate".equals(u.getRawPath())||u.getRawQuery()!=null||
                !valid(u.getRawFragment()))return null;
            return u.getRawFragment();
        }catch(Exception e){return null;}
    }
}
