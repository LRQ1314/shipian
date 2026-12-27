package app.shipian;
import java.io.*;
import java.net.*;
import java.util.*;
public class Check {
    public static void main(String... args)throws Exception{
        String d="1234567890123456789",x="987654321012345678";
        if(args.length>0){
            for(String s:args){
                try{
                    Source.Link l=Source.expand(Source.parse(s));
                    for(Source.Clip clip:Source.resolve(l)){
                        System.out.println(l.name()+" "+l.id+" "+new URL(clip.url).getHost());
                        Source.save(l,clip,0,(name,in,size,p)->{
                            System.out.println("MP4 verified, size="+size);
                            return name;
                        },(n,t)->{});
                    }
                }catch(Exception e){e.printStackTrace();}
            }
            return;
        }
        assert Source.parse("2.23 复制打开抖音 https://v.douyin.com/abc-d_e/ 11/23").id==null;
        assert Source.parse("https://www.douyin.com/video/"+d+"?foo=1").id.equals(d);
        assert Source.parse("https://www.douyin.com/user/abc?modal_id="+d).id.equals(d);
        assert Source.parse("分享 https://mobile.twitter.com/test/status/"+x+"/video/2?s=14").index==2;
        assert Source.parse("x.com/i/web/status/"+x).id.equals(x);
        for(String s:new String[]{"https://evilx.com/t/status/1234567","https://x.com.fake.example/t/status/1234567"})assert Source.parse(s).site.equals(Web.NET);
        for(String s:new String[]{"https://localhost:123","a"}){
            try{Source.parse(s);throw new AssertionError();}catch(Source.Fail expected){}
        }
        for(String s:new String[]{"https://localhost","https://video.twimg.com.evil.test/a","http://video.twimg.com/","https://127.0.0.1/"}){
            try{Source.checkHost(new URL(s),false,true);throw new AssertionError();}catch(Source.Fail expected){}
        }
        byte[] bytes=new byte[100000];
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        Source.copy(new ByteArrayInputStream(bytes),out,bytes.length,(n,t)->{});
        assert out.size()==bytes.length;
        try{Source.copy(new ByteArrayInputStream(bytes),out,bytes.length+1,(n,t)->{});throw new AssertionError();}catch(Source.Fail expected){}
        System.out.println("OK");
    }
}
