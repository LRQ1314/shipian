package app.shipian;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.net.*;
import javax.net.ssl.SSLException;
final class Queue {
    static final String HELP="复制链接或整段分享文案，粘贴后会自动下载第一个链接。支持抖音、快手、B 站、X 的公开视频，以及公开 HTTPS 文件直链。普通网页会尝试查找直接提供的音视频或下载附件。\n\nB 站可以直接粘贴 BV 号，分 P 链接按指定分集保存。快手优先高分辨率。抖音仅保存无平台水印的最高可用画质，保留作者原有字幕和署名。X 多视频帖子会逐个保存。\n\n请确认链接可信，注意流量与剩余空间。仅在点粘贴时读取剪贴板。链接会发给对应网站，X 帖子编号交由 FxTwitter 解析。记录保留到退出。\n\n只下载自己有权保存的文件。登录、付费、加密或仅提供分段播放的内容可能无法下载。抖音和 X 单条视频上限 1 GB。";
    static final class Task {
        final Source.Link link;
        String title,status="等待下载",file="";
        int percent=-1;
        boolean done,failed;
        volatile boolean cancel;
        List<String> saved=new ArrayList<>();
        Task(Source.Link l){link=l;title=Web.NET.equals(l.site)?"文件下载":l.name()+" 视频";}
    }
    final ArrayList<Task> tasks=new ArrayList<>();
    private final ExecutorService pool=Executors.newSingleThreadExecutor();
    private final Executor ui;
    private final Source.Destination dest;
    Runnable changed=()->{};
    Queue(Executor ui,Source.Destination dest){this.ui=ui;this.dest=dest;}
    String submit(String raw){
        try{
            Source.Link l=Source.parse(raw);
            for(Task t:tasks)if(!t.done&&t.link.url.equals(l.url))return "这条链接正在下载";
            if(tasks.stream().filter(t->!t.done).count()>=12)return "队列已满，请稍后再试";
            Task t=new Task(l);
            tasks.add(0,t);
            if(tasks.size()>60)tasks.remove(tasks.size()-1);
            changed.run();
            pool.execute(()->work(t));
            return "";
        }catch(Source.Fail e){return e.getMessage();}
    }
    void clear(){tasks.removeIf(t->t.done);changed.run();}
    void update(Task t,String title,String status,int percent){
        ui.execute(()->{if(title!=null)t.title=title;t.status=status;t.percent=percent;changed.run();});
    }
    void check(Task t)throws IOException{if(t.cancel)throw new Source.Fail("已取消");}
    void work(Task t){
        String result;
        ArrayList<String> saved=new ArrayList<>();
        boolean fail=false;
        try{
            check(t);update(t,null,"正在解析"+t.link.name()+"链接…",-1);
            Source.Link link=Source.expand(t.link);
            check(t);
            if(link.site!=null){
                String[] quality={""};
                Web.run(link,dest,new Web.Events(){
                    public void status(String title,String msg){
                        update(t,title==null||title.isEmpty()?null:title,msg,-1);
                    }
                    public void tick(long count,long total)throws IOException{
                        check(t);if(count<=0)return;
                        int pct=total>0?(int)(count*100d/total):-1;
                        update(t,null,String.format(Locale.ROOT,"%.1f MB",count/1048576d)+(pct>=0?"  ·  "+pct+"%":""),pct);
                    }
                    public void saved(String path,String name,String info){saved.add(path);quality[0]=info;}
                });
                result=saved.size()>1?"已保存 "+saved.size()+" 个文件":"已保存"+(quality[0].isEmpty()?"":" · "+quality[0]);
            }else{
                List<Source.Clip> clips=Source.resolve(link);
                int i=0;
                for(Source.Clip clip:clips){
                    check(t);i++;
                    String prefix=clips.size()==1?"":i+"/"+clips.size()+" · ";
                    update(t,clip.title.trim().isEmpty()?link.name()+" 视频":clip.title.trim(),prefix+(link.dou?"正在比较无水印画质…":"正在连接…"),-1);
                    String file=Source.save(link,clip,clips.size()>1?i:link.index,dest,(bytes,total)->{
                        check(t);
                        if(bytes==0)return;
                        int pct=total>0?(int)(bytes*100/total):-1;
                        update(t,null,prefix+String.format(Locale.ROOT,"%.1f MB",bytes/1048576d)+(pct>=0?"  ·  "+pct+"%":""),pct);
                    });
                    saved.add(file);
                }
                result=saved.size()>1?"已保存 "+saved.size()+" 个视频":"已保存";
                if(clips.size()==1&&!clips.get(0).quality.isEmpty())result+=" · "+clips.get(0).quality;
            }
        }catch(Exception e){
            fail=true;
            if(t.cancel)result="已取消";
            else if(e instanceof Source.Fail)result=e.getMessage();
            else if(e instanceof SocketTimeoutException)result="连接超时，请检查网络后重试";
            else if(e instanceof SSLException)result="安全连接失败，请检查网络和系统时间";
            else if(e instanceof UnknownHostException||e instanceof SocketException)result="网络无法连接，请稍后重试";
            else if(e instanceof org.json.JSONException)result="平台页面有变化，暂时无法解析";
            else result="保存失败，请检查网络和剩余空间";
            if(saved.size()>0)result="已保存 "+saved.size()+" 个 · "+result;
        }
        final String msg=result;final boolean bad=fail;
        ui.execute(()->{t.done=true;t.failed=bad;t.saved=saved;t.status=msg;t.file=saved.isEmpty()?"":saved.get(0);changed.run();});
    }
}
