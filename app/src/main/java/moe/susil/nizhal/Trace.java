package moe.susil.nizhal;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.util.List;

final class Trace extends View {
    final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    final float[] x,y;
    final Solar sun;
    final float unit;
    final int[] colors={0xffbd6011,0xff2661c5,0xff8595aa};
    int cursor;
    Bitmap base;
    Trace(Context context,List<Solar.Leg> legs,Solar solar){
        super(context);
        sun=solar;
        unit=getResources().getDisplayMetrics().density;
        x=new float[legs.size()];y=new float[x.length];
        double scale=Math.cos(Math.toRadians(legs.get(0).lat));
        double west=Double.MAX_VALUE,north=Double.MAX_VALUE,east=-Double.MAX_VALUE,south=-Double.MAX_VALUE;
        for(Solar.Leg l:legs){
            west=Math.min(west,l.lon*scale);east=Math.max(east,l.lon*scale);
            north=Math.min(north,-l.lat);south=Math.max(south,-l.lat);
        }
        double span=Math.max(.000001,Math.max(east-west,south-north));
        for(int i=0;i<x.length;i++){
            Solar.Leg l=legs.get(i);
            x[i]=(float)((l.lon*scale-(east+west)/2)/span);
            y[i]=(float)((-l.lat-(north+south)/2)/span);
        }
        pen.setStrokeCap(Paint.Cap.ROUND);
    }
    float px(int i){return getWidth()/2f+x[i]*extent();}
    float py(int i){return getHeight()/2f+y[i]*extent();}
    float extent(){return Math.min(getWidth(),getHeight())-40*unit;}
    void dot(Canvas c,int i,int color,float radius){
        pen.setColor(Color.WHITE);c.drawCircle(px(i),py(i),(radius+2)*unit,pen);
        pen.setColor(color);c.drawCircle(px(i),py(i),radius*unit,pen);
    }
    protected void onSizeChanged(int w,int h,int oldW,int oldH){
        if(w<=0||h<=0)return;
        base=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(base);
        pen.setColor(0xffeff3f8);
        c.drawRoundRect(0,0,w,h,18*unit,18*unit,pen);
        pen.setColor(0xffcdd9e8);
        for(float a=12*unit;a<w;a+=16*unit)for(float b=12*unit;b<h;b+=16*unit)c.drawCircle(a,b,unit,pen);
        for(int pass=0;pass<2;pass++){
            pen.setStrokeWidth((pass==0?8:4)*unit);
            for(int i=1;i<x.length;i++){
                pen.setColor(pass==0?Color.WHITE:colors[sun.segmentSide[i]]);
                c.drawLine(px(i-1),py(i-1),px(i),py(i),pen);
            }
        }
        dot(c,0,0xff008265,6);dot(c,x.length-1,0xff172948,6);
        pen.setTextSize(13*unit);pen.setTypeface(Typeface.DEFAULT_BOLD);
        c.drawText("↑ N",14*unit,24*unit,pen);
    }
    protected void onDraw(Canvas c){
        if(base!=null)c.drawBitmap(base,0,0,null);
        dot(c,cursor,0xff18294a,10);dot(c,cursor,0xffffc139,5);
    }
}
