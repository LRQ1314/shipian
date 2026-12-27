package app.shipian;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import javax.imageio.ImageIO;
public class DesktopTest {
    static Desk app;
    static void snap(String path)throws Exception{
        SwingUtilities.invokeAndWait(()->{
            try{
                app.validate();Container page=app.getContentPane();
                BufferedImage img=new BufferedImage(page.getWidth(),page.getHeight(),BufferedImage.TYPE_INT_RGB);
                Graphics2D g=img.createGraphics();page.printAll(g);g.dispose();
                ImageIO.write(img,"png",new File(".build/"+path+".png"));
            }catch(Exception e){throw new RuntimeException(e);}
        });
    }
    public static void main(String[] args)throws Exception{
        UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        SwingUtilities.invokeAndWait(()->{app=new Desk();app.addNotify();app.validate();});
        snap("desktop");
        if(args.length==0)System.exit(0);
        String[] samples=args;
        for(String sample:samples)SwingUtilities.invokeAndWait(()->app.entry.setText(sample));
        for(int i=0;i<240;i++){
            Thread.sleep(1000);
            boolean[] finished={false};
            SwingUtilities.invokeAndWait(()->finished[0]=app.queue.tasks.size()==samples.length&&app.queue.tasks.stream().allMatch(x->x.done));
            if(finished[0])break;
        }
        snap("desktopdone");
        boolean ok=app.queue.tasks.size()==samples.length;
        for(Queue.Task t:app.queue.tasks){
            System.out.println(t.title+" "+t.status+" "+new File(t.file).length());
            ok&=t.done&&!t.failed&&new File(t.file).length()>0;
        }
        System.exit(ok?0:1);
    }
}
