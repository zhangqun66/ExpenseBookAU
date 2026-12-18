package com.zhangqun.expensebook;
import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.util.*;
public class ChartView extends View {
    List<String> labels=new ArrayList<>();
    List<Double> values=new ArrayList<>();
    public ChartView(Context c){ super(c); }
    public void setData(List<String> l,List<Double> v){ labels=l; values=v; invalidate(); }
    protected void onMeasure(int w,int h){ setMeasuredDimension(MeasureSpec.getSize(w), 520); }
    protected void onDraw(Canvas cv){
        super.onDraw(cv);
        if(values.isEmpty()){ Paint p=new Paint(Paint.ANTI_ALIAS_FLAG); p.setTextSize(36); p.setColor(0xFF888888);
            cv.drawText("暂无数据",40,80,p); return; }
        double max=0; for(double v:values) max=Math.max(max,v);
        if(max<=0) max=1;
        int n=values.size(), W=getWidth(), H=getHeight();
        float padL=20,padR=20,padT=60,padB=90;
        float cw=(W-padL-padR)/n;
        Paint bar=new Paint(Paint.ANTI_ALIAS_FLAG); bar.setColor(0xFF2E7D32);
        Paint txt=new Paint(Paint.ANTI_ALIAS_FLAG); txt.setTextSize(26); txt.setColor(0xFF333333);
        Paint small=new Paint(Paint.ANTI_ALIAS_FLAG); small.setTextSize(22); small.setColor(0xFF666666);
        int[] colors={0xFF2E7D32,0xFF1565C0,0xFFEF6C00,0xFF6A1B9A,0xFFC62828,0xFF00838F,0xFF4E342E,0xFF283593};
        for(int i=0;i<n;i++){
            float bh=(float)((H-padT-padB)*values.get(i)/max);
            float x=padL+i*cw+cw*0.15f, y=H-padB-bh;
            bar.setColor(colors[i%colors.length]);
            cv.drawRoundRect(new RectF(x,y,x+cw*0.7f,H-padB),10,10,bar);
            String amt=String.format(Locale.US,"%.0f",values.get(i));
            cv.drawText(amt,x,H-padB-bh-10,txt);
            String lab=labels.get(i);
            if(lab.length()>10) lab=lab.substring(0,10);
            cv.save(); cv.translate(x,H-padB+12); cv.rotate(35);
            cv.drawText(lab,0,24,small); cv.restore();
        }
    }
}
