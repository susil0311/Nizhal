package moe.susil.nizhal;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Forward-facing cabin. The brighter windows indicate the more exposed side. */
final class Cabin extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int seat;
    private final boolean dim;
    Cabin(Context context,Solar solar){
        super(context);
        seat=solar.seat();
        dim=solar.exposure[2]>99.99;
    }
    void fill(int color){p.setShader(null);p.setColor(color);}
    void poly(Canvas c,int color,float... coords){
        fill(color);
        Path path=new Path();path.moveTo(coords[0],coords[1]);
        for(int i=2;i<coords.length;i+=2)path.lineTo(coords[i],coords[i+1]);
        path.close();c.drawPath(path,p);
    }
    void gradient(int top,int bottom,float y,float end){
        fill(Color.WHITE);p.setShader(new LinearGradient(0,y,0,end,top,bottom,Shader.TileMode.CLAMP));
    }
    protected void onDraw(Canvas c){
        c.scale(getWidth()/360f,getHeight()/192f);
        Path clip=new Path();clip.addRoundRect(0,0,360,192,20,20,Path.Direction.CW);c.clipPath(clip);
        gradient(dim?0xff182744:0xff69b8df,dim?0xff586e98:0xffffecca,0,108);
        c.drawRect(0,0,360,192,p);
        poly(c,0xff7693aa,0,80,36,69,86,94,118,82,180,102,238,83,294,95,360,70,360,136,0,136);
        poly(c,0xff476481,0,96,47,89,88,104,137,98,215,110,290,84,360,100,360,145,0,145);
        fill(0xff1b2f4b);c.drawRect(0,113,360,192,p);
        poly(c,0xff496482,141,113,219,113,261,192,99,192);
        poly(c,0xff263d59,0,0,360,0,224,68,136,68);
        poly(c,0xff658299,61,0,299,0,211,60,149,60);
        poly(c,0xffb3c7d4,96,0,264,0,205,55,155,55);
        for(int side=0;side<2;side++){
            c.save();
            if(side==1){c.translate(360,0);c.scale(-1,1);}
            boolean sunny=seat!=2 && side!=seat;
            poly(c,0xff18304a,0,0,144,62,144,118,136,118,136,69,0,13);
            poly(c,0xff223753,0,130,139,111,139,128,0,164);
            for(int x:new int[]{8,69,109}){
                poly(c,0xff1d3651,x,10+x*.4f,x+6,13+x*.4f,x+6,134-x*.14f,x,134-x*.14f);
            }
            if(sunny){
                p.setShader(new RadialGradient(42,80,108,new int[]{0xffffffff,0xffffdf82,0x00ffbf52},new float[]{0,.18f,1},Shader.TileMode.CLAMP));
                c.drawCircle(42,80,108,p);
                fill(0xffffffdb);c.drawCircle(42,80,12,p);
                poly(c,0x4affda74,20,93,64,90,252,192,161,192);
            }
            for(int i=0;i<4;i++){
                c.save();
                c.translate(131-i*i*8,105+i*i*4);
                float scale=.42f+i*i*.098f;c.scale(scale,scale);
                fill(0xffcadbe2);c.drawRoundRect(-41,-9,41,55,10,10,p);
                gradient(sunny?0xffd59354:0xff486c94,sunny?0xff774331:0xff192e4c,-7,44);
                c.drawRoundRect(-39,-7,39,57,9,9,p);
                fill(sunny?0xfff5be7b:0xff6c91b4);c.drawRoundRect(-25,-7,25,6,5,5,p);
                fill(0x440e203d);c.drawRoundRect(-27,15,27,42,5,5,p);
                c.restore();
            }
            c.restore();
        }
        if(seat!=2){
            float x=seat==0?59:301;
            fill(0xfffcfffa);c.drawCircle(x,152,15,p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);p.setStrokeCap(Paint.Cap.ROUND);
            fill(0xff08745a);c.drawLine(x-6,152,x-1,157,p);c.drawLine(x-1,157,x+7,147,p);
            p.setStyle(Paint.Style.FILL);
        }
    }
}
