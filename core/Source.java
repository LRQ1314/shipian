package app.shipian;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.regex.*;
import org.json.*;

final class Source {
    static final String UA="Mozilla/5.0 (iPhone; CPU iPhone OS 17_1 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1";
    static final Pattern URLS=Pattern.compile("(?i)(?<![a-z0-9._@/-])(?:https?://)?(?:(?:[a-z0-9-]+\\.)*(?:douyin\\.com|iesdouyin\\.com|twitter\\.com|x\\.com)|t\\.co)/[a-z0-9_./?=&#%~+@-]+");
    static final Pattern DY=Pattern.compile("/(?:share/)?video/(\\d{8,21})(?:/|$)|[?&](?:modal_id|aweme_id|item_id)=(\\d{8,21})(?:&|$)");
    static final Pattern X=Pattern.compile("^/(?:[\\w]{1,50}|i/web)/status(?:es)?/(\\d{5,21})(?:/video/([1-9]))?(?:/|$)");
    static final String BAD="请粘贴分享链接或公开的文件直链";
    static final class Fail extends IOException { Fail(String s){super(s);} }
    static final class Link {
        final boolean dou;
        final String url,id,site;
        final int index;
        Link(boolean dou,String url,String id,int index){this.dou=dou;this.url=url;this.id=id;this.index=index;site=null;}
        Link(String url,String site){this.url=url;this.site=site;dou=false;id=null;index=0;}
        String name(){return site!=null?site:dou?"抖音":"X";}
    }
    static final class Clip {
        final String title, url;
        final List<Quality.Stream> choices;
        String quality="";
        Clip(String t,String u){title=t;url=u;choices=null;}
        Clip(String t,List<Quality.Stream> candidates){title=t;choices=candidates;url=candidates.get(0).url;}
    }
    static boolean under(String h,String ... domains){
        for(String d:domains) if(h.equals(d)||h.endsWith("."+d))return true;
        return false;
    }
    static Link parse(String raw)throws Fail{return Web.parse(raw);}
    static Link social(String raw) throws Fail{
        Matcher m=URLS.matcher(raw.substring(0,Math.min(raw.length(),32000)));
        while(m.find()){
            String v=m.group().replaceFirst("(?i)^https?://","").replaceFirst("[.]+$","");
            try{
                URL u=new URL("https://"+v);
                String h=u.getHost().toLowerCase(Locale.ROOT),p=u.getPath();
                if(h.equals("v.douyin.com")||h.equals("t.co")){
                    Matcher sm=Pattern.compile("^/([\\w-]{3,80})/?$").matcher(p);
                    if(sm.matches())return new Link(h.startsWith("v."),"https://"+h+"/"+sm.group(1)+(h.startsWith("v.")?"/":""),null,0);
                } else if (under(h,"douyin.com","iesdouyin.com")){
                    Matcher dm=DY.matcher(p+"?"+u.getQuery());
                    if(!dm.find()){dm=DY.matcher(p);if(!dm.find())continue;}
                    String id=dm.group(1)==null?dm.group(2):dm.group(1);
                    return new Link(true,"https://www.douyin.com/video/"+id,id,0);
                } else if (under(h,"twitter.com","x.com")){
                    Matcher xm=X.matcher(p);
                    if(!xm.find())continue;
                    int no=xm.group(2)==null?0:Integer.parseInt(xm.group(2));
                    return new Link(false,"https://x.com/i/status/"+xm.group(1)+(no==0?"":"/video/"+no),xm.group(1),no);
                }
            }catch(MalformedURLException ignored){}
        }
        throw new Fail(BAD);
    }
    interface Progress { void tick(long count,long total) throws IOException; }
    interface Destination {String save(String name,InputStream in,long size,Progress p)throws Exception;}
    static void checkHost(URL u,boolean dou,boolean media)throws IOException{
        String h=u.getHost().toLowerCase(Locale.ROOT);
        boolean valid=dou?under(h,"douyin.com","iesdouyin.com")||(media&&under(h,"douyinvod.com","douyinpic.com","snssdk.com","amemv.com","bytecdn.cn","bytedance.com","toutiaovod.com","zjcdn.com","byteimg.com","douyinstatic.com"))
                     :media?h.equals("video.twimg.com"):under(h,"x.com","twitter.com","t.co","api.fxtwitter.com");
        if(!valid||!u.getProtocol().equals("https")||u.getUserInfo()!=null||(u.getPort()!=-1&&u.getPort()!=443))throw new Fail("视频地址异常，已停止连接");
    }
    static HttpURLConnection open(URL u,boolean dou,boolean media)throws IOException{
        checkHost(u,dou,media);
        HttpURLConnection c=(HttpURLConnection)u.openConnection();
        c.setInstanceFollowRedirects(false);c.setConnectTimeout(13000);c.setReadTimeout(20000);
        c.setRequestProperty("User-Agent",dou?UA:"Shipian/1.2 (public video saver)");
        c.setRequestProperty("Accept-Encoding","identity");
        if(media)c.setRequestProperty("Referer",dou?"https://www.iesdouyin.com/":"https://x.com/");
        return c;
    }
    static HttpURLConnection follow(String raw,boolean dou,boolean media)throws IOException{
        return follow(raw,dou,media,null);
    }
    static HttpURLConnection follow(String raw,boolean dou,boolean media,String range)throws IOException{
        URL url=new URL(raw);
        for(int i=0;i<7;i++){
            if(dou&&media&&Quality.marked(url))throw new Fail(Quality.NONE);
            HttpURLConnection c=open(url,dou,media);
            if(range!=null){
                c.setRequestProperty("Range",range);
                c.setConnectTimeout(7000);c.setReadTimeout(9000);
            }
            try{
                int status=c.getResponseCode();
                if(status==200||(range!=null&&status==206))return c;
                if(status>=300&&status<400&&c.getHeaderField("Location")!=null){
                    url=new URL(url,c.getHeaderField("Location").replaceFirst("^http://","https://"));
                }else if(status==429)throw new Fail("请求太频繁，请稍后重试");
                else if(status==404)throw new Fail("作品不存在，或当前无法公开访问");
                else if(status==403||status==401)throw new Fail("平台拒绝访问，请检查网络和作品权限");
                else throw new Fail("平台暂时不可用（"+status+"），请稍后重试");
            }catch(IOException e){c.disconnect();throw e;}
            c.disconnect();
        }
        throw new Fail("跳转次数过多，请重新复制链接");
    }
    static Link expand(Link l)throws IOException{
        if(l.id!=null||l.site!=null)return l;
        URL u=new URL(l.url);
        for(int i=0;i<6;i++){
            HttpURLConnection c=open(u,l.dou,false);
            try{
                int status=c.getResponseCode();
                String to=c.getHeaderField("Location");
                if(status<300||status>=400||to==null)break;
                u=new URL(u,to.replaceFirst("^http://","https://"));
                checkHost(u,l.dou,false);
                try{Link next=social(u.toString());if(next.dou==l.dou&&next.id!=null)return next;}catch(Fail ignored){}
            }finally{c.disconnect();}
        }
        throw new Fail("短链接无法展开，请在原应用重新分享视频");
    }
    static String text(String url,boolean dou)throws IOException{
        HttpURLConnection c=follow(url,dou,false);
        try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[16384];int n;
            while((n=in.read(buf))!=-1){
                if(out.size()+n>5*1024*1024)throw new Fail("网页过大，请检查链接");
                out.write(buf,0,n);
            }
            return out.toString("UTF-8");
        }finally{c.disconnect();}
    }
    static JSONObject item(Object o,String id,int depth){
        if(depth>14)return null;
        if(o instanceof JSONObject){
            JSONObject j=(JSONObject)o;
            if(id.equals(j.optString("aweme_id"))&&j.has("video"))return j;
            Iterator<String> it=j.keys();
            while(it.hasNext()){JSONObject found=item(j.opt(it.next()),id,depth+1);if(found!=null)return found;}
        }else if(o instanceof JSONArray){
            JSONArray a=(JSONArray)o;
            for(int i=0;i<a.length();i++){JSONObject found=item(a.opt(i),id,depth+1);if(found!=null)return found;}
        }
        return null;
    }
    static List<Clip> douyin(String html,String id)throws Exception{
        Matcher m=Pattern.compile("_ROUTER_DATA\\s*=\\s*").matcher(html);
        if(!m.find())throw new Fail("抖音未返回公开视频，请换个链接或稍后重试");
        JSONObject j=item(new JSONTokener(html.substring(m.end())).nextValue(),id,0);
        if(j==null)throw new Fail("抖音作品不可用，请确认链接公开且有效");
        if(j.optJSONArray("images")!=null&&j.optJSONArray("images").length()>0)throw new Fail("这条是图文作品，请选择视频");
        JSONObject ctl=j.optJSONObject("video_control");
        if(ctl!=null&&!ctl.optBoolean("allow_download",true))throw new Fail("作者未允许下载");
        JSONObject v=j.optJSONObject("video");
        if(v==null)throw new Fail("未找到可保存的抖音视频");
        if(!j.optBoolean("allow_download",true)||!v.optBoolean("allow_download",true)
            ||j.optInt("allow_download",1)==0||v.optInt("allow_download",1)==0
            ||(ctl!=null&&ctl.optInt("allow_download",1)==0))throw new Fail("作者未允许下载");
        return Collections.singletonList(new Clip(j.optString("desc",""),Quality.candidates(v)));
    }
    static List<Clip> twitter(String data,int index)throws Exception{
        JSONObject tweet=new JSONObject(data).optJSONObject("tweet");
        if(tweet==null||tweet.has("reason"))throw new Fail("帖子已删除或无法公开访问");
        JSONObject media=tweet.optJSONObject("media");
        JSONArray arr=media==null?null:media.optJSONArray("all");
        if(arr==null&&media!=null)arr=media.optJSONArray("videos");
        List<Clip> clips=new ArrayList<>();
        if(arr!=null)for(int i=0;i<arr.length();i++){
            if(index>0&&index!=i+1)continue;
            JSONObject v=arr.optJSONObject(i);
            if(v==null||!v.optBoolean("allow_download",true))continue;
            String best=v.optString("url","");
            if(!best.contains(".mp4"))best="";
            long rate=-1;
            JSONArray opts=v.optJSONArray("formats");
            if(opts!=null)for(int k=0;k<opts.length();k++){
                JSONObject f=opts.optJSONObject(k);
                if(f==null)continue;
                String u=f.optString("url","");
                long b=f.optLong("bitrate",0);
                if(u.contains(".mp4")&&b>rate&&!"hevc".equals(f.optString("codec"))){best=u;rate=b;}
            }
            if(best.startsWith("https://video.twimg.com/"))clips.add(new Clip(tweet.optString("text","").replaceAll("https?://\\S+","").trim(),best));
        }
        if(clips.isEmpty())throw new Fail("帖子里没有可保存的 MP4 视频");
        return clips;
    }
    static List<Clip> resolve(Link l)throws Exception{
        if(!l.dou)return twitter(text("https://api.fxtwitter.com/status/"+l.id,false),l.index);
        String path="/share/video/"+l.id+"/";
        try{return douyin(text("https://www.iesdouyin.com"+path,true),l.id);}
        catch(IOException|JSONException e){
            if(e instanceof Fail && (e.getMessage().contains("作者")||e.getMessage().contains("图文")||e.getMessage().contains("频繁")))throw e;
            return douyin(text("https://www.douyin.com"+path,true),l.id);
        }
    }
    static String name(Link l,Clip v,int no){
        String t=v.title.replaceAll("[\\p{Cntrl}\\\\/:*?\"<>|\\p{Cf}]"," ").replaceAll("\\s+"," ").trim();
        if(t.codePointCount(0,t.length())>30)t=t.substring(0,t.offsetByCodePoints(0,30));
        return l.name()+"_"+(t.isEmpty()?"":t+"_")+l.id+(no>0?"_"+no:"")+".mp4";
    }
    static final long LIMIT=1024L*1024*1024;
    static String save(Link l,Clip video,int no,Destination dest,Progress p)throws Exception{
        List<Quality.Stream> choices=l.dou?Quality.select(video.choices,p):
            Collections.singletonList(new Quality.Stream(video.url,new Quality.Meta(0,0,0)));
        IOException error=null;
        for(Quality.Stream option:choices){
            HttpURLConnection c=null;
            boolean started=false;
            try{
                p.tick(0,-1);
                c=follow(option.url,l.dou,true);
                try(BufferedInputStream in=new BufferedInputStream(c.getInputStream(),65536)){
                    long size=c.getContentLengthLong();
                    if(size>LIMIT)throw new Fail("单条视频超过 1 GB");
                    in.mark(262145);
                    byte[] head=Quality.read(in,65536);
                    in.reset();
                    if(head.length<12||!"ftyp".equals(new String(head,4,4,"US-ASCII")))
                        throw new Fail("返回的文件不是 MP4，已停止保存");
                    Quality.Meta meta=Quality.inspect(head);
                    if(meta==null)meta=option.meta;
                    video.quality=meta.label();
                    started=true;
                    return dest.save(name(l,video,no),in,size,p);
                }
            }catch(IOException e){
                if(started||e instanceof Fail&&e.getMessage().contains("频繁"))throw e;
                error=e;
            }finally{if(c!=null)c.disconnect();}
        }
        throw error==null?new Fail(Quality.NONE):error;
    }
    static void copy(InputStream in,OutputStream out,long size,Progress p)throws IOException{
        long read=0,at=0;int n;byte[] buffer=new byte[65536];
        while((n=in.read(buffer))!=-1){
            read+=n;
            out.write(buffer,0,n);
            long now=System.currentTimeMillis();
            if(now-at>180){p.tick(read,size);at=now;}
        }
        if(size>=0&&read!=size)throw new Fail("传输中断，文件不完整，请重试");
        out.flush();p.tick(read,size);
    }
}
