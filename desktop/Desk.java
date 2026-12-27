package app.shipian;
import javax.swing.*;
import javax.swing.border.*;
import javax.swing.event.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.*;
import java.awt.datatransfer.*;
import java.io.*;
import java.nio.file.*;
import java.nio.*;
import javax.imageio.ImageIO;
import java.util.*;
public class Desk extends JFrame {
    static final Color bg=new Color(0xF3F6F3),ink=new Color(0x132D26),green=new Color(0x006B54),muted=new Color(0x546961),white=Color.WHITE,line=new Color(0xd5e1da);
    static final Path folder=Paths.get(System.getProperty("user.home"),"Downloads","拾片");
    final Queue queue=new Queue(SwingUtilities::invokeLater,Desk::store);
    final JTextArea entry=new JTextArea(3,22){
        protected void paintComponent(Graphics g){
            super.paintComponent(g);
            if(getText().isEmpty()){g.setFont(getFont());g.setColor(new Color(0x73847b));g.drawString("粘贴链接或整段分享文案…",1,19);}
        }
    };
    final JLabel message=label("",13,muted,false);
    final JButton submit=button("粘贴并下载",true,()->pasteOrSubmit());
    final JButton reset=button("清空",false,()->entry.setText(""));
    final JButton clear=button("清除记录",false,queue::clear);
    final JPanel list=new JPanel();
    static String store(String filename,InputStream in,long size,Source.Progress p)throws Exception{
        Files.createDirectories(folder);
        Path part=Files.createTempFile(folder,".shipian-",".part");
        try{
            try(OutputStream out=Files.newOutputStream(part)){Source.copy(in,out,size,p);}
            Path path=folder.resolve(filename);
            int dot=filename.lastIndexOf('.');
            if(dot<=0)dot=filename.length();
            for(int i=2;Files.exists(path);i++)path=folder.resolve(filename.substring(0,dot)+" ("+i+")"+filename.substring(dot));
            Files.move(part,path);return path.toString();
        }finally{Files.deleteIfExists(part);}
    }
    static Font font(int size,boolean bold){return new Font("Microsoft YaHei UI",bold?1:0,size);}
    static JLabel label(String text,int size,Color color,boolean bold){
        JLabel l=new JLabel(text);l.putClientProperty("html.disable",Boolean.TRUE);l.setFont(font(size,bold));l.setForeground(color);return l;
    }
    static void smooth(Graphics2D g){g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);}
    static JButton button(String t,boolean primary,Runnable r){
        JButton b=new JButton(t){
            protected void paintComponent(Graphics gr){
                Graphics2D g=(Graphics2D)gr.create();smooth(g);
                boolean down=getModel().isPressed(),hot=getModel().isRollover()||hasFocus();
                g.setColor(primary?(down?new Color(0x004331):hot?new Color(0x007C60):green):hot?new Color(0xddeee3):new Color(0,0,0,0));
                g.fillRoundRect(0,0,getWidth(),getHeight(),primary?26:17,primary?26:17);g.dispose();super.paintComponent(gr);
            }
        };
        b.setContentAreaFilled(false);b.setBorder(new EmptyBorder(4,10,4,10));b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));b.setFont(font(primary?16:14,true));b.setForeground(primary?white:green);b.addActionListener(e->r.run());return b;
    }
    static JPanel panel(LayoutManager layout,Color color,int radius){
        JPanel p=new JPanel(layout){
            protected void paintComponent(Graphics gr){
                if(color!=null){Graphics2D g=(Graphics2D)gr.create();smooth(g);g.setColor(color);g.fillRoundRect(0,0,getWidth(),getHeight(),radius,radius);
                if(radius>35){g.setColor(line);g.drawRoundRect(0,0,getWidth()-1,getHeight()-1,radius,radius);}
                g.dispose();}
                super.paintComponent(gr);
            }
        };
        p.setOpaque(false);return p;
    }
    static BufferedImage logo(int size){
        BufferedImage img=new BufferedImage(size,size,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=img.createGraphics();smooth(g);g.scale(size/48d,size/48d);g.setColor(green);g.fillRoundRect(0,0,48,48,26,26);
        g.setColor(new Color(0xbfff90));g.fillPolygon(new int[]{21,27,27,35,24,13,21},new int[]{10,10,20,20,31,20,20},7);
        g.setColor(white);g.setStroke(new BasicStroke(3.4f,1,1));g.drawPolyline(new int[]{11,11,13,35,37,37},new int[]{30,35,37,37,35,30},6);g.dispose();return img;
    }
    static void ico()throws Exception{
        ByteArrayOutputStream b=new ByteArrayOutputStream();ImageIO.write(logo(256),"png",b);
        ByteBuffer header=ByteBuffer.allocate(22+b.size()).order(ByteOrder.LITTLE_ENDIAN);
        header.putShort((short)0).putShort((short)1).putShort((short)1).putInt(0).putShort((short)1).putShort((short)32).putInt(b.size()).putInt(22).put(b.toByteArray());
        Files.write(Path.of(".build/shipian.ico"),header.array());
    }
    static void size(JComponent c,int height){c.setPreferredSize(new Dimension(1,height));c.setMaximumSize(new Dimension(Integer.MAX_VALUE,height));c.setAlignmentX(0);}
    static void space(JPanel p,int h){p.add(Box.createVerticalStrut(h));}
    static JPanel bar(Component left,Component right,int height){
        JPanel p=panel(new BorderLayout(),null,0);p.add(left,BorderLayout.WEST);p.add(right,BorderLayout.EAST);size(p,height);return p;
    }
    void note(String err){
        message.setForeground(err.isEmpty()?muted:new Color(0xb3451f));
        message.setText(err.isEmpty()?"粘贴后自动下载到「下载 / 拾片」":err);
    }
    void pasteOrSubmit(){
        String s=entry.getText();
        if(s.trim().isEmpty()){
            try{s=(String)Toolkit.getDefaultToolkit().getSystemClipboard().getData(DataFlavor.stringFlavor);}
            catch(Exception e){note("剪贴板里没有文字，请先复制链接");return;}
        }
        send(s);
    }
    void send(String s){String err=queue.submit(s);if(err.isEmpty())entry.setText("");note(err);}
    void open(Path path){
        try{Files.createDirectories(folder);Desktop.getDesktop().open(path.toFile());}
        catch(Exception e){note("无法打开，请检查文件是否仍在下载目录");}
    }
    Desk(){
        super("拾片 1.2  ·  链接下载");
        setIconImage(logo(128));setSize(618,730);setMinimumSize(new Dimension(492,615));setLocationRelativeTo(null);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter(){public void windowClosing(WindowEvent e){
            if(queue.tasks.stream().noneMatch(t->!t.done))System.exit(0);
            else JOptionPane.showMessageDialog(Desk.this,"还有任务正在进行，请先取消或等待完成。");
        }});
        JPanel page=new JPanel(new BorderLayout());page.setBackground(bg);page.setBorder(new EmptyBorder(23,33,19,33));setContentPane(page);
        JPanel top=panel(null,null,0);top.setLayout(new BoxLayout(top,BoxLayout.Y_AXIS));page.add(top,"North");
        JLabel brand=label(" 拾片",21,ink,true);brand.setIcon(new ImageIcon(logo(37)));
        JPanel controls=panel(new FlowLayout(FlowLayout.RIGHT,0,3),null,0);
        controls.add(button("使用说明",false,()->{
            JTextArea a=new JTextArea(Queue.HELP+"\n\nWindows 保存位置\n"+folder,19,34);a.setFont(font(14,false));a.setLineWrap(true);a.setWrapStyleWord(true);a.setEditable(false);a.setOpaque(false);
            JOptionPane.showMessageDialog(this,new JScrollPane(a),"使用说明",JOptionPane.PLAIN_MESSAGE);
        }));controls.add(button("打开文件夹",false,()->open(folder)));
        top.add(bar(brand,controls,39));space(top,23);
        JLabel title=label("链接下载",30,ink,true);size(title,46);top.add(title);
        JLabel sub=label("抖音、快手、B 站、X 和文件直链",15,muted,false);size(sub,29);top.add(sub);space(top,16);
        JPanel card=panel(new BorderLayout(0,10),white,40);card.setBorder(new EmptyBorder(13,20,20,20));size(card,204);
        card.add(bar(label("分享链接或文件直链",15,ink,true),reset,32),"North");reset.setVisible(false);
        entry.setFont(font(16,false));entry.setForeground(ink);entry.setLineWrap(true);entry.setCaretColor(green);
        JScrollPane field=new JScrollPane(entry);field.setBorder(null);card.add(field);
        size(submit,49);card.add(submit,"South");top.add(card);note("");size(message,43);message.setHorizontalAlignment(0);top.add(message);
        space(top,12);top.add(bar(label("本次下载",18,ink,true),clear,39));space(top,5);
        list.setOpaque(false);list.setLayout(new BoxLayout(list,BoxLayout.Y_AXIS));
        JScrollPane scroll=new JScrollPane(list);scroll.setBorder(null);scroll.setOpaque(false);scroll.getViewport().setOpaque(false);scroll.getVerticalScrollBar().setUnitIncrement(22);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);page.add(scroll);
        JLabel privacy=label("仅下载已获授权的文件。X 由 FxTwitter 解析，仅发送帖子编号。",12,muted,false);privacy.setBorder(new EmptyBorder(17,0,0,0));page.add(privacy,"South");
        entry.getDocument().addDocumentListener(new DocumentListener(){
            void change(DocumentEvent e){
                String s=entry.getText();boolean blank=s.trim().isEmpty();reset.setVisible(!blank);submit.setText(blank?"粘贴并下载":"开始下载");note("");
                if(e.getType()==DocumentEvent.EventType.INSERT&&e.getLength()>5)
                    try{Source.parse(s);SwingUtilities.invokeLater(()->{if(entry.getText().equals(s))send(s);});}catch(Exception ignored){}
            }
            public void insertUpdate(DocumentEvent e){change(e);}
            public void removeUpdate(DocumentEvent e){change(e);}
            public void changedUpdate(DocumentEvent e){}
        });
        getRootPane().registerKeyboardAction(e->{entry.requestFocusInWindow();entry.paste();},KeyStroke.getKeyStroke("control V"),JComponent.WHEN_IN_FOCUSED_WINDOW);
        entry.getInputMap().put(KeyStroke.getKeyStroke("ENTER"),"save");entry.getActionMap().put("save",new AbstractAction(){public void actionPerformed(ActionEvent e){pasteOrSubmit();}});
        queue.changed=this::render;render();
    }
    void render(){
        list.removeAll();clear.setVisible(queue.tasks.stream().anyMatch(t->t.done));
        if(queue.tasks.isEmpty()){
            JPanel empty=panel(new BorderLayout(),new Color(0xe8efea),26);
            JLabel t=label("暂无任务，按 Ctrl + V 即可开始下载",14,muted,false);t.setHorizontalAlignment(0);empty.add(t);size(empty,77);list.add(empty);
        }
        for(Queue.Task t:queue.tasks){
            JPanel row=panel(new BorderLayout(10,0),white,24);size(row,75);row.setBorder(new EmptyBorder(11,17,11,12));
            JPanel left=panel(new GridLayout(2,1),null,0);
            JLabel caption=label(t.title,15,ink,true);caption.setPreferredSize(new Dimension(10,24));left.add(caption);
            left.add(label(t.cancel&&!t.done?"取消中…":t.status,13,t.failed?new Color(0xaf411e):muted,false));row.add(left);
            JButton btn=button(t.done?(t.failed?"重试":t.saved.size()==1&&t.file.toLowerCase(Locale.ROOT).endsWith(".mp4")?"播放":"查看"):"取消",false,()->{
                if(!t.done){t.cancel=true;render();}else if(t.failed)send(t.link.url);else open(t.saved.size()==1&&t.file.toLowerCase(Locale.ROOT).endsWith(".mp4")?Paths.get(t.file):folder);
            });row.add(btn,"East");list.add(row);space(list,8);
        }
        list.revalidate();list.repaint();
    }
    public static void main(String[] args)throws Exception{
        if(args.length>0&&args[0].equals("--icon")){ico();return;}
        UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        SwingUtilities.invokeLater(()->{Desk d=new Desk();d.setVisible(true);d.entry.requestFocusInWindow();});
    }
}
