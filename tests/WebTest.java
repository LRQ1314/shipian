package app.shipian;
import java.io.*;
import java.net.URL;
public class WebTest {
    public static void main(String... args)throws Exception{
        assert Source.parse("快手 https://v.kuaishou.com/Sample01。").site.equals(Web.KS);
        assert Source.parse("【测试】 https://b23.tv/hello").site.equals(Web.BILI);
        assert Source.parse("BV1A23456789?p=2").url.endsWith("?p=2");
        assert Web.page("<video><source src='/test.mp4'></video>",new URL("https://example.org/v/")).get(0).urls.get(0).equals("https://example.org/test.mp4");
        assert Web.page("<a download href='f.zip'>保存</a>",new URL("https://example.org/v/")).get(0).urls.get(0).equals("https://example.org/v/f.zip");
        assert Web.name("/d","attachment; filename*=utf-8''%E5%9B%BE%E7%89%87.png","image/png","").equals("图片.png");
        assert Web.name("/d.exe",null,"application/octet-stream","").endsWith(".download");
        assert Web.safe("../../hello.txt").indexOf('/')==-1;
        for(String bad:new String[]{"https://user@example.com/","https://localhost/","https://127.0.0.1/","https://example.com:21/", "https://example.com\\@evil.com/"}){
            try{Web.address(bad);throw new AssertionError(bad);}catch(Source.Fail expected){}
        }
        Source.copy(new ByteArrayInputStream(new byte[]{1}),new ByteArrayOutputStream(),1,(n,t)->{});
        String ks="window.INIT_STATE = {\"share\":{\"photo\":{\"manifest\":{\"adaptationSet\":[{\"representation\":["+
            "{\"width\":320,\"height\":180,\"url\":\"https://example.org/low.mp4\"},"+
            "{\"width\":1280,\"height\":720,\"url\":\"https://example.org/high.mp4\"}] }]}}}}";
        Web.Asset video=Sites.kuaishou(ks).get(0);
        assert video.urls.size()==2&&video.urls.get(0).endsWith("high.mp4");
        System.out.println("Offline checks passed");
        int failures=0;
        for(String s:args)try{
            Source.Link l=Source.parse(s);
            System.out.println(l.name());
            Web.run(l,(name,in,size,p)->{System.out.println(name+" "+size+" "+in.read());return name;},new Web.Events(){
                public void status(String title,String msg){}
                public void saved(String path,String name,String info){System.out.println("header checked "+info);}
                public void tick(long n,long total){}
            });
        }catch(Exception e){e.printStackTrace();failures++;}
        if(failures>0)throw new AssertionError(failures);
    }
}
