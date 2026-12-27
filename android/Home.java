package app.shipian;
import android.app.*;
import android.content.*;
import android.content.ClipboardManager;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import android.net.Uri;
import android.provider.MediaStore;
import java.util.*;
import java.io.*;

public class Home extends Activity {
    static final int BG=0xfff3f6f3,INK=0xff132d26,MUTE=0xff546961,GREEN=0xff006b54,WHITE=0xffffffff,LINE=0xffd5e1da;
    static Queue queue;
    EditText input;
    TextView action,error,clear,heading;
    LinearLayout rows;
    final Map<Queue.Task,Row> views=new HashMap<>();
    final Runnable redraw=this::render;
    int dp(float x){return Math.round(getResources().getDisplayMetrics().density*x);}
    LinearLayout box(boolean vertical){
        LinearLayout v=new LinearLayout(this);v.setOrientation(vertical?1:0);v.setGravity(Gravity.CENTER_VERTICAL);return v;
    }
    GradientDrawable bg(int color,int radius,int edge){
        GradientDrawable d=new GradientDrawable();d.setCornerRadius(dp(radius));d.setColor(color);
        if(edge!=0)d.setStroke(dp(1),edge);return d;
    }
    void pad(View v,int x,int y){v.setPadding(dp(x),dp(y),dp(x),dp(y));}
    void add(LinearLayout p,View v,int w,int h,int top){
        LinearLayout.LayoutParams a=new LinearLayout.LayoutParams(w>0?dp(w):w,h>0?dp(h):h,w==0?1:0);
        a.topMargin=dp(top);p.addView(v,a);
    }
    TextView text(String title,int size,int color,boolean bold){
        TextView v=new TextView(this);v.setText(title);v.setTextSize(size);v.setTextColor(color);
        if(bold)v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setGravity(Gravity.CENTER_VERTICAL);return v;
    }
    TextView button(String title,int size,int color,int fill,Runnable run){
        TextView t=text(title,size,color,true);t.setGravity(Gravity.CENTER);pad(t,10,0);
        t.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x3391c5ad),bg(fill,15,0),bg(WHITE,15,0)));
        t.setOnClickListener(v->run.run());t.setFocusable(true);return t;
    }
    static String store(ContentResolver r,String name,InputStream in,long size,Source.Progress p)throws Exception{
        ContentValues cv=new ContentValues();
        cv.put(MediaStore.MediaColumns.DISPLAY_NAME,name);
        String type=Web.mime(name);
        boolean video=type.startsWith("video/"),image=type.startsWith("image/");
        cv.put(MediaStore.MediaColumns.MIME_TYPE,type);
        cv.put(MediaStore.MediaColumns.RELATIVE_PATH,(video?"Movies":image?"Pictures":"Download")+"/拾片");
        cv.put(MediaStore.MediaColumns.IS_PENDING,1);
        Uri u=r.insert(video?MediaStore.Video.Media.EXTERNAL_CONTENT_URI:image?MediaStore.Images.Media.EXTERNAL_CONTENT_URI:MediaStore.Downloads.EXTERNAL_CONTENT_URI,cv);
        if(u==null)throw new Source.Fail("无法创建文件，检查剩余空间");
        boolean ok=false;
        try{
            try(OutputStream out=r.openOutputStream(u)){if(out==null)throw new IOException();Source.copy(in,out,size,p);}
            cv.clear();cv.put(MediaStore.MediaColumns.IS_PENDING,0);
            if(r.update(u,cv,null,null)<1)throw new IOException();
            ok=true;return u.toString();
        }finally{if(!ok)r.delete(u,null,null);}
    }
    public void onCreate(Bundle state){
        super.onCreate(state);
        if(queue==null){
            ContentResolver r=getApplicationContext().getContentResolver();
            queue=new Queue(getApplicationContext().getMainExecutor(),(n,i,s,p)->store(r,n,i,s,p));
        }
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(BG);scroll.setFillViewport(true);
        if(Build.VERSION.SDK_INT>=35)scroll.setOnApplyWindowInsetsListener((v,w)->{
            Insets b=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
            v.setPadding(b.left,b.top,b.right,b.bottom);return w;
        });
        LinearLayout page=box(true);page.setGravity(Gravity.TOP);
        int margin=Math.max(20,(getResources().getConfiguration().screenWidthDp-570)/2);
        page.setPadding(dp(margin),dp(19),dp(margin),dp(30));scroll.addView(page);
        LinearLayout bar=box(false);add(page,bar,-1,-2,0);
        ImageView mark=new ImageView(this);mark.setImageResource(getApplicationInfo().icon);add(bar,mark,37,37,0);
        TextView brand=text("拾片",21,INK,true);pad(brand,10,0);add(bar,brand,0,-2,0);
        add(bar,button("使用说明",14,GREEN,0,()->new AlertDialog.Builder(this).setTitle("使用说明").setMessage(Queue.HELP+"\n\n也可以直接从系统分享菜单选「拾片」。下载完成前请保持应用在前台。").setPositiveButton("知道了",null).show()),-2,48,0);
        add(page,text("链接下载",31,INK,true),-1,-2,32);
        add(page,text("抖音、快手、B 站、X 和文件直链",15,MUTE,false),-1,-2,6);
        LinearLayout card=box(true);card.setBackground(bg(WHITE,22,LINE));pad(card,16,14);add(page,card,-1,-2,22);
        LinearLayout label=box(false);add(card,label,-1,-2,0);
        add(label,text("分享链接或文件直链",15,INK,true),0,-2,0);
        TextView reset=button("清空",14,GREEN,0,()->input.setText(""));add(label,reset,-2,44,0);reset.setVisibility(View.INVISIBLE);
        input=new EditText(this);input.setHint("粘贴链接或整段分享文案…");input.setHintTextColor(0xff78867f);input.setTextSize(16);
        input.setTextColor(INK);input.setBackground(null);input.setPadding(0,dp(6),0,dp(6));input.setGravity(Gravity.TOP);
        input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(32000)});
        add(card,input,-1,90,0);
        error=text("",13,0xffaa4024,false);add(card,error,-1,-2,0);error.setVisibility(View.GONE);
        action=button("粘贴并下载",17,WHITE,GREEN,()->{
            String raw=input.getText().toString();
            if(raw.trim().isEmpty()){
                ClipboardManager m=getSystemService(ClipboardManager.class);
                ClipData c=m.getPrimaryClip();
                CharSequence s=c!=null&&c.getItemCount()>0?c.getItemAt(0).getText():null;
                if(s==null){warn("剪贴板里没有文字，请先复制链接");return;}
                raw=s.toString();
            }
            send(raw);
        });add(card,action,-1,54,10);
        input.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            boolean pasted; public void onTextChanged(CharSequence s,int start,int before,int count){pasted=count>5;}
            public void afterTextChanged(Editable s){
                error.setVisibility(View.GONE);boolean blank=s.toString().trim().isEmpty();
                reset.setVisibility(blank?View.INVISIBLE:View.VISIBLE);action.setText(blank?"粘贴并下载":"开始下载");
                if(!blank&&pasted&&s.length()>5){
                    String raw=s.toString();
                    try{Source.parse(raw);input.post(()->{if(input.getText().toString().equals(raw))send(raw);});}catch(Exception ignored){}
                }
            }
        });
        TextView note=text("粘贴即下载 · 图片和视频存相册，其他存下载/拾片",13,MUTE,false);note.setGravity(Gravity.CENTER);add(page,note,-1,-2,13);
        LinearLayout title=box(false);add(page,title,-1,-2,27);
        heading=text("本次下载",18,INK,true);add(title,heading,0,-2,0);
        clear=button("清除记录",13,GREEN,0,queue::clear);add(title,clear,-2,44,0);
        rows=box(true);add(page,rows,-1,-2,2);
        TextView hint=text("仅下载已获授权的文件。X 由 FxTwitter 解析，仅发送帖子编号。",12,MUTE,false);hint.setLineSpacing(dp(3),1);add(page,hint,-1,-2,24);
        page.setFocusableInTouchMode(true);page.requestFocus();setContentView(scroll);
        queue.changed=redraw;render();
        if(state==null)receive(getIntent());
    }
    void warn(String msg){error.setText(msg);error.setVisibility(View.VISIBLE);}
    void send(String raw){
        String err=queue.submit(raw);
        if(err.isEmpty()){
            input.setText("");input.clearFocus();getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(input.getWindowToken(),0);
        }else warn(err);
    }
    void receive(Intent i){
        if(Intent.ACTION_SEND.equals(i.getAction())){
            CharSequence s=i.getCharSequenceExtra(Intent.EXTRA_TEXT);
            if(s!=null)send(s.toString());else warn(Source.BAD);
            setIntent(new Intent());
        }
    }
    protected void onNewIntent(Intent i){super.onNewIntent(i);receive(i);}
    protected void onDestroy(){if(queue.changed==redraw)queue.changed=()->{};super.onDestroy();}
    void play(String s){
        try{startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(s),getContentResolver().getType(Uri.parse(s))).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));}
        catch(Exception e){Toast.makeText(this,"请在相册或下载目录的「拾片」中查看",Toast.LENGTH_LONG).show();}
    }
    class Row{
        LinearLayout root=box(false);
        TextView name=text("",15,INK,true),status=text("",13,MUTE,false),btn;
        ProgressBar progress=new ProgressBar(Home.this,null,android.R.attr.progressBarStyleHorizontal);
        Row(Queue.Task t){
            root.setBackground(bg(WHITE,15,0));pad(root,13,12);
            LinearLayout left=box(true);add(root,left,0,-2,0);
            name.setSingleLine();name.setEllipsize(TextUtils.TruncateAt.END);
            add(left,name,-1,-2,0);add(left,status,-1,-2,4);add(left,progress,-1,6,5);
            btn=button("",14,GREEN,0,()->{
                if(!t.done){t.cancel=true;render();}
                else if(t.failed)send(t.link.url);
                else if(t.saved.size()==1)play(t.file);
                else {String[] items=new String[t.saved.size()];for(int i=0;i<items.length;i++)items[i]="文件 "+(i+1);
                    new AlertDialog.Builder(Home.this).setItems(items,(d,i)->play(t.saved.get(i))).show();}
            });add(root,btn,-2,46,0);
        }
        void update(Queue.Task t){
            name.setText(t.title);status.setText(!t.done&&t.cancel?"取消中…":t.status);status.setTextColor(t.failed?0xffaa4024:MUTE);
            btn.setText(t.done?(t.failed?"重试":"打开"):"取消");progress.setVisibility(t.done?View.GONE:View.VISIBLE);
            progress.setIndeterminate(t.percent<0);progress.setProgress(t.percent);
        }
    }
    void render(){
        clear.setVisibility(queue.tasks.stream().anyMatch(t->t.done)?View.VISIBLE:View.INVISIBLE);
        if(queue.tasks.isEmpty()){
            views.clear();rows.removeAllViews();
            TextView empty=text("暂无任务，也可以从分享菜单发送到拾片",14,MUTE,false);
            empty.setGravity(Gravity.CENTER);empty.setBackground(bg(0xffe8efea,15,0));pad(empty,14,22);add(rows,empty,-1,-2,4);return;
        }
        if(views.size()!=queue.tasks.size()||!views.containsKey(queue.tasks.get(0))){
            rows.removeAllViews();views.keySet().retainAll(queue.tasks);
            for(Queue.Task t:queue.tasks){Row r=views.computeIfAbsent(t,Row::new);add(rows,r.root,-1,-2,8);}
        }
        for(Queue.Task t:queue.tasks)views.get(t).update(t);
    }
}
