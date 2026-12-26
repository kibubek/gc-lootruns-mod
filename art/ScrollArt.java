import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;
import javax.imageio.ImageIO;

// Build the original pixel-art atlas components with: java art/ScrollArt.java
public class ScrollArt {
    static Random rng=new Random(43712);
    static BufferedImage img;
    static Graphics2D g;
    static void canvas(int w,int h) {img=new BufferedImage(w,h,2);g=img.createGraphics();}
    static void color(int c){g.setColor(new Color(c,true));}
    static void rect(int x,int y,int w,int h,int c){color(c);g.fillRect(x,y,w,h);}
    static void poly(int c,int... p){
        var shape=new Polygon();
        for(int i=0;i<p.length;i+=2) shape.addPoint(p[i],p[i+1]);
        color(c);g.fillPolygon(shape);
    }
    static int limit(double n){return Math.max(0,Math.min(255,(int)n));}
    static int rgb(double r,double g,double b){return 0xff000000|limit(r)<<16|limit(g)<<8|limit(b);}
    static void save(String name)throws Exception{
        File out=new File("resources/assets/lootcompass/textures/gui/"+name+".png");
        out.getParentFile().mkdirs();
        g.dispose();ImageIO.write(img,"png",out);
    }
    static void star(int x,int y,int r,int a,int b){
        for(int i=0;i<8;i++){
            double theta=i*Math.PI/4;
            int k=i%2==0?r:(int)(r*.65);
            int tx=x+(int)Math.round(k*Math.cos(theta)), ty=y+(int)Math.round(k*Math.sin(theta));
            for(int j:new int[]{-1,1}){
                double ang=theta+j*Math.PI/8;
                int u=x+(int)Math.round(.32*r*Math.cos(ang)),v=y+(int)Math.round(.32*r*Math.sin(ang));
                poly(j==1?a:b,x,y,tx,ty,u,v);
            }
        }
    }
    static void paper() throws Exception {
        canvas(384,236);
        for(int y=0;y<236;y++)for(int x=0;x<384;x++){
            int d=Math.min(x,383-x), dy=Math.min(y,235-y);
            int rag=(int)(2.1+Math.sin(y*.19)+Math.sin(y*.31+x/190)*.8+rng.nextDouble());
            if (d<rag) continue;
            double n=rng.nextGaussian()*4+Math.sin(x*.073+y*.09)*2.3+Math.sin(x*.23-y*.16)*1.6;
            n-=Math.exp(-d/12.)*59+Math.exp(-dy/12.)*83;
            n-=Math.pow((x-192)/192.,2)*9+Math.pow((y-118)/118.,2)*11;
            if(d<=rag+1)n-=65;
            img.setRGB(x,y,rgb(253+n,227+n*1.23,166+n*1.15));
        }
        for(int i=0;i<930;i++){
            int x=5+rng.nextInt(374),y=rng.nextInt(236);
            rect(x,y,rng.nextInt(3)+1,1,rng.nextBoolean()?0x1644210f:0x25fffdc0);
        }
        for(int i=0;i<60;i++){
            int x=rng.nextBoolean()?12+rng.nextInt(40):319+rng.nextInt(40);
            int y=rng.nextInt(236);
            color(0x08673512);g.fillOval(x,y,5+rng.nextInt(16),6+rng.nextInt(12));
        }
        for(int x:new int[]{10,13,370,373})rect(x,0,1,236,0x96602e16);
        for(int y:new int[]{14,221})rect(10,y,364,1,0x86552c16);
        for(int i:new int[]{1,-1})for(int j:new int[]{1,-1}){
            int x=i==1?13:370,y=j==1?14:221;
            color(0xb2793d17);
            g.drawLine(x+i*18,y,x,y+j*18);
            g.drawLine(x+i*10,y,x,y+j*10);
            star(x+i*6,y+j*6,7,0xff784017,0xffa45d22);
        }
        color(0x16985b28);g.drawOval(142,78,100,100);g.drawOval(145,81,94,94);
        star(192,128,60,0x16985b28,0x12985b28);
        save("vellum");
    }
    static void roller() throws Exception {
        canvas(420,20);
        for(int x=1;x<419;x++) {
            int d=Math.min(x,419-x);
            boolean gold=d<=6 || d>=12 && d<20;
            int r=d>=21?8:d<3?4:d<7?7:d<12?5:d==12||d==19?8:10;
            for(int y=10-r;y<10+r;y++){
                double v=(y-10.)/r, t=Math.max(0,1-Math.abs(v+.25));
                double n=rng.nextGaussian()*3;
                int c=gold?rgb(118+132*t+n,59+148*t+n,10+90*t):
                    d<21?rgb(54+103*t,26+54*t,12+25*t):
                    rgb(146+116*t+n,75+155*t+n,29+139*t+n);
                if(y==10-r || y==9+r || d==1||d==7||d==12||d==19||d==21)c=0xff4a2316;
                if(d==15||d==5||y==10-r/2)c=gold?0xfffee390:0xfff6cf84;
                img.setRGB(x,y,c);
            }
        }
        save("roller");
    }
    static void seal() throws Exception {
        canvas(52,62);
        poly(0xff5d1a1b,12,28,26,34,16,61,11,53,2,56);
        poly(0xff911f25,23,35,39,26,48,57,38,53,34,61);
        g.setColor(new Color(0x630e0500,true));g.fillOval(4,4,46,46);
        for(int y=0;y<47;y++) for(int x=1;x<51;x++){
            double dx=x-25.5,dy=y-23.5,r=Math.sqrt(dx*dx+dy*dy);
            double th=Math.atan2(dy,dx);
            double out=22.8+.7*Math.cos(11*th)+Math.sin(7*th);
            if(r>out) continue;
            double t=-(dx+dy)*1.6+rng.nextGaussian()*4;
            if(r>out-1.6)t-=85;
            else if(r>out-3)t+=26;
            if(r>15.5&&r<17.5)t-=53;
            if(r>13.8&&r<=15.5)t+=19;
            img.setRGB(x,y,rgb(161+t,35+.38*t,33+.24*t));
        }
        star(26,24,14,0xffc97c36,0xffffda80);
        rect(24,22,4,4,0xffffe8a7);
        save("seal");
    }
    static void banner() throws Exception {
        canvas(180,26);
        poly(0xff581e1c,0,5,180,5,174,15,180,25,0,25,6,15);
        rect(14,3,152,23,0xff471815);
        rect(14,0,152,22,0xff8a2825);
        for(int y:new int[]{2,19})rect(15,y,150,1,0xffe6ad58);
        for(int x:new int[]{24,156}) star(x,11,6,0xffecad44,0xffffdf93);
        save("banner");
    }
    public static void main(String[] args)throws Exception {
        paper();roller();seal();banner();
        canvas(64,64);
        for(int x=0;x<64;x++) for(int y=0;y<64;y++){
            double r=Math.hypot(x-31.5,y-31.5)/32;
            double f=Math.max(0,1-r*r);
            img.setRGB(x,y,limit(330*f*f)<<24|0xffffff);
        }
        save("halo");
    }
}
