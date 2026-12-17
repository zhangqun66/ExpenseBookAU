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
        c.close(); return out;
    }
}
