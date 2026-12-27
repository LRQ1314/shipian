package app.shipian;

import java.net.*;
import java.util.*;
import java.util.regex.*;
import org.json.*;
import static app.shipian.Source.Fail;
import static app.shipian.Web.*;

final class Sites {
    static final String BREF="https://www.bilibili.com/";
    static final String KREF="https://www.kuaishou.com/";
    static JSONObject api(String endpoint,String ref)throws Exception{
        try(Response r=get("https://api.bilibili.com/x/"+endpoint,BILI,ref)){
            if(r.html())throw new Fail("B 站暂时无法访问，请稍后再试");
            JSONObject o=new JSONObject(r.text());
            if(o.optInt("code",-1)!=0||o.isNull("data"))
                throw new Fail("B 站未提供公开视频，请确认链接或稍后再试");
            return o.getJSONObject("data");
        }
    }
    static List<Asset> bili(String raw)throws Exception{
        URL u=address(raw);
        if(!Source.under(u.getHost().toLowerCase(Locale.ROOT),"bilibili.com")){
            String[] canonical={null};
            try(Response ignored=get(raw,BILI,null,canonical)){
                if(canonical[0]==null)throw new Fail("B 站短链接已失效，请复制视频页链接");
            }
            u=address(canonical[0]);
        }
        Matcher id=BV.matcher(u.getFile());
        if(!id.find())throw new Fail("请复制 B 站普通投稿视频的链接或 BV 号");
        String code=id.group(1);
        Matcher part=PAGE.matcher(u.getFile());
        int page=part.find()?Integer.parseInt(part.group(1)):1;
        String query=(code.startsWith("a")||code.startsWith("A"))?"aid="+code.substring(2):"bvid=BV"+code.substring(2);
        JSONObject meta=api("web-interface/view?"+query,BREF);
        JSONObject rights=meta.optJSONObject("rights");
        if(rights!=null&&(rights.optInt("download",1)==0||rights.optInt("pay")==1||rights.optInt("ugc_pay")==1))
            throw new Fail("该视频未开放下载");
        JSONArray pages=meta.getJSONArray("pages");
        if(page<1||page>pages.length())throw new Fail("找不到指定的分 P");
        JSONObject section=pages.getJSONObject(page-1);
        String bv=meta.getString("bvid");
        if(!BARE.matcher(bv).matches())throw new Fail("视频编号无效");
        String title=meta.optString("title",bv);
        if(pages.length()>1)title+="_P"+page+"_"+section.optString("part","");
        String ref=BREF+"video/"+bv+"/";
        JSONObject stream=api("player/playurl?bvid="+bv+"&cid="+section.getLong("cid")+"&qn=80&fnval=1&fnver=0&fourk=1",ref);
        JSONArray files=stream.optJSONArray("durl");
        if(files==null||files.length()==0||stream.optInt("is_preview")==1||!stream.optString("format","").startsWith("mp4"))
            throw new Fail("B 站未提供可直接保存的完整 MP4");
        List<Asset> result=new ArrayList<>();
        for(int i=0;i<files.length();i++){
            JSONObject file=files.getJSONObject(i);
            Asset a=new Asset((files.length()>1?"片段"+(i+1)+"_":"")+safe(title)+".mp4","video",ref);
            a.add(file.optString("url",""));append(a,file.optJSONArray("backup_url"));result.add(a);
        }
        return result;
    }
    static void append(Asset a,JSONArray urls){
        if(urls==null)return;
        for(int i=0;i<urls.length();i++){
            JSONObject o=urls.optJSONObject(i);
            a.add(o==null?urls.optString(i,""):o.optString("url",""));
        }
    }
    static JSONObject obj(Object v){
        if(v instanceof JSONObject)return (JSONObject)v;
        if(v instanceof String)try{return new JSONObject((String)v);}catch(JSONException ignore){}
        return null;
    }
    static long pixels(JSONObject o){return (long)o.optInt("width")*o.optInt("height");}
    static Asset video(JSONObject photo){
        String title=photo.optString("caption","").trim();
        if(title.isEmpty())title="快手_"+photo.optString("photoId","视频");
        Asset a=new Asset(safe(title)+".mp4","video",KREF);
        JSONObject m=obj(photo.opt("manifest"));
        JSONArray sets=m==null?null:m.optJSONArray("adaptationSet");
        List<JSONObject> choices=new ArrayList<>();
        if(sets!=null)for(int i=0;i<sets.length();i++){
            JSONObject set=sets.optJSONObject(i);
            JSONArray reps=set==null?null:set.optJSONArray("representation");
            if(reps==null)continue;
            for(int j=0;j<reps.length();j++){
                JSONObject v=reps.optJSONObject(j);
                if(v!=null&&!v.optBoolean("hidden")&&!v.optBoolean("mute"))choices.add(v);
            }
        }
        choices.sort((a1,b)->{
            int diff=Long.compare(pixels(b),pixels(a1));
            return diff==0?Integer.compare(b.optInt("avgBitrate"),a1.optInt("avgBitrate")):diff;
        });
        for(JSONObject v:choices){
            a.add(v.optString("url",""));append(a,v.optJSONArray("backupUrl"));
        }
        append(a,photo.optJSONArray("mainMvUrls"));
        a.add(photo.optString("photoUrl",""));
        return a;
    }
    static List<Asset> kuaishou(String html)throws Exception{
        Matcher state=Pattern.compile("window\\.(?:INIT_STATE|__APOLLO_STATE__)\\s*=\\s*\\{").matcher(html);
        while(state.find()){
            JSONObject root;
            try{root=(JSONObject)new JSONTokener(html.substring(state.end()-1)).nextValue();}
            catch(JSONException e){continue;}
            if(root.optJSONObject("defaultClient")!=null)root=root.optJSONObject("defaultClient");
            for(Iterator<String> it=root.keys();it.hasNext();){
                String key=it.next();
                JSONObject node=root.optJSONObject(key);
                if(node==null)continue;
                JSONObject p=node.optJSONObject("photo");
                if(key.startsWith("VisionVideoPhoto:")||key.equals("photo"))p=node;
                if(p==null)continue;
                Asset a=video(p);
                if(!a.urls.isEmpty())return Collections.singletonList(a);
            }
        }
        throw new Fail("快手未返回公开视频，请从作品的分享菜单重新复制链接");
    }
}
