package com.fr3ts0n.ecu.gui.androbd;

import android.content.Context;
import android.webkit.WebResourceResponse;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Review editions use a virtual HTTPS origin. Only bundled code can access the bridge. */
final class StoreWebPolicy {
    static final String ORIGIN = "https://appassets.androidplatform.net";
    static final String DOCUMENT = ORIGIN + "/lotot/index.html";
    static final String CSP = "default-src 'none'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data: https://tile.openstreetmap.org; font-src 'self' data:; connect-src https://photon.komoot.io https://router.project-osrm.org; frame-src 'none'; child-src 'none'; worker-src 'none'; object-src 'none'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'";
    static boolean isDocument(String url) { return DOCUMENT.equals(url); }
    static String assetPath(String url) {
        if(url==null || !url.startsWith(ORIGIN+"/lotot/"))return null;
        String path=url.substring((ORIGIN+"/").length());
        if(!path.matches("lotot/[A-Za-z0-9_./-]+") || path.contains("..") || path.contains("//"))return null;
        if(!path.matches(".*\\.(html|js|css|png|jpg|jpeg|webp|svg|woff2?|ttf|json|ico)$"))return null;
        return path;
    }
    static boolean isNetworkResource(String url) {
        try {
            URI u=new URI(url);
            if(!"https".equals(u.getScheme())||u.getUserInfo()!=null||u.getPort()!=-1)return false;
            String host=u.getHost(),path=u.getPath();
            if("tile.openstreetmap.org".equals(host))return path.matches("/[0-9]+/[0-9]+/[0-9]+\\.png");
            if("photon.komoot.io".equals(host))return "/api/".equals(path);
            return "router.project-osrm.org".equals(host)&&path.startsWith("/route/v1/driving/");
        }catch(Exception e){return false;}
    }
    static boolean isExternalLink(String url) {
        try {URI u=new URI(url);return "https".equals(u.getScheme())&&u.getHost()!=null&&u.getUserInfo()==null&&!ORIGIN.equals("https://"+u.getHost());}
        catch(Exception e){return false;}
    }
    static WebResourceResponse blocked() {
        return new WebResourceResponse("text/plain","UTF-8",403,"Blocked",Map.of("Cache-Control","no-store"),new ByteArrayInputStream(new byte[0]));
    }
    static WebResourceResponse asset(Context c,String path) {
        try {
            String ext=path.substring(path.lastIndexOf('.')+1).toLowerCase(Locale.ROOT);
            String mime=switch(ext){
                case "html"->"text/html";case "js"->"application/javascript";case "css"->"text/css";
                case "svg"->"image/svg+xml";case "png"->"image/png";case "webp"->"image/webp";
                case "jpg","jpeg"->"image/jpeg";case "woff"->"font/woff";case "woff2"->"font/woff2";
                case "ttf"->"font/ttf";case "json"->"application/json";case "ico"->"image/x-icon";default->"application/octet-stream";
            };
            Map<String,String> headers=new HashMap<>();
            headers.put("Content-Security-Policy",CSP);
            headers.put("X-Content-Type-Options","nosniff");
            headers.put("Cache-Control","no-store");
            return new WebResourceResponse(mime,mime.startsWith("text/")||"js".equals(ext)||"json".equals(ext)?"UTF-8":null,200,"OK",headers,c.getAssets().open(path));
        }catch(Exception e){return blocked();}
    }
}
