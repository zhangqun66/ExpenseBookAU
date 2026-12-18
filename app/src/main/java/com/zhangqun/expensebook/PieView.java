package com.zhangqun.expensebook;
import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.util.*;
public class PieView extends View {
    List<String> labels=new ArrayList<>();
    List<Double> values=new ArrayList<>();
    String title="";
    public PieView(Context c){ super(c); }
    public void setData(String t,List<String> l,List<Double> v){ title=t; labels=l; values=v; invalidate(); }
    protected void onMeasure(int w,int h){ setMeasuredDimension(MeasureSpec.getSize(w), 640); }
    protected void onDraw(Canvas cv){
        super.onDraw(cv);
        Paint txt=new Paint(Paint.ANTI_ALIAS_FLAG); txt.setTextSize(32); txt.setColor(0xFF222222);
        txt.setTypeface(Typeface.DEFAULT_BOLD);
        cv.drawText(title,20,44,txt);
        double sum=0; for(double v:values) sum+=v;
        if(sum<=0){ txt.setTypeface(Typeface.DEFAULT); txt.setColor(0xFF888888);
            cv.drawText("暂无数据",20,110,txt); return; }
        int[] colors={0xFF2E7D32,0xFF1565C0,0xFFEF6C00,0xFF6A1B9A,0xFFC62828,0xFF00838F,0xFF4E342E,0xFF283593,0xFFAD1457,0xFF558B2F};
        float cx=210,cy=330,r=170;
        RectF oval=new RectF(cx-r,cy-r,cx+r,cy+r);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        float start=-90;
        for(int i=0;i<values.size();i++){
            float sweep=(float)(360*values.get(i)/sum);
            p.setColor(colors[i%colors.length]);
            cv.drawArc(oval,start,sweep,true,p);
            start+=sweep;
        }
        p.setColor(0xFFFFFFFF);
        cv.drawCircle(cx,cy,r*0.55f,p);
        txt.setTextSize(30); txt.setColor(0xFF222222); txt.setTextAlign(Paint.Align.CENTER);
        cv.drawText(String.format(Locale.US,"$%.0f",sum),cx,cy+10,txt);
        txt.setTextAlign(Paint.Align.LEFT); txt.setTypeface(Typeface.DEFAULT); txt.setTextSize(26);
        float lx=410,ly=110;
        for(int i=0;i<labels.size()&&i<12;i++){
            p.setColor(colors[i%colors.length]);
            cv.drawRect(lx,ly-22,lx+28,ly+4,p);
            String lab=labels.get(i);
            if(lab.length()>16) lab=lab.substring(0,16);
            cv.drawText(lab+" "+String.format(Locale.US,"%.0f%%",100*values.get(i)/sum),lx+38,ly,txt);
            ly+=44;
        }
    }
}
