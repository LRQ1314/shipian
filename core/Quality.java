package app.shipian;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;
import org.json.*;

/** Rank the MP4 streams actually available for a public Douyin post. */
final class Quality {
    private static final int WINDOW=65536;
    static final String NONE="未找到可用的无水印视频，未保存";
    static final class Meta {
        final int width,height;
        final long rate;
        Meta(int w,int h,long b){width=w;height=h;rate=b;}
        long pixels(){return (long)width*height;}
        String label(){
            if(pixels()==0)return "";
            return width+"×"+height+(rate>0?String.format(Locale.ROOT," · %.2f Mbps",rate/1e6):"");
        }
    }
    static final class Stream {
        final String url;
        Meta meta;
        Stream(String u,Meta m){url=u;meta=m;}
    }
    // Only use platform playback sources. Never re-encode or crop the author's pixels.
    static boolean marked(URL u){
        String value=u.getFile().toLowerCase(Locale.ROOT);
        return value.contains("playwm")||value.contains("downloadwm")||
            value.matches(".*[?&](?:watermark|wm|is_watermark|with_watermark)=(?:1|true)(?:&.*)?$");
    }
    static boolean flagged(JSONObject j){
        if(j==null)return false;
        for(String k:new String[]{"has_watermark","is_watermark","watermark","with_watermark"})
            if(j.optBoolean(k,false)||j.optInt(k,0)==1)return true;
        return false;
    }
    private static String id(JSONObject obj){
        if(obj==null)return "";
        String id=obj.optString("uri","");
        if(id.matches("[A-Za-z0-9_-]{10,96}"))return id;
        JSONArray list=obj.optJSONArray("url_list");
        if(list!=null)for(int i=0;i<list.length();i++){
            try{
                URL u=new URL(list.optString(i,""));
                Source.checkHost(u,true,true);
                Matcher m=Pattern.compile("[?&]video_id=([A-Za-z0-9_-]{10,96})(?:&|$)").matcher(u.getFile());
                if(m.find())return m.group(1);
            }catch(IOException ignored){}
        }
        return "";
    }
    private static void add(Map<String,Stream> choices,JSONObject addr,long rate){
        if(addr==null||flagged(addr))return;
        JSONArray list=addr.optJSONArray("url_list");
        if(list==null)return;
        for(int i=0;i<list.length();i++){
            try{
                URL u=new URL(list.optString(i,"").replaceFirst("^http://","https://"));
                Source.checkHost(u,true,true);
                if(marked(u)||u.getPath().contains("/download/")||u.getPath().endsWith(".m3u8"))continue;
                if(Source.under(u.getHost(),"snssdk.com","amemv.com")&&!u.getPath().contains("/play/"))continue;
                String key=u.toString();
                if(!choices.containsKey(key))choices.put(key,new Stream(key,new Meta(
                    dimension(addr.optInt("width")),dimension(addr.optInt("height")),Math.max(0,rate))));
                break; // Mirrors of one rendition have identical quality.
            }catch(IOException ignored){}
        }
    }
    static List<Stream> candidates(JSONObject video)throws Source.Fail{
        Map<String,Stream> choices=new LinkedHashMap<>();
        String id=id(video.optJSONObject("play_addr"));
        if(id.isEmpty())id=id(video.optJSONObject("download_addr"));
        if(!id.isEmpty()){
            int shortSide=Math.min(video.optInt("width"),video.optInt("height"));
            String high=shortSide>1440?"2160p":shortSide>1080?"1440p":"1080p";
            for(String level:new String[]{"default",high}){
                String s="https://aweme.snssdk.com/aweme/v1/play/?video_id="+id+"&ratio="+level+"&line=0";
                choices.put(s,new Stream(s,new Meta(0,0,0)));
            }
        }
        JSONArray rates=video.optJSONArray("bit_rate");
        if(rates!=null)for(int i=0;i<rates.length()&&i<32;i++){
            JSONObject r=rates.optJSONObject(i);
            if(r==null||flagged(r))continue;
            for(String k:new String[]{"play_addr","play_addr_h264","play_addr_265"})
                add(choices,r.optJSONObject(k),r.optLong("bit_rate",0));
        }
        for(String k:new String[]{"play_addr","play_addr_h264","play_addr_265","play_addr_bytevc1"})
            add(choices,video.optJSONObject(k),0);
        if(choices.isEmpty())throw new Source.Fail(NONE);
        return new ArrayList<>(choices.values());
    }

    // Parse bounded ISO BMFF boxes. Use the video track, excluding audio and container overhead.
    private static long u32(byte[] b,int i){
        return ((b[i]&255L)<<24)|((b[i+1]&255L)<<16)|((b[i+2]&255L)<<8)|(b[i+3]&255L);
    }
    private static int dimension(int n){return n>0&&n<=32768?n:0;}
    private static int end(byte[] b,int pos,int stop){
        long len=u32(b,pos);
        if(len==0)return stop;
        if(len==1&&pos+16<=stop&&u32(b,pos+8)==0)len=u32(b,pos+12);
        return len<8?pos:(int)Math.min(pos+len,stop);
    }
    private static int child(byte[] b,int pos,int stop,String type){
        while(pos+8<=stop){
            int next=end(b,pos,stop);
            if(next<=pos)return -1;
            if(new String(b,pos+4,4,StandardCharsets.US_ASCII).equals(type))return pos;
            pos=next;
        }
        return -1;
    }
    private static int box(byte[] b,int pos,String type){
        if(pos<0)return -1;
        return child(b,pos+8,end(b,pos,b.length),type);
    }
    private static long videoRate(byte[] b,int mdia){
        int hd=box(b,mdia,"mdhd"),sz=box(b,box(b,box(b,mdia,"minf"),"stbl"),"stsz");
        if(hd<0||sz<0||hd+32>b.length||sz+20>b.length)return 0;
        boolean wide=b[hd+8]==1;
        if(wide&&(hd+40>b.length||u32(b,hd+32)!=0))return 0;
        long scale=u32(b,hd+(wide?28:20)),ticks=u32(b,hd+(wide?36:24));
        long fixed=u32(b,sz+12),count=u32(b,sz+16);
        if(ticks<=0||count>10000000||scale==0)return 0;
        long bytes=fixed*count;
        if(fixed==0){
            if(sz+20+count*4>end(b,sz,b.length))return 0;
            for(int i=0;i<count;i++)bytes+=u32(b,sz+20+4*i);
        }
        return bytes>Source.LIMIT?0:Math.round(bytes*8.0*scale/ticks);
    }
    static Meta inspect(byte[] b){
        int moov=child(b,0,b.length,"moov");
        if(moov<0){
            // Some encoders place moov at the end of the file.
            for(int p=4;p+12<b.length;p++)if(b[p]=='m'&&b[p+1]=='o'&&b[p+2]=='o'&&b[p+3]=='v'
                    &&u32(b,p-4)>=24&&u32(b,p-4)<=b.length-p+4){moov=p-4;break;}
        }
        if(moov<0)return null;
        int stop=end(b,moov,b.length),pos=moov+8;
        while(pos<stop){
            int trak=child(b,pos,stop,"trak");
            if(trak<0)break;
            pos=end(b,trak,stop);
            int h=box(b,trak,"tkhd"),mdia=box(b,trak,"mdia"),handler=box(b,mdia,"hdlr");
            if(h<0||handler<0||handler+20>b.length||u32(b,handler+16)!=0x76696465L)continue;
            int last=end(b,h,b.length);
            if(last<h+92)continue;
            int w=dimension((int)(u32(b,last-8)>>>16)),height=dimension((int)(u32(b,last-4)>>>16));
            if(w>0&&height>0)return new Meta(w,height,videoRate(b,mdia));
        }
        return null;
    }
    static long length(HttpURLConnection c)throws IOException{
        String range=c.getHeaderField("Content-Range");
        if(range!=null)try{return Long.parseLong(range.substring(range.lastIndexOf('/')+1));}catch(NumberFormatException ignored){}
        return c.getResponseCode()==206?-1:c.getContentLengthLong();
    }
    static byte[] read(InputStream in,int max)throws IOException{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        byte[] buf=new byte[8192];
        while(bytes.size()<max){
            int n=in.read(buf,0,Math.min(buf.length,max-bytes.size()));
            if(n<0)break;
            bytes.write(buf,0,n);
        }
        return bytes.toByteArray();
    }
    static void probe(Stream s)throws IOException{
        HttpURLConnection c=Source.follow(s.url,true,true,"bytes=0-"+(WINDOW-1));
        long size;
        Meta meta;
        try(InputStream in=c.getInputStream()){
            size=length(c);
            if(size>Source.LIMIT)throw new Source.Fail("单条视频超过 1 GB");
            byte[] b=read(in,WINDOW);
            if(b.length<12||u32(b,4)!=0x66747970L)throw new Source.Fail(NONE);
            meta=inspect(b);
        }finally{c.disconnect();}
        if(meta==null&&size>WINDOW){
            HttpURLConnection tail=Source.follow(s.url,true,true,"bytes="+Math.max(0,size-262144)+"-");
            try(InputStream in=tail.getInputStream()){meta=inspect(read(in,262144));}
            finally{tail.disconnect();}
        }
        if(meta!=null)s.meta=meta;
    }
    static void rank(List<Stream> streams){
        streams.sort((a,b)->{
            int n=Long.compare(b.meta.pixels(),a.meta.pixels());
            return n==0?Long.compare(b.meta.rate,a.meta.rate):n;
        });
    }
    static List<Stream> select(List<Stream> choices,Source.Progress p)throws IOException{
        List<Stream> valid=new ArrayList<>();
        IOException last=null;
        for(Stream s:choices){
            p.tick(0,-1);
            try{probe(s);valid.add(s);}
            catch(IOException e){
                if(e instanceof Source.Fail&&e.getMessage().contains("频繁"))throw e;
                last=e;
            }
        }
        if(valid.isEmpty()){
            if(last!=null)throw last;
            throw new Source.Fail(NONE);
        }
        rank(valid);
        return valid;
    }
}
