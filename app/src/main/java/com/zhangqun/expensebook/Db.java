package com.zhangqun.expensebook;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import java.util.*;
public class Db extends SQLiteOpenHelper {
    public Db(Context c){ super(c,"expenses.db",null,2); }
    public void onCreate(SQLiteDatabase d){
        d.execSQL("CREATE TABLE expenses(id INTEGER PRIMARY KEY AUTOINCREMENT,"+
        "merchant TEXT,address TEXT,abn TEXT,date TEXT,time TEXT,total REAL,gst REAL,category TEXT,"+
        "payment TEXT,business_pct INTEGER,items TEXT,note TEXT,photo TEXT,ocr TEXT,created INTEGER)");
    }
    public void onUpgrade(SQLiteDatabase d,int o,int n){
        if(o<2){ try{d.execSQL("ALTER TABLE expenses ADD COLUMN address TEXT");}catch(Exception ignored){} }
    }
    public long save(ContentValues v,long id){
        SQLiteDatabase d=getWritableDatabase();
        if(id>0){ d.update("expenses",v,"id=?",new String[]{String.valueOf(id)}); return id; }
        return d.insert("expenses",null,v);
    }
    static String normDate(String d){
        if(d==null) return "";
        d=d.trim().replace('/','-');
        String[] a=d.split("-");
        if(a.length==3){
            try{
                int y=Integer.parseInt(a[0]),m=Integer.parseInt(a[1]),dd=Integer.parseInt(a[2]);
                if(y<100){int t=y;y=dd;dd=t;}
                return String.format("%04d-%02d-%02d",y,m,dd);
            }catch(Exception ignored){}
        }
        return d;
    }
    static String normTime(String t){
        if(t==null) return "";
        t=t.trim().toUpperCase();
        boolean pm=t.contains("PM"),am=t.contains("AM");
        t=t.replaceAll("[^0-9:]","");
        String[] a=t.split(":");
        if(a.length>=2){
            try{
                int h=Integer.parseInt(a[0]),m=Integer.parseInt(a[1]);
                if(pm&&h<12)h+=12; if(am&&h==12)h=0;
                return String.format("%02d:%02d",h,m);
            }catch(Exception ignored){}
        }
        return t;
    }
    public Map<String,String> findDuplicate(String date,String time,String merchant,double total){
        if(date==null||date.isEmpty()) return null;
        Cursor c=getReadableDatabase().rawQuery(
          "SELECT * FROM expenses WHERE ABS(total-?)<0.005",
          new String[]{String.valueOf(total)});
        Map<String,String> out=null;
        String nd=normDate(date),nt=normTime(time);
        while(c.moveToNext()){
            Map<String,String> m=new HashMap<>();
            for(int i=0;i<c.getColumnCount();i++) m.put(c.getColumnName(i),c.getString(i)==null?"":c.getString(i));
            if(normDate(m.get("date")).equals(nd)
               && (nt.isEmpty()||normTime(m.get("time")).isEmpty()||normTime(m.get("time")).equals(nt))){
                out=m; break;
            }
        }
        c.close(); return out;
    }
    public void delete(long id){ getWritableDatabase().delete("expenses","id=?",new String[]{String.valueOf(id)}); }
    public List<Map<String,String>> all(String q){
        List<Map<String,String>> out=new ArrayList<>();
        String sql="SELECT * FROM expenses WHERE merchant LIKE ? OR category LIKE ? OR note LIKE ? ORDER BY date DESC,id DESC";
        Cursor c=getReadableDatabase().rawQuery(sql,new String[]{"%"+q+"%","%"+q+"%","%"+q+"%"});
        while(c.moveToNext()){
            Map<String,String> m=new HashMap<>();
            for(int i=0;i<c.getColumnCount();i++) m.put(c.getColumnName(i),c.getString(i)==null?"":c.getString(i));
            out.add(m);
        }
        c.close();
        Collections.sort(out,(x,y)->{
            int d=normDate(y.get("date")).compareTo(normDate(x.get("date")));
            if(d!=0) return d;
            return normTime(y.get("time")).compareTo(normTime(x.get("time")));
        });
        return out;
    }
}
