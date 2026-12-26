package cz.lootcompass;

import java.util.Arrays;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.joml.Vector3f;

/** A small depth-buffered, shaded arrow rendered independently of world shaders. */
final class Arrow3D {
    private static final int SIZE=72;
    // The local Y axis runs from tail to tip. A raised central ridge runs down both sides.
    private static final float[][] MODEL={
        {0,33,0},{-19,-3,0},{0,4,10},{19,-3,0},{0,4,-10},
        {-7,3,0},{0,3,6},{7,3,0},{0,3,-6},
        {-7,-26,0},{0,-30,6},{7,-26,0},{0,-30,-6},
        {0,-26,0}
    };
    private static final int[][] FACES={
        {0,1,2},{0,2,3},{0,3,4},{0,4,1},{1,4,2},{3,2,4},
        {5,9,10},{5,10,6},{6,10,11},{6,11,7},
        {7,11,12},{7,12,8},{8,12,9},{8,9,5},
        {9,13,10},{10,13,11},{11,13,12},{12,13,9}
    };
    private final Vector3f[] vertices=new Vector3f[MODEL.length];
    private final Vector3f side=new Vector3f(),axis=new Vector3f(),ridge=new Vector3f();
    private final Vector3f normal=new Vector3f(),edge=new Vector3f();
    private final float[] depth=new float[SIZE*SIZE];
    private final int[] pixels=new int[SIZE*SIZE];
    Arrow3D() { Arrays.setAll(vertices,_ -> new Vector3f()); }

    // Camera space: X right, Y up, Z towards the viewer. Keep the tip readable end-on.
    static Vector3f direction(double x,double y,double z,float yaw,float pitch,Vector3f result) {
        double heading=Math.toRadians(yaw), tilt=Math.toRadians(pitch);
        double right=-x*Math.cos(heading)-z*Math.sin(heading);
        double ahead=z*Math.cos(heading)-x*Math.sin(heading);
        double up=y*Math.cos(tilt)+ahead*Math.sin(tilt);
        double forward=ahead*Math.cos(tilt)-y*Math.sin(tilt);
        return result.set((float)right,(float)up,(float)-forward);
    }

    boolean draw(GuiGraphicsExtractor g,int cx,int cy,double dx,double dy,double dz,float yaw,float pitch,boolean near) {
        direction(dx,dy,dz,yaw,pitch,axis);
        boolean behind=axis.z>0;
        float planar=(float)Math.hypot(axis.x,axis.y);
        float tilt=(float)Math.atan2(axis.z,planar)*.54f;
        // A straight-ahead target has no bearing on the image plane.
        if (planar<.0001f) side.set(behind?-1:1,0,0);
        else side.set(axis.y/planar,-axis.x/planar,0);
        float c=(float)Math.cos(tilt);
        axis.set(-side.y*c,side.x*c,(float)Math.sin(tilt));
        side.cross(axis,ridge);
        Arrays.fill(depth,Float.NEGATIVE_INFINITY);
        Arrays.fill(pixels,0);
        for (int i=0;i<MODEL.length;i++) {
            float[] p=MODEL[i];
            var v=vertices[i].set(side).mul(p[0]).fma(p[1],axis).fma(p[2],ridge);
            v.x+=SIZE*.5f;
            v.y=SIZE*.5f-v.y;
        }
        for (var face:FACES) {
            var a=vertices[face[0]];var b=vertices[face[1]];var c1=vertices[face[2]];
            b.sub(a,normal).cross(c1.sub(a,edge));
            if (Math.abs(normal.z)<.001f) continue;
            if (normal.z<0) normal.negate();
            normal.normalize();
            float light=-.55f*normal.x-.56f*normal.y+.62f*normal.z;
            int color=shade(near,light);
            triangle(a,b,c1,color);
        }
        // Coalesce adjacent pixels of each lit face into one HUD rectangle per row.
        var pose=g.pose();
        pose.pushMatrix();
        pose.translate(cx-18,cy-18);
        pose.scale(.5f,.5f);
        for (int y=0;y<SIZE;y++) {
            int row=y*SIZE;
            for (int x=0;x<SIZE;) {
                int start=x, color=pixels[row+x++];
                while (x<SIZE && pixels[row+x]==color) x++;
                if (color!=0) g.fill(start,y,x,y+1,color);
            }
        }
        pose.popMatrix();
        return behind;
    }

    private static int shade(boolean near,float light) {
        float t=Math.clamp(.38f+.62f*light,0f,1f);
        int r=near?(int)(15+130*t):(int)(159+96*Math.min(1,t*1.7f));
        int g=near?(int)(107+148*t):(int)(69+168*t);
        int b=near?(int)(99+125*t):(int)(14+130*t*t);
        return 0xff000000|(r<<16)|(g<<8)|b;
    }
    private void triangle(Vector3f a,Vector3f b,Vector3f c,int color) {
        float bx=b.x-a.x,by=b.y-a.y,cx=c.x-a.x,cy=c.y-a.y;
        float inv=1/(bx*cy-cx*by);
        int minX=Math.max(0,(int)Math.min(a.x,Math.min(b.x,c.x)));
        int maxX=Math.min(SIZE-1,(int)Math.max(a.x,Math.max(b.x,c.x)));
        int minY=Math.max(0,(int)Math.min(a.y,Math.min(b.y,c.y)));
        int maxY=Math.min(SIZE-1,(int)Math.max(a.y,Math.max(b.y,c.y)));
        for (int y=minY;y<=maxY;y++) for (int x=minX;x<=maxX;x++) {
            float dx=x+.5f-a.x,dy=y+.5f-a.y;
            float u=(dx*cy-dy*cx)*inv,v=(dy*bx-dx*by)*inv;
            if (u<-.00001f || v<-.00001f || u+v>1.00001f) continue;
            float z=a.z+u*(b.z-a.z)+v*(c.z-a.z);
            int i=y*SIZE+x;
            if (z>depth[i]) {depth[i]=z;pixels[i]=color;}
        }
    }
}
