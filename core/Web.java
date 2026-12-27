package app.shipian;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;
import org.json.*;
import org.jsoup.Jsoup;
import org.jsoup.nodes.*;
import static app.shipian.Source.Fail;

/** Public HTTPS links, share pages and byte-preserving direct downloads. */
final class Web {
    static final String PC="Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";
    static final String BILI="B站",KS="快手",NET="网页";
    static final Pattern LINKS=Pattern.compile("(?i)https?://[^\\s\\p{Z}<>\"“”‘’【】《》。，；！、]+|(?<![\\w.@/-])(?:(?:[a-z\\d-]+\\.)*(?:douyin\\.com|iesdouyin\\.com|twitter\\.com|x\\.com|bilibili\\.com|bili2233\\.cn|b23\\.tv|kuaishou\\.com|kuaishou\\.cn|gifshow\\.com|t\\.co))/[^\\s\\p{Z}<>\"“”‘’【】《》。，；！、]+");
    static final Pattern BV=Pattern.compile("(?i)/(?:video/|festival/[^/]+\\?bvid=)?(BV[A-Za-z0-9]{10}|av[0-9]{1,18})(?:[/?#&]|$)");
    static final Pattern PAGE=Pattern.compile("[?&]p=(\\d{1,6})(?:&|$)");
    static final Pattern BARE=Pattern.compile("(?i)^(BV[A-Za-z0-9]{10}|av\\d{1,18})(\\?p=\\d{1,6})?$");
    static final int PAGE_LIMIT=6*1024*1024;
    static final Map<String,String> types=new HashMap<>();
    static {
        String[] formats={"mp4 video/mp4","webm video/webm","m4v video/x-m4v","mov video/quicktime","avi video/x-msvideo","mkv video/x-matroska",
            "mp3 audio/mpeg","m4a audio/mp4","wav audio/wav","ogg audio/ogg","opus audio/opus","flac audio/flac","aac audio/aac",
            "jpg image/jpeg","png image/png","webp image/webp","gif image/gif","avif image/avif","bmp image/bmp","heic image/heic",
            "pdf application/pdf","zip application/zip","rar application/vnd.rar","7z application/x-7z-compressed","gz application/gzip","tar application/x-tar",
            "txt text/plain","csv text/csv","json application/json","xml application/xml","epub application/epub+zip","apk application/vnd.android.package-archive",
            "doc application/msword","ppt application/vnd.ms-powerpoint","xls application/vnd.ms-excel",
            "docx application/vnd.openxmlformats-officedocument.wordprocessingml.document","xlsx application/vnd.openxmlformats-officedocument.spreadsheetml.sheet","pptx application/vnd.openxmlformats-officedocument.presentationml.presentation"};
        for(String item:formats){String[] parts=item.split(" ");types.put(parts[0],parts[1]);}
    }
    static String ext(String name){
        int dot=name.lastIndexOf('.');
        if(dot<0)return "";
        String e=name.substring(dot+1).toLowerCase(Locale.ROOT);
        return e.equals("jpeg")?"jpg":e;
    }
    static String mime(String name){
        String v=types.get(ext(name));return v==null?"application/octet-stream":v;
    }
    static boolean media(String name){String m=mime(name);return m.startsWith("image/")||m.startsWith("audio/")||m.startsWith("video/");}
    static String decode(String s){
        try{return URLDecoder.decode(s.replace("+","%2B"),"UTF-8");}catch(Exception e){return s;}
    }
    static String safe(String name){
        String s=name.replaceAll("[\\p{Cc}\\p{Cf}\\\\/:*?\"<>|]","_").trim().replaceFirst("^\\.+","").replaceFirst("[. ]+$","");
        if(s.isEmpty())s="下载文件";
        if(s.matches("(?i)(con|prn|aux|nul|com[1-9¹²³]|lpt[1-9¹²³]|desktop|autorun)(\\..*)?"))s="_"+s;
        int dot=s.lastIndexOf('.');
        String suffix=dot>0&&s.length()-dot<=18?s.substring(dot):"";
        String base=s.substring(0,s.length()-suffix.length());
        if(base.codePointCount(0,base.length())>106)base=base.substring(0,base.offsetByCodePoints(0,106));
        while((base+suffix).getBytes(StandardCharsets.UTF_8).length>205)base=base.substring(0,base.offsetByCodePoints(base.length(),-1));
        return base+suffix;
    }
    static String name(String path,String disposition,String type,String forced){
        String s=forced;
        if(s.isEmpty()&&disposition!=null){
            Matcher m=Pattern.compile("(?i)(?:^|;)\\s*filename\\*\\s*=\\s*\"?utf-8'[^']*'([^;\"\\r\\n]+)").matcher(disposition);
            if(m.find())s=decode(m.group(1).trim());
            else{
                m=Pattern.compile("(?i)(?:^|;)\\s*filename\\s*=\\s*(?:\"([^\"]+)\"|([^;]+))").matcher(disposition);
                if(m.find())s=m.group(1)==null?m.group(2).trim():m.group(1);
            }
        }
        if(s.isEmpty())s=decode(path.substring(path.lastIndexOf('/')+1));
        s=safe(s);String e=ext(s);
        for(Map.Entry<String,String> ent:types.entrySet())if(ent.getValue().equals(type)){
            if(e.equals(ent.getKey()))break;
            if(e.isEmpty()||e.matches("(?i)php|aspx?|jsp|cgi|bin|html?")||!forced.isEmpty()||media("x."+ent.getKey())||type.equals("application/pdf")){
                if(e.matches("(?i)php|aspx?|jsp|cgi|bin|html?"))s=s.substring(0,s.lastIndexOf('.'));
                s+="."+ent.getKey();
            }
            break;
        }
        if(ext(s).matches("(?i)lnk|url|scf|library-ms|search-ms|website|settingcontent-ms|local|desktop|reg|hta|cmd|bat|ps1|vbs|wsf|js|jse|vbe|scr|pif|com|cpl|msi|exe"))s+=".download";
        return safe(s);
    }
    static String site(String host){
        if(Source.under(host,"kuaishou.com","kuaishou.cn","gifshow.com","v.m.chenzhongtech.com","v.m.chenzhongkj.com"))return KS;
        if(Source.under(host,"bilibili.com","b23.tv","bili2233.cn"))return BILI;
        return NET;
    }
    static URL address(String raw)throws Fail{
        try{
            String v=raw.replaceFirst("(?i)^http://","https://");
            URL url=new URL(v);
            String h=url.getHost().toLowerCase(Locale.ROOT);
            if(!url.getProtocol().equals("https")||url.getUserInfo()!=null||url.getPort()!=-1&&url.getPort()!=443
                ||!h.matches("[a-z0-9][a-z0-9.-]*\\.[a-z]{2,63}")||h.endsWith(".local")||h.endsWith(".localhost")||h.contains("..")
                ||v.matches("(?s).*[\\p{Cc}].*")||v.length()>16384||v.indexOf('\\')>=0)throw new IOException();
            return url;
        }catch(Exception e){throw new Fail("只支持公开的 HTTPS 网站链接");}
    }
    static void publicAddress(URL url)throws IOException{
        for(InetAddress ip:InetAddress.getAllByName(url.getHost())){
            byte[] b=ip.getAddress();int a=b[0]&255,d=b[1]&255;
            if(ip.isAnyLocalAddress()||ip.isLoopbackAddress()||ip.isLinkLocalAddress()||ip.isSiteLocalAddress()||ip.isMulticastAddress()
                ||b.length==4&&(a==0||a>=224||a==100&&d>=64&&d<=127)||b.length==16&&(a&254)==252)
                throw new Fail("不访问本机或内网链接");
        }
    }
    static Source.Link parse(String input)throws Fail{
        String raw=input.trim();
        if(BARE.matcher(raw).matches())raw="https://www.bilibili.com/video/"+raw;
        Matcher matcher=LINKS.matcher(raw.substring(0,Math.min(raw.length(),32000)));
        while(matcher.find()){
            String v=matcher.group().replaceFirst("[.,;!！。)）\\]』》'’]+$","");
            if(!v.contains("://"))v="https://"+v;
            URL url=address(v);String h=url.getHost().toLowerCase(Locale.ROOT);
            if(Source.under(h,"xhslink.com","xhslink.cn","xiaohongshu.com"))throw new Fail("暂不支持此平台，请换一个链接");
            if(Source.under(h,"douyin.com","iesdouyin.com","x.com","twitter.com","t.co"))return Source.social(url.toString());
            return new Source.Link(url.toString(),site(h));
        }
        throw new Fail(Source.BAD);
    }
    static String type(HttpURLConnection c){
        String t=c.getContentType();return t==null?"":t.split(";",2)[0].trim().toLowerCase(Locale.ROOT);
    }
    static class Response implements AutoCloseable{
        final HttpURLConnection c;
        final URL url;
        final BufferedInputStream in;
        final String type;
        Response(HttpURLConnection conn)throws IOException{
            c=conn;url=c.getURL();type=Web.type(c);
            in=new BufferedInputStream(c.getInputStream(),65536);
        }
        byte[] head(int n)throws IOException{in.mark(n+1);byte[] b=Quality.read(in,n);in.reset();return b;}
        boolean html()throws IOException{
            if(type.contains("html"))return true;
            String text=new String(head(512),StandardCharsets.UTF_8).replace("\ufeff","").trim().toLowerCase(Locale.ROOT);
            return text.startsWith("<!doctype html")||text.startsWith("<html")||text.startsWith("<head")||text.startsWith("<script");
        }
        String text()throws IOException{
            byte[] b=Quality.read(in,PAGE_LIMIT+1);
            if(b.length>PAGE_LIMIT)throw new Fail("页面内容过大，请使用文件直链");
            return new String(b,StandardCharsets.UTF_8);
        }
        public void close(){try{in.close();}catch(Exception ignored){}c.disconnect();}
    }
    static boolean hostOK(String site,String host){
        if(site.equals(BILI))return Source.under(host,"bilibili.com","b23.tv","bili2233.cn","bilivideo.com","bilivideo.cn","biliapi.net","biliapi.com","acgvideo.com","hdslb.com","bilivideo.net");
        if(site.equals(KS))return Source.under(host,"kuaishou.com","kuaishou.cn","gifshow.com","v.m.chenzhongtech.com","v.m.chenzhongkj.com","kwimgs.com","yximgs.com","kwaicdn.com","ndcimgs.com","kspkg.com","gifshow.cn","ksapisrv.com","kwaivod.com","ks-cdn.com");
        return true;
    }
    static Response get(String raw,String site,String referer)throws IOException{
        return get(raw,site,referer,null);
    }
    // Stop at the canonical Bilibili URL, without requesting its HTML.
    static Response get(String raw,String site,String referer,String[] canonical)throws IOException{
        URL u=address(raw);
        for(int i=0;i<9;i++){
            if(!hostOK(site,u.getHost().toLowerCase(Locale.ROOT)))throw new Fail("平台跳转到未知网站，已停止下载");
            if(canonical!=null&&Source.under(u.getHost().toLowerCase(Locale.ROOT),"bilibili.com")&&BV.matcher(u.getPath()).find()){
                canonical[0]=u.toString();return null;
            }
            publicAddress(u);
            HttpURLConnection c=(HttpURLConnection)u.openConnection();
            c.setConnectTimeout(12800);c.setReadTimeout(24000);c.setInstanceFollowRedirects(false);
            c.setRequestProperty("Accept-Encoding","identity");
            c.setRequestProperty("User-Agent",site.equals(KS)&&!u.getPath().startsWith("/short-video/")?Source.UA:PC);
            if(referer!=null)c.setRequestProperty("Referer",referer);
            try{
                int n=c.getResponseCode();
                if(n==200)return new Response(c);
                String to=c.getHeaderField("Location");
                if(n>=300&&n<=399&&to!=null){
                    u=address(new URL(u,to).toString());c.disconnect();continue;
                }
                if(n==404||n==410)throw new Fail("链接已失效，或文件不存在");
                if(n==401||n==403||n==412)throw new Fail("网站拒绝访问，请确认链接公开且有效");
                if(n==429)throw new Fail("请求太频繁，请稍后重试");
                throw new Fail("下载失败（HTTP "+n+"）");
            }catch(IOException ex){c.disconnect();throw ex;}
        }
        throw new Fail("链接跳转次数过多");
    }
    static final class Asset{
        final List<String> urls=new ArrayList<>();
        String title,kind,referer;
        Asset(String title,String kind,String ref){this.title=title;this.kind=kind;referer=ref;}
        void add(String s){
            if(s==null||s.isEmpty())return;
            if(s.startsWith("//"))s="https:"+s;
            s=s.replaceFirst("^http://","https://");
            if(s.startsWith("https://")&&!urls.contains(s))urls.add(s);
        }
    }
    interface Events extends Source.Progress {
        void status(String title,String message);
        void saved(String path,String name,String info);
    }
    static void save(Response r,Asset a,Source.Destination dest,Events events)throws Exception{
        if(r.html())throw new Fail("网站返回了网页，请复制公开的文件下载链接");
        long size=r.c.getContentLengthLong();
        byte[] bytes=r.head(65536);
        String t=r.type;
        String sig=new String(bytes,0,Math.min(bytes.length,16),StandardCharsets.ISO_8859_1);
        if(sig.startsWith("#EXTM3U")||t.contains("mpegurl")||t.contains("dash+xml"))throw new Fail("暂不支持分段播放列表，请使用完整文件直链");
        boolean mp4=sig.length()>=8&&sig.substring(4,8).equals("ftyp");
        if(a.kind.equals("video")&&!mp4&&!sig.startsWith("\u001aEß£")&&!(sig.startsWith("RIFF")&&sig.contains("AVI ")))throw new Fail("未获取到完整视频，已停止保存");
        if(mp4&&!t.startsWith("audio/")&&!t.startsWith("image/")&&!t.equals("video/quicktime")){
            if(sig.contains("M4A "))t="audio/mp4";
            else if(sig.contains("avif"))t="image/avif";
            else if(sig.contains("heic"))t="image/heic";
            else t="video/mp4";
        }
        if(sig.startsWith("%PDF-"))t="application/pdf";
        if(sig.startsWith("\u0089PNG"))t="image/png";
        if(sig.startsWith("\u00ff\u00d8\u00ff"))t="image/jpeg";
        if(sig.startsWith("GIF8"))t="image/gif";
        if(sig.startsWith("RIFF")&&sig.contains("WEBP"))t="image/webp";
        if(a.kind.equals("image")&&!t.startsWith("image/"))throw new Fail("未获取到图片");
        if(a.kind.equals("audio")&&!t.startsWith("audio/")&&!t.equals("application/octet-stream"))throw new Fail("未获取到音频文件");
        String disposition=r.c.getHeaderField("Content-Disposition");
        String file=name(r.url.getPath(),disposition,t,a.title);
        if(a.kind.isEmpty()&&disposition==null&&(t.startsWith("text/")||t.contains("json")||t.contains("xml"))
            &&!r.url.getPath().matches("(?i).*\\.(txt|csv|json|xml|md|svg|srt|vtt|log|tsv|ics|css|js|yml|yaml)$"))
            throw new Fail("该链接返回的是文字页面，请使用文件直链");
        if(a.kind.isEmpty()&&mime(file).startsWith("video/")&&ext(file).equals("mp4")&&!mp4)
            throw new Fail("视频地址未返回有效的 MP4");
        if(a.kind.isEmpty()&&t.isEmpty()&&ext(file).isEmpty()&&disposition==null)throw new Fail("无法识别文件类型");
        String info="";
        if(mp4){Quality.Meta meta=Quality.inspect(bytes);if(meta!=null)info=meta.label();}
        events.status(file,"开始下载…");events.tick(0,size);
        String path=dest.save(file,r.in,size,events);
        events.saved(path,file,info);
    }
    static void transfer(String site,List<Asset> assets,Source.Destination dest,Events events)throws Exception{
        if(assets.isEmpty())throw new Fail("没有找到可下载的公开文件");
        int i=0;
        for(Asset asset:assets){
            if(++i>60)throw new Fail("单次最多保存 60 个文件");
            events.tick(0,-1);events.status(asset.title,assets.size()>1?"正在连接 "+i+"/"+assets.size():"正在连接…");
            IOException last=null;boolean ok=false;
            for(String raw:asset.urls){
                events.tick(0,-1);
                boolean[] writing={false};
                try(Response r=get(raw,site,asset.referer)){
                    if(r.html()||asset.kind.equals("video")&&r.type.contains("json"))throw new Fail("视频源已失效，请重新复制分享链接");
                    save(r,asset,(name,in,size,p)->{
                        writing[0]=true;
                        return dest.save(name,in,size,p);
                    },events);ok=true;break;
                }catch(IOException e){if(writing[0]||e instanceof Fail&&e.getMessage().contains("频繁"))throw e;last=e;}
            }
            if(!ok)throw last==null?new Fail("未找到可下载的地址"):last;
        }
    }
    static List<Asset> page(String html,URL base)throws IOException{
        Document d=Jsoup.parse(html,base.toString());
        String ref="https://"+base.getHost()+"/";
        String[] tags={"video[src],video source[src],meta[property=og:video:url],meta[property=og:video:secure_url],meta[property=og:video]",
            "audio[src],audio source[src],meta[property=og:audio],meta[property=og:audio:url]","a[download][href]"};
        for(int i=0;i<tags.length;i++){
            Asset a=new Asset("",i==0?"video":i==1?"audio":"",ref);
            for(Element e:d.select(tags[i])){
                String u=e.absUrl(e.hasAttr("src")?"src":e.hasAttr("href")?"href":"content");
                if(!u.isEmpty()&&!u.matches("(?i).*\\.(?:m3u8|mpd)(?:[?#].*)?")&&!u.equals(base.toString()))a.add(u);
                if(a.urls.size()==4||i==2&&!a.urls.isEmpty())break;
            }
            if(!a.urls.isEmpty())return Collections.singletonList(a);
        }
        throw new Fail("页面未提供可下载的媒体或附件，请复制文件直链");
    }
    static void run(Source.Link link,Source.Destination dest,Events events)throws Exception{
        String site=link.name();
        if(site.equals(BILI)){transfer(site,Sites.bili(link.url),dest,events);return;}
        List<Asset> assets;
        String pageUrl=link.url;
        if(site.equals(KS)){
            // Desktop share pages can be JS-only. Use the public share page for the same work.
            Matcher photo=Pattern.compile("^/(?:short-video|fw/photo)/([A-Za-z0-9_-]{8,40})/?$").matcher(address(link.url).getPath());
            if(photo.matches()&&Source.under(address(link.url).getHost().toLowerCase(Locale.ROOT),"kuaishou.com","kuaishou.cn"))
                pageUrl="https://v.m.chenzhongtech.com/fw/photo/"+photo.group(1);
        }
        try(Response r=get(pageUrl,site,null)){
            if(!r.html()&&!site.equals(KS)){
                save(r,new Asset("","",null),dest,events);return;
            }
            String html=r.text();
            assets=site.equals(KS)?Sites.kuaishou(html):page(html,r.url);
        }
        transfer(site,assets,dest,events);
    }
}
