package app.shipian;
import java.nio.file.*;
import java.util.*;
import java.net.*;
import org.json.*;
public class QualityTest {
    public static void main(String[] args)throws Exception{
        ArrayList<Quality.Stream> arr=new ArrayList<>();
        for(String variant:new String[]{"720p","1080p","default","2160p"}){
            Path path=Path.of(".build/quality/"+variant+".bin");
            if(!Files.exists(path))continue;
            byte[] head=Files.readAllBytes(path);
            Quality.Meta meta=Quality.inspect(head);
            assert meta!=null;
            System.out.println(variant+" "+meta.label());
            arr.add(new Quality.Stream(variant,meta));
            for(int n=0;n<Math.min(5000,head.length);n+=17)Quality.inspect(Arrays.copyOf(head,n));
        }
        if(arr.size()==4){
            Quality.rank(arr);
            assert arr.get(0).url.equals("default")&&arr.get(0).meta.width==1080&&arr.get(0).meta.rate>8000000;
            assert arr.get(3).meta.width==720;
        }
        String water="https://aweme.snssdk.com/aweme/v1/playwm/?video_id=samplevideo12345678&ratio=720p";
        String clean="https://dummy.douyinvod.com/example.mp4";
        assert Quality.marked(new URL(water));
        assert Quality.marked(new URL(clean+"?watermark=1"));
        assert !Quality.marked(new URL(clean));
        JSONObject addr=new JSONObject().put("url_list",new JSONArray().put(water));
        JSONObject video=new JSONObject().put("play_addr",addr);
        List<Quality.Stream> choices=Quality.candidates(video);
        assert choices.size()==2;
        for(Quality.Stream s:choices)assert !Quality.marked(new URL(s.url));
        assert choices.get(0).url.contains("ratio=default");
        video.remove("play_addr");
        video.put("download_addr",new JSONObject().put("url_list",new JSONArray().put(clean)));
        try{Quality.candidates(video);throw new AssertionError();}catch(Source.Fail expected){}
        JSONObject cleanAddr=new JSONObject().put("url_list",new JSONArray().put(clean));
        video.put("bit_rate",new JSONArray().put(new JSONObject().put("play_addr",cleanAddr)));
        assert Quality.candidates(video).get(0).url.equals(clean);
        cleanAddr.put("has_watermark",true);
        try{Quality.candidates(video);throw new AssertionError();}catch(Source.Fail expected){}
        String data="_ROUTER_DATA = {\"aweme_id\":\"321\",\"video\":"+video+",\"video_control\":{\"allow_download\":false}}";
        try{Source.douyin(data,"321");throw new AssertionError();}catch(Source.Fail expected){assert expected.getMessage().contains("作者");}
        System.out.println("Quality tests passed");
    }
}
