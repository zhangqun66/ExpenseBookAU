package com.zhangqun.expensebook;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.net.Uri;
import android.util.Base64;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;

public class AiReceipt {
    public static SharedPreferences prefs(Context c){
        return c.getSharedPreferences("ai",Context.MODE_PRIVATE); }
    public static boolean configured(Context c){
        return prefs(c).getString("key","").length()>0; }
    // 把小票照片直接发给 Agnes 多模态模型识别，返回字段 Map；失败抛异常
    public static Map<String,String> recognize(Context ctx,Uri uri) throws Exception {
        SharedPreferences p=prefs(ctx);
        String base=p.getString("base","https://apihub.agnes-ai.com/v1");
        String key=p.getString("key","");
        String model=p.getString("model","agnes-3.0-flash");
        Bitmap bm=BitmapFactory.decodeStream(ctx.getContentResolver().openInputStream(uri));
        if(bm==null) throw new Exception("读不到图片");
        int max=1400;
        if(bm.getWidth()>max||bm.getHeight()>max){
            float sc=(float)max/Math.max(bm.getWidth(),bm.getHeight());
            bm=Bitmap.createScaledBitmap(bm,(int)(bm.getWidth()*sc),(int)(bm.getHeight()*sc),true);
        }
        ByteArrayOutputStream bos=new ByteArrayOutputStream();
        bm.compress(Bitmap.CompressFormat.JPEG,80,bos);
        String dataUri="data:image/jpeg;base64,"+Base64.encodeToString(bos.toByteArray(),Base64.NO_WRAP);
        String prompt="这是澳洲小生意消费小票照片。仔细看图，提取信息，只输出一个 JSON 对象，不要解释，不要 markdown。"
          +"澳洲日期格式是日/月/年 DD/MM/YYYY，例如 14/10/2026 是2026年10月14日，05/11/2026 是2026年11月5日，绝不是美式月/日。date 字段按这个理解后输出 yyyy-MM-dd。"
          +"字段: merchant(商家名), address(商家地址), abn, date(yyyy-MM-dd), time, total(总金额数字), gst(GST金额数字),"
          +"payment(付款方式如 AMEX/VISA/CASH), items(消费明细，每行一项，含数量单价),"
          +"category(从这些里选一个: Accountancy,Cost of goods sold ( purchase),Advertising,Bank Fees & Charges,Cleaning,Computer Expense,Depreciation,Directors Fees,Directors Salaries,Donations,Electricity & Gas,Fees & Charges,Filing Fees (ASIC),Fines,Freight and couriers,General Expenses,Hire Purchase Charges,Home Office,Insurance,Interest,Journals & Periodicals,Legal Fees,Management Fees,Materials & Supplies,Motor Vehicle Expense,Postage,Printing & Stationary,Rent,Registration & Insurance,Repairs & Maintenance,Salaries - Ordinary,Salaries - Associated Persons,Staff Training,Subscriptions / membership,Superannuation - Ordinary,Superannuation - Associated Persons,Telephone,Travel, Accommodation & Conference,Workcover,Rental Expenses,Others)。"
          +"看不清的字段给空字符串。金额不要带 $ 号。";
        JSONObject img=new JSONObject().put("type","image_url")
            .put("image_url",new JSONObject().put("url",dataUri));
        JSONObject txt=new JSONObject().put("type","text").put("text",prompt);
        JSONArray content=new JSONArray().put(txt).put(img);
        JSONObject msg=new JSONObject().put("role","user").put("content",content);
        JSONObject body=new JSONObject().put("model",model)
            .put("messages",new JSONArray().put(msg)).put("temperature",0.1);
        HttpURLConnection conn=(HttpURLConnection)new URL(base+"/chat/completions").openConnection();
        conn.setRequestMethod("POST"); conn.setConnectTimeout(30000); conn.setReadTimeout(90000);
        conn.setRequestProperty("Content-Type","application/json");
        conn.setRequestProperty("Authorization","Bearer "+key);
        conn.setDoOutput(true);
        conn.getOutputStream().write(body.toString().getBytes("UTF-8"));
        int code=conn.getResponseCode();
        InputStream in=code>=400?conn.getErrorStream():conn.getInputStream();
        String resp=new String(readAll(in),"UTF-8");
        if(code>=400) throw new Exception("AI HTTP "+code+" "+resp.substring(0,Math.min(200,resp.length())));
        String text=new JSONObject(resp).getJSONArray("choices").getJSONObject(0)
            .getJSONObject("message").getString("content");
        int a=text.indexOf('{'),b=text.lastIndexOf('}');
        if(a<0||b<=a) throw new Exception("AI 没返回 JSON");
        JSONObject o=new JSONObject(text.substring(a,b+1));
        Map<String,String> m=new HashMap<>();
        for(String k:new String[]{"merchant","address","abn","date","time","total","gst","payment","items","category"})
            m.put(k,o.optString(k,"").replace("$","").trim());
        m.put("ocr","AI识别:\n"+text);
        return m;
    }
    static byte[] readAll(InputStream in) throws Exception {
        ByteArrayOutputStream bos=new ByteArrayOutputStream();
        byte[] buf=new byte[8192]; int n;
        while((n=in.read(buf))>0) bos.write(buf,0,n);
        return bos.toByteArray();
    }

    // Muse 记账助手：带账目摘要回答问题
    public static String chat(Context ctx,String summary,String question) throws Exception {
        SharedPreferences sp=ctx.getSharedPreferences("ai",Context.MODE_PRIVATE);
        String base=sp.getString("base","https://apihub.agnes-ai.com/v1");
        String key=sp.getString("key","");
        String model=sp.getString("model","agnes-3.0-flash");
        JSONObject body=new JSONObject();
        body.put("model",model); body.put("temperature",0.3);
        JSONArray msgs=new JSONArray();
        msgs.put(new JSONObject().put("role","system").put("content",
            "你是 Muse，老张的记账助手，帮澳洲小生意者管消费记录、GST 和报税/BAS。"
            +"用中文简短回答，金额带 $，数字必须按下面账目算，不要编造。账目:\n"+summary));
        msgs.put(new JSONObject().put("role","user").put("content",question));
        body.put("messages",msgs);
        HttpURLConnection c=(HttpURLConnection)new URL(base+"/chat/completions").openConnection();
        c.setRequestMethod("POST"); c.setDoOutput(true);
        c.setConnectTimeout(30000); c.setReadTimeout(90000);
        c.setRequestProperty("Content-Type","application/json");
        c.setRequestProperty("Authorization","Bearer "+key);
        try(OutputStream os=c.getOutputStream()){ os.write(body.toString().getBytes("UTF-8")); }
        int code=c.getResponseCode();
        InputStream is=code>=400?c.getErrorStream():c.getInputStream();
        String resp=new String(readAll(is),"UTF-8");
        if(code>=400) throw new Exception("HTTP "+code+" "+resp);
        return new JSONObject(resp).getJSONArray("choices").getJSONObject(0)
            .getJSONObject("message").getString("content").trim();
    }

    static String normalizeDate(String d){
        // 澳洲格式 DD/MM/YYYY 直接转 yyyy-MM-dd
        try{
            String t=d.trim();
            if(t.contains("/")){
                String[] p=t.split("/");
                if(p.length==3){
                    int dd=Integer.parseInt(p[0]),mo=Integer.parseInt(p[1]),y=Integer.parseInt(p[2]);
                    if(y<100)y+=2000;
                    return String.format("%04d-%02d-%02d",y,mo,dd);
                }
            }
            String[] a=t.split("-");
            if(a.length==3){
                int mo=Integer.parseInt(a[1]),day=Integer.parseInt(a[2]);
                if(mo>12&&day<=12) return a[0]+"-"+a[2]+"-"+a[1];
            }
        }catch(Exception ignored){}
        return d;
    }
}
