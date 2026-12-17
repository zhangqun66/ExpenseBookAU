package com.zhangqun.expensebook;
import java.util.*;
import java.util.regex.*;
public class ReceiptParser {
    public static Map<String,String> parse(String text){
        Map<String,String> m=new HashMap<>();
        String[] lines=text.split("\\n");
        for(String l:lines){ l=l.trim();
            if(l.length()>2 && !l.toLowerCase().contains("tax invoice")){ m.put("merchant",l); break; } }
        Matcher abn=Pattern.compile("ABN[:\\s]*([0-9 ]{11,14})",Pattern.CASE_INSENSITIVE).matcher(text);
        if(abn.find()) m.put("abn",abn.group(1).replaceAll("\\s+"," ").trim());
        Matcher date=Pattern.compile("(\\d{1,2})/(\\d{1,2})/(\\d{2,4})").matcher(text);
        if(date.find()){
            int y=Integer.parseInt(date.group(3)); if(y<100)y+=2000;
            m.put("date",String.format(Locale.US,"%04d-%02d-%02d",y,Integer.parseInt(date.group(2)),Integer.parseInt(date.group(1))));
        }
        Matcher time=Pattern.compile("(\\d{1,2}:\\d{2}(?::\\d{2})?\\s*(?:AM|PM)?)",Pattern.CASE_INSENSITIVE).matcher(text);
        if(time.find()) m.put("time",time.group(1).trim());
        m.put("total",moneyNear(text,new String[]{"Sale Total","TOTAL AUD","Total","PURCHASE"}));
        String gst=moneyNear(text,new String[]{"GST total","GST"});
        if(gst.isEmpty()){
            Matcher gm=Pattern.compile("GST[^$]{0,80}\\$\\s*([0-9]+\\.[0-9]{2})",Pattern.CASE_INSENSITIVE|Pattern.DOTALL).matcher(text);
            if(gm.find()) gst=gm.group(1);
        }
        // ML Kit 常把标签和金额分两栏读，标签后面跟不到金额。
        // 兜底：所有 $ 金额里出现最多的是总额，接近总额/11 的是 GST。
        if(m.getOrDefault("total","").isEmpty() || gst.isEmpty()){
            Matcher am=Pattern.compile("\\$\\s*([0-9]+\\.[0-9]{2})").matcher(text);
            Map<String,Integer> freq=new HashMap<>();
            List<Double> amounts=new ArrayList<>();
            while(am.find()){ freq.merge(am.group(1),1,Integer::sum);
                amounts.add(Double.parseDouble(am.group(1))); }
            String amountMode=""; int best=0;
            for(Map.Entry<String,Integer> e:freq.entrySet())
                if(e.getValue()>best){best=e.getValue();amountMode=e.getKey();}
            if(m.getOrDefault("total","").isEmpty() && !amountMode.isEmpty())
                m.put("total",amountMode);
            if(gst.isEmpty() && !m.getOrDefault("total","").isEmpty()){
                double tot=Double.parseDouble(m.get("total"));
                for(double a:amounts)
                    if(Math.abs(a-tot/11.0)<0.03){ gst=String.format(Locale.US,"%.2f",a); break; }
                if(gst.isEmpty()) gst=String.format(Locale.US,"%.2f",tot/11.0);
            }
        }
        m.put("gst",gst);
        String up=text.toUpperCase();
        for(String p:new String[]{"AMEX","VISA","MASTERCARD","EFTPOS","CASH"})
            if(up.contains(p)){ m.put("payment",p); break; }
        // 明细行: 带 $ 金额且不是 total/gst 的行
        StringBuilder items=new StringBuilder();
        for(String l:lines){ String t=l.trim();
            if(t.contains("$") && !t.toLowerCase().contains("total") && !t.toLowerCase().contains("gst"))
                items.append(t).append("\n"); }
        m.put("items",items.toString().trim());
        return m;
    }
    static String moneyNear(String text,String[] keys){
        for(String k:keys){
            Matcher mt=Pattern.compile(Pattern.quote(k)+"[^0-9$\\n]{0,20}\\$\\s*([0-9,]+\\.[0-9]{2})",
                Pattern.CASE_INSENSITIVE).matcher(text);
            if(mt.find()) return mt.group(1).replace(",","");
        }
        return "";
    }
}
