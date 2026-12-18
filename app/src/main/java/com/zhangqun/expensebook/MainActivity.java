package com.zhangqun.expensebook;
import android.app.*;
import android.content.*;
import android.graphics.BitmapFactory;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Environment;
import android.provider.MediaStore;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.View;
import android.widget.*;
import androidx.core.content.FileProvider;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.*;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class MainActivity extends Activity {
    Db db; LinearLayout listBox; EditText search; TextView summaryView; TextView listTitle;
    Uri photoUri; String photoPath="", ocrText="";
    static final String[] CATS={"Accountancy","Cost of goods sold ( purchase)","Advertising","Bank Fees & Charges","Cleaning","Computer Expense","Depreciation","Directors Fees","Directors Salaries","Donations","Electricity & Gas","Fees & Charges","Filing Fees (ASIC)","Fines","Freight and couriers","General Expenses","Hire Purchase Charges","Home Office","Insurance","Interest","Journals & Periodicals","Legal Fees","Management Fees","Materials & Supplies","Motor Vehicle Expense","Postage","Printing & Stationary","Rent","Registration & Insurance","Repairs & Maintenance","Salaries - Ordinary","Salaries - Associated Persons","Staff Training","Subscriptions / membership","Superannuation - Ordinary","Superannuation - Associated Persons","Telephone","Travel, Accommodation & Conference","Workcover","Rental Expenses","Others"};
    protected void onCreate(Bundle b){
        super.onCreate(b); db=new Db(this);
        ScrollView sv=new ScrollView(this); sv.setBackgroundColor(Color.parseColor("#F2F4F7"));
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL); root.setPadding(36,30,36,36); sv.addView(root);
        summaryView=new TextView(this); summaryView.setTextColor(Color.WHITE);
        summaryView.setTextSize(16); summaryView.setPadding(40,34,40,34);
        summaryView.setBackground(roundBg("#0E7C66",28));
        LinearLayout.LayoutParams slp=new LinearLayout.LayoutParams(-1,-2);
        slp.bottomMargin=28; summaryView.setLayoutParams(slp);
        root.addView(summaryView);
        LinearLayout row=new LinearLayout(this);
        row.addView(btn("📷 拍小票",v->takePhoto()));
        row.addView(btn("🖼 选照片",v->pickPhoto()));
        row.addView(btn("✍ 手工记",v->showForm(null,null)));
        root.addView(row);
        LinearLayout row2=new LinearLayout(this);
        row2.addView(btn("📊 统计",v->stats()));
        row2.addView(btn("导出Excel",v->exportXlsx()));
        row2.addView(btn("🤖 AI设置",v->aiSettings()));
        root.addView(row2);
        LinearLayout row3=new LinearLayout(this);
        row3.addView(btn("💬 问 Muse（查账/报税问题）",v->askMuse()));
        root.addView(row3);
        search=new EditText(this); search.setHint("🔍 搜索商家/类别/备注");
        search.setBackground(roundBg("#FFFFFF",22)); search.setPadding(34,28,34,28);
        LinearLayout.LayoutParams qlp=new LinearLayout.LayoutParams(-1,-2);
        qlp.setMargins(6,16,6,20); search.setLayoutParams(qlp);
        search.setOnEditorActionListener((v,a,e)->{refresh();return true;}); root.addView(search);
        LinearLayout browseRow=new LinearLayout(this);
        listTitle=new TextView(this); listTitle.setText("全部记录");
        listTitle.setTextSize(17); listTitle.setTextColor(Color.parseColor("#14201E"));
        listTitle.setTypeface(null,android.graphics.Typeface.BOLD);
        listTitle.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        browseRow.addView(listTitle);
        browseRow.addView(btn("浏览全部",v->{ search.setText(""); refresh(); }));
        root.addView(browseRow);
        listBox=new LinearLayout(this); listBox.setOrientation(LinearLayout.VERTICAL); root.addView(listBox);
        setContentView(sv); refresh();
    }
    GradientDrawable roundBg(String color,int radius){
        GradientDrawable g=new GradientDrawable();
        g.setColor(Color.parseColor(color)); g.setCornerRadius(radius); return g; }
    Button btn(String t,View.OnClickListener l){
        Button b=new Button(this); b.setText(t); b.setOnClickListener(l);
        b.setTextSize(15); b.setAllCaps(false);
        boolean primary=t.contains("拍小票");
        b.setTextColor(primary?Color.WHITE:Color.parseColor("#123332"));
        b.setBackground(roundBg(primary?"#0E7C66":"#FFFFFF",22));
        b.setPadding(8,26,8,26);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
        lp.setMargins(6,6,6,6); b.setLayoutParams(lp); return b; }
    void takePhoto(){
      try{
        File dir=new File(getCacheDir(),"receipts"); dir.mkdirs();
        File f=new File(dir,"r"+System.currentTimeMillis()+".jpg"); photoPath=f.getAbsolutePath();
        photoUri=FileProvider.getUriForFile(this,"com.zhangqun.expensebook.fileprovider",f);
        Intent i=new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        i.putExtra(MediaStore.EXTRA_OUTPUT,photoUri);
        i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivityForResult(i,1);
      }catch(Exception e){
        Toast.makeText(this,"打开相机失败: "+e.getMessage(),Toast.LENGTH_LONG).show();
      }
    }
    void pickPhoto(){
        Intent i=new Intent(Intent.ACTION_PICK,MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        startActivityForResult(i,2);
    }
    protected void onActivityResult(int req,int res,Intent data){
        super.onActivityResult(req,res,data);
        if(res!=RESULT_OK) return;
        Uri uri=req==1?photoUri:(data==null?null:data.getData());
        if(uri==null) return;
        photoPath=uri.toString();
        if(AiReceipt.configured(this)){
            Toast.makeText(this,"AI 识别中…",Toast.LENGTH_LONG).show();
            new Thread(()->{
                try{
                    Map<String,String> m=AiReceipt.recognize(this,uri);
                    ocrText=m.getOrDefault("ocr","");
                    runOnUiThread(()->showForm(m,null));
                }catch(Exception e){
                    runOnUiThread(()->{
                        Toast.makeText(this,"AI识别失败，转OCR: "+e.getMessage(),Toast.LENGTH_LONG).show();
                        ocrFallback(uri);
                    });
                }
            }).start();
            return;
        }
        ocrFallback(uri);
    }
    void ocrFallback(Uri uri){
        Toast.makeText(this,"OCR 识别中…",Toast.LENGTH_SHORT).show();
        try{
            InputImage img=InputImage.fromFilePath(this,uri);
            TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(img)
              .addOnSuccessListener(t->{ ocrText=t.getText();
                  showForm(ReceiptParser.parse(ocrText),null); })
              .addOnFailureListener(e->{
                  Toast.makeText(this,"OCR失败: "+e.getMessage(),Toast.LENGTH_LONG).show();
                  showForm(new HashMap<>(),null); });
        }catch(Exception e){
            Toast.makeText(this,"OCR失败: "+e.getMessage(),Toast.LENGTH_LONG).show();
            showForm(new HashMap<>(),null);
        }
    }

    void aiSettings(){
        android.content.SharedPreferences p=AiReceipt.prefs(this);
        LinearLayout box=new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(40,10,40,10);
        EditText base=field(box,"AI地址",p.getString("base","https://apihub.agnes-ai.com/v1"));
        EditText key=field(box,"AI Key (sk-...)",p.getString("key",""));
        EditText model=field(box,"AI模型",p.getString("model","agnes-3.0-flash"));
        new AlertDialog.Builder(this).setTitle("AI 识别设置（同 WebMonkey）").setView(box)
          .setPositiveButton("保存",(d,w)->{
              p.edit().putString("base",base.getText().toString().trim())
                .putString("key",key.getText().toString().trim())
                .putString("model",model.getText().toString().trim()).apply();
              Toast.makeText(this,"已保存，拍小票将用 AI 识别",Toast.LENGTH_SHORT).show();
          }).setNegativeButton("取消",null).show();
    }
    EditText field(LinearLayout p,String hint,String val){
        TextView lab=new TextView(this); lab.setText(hint); lab.setTextSize(12);
        lab.setTextColor(Color.parseColor("#0E7C66")); lab.setPadding(4,18,4,0);
        p.addView(lab);
        EditText e=new EditText(this); e.setHint(hint); e.setText(val==null?"":val);
        p.addView(e); return e; }
    void askMuse(){
        if(!AiReceipt.configured(this)){
            Toast.makeText(this,"先在 AI设置 里填 Key",Toast.LENGTH_LONG).show(); return; }
        LinearLayout box=new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(40,10,40,10);
        EditText q=new EditText(this);
        q.setHint("如：这个月花了多少？GST 能抵多少？");
        box.addView(q);
        new AlertDialog.Builder(this).setTitle("💬 问 Muse").setView(box)
          .setPositiveButton("问",(d,w)->{
              String question=q.getText().toString().trim();
              if(question.isEmpty()) return;
              Toast.makeText(this,"Muse 思考中…",Toast.LENGTH_LONG).show();
              new Thread(()->{
                  try{
                      String ans=AiReceipt.chat(this,ledgerSummary(),question);
                      runOnUiThread(()->{
                          TextView tv=new TextView(this); tv.setText(ans);
                          tv.setTextSize(16); tv.setPadding(48,32,48,32);
                          tv.setTextIsSelectable(true);
                          ScrollView sv=new ScrollView(this); sv.addView(tv);
                          new AlertDialog.Builder(this).setTitle("💬 Muse 回答")
                            .setView(sv).setPositiveButton("好",null).show();
                      });
                  }catch(Exception e){
                      runOnUiThread(()->Toast.makeText(this,
                        "问失败: "+e.getMessage(),Toast.LENGTH_LONG).show());
                  }
              }).start();
          }).setNegativeButton("取消",null).show();
    }
    String ledgerSummary(){
        StringBuilder sb=new StringBuilder();
        double tot=0,gstClaim=0; int n=0;
        Map<String,double[]> byCat=new TreeMap<>(), byMonth=new TreeMap<>();
        for(Map<String,String> m:db.all("")){
            double total=parse(m.get("total")),gst=parse(m.get("gst"));
            double pct=parse(m.get("business_pct"))/100.0;
            tot+=total; gstClaim+=gst*pct; n++;
            String date=m.getOrDefault("date","");
            String month=date.length()>=7?date.substring(0,7):"未知日期";
            double[] a=byMonth.computeIfAbsent(month,x->new double[3]);
            a[0]++; a[1]+=total; a[2]+=gst*pct;
            double[] c=byCat.computeIfAbsent(m.getOrDefault("category","Others"),x->new double[3]);
            c[0]++; c[1]+=total; c[2]+=gst*pct;
            sb.append(date).append(" ").append(m.get("merchant"))
              .append(" $").append(m.get("total")).append(" GST $").append(m.get("gst"))
              .append(" ").append(m.get("category")).append(" 生意")
              .append(m.get("business_pct")).append("%\n");
        }
        StringBuilder head=new StringBuilder();
        head.append(String.format(Locale.US,"共 %d 笔，总支出 $%.2f，可抵 GST $%.2f\n",n,tot,gstClaim));
        head.append("按月:\n");
        for(Map.Entry<String,double[]> e:byMonth.entrySet())
            head.append(String.format(Locale.US,"%s %d笔 $%.2f 可抵GST $%.2f\n",
                e.getKey(),(int)e.getValue()[0],e.getValue()[1],e.getValue()[2]));
        head.append("按类别:\n");
        for(Map.Entry<String,double[]> e:byCat.entrySet())
            head.append(String.format(Locale.US,"%s %d笔 $%.2f 可抵GST $%.2f\n",
                e.getKey(),(int)e.getValue()[0],e.getValue()[1],e.getValue()[2]));
        head.append("明细:\n");
        return head.toString()+sb.toString();
    }
    void showForm(Map<String,String> pre,Map<String,String> exist){
        Map<String,String> v=exist!=null?exist:(pre!=null?pre:new HashMap<>());
        ScrollView sv=new ScrollView(this); LinearLayout p=new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL); p.setPadding(30,10,30,10); sv.addView(p);
        EditText merchant=field(p,"商家名称",v.get("merchant"));
        EditText address=field(p,"商家地址",v.get("address"));
        EditText abn=field(p,"商家 ABN",v.get("abn"));
        String today=new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(new Date());
        EditText date=field(p,"日期 yyyy-MM-dd",v.getOrDefault("date",today));
        EditText time=field(p,"时间",v.get("time"));
        EditText total=field(p,"总金额 $（含GST）",v.get("total"));
        EditText gst=field(p,"GST 金额 $",v.get("gst"));
        TextView catLab=new TextView(this); catLab.setText("类别");
        catLab.setTextSize(12);
        catLab.setTextColor(android.graphics.Color.parseColor("#0E7C66"));
        catLab.setPadding(4,18,4,0); p.addView(catLab);
        Spinner cat=new Spinner(this);
        cat.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,CATS));
        int ci=Arrays.asList(CATS).indexOf(v.getOrDefault("category","Others")); if(ci>=0)cat.setSelection(ci);
        p.addView(cat);
        EditText payment=field(p,"付款方式 AMEX/VISA/现金…",v.get("payment"));
        EditText pct=field(p,"生意占比 %（报税抵扣比例）",v.getOrDefault("business_pct","100"));
        EditText items=field(p,"消费明细（每行一项）",v.get("items"));
        EditText note=field(p,"事由/备注（如：送货加油）",v.get("note"));
        long id=exist==null?0:Long.parseLong(exist.get("id"));
        AlertDialog.Builder bd=new AlertDialog.Builder(this)
          .setTitle(id>0?"编辑消费":"记一笔消费").setView(sv)
          .setPositiveButton("保存",(d,w)->{
              ContentValues cv=new ContentValues();
              cv.put("merchant",merchant.getText().toString().trim());
              cv.put("address",address.getText().toString().trim());
              cv.put("abn",abn.getText().toString().trim());
              cv.put("date",date.getText().toString().trim());
              cv.put("time",time.getText().toString().trim());
              cv.put("total",num(total)); cv.put("gst",num(gst));
              cv.put("category",CATS[cat.getSelectedItemPosition()]);
              cv.put("payment",payment.getText().toString().trim());
              cv.put("business_pct",(int)num(pct));
              cv.put("items",items.getText().toString().trim());
              cv.put("note",note.getText().toString().trim());
              cv.put("photo",photoPath); cv.put("ocr",ocrText);
              cv.put("created",System.currentTimeMillis());
              if(id==0){
                  Map<String,String> dup=db.findDuplicate(
                      date.getText().toString().trim(),time.getText().toString().trim(),
                      merchant.getText().toString().trim(),num(total));
                  if(dup!=null){
                      new AlertDialog.Builder(this).setTitle("⚠ 重复小票")
                        .setMessage("数据库里已有同一张：\n"+dup.get("date")+" "+dup.get("time")
                          +"\n"+dup.get("merchant")+"  $"+dup.get("total")
                          +"\n日期、时间、商家、金额都一样，不会重复保存。")
                        .setPositiveButton("知道了",null)
                        .setNegativeButton("仍然保存",(dd,ww)->doSave(cv,id,date,merchant))
                        .show();
                      return;
                  }
              }
              doSave(cv,id,date,merchant);
          }).setNegativeButton("取消",null);
        if(id>0) bd.setNeutralButton("删除",(d,w)->confirmDelete(exist));
        bd.show();
    }
    void doSave(ContentValues cv,long id,EditText date,EditText merchant){
              long rowId=db.save(cv,id);
              String savedPhoto=copyPhotoByDate(date.getText().toString().trim(),merchant.getText().toString().trim());
              if(savedPhoto.length()>0){ ContentValues pv=new ContentValues();
                  pv.put("photo",savedPhoto); db.save(pv,rowId); }
              refresh();
              Toast.makeText(this,"已保存",Toast.LENGTH_SHORT).show();
    }

    void showDetail(Map<String,String> m){
        ScrollView sv=new ScrollView(this); LinearLayout p=new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL); p.setPadding(30,10,30,10); sv.addView(p);
        try{
            Bitmap bm=null;
            String ph=m.getOrDefault("photo","");
            if(ph.startsWith("content://")) bm=MediaStore.Images.Media.getBitmap(getContentResolver(),Uri.parse(ph));
            else if(ph.length()>0) bm=BitmapFactory.decodeFile(ph);
            if(bm!=null){ ImageView iv=new ImageView(this); iv.setImageBitmap(bm);
                iv.setAdjustViewBounds(true); p.addView(iv); }
        }catch(Exception ignored){}
        TextView t=new TextView(this); t.setTextSize(16);
        double pct=parse(m.get("business_pct"))/100.0;
        t.setText("商家: "+m.get("merchant")+"\n地址: "+m.getOrDefault("address","")+"\nABN: "+m.get("abn")
          +"\n日期: "+m.get("date")+" "+m.get("time")
          +"\n总额: $"+m.get("total")+"  GST: $"+m.get("gst")
          +"\n类别: "+m.get("category")+"  付款: "+m.get("payment")
          +"\n生意占比: "+m.get("business_pct")+"%  可抵GST: $"+String.format(Locale.US,"%.2f",parse(m.get("gst"))*pct)
          +"\n明细:\n"+m.get("items")+"\n事由: "+m.get("note")
          +"\n\n--- OCR 原文 ---\n"+m.getOrDefault("ocr",""));
        p.addView(t);
        new AlertDialog.Builder(this).setTitle("消费详情").setView(sv)
          .setPositiveButton("编辑",(d,w)->showForm(null,m))
          .setNeutralButton("删除",(d,w)->confirmDelete(m))
          .setNegativeButton("关闭",null).show();
    }
    String copyPhotoByDate(String date,String merchant){
        // 小票图片按识别日期存到 Download/ExpenseBook/yyyy-MM-dd/商家.jpg
        try{
            if(photoPath==null||photoPath.length()==0) return "";
            InputStream in=photoPath.startsWith("content://")
                ? getContentResolver().openInputStream(Uri.parse(photoPath))
                : new FileInputStream(photoPath);
            if(in==null) return "";
            String name=(merchant.length()>0?merchant:"receipt").replaceAll("[^A-Za-z0-9._-]","_")
                +"_"+System.currentTimeMillis()+".jpg";
            ContentValues cv=new ContentValues();
            cv.put(MediaStore.Downloads.DISPLAY_NAME,name);
            cv.put(MediaStore.Downloads.MIME_TYPE,"image/jpeg");
            cv.put(MediaStore.Downloads.RELATIVE_PATH,
                Environment.DIRECTORY_DOWNLOADS+"/ExpenseBook/"+date);
            Uri out=getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,cv);
            if(out==null) return "";
            OutputStream os=getContentResolver().openOutputStream(out);
            byte[] buf=new byte[8192]; int n;
            while((n=in.read(buf))>0) os.write(buf,0,n);
            os.close(); in.close();
            Toast.makeText(this,"图片已存 Download/ExpenseBook/"+date,Toast.LENGTH_SHORT).show();
            return out.toString();
        }catch(Exception e){
            Toast.makeText(this,"图片保存失败: "+e.getMessage(),Toast.LENGTH_LONG).show();
            return "";
        }
    }
    void confirmDelete(Map<String,String> m){
        new AlertDialog.Builder(this).setTitle("删除这条记录？")
          .setMessage(m.get("date")+" "+m.get("merchant")+" $"+m.get("total")
              +"\n记录和小票图片一起删除，不能恢复。")
          .setPositiveButton("删除",(d,w)->{
              try{
                  String ph=m.getOrDefault("photo","");
                  if(ph.startsWith("content://"))
                      getContentResolver().delete(Uri.parse(ph),null,null);
                  else if(ph.length()>0) new File(ph).delete();
              }catch(Exception ignored){}
              db.delete(Long.parseLong(m.get("id"))); refresh();
              Toast.makeText(this,"已删除，图片一起删了",Toast.LENGTH_SHORT).show();
          }).setNegativeButton("取消",null).show();
    }
    double num(EditText e){ try{return Double.parseDouble(e.getText().toString().trim());}catch(Exception x){return 0;} }
    void refresh(){
        listBox.removeAllViews();
        String q=search==null?"":search.getText().toString().trim();
        // 本月汇总卡
        String month=new SimpleDateFormat("yyyy-MM",Locale.US).format(new Date());
        double mTotal=0,mGst=0; int mCount=0;
        for(Map<String,String> m:db.all("")){
            if(m.getOrDefault("date","").startsWith(month)){
                mCount++; mTotal+=parse(m.get("total"));
                mGst+=parse(m.get("gst"))*parse(m.get("business_pct"))/100.0;
            }
        }
        if(summaryView!=null) summaryView.setText(
            "本月支出  $"+String.format(Locale.US,"%.2f",mTotal)
            +"\n可抵 GST  $"+String.format(Locale.US,"%.2f",mGst)
            +"    共 "+mCount+" 笔");
        java.util.List<Map<String,String>> rows=db.all(q);
        if(listTitle!=null) listTitle.setText(q.isEmpty()?"全部记录（"+rows.size()+"笔）":"搜索结果（"+rows.size()+"笔）");
        if(rows.isEmpty()){
            TextView empty=new TextView(this);
            empty.setText(q.isEmpty()?"还没有记录，点上面「拍小票」或「手工记」添加":"没搜到，点「浏览全部」看所有记录");
            empty.setTextColor(Color.parseColor("#6B7A76")); empty.setPadding(20,30,20,30);
            listBox.addView(empty);
        }
        for(Map<String,String> m:rows){
            LinearLayout card=new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(roundBg("#FFFFFF",24));
            card.setPadding(36,28,36,28);
            LinearLayout.LayoutParams clp=new LinearLayout.LayoutParams(-1,-2);
            clp.setMargins(6,8,6,8); card.setLayoutParams(clp);
            LinearLayout top=new LinearLayout(this);
            TextView name=new TextView(this);
            name.setText(m.get("merchant")); name.setTextSize(17);
            name.setTextColor(Color.parseColor("#14201E"));
            name.setTypeface(null,android.graphics.Typeface.BOLD);
            name.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
            TextView amt=new TextView(this);
            amt.setText("$"+m.get("total")); amt.setTextSize(17);
            amt.setTextColor(Color.parseColor("#0E7C66"));
            amt.setTypeface(null,android.graphics.Typeface.BOLD);
            top.addView(name); top.addView(amt); card.addView(top);
            TextView sub=new TextView(this);
            sub.setText(m.get("date")+"  ·  GST $"+m.get("gst")+"  ·  生意"+m.get("business_pct")+"%");
            sub.setTextColor(Color.parseColor("#6B7A76")); sub.setTextSize(13);
            sub.setPadding(0,8,0,0); card.addView(sub);
            TextView chip=new TextView(this);
            chip.setText(m.get("category")); chip.setTextSize(12);
            chip.setTextColor(Color.parseColor("#0E7C66"));
            chip.setBackground(roundBg("#E3F2EE",16)); chip.setPadding(20,6,20,6);
            LinearLayout.LayoutParams chlp=new LinearLayout.LayoutParams(-2,-2);
            chlp.topMargin=14; chip.setLayoutParams(chlp); card.addView(chip);
            if(!m.getOrDefault("note","").isEmpty()){
                TextView note=new TextView(this); note.setText(m.get("note"));
                note.setTextColor(Color.parseColor("#6B7A76")); note.setTextSize(13);
                note.setPadding(0,10,0,0); card.addView(note);
            }
            card.setOnClickListener(v->showDetail(m));
            listBox.addView(card);
        }
    }
    void stats(){
        // 表格统计：下拉选 按月/按季/按年/按类型
        LinearLayout box=new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(24,10,24,10);
        Spinner mode=new Spinner(this);
        String[] modes={"按月","按季（BAS）","按年","按类型"};
        mode.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,modes));
        box.addView(mode);
        ChartView chart=new ChartView(this); box.addView(chart);
        PieView pie=new PieView(this); box.addView(pie);
        ScrollView sv=new ScrollView(this);
        TableLayout table=new TableLayout(this);
        table.setStretchAllColumns(true);
        sv.addView(table); box.addView(sv);
        Runnable rebuild=()->{
            table.removeAllViews();
            Map<String,double[]> agg=new TreeMap<>();
            for(Map<String,String> m:db.all("")){
                double total=parse(m.get("total")),gst=parse(m.get("gst"));
                double pct=parse(m.get("business_pct"))/100.0;
                String date=m.getOrDefault("date","");
                String key;
                int sel=mode.getSelectedItemPosition();
                if(sel==3) key=m.getOrDefault("category","Others");
                else if(date.length()>=7){
                    int y=Integer.parseInt(date.substring(0,4));
                    int mo=Integer.parseInt(date.substring(5,7));
                    if(sel==0) key=date.substring(0,7);
                    else if(sel==2) key=String.valueOf(y);
                    else { // 澳洲财年季: Q1 7-9月 Q2 10-12月 Q3 1-3月 Q4 4-6月
                        int fy=mo>=7?y+1:y;
                        int q=mo>=7?1:(mo>=10?2:2);
                        q=(mo>=7&&mo<=9)?1:(mo>=10)?2:(mo<=3)?3:4;
                        key=fy+"财年Q"+q;
                    }
                } else key="未知日期";
                double[] a=agg.computeIfAbsent(key,x->new double[4]);
                a[0]+=1; a[1]+=total; a[2]+=gst*pct; a[3]+=total*pct;
            }
            table.addView(statRow(new String[]{"期间","笔数","总额","可抵GST","生意支出"},true));
            double[] sum=new double[4];
            for(Map.Entry<String,double[]> e:agg.entrySet()){
                double[] a=e.getValue();
                for(int i=0;i<4;i++) sum[i]+=a[i];
                table.addView(statRow(new String[]{e.getKey(),
                    String.valueOf((int)a[0]),
                    String.format(Locale.US,"%.2f",a[1]),
                    String.format(Locale.US,"%.2f",a[2]),
                    String.format(Locale.US,"%.2f",a[3])},false));
            }
            List<String> cl=new ArrayList<>(); List<Double> cv2=new ArrayList<>();
            for(Map.Entry<String,double[]> e:agg.entrySet()){ cl.add(e.getKey()); cv2.add(e.getValue()[1]); }
            chart.setData(cl,cv2);
            // 饼图：本月各类型占比
            String ym=new java.text.SimpleDateFormat("yyyy-MM",Locale.US).format(new java.util.Date());
            boolean has=false;
            for(Map<String,String> m:db.all("")) if(Db.normDate(m.get("date")).startsWith(ym)) has=true;
            if(!has){
                String latest="";
                for(Map<String,String> m:db.all("")){
                    String d=Db.normDate(m.get("date"));
                    if(d.length()>=7&&d.substring(0,7).compareTo(latest)>0) latest=d.substring(0,7);
                }
                if(!latest.isEmpty()) ym=latest;
            }
            Map<String,Double> byCat=new TreeMap<>();
            for(Map<String,String> m:db.all("")){
                if(Db.normDate(m.get("date")).startsWith(ym)){
                    String cat=m.getOrDefault("category","Others");
                    byCat.put(cat,byCat.getOrDefault(cat,0.0)+parse(m.get("total")));
                }
            }
            List<Map.Entry<String,Double>> es=new ArrayList<>(byCat.entrySet());
            Collections.sort(es,(x,y)->Double.compare(y.getValue(),x.getValue()));
            List<String> pl=new ArrayList<>(); List<Double> pv=new ArrayList<>();
            for(Map.Entry<String,Double> e:es){ pl.add(e.getKey()); pv.add(e.getValue()); }
            pie.setData(ym+" 类型占比",pl,pv);
            table.addView(statRow(new String[]{"合计",String.valueOf((int)sum[0]),
                String.format(Locale.US,"%.2f",sum[1]),
                String.format(Locale.US,"%.2f",sum[2]),
                String.format(Locale.US,"%.2f",sum[3])},true));
        };
        mode.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            public void onItemSelected(AdapterView<?> p,View v,int i,long id){ rebuild.run(); }
            public void onNothingSelected(AdapterView<?> p){}
        });
        rebuild.run();
        new AlertDialog.Builder(this).setTitle("统计（报税/BAS）").setView(box)
          .setPositiveButton("好",null).show();
    }
    TableRow statRow(String[] cells,boolean bold){
        TableRow r=new TableRow(this);
        for(String c:cells){
            TextView t=new TextView(this); t.setText(c); t.setPadding(10,8,10,8);
            t.setTextSize(14);
            if(bold) t.setTypeface(null,android.graphics.Typeface.BOLD);
            r.addView(t);
        }
        return r;
    }
    void add(Map<String,double[]> map,String k,double t,double g,double biz){
        double[] a=map.computeIfAbsent(k,x->new double[3]); a[0]+=t;a[1]+=g;a[2]+=biz; }
    double parse(String s){ try{return Double.parseDouble(s);}catch(Exception e){return 0;} }

    void exportXlsx(){
        // 真 .xlsx：手写最小 Office Open XML，不引第三方库
        try{
            List<String[]> rows=new ArrayList<>();
            rows.add(new String[]{"日期","时间","商家","地址","ABN","总额","GST","类别","付款方式","生意占比%","可抵GST","生意金额","明细","事由"});
            for(Map<String,String> m:db.all("")){
                double pct=parse(m.get("business_pct"))/100.0;
                rows.add(new String[]{m.get("date"),m.get("time"),m.get("merchant"),
                    m.getOrDefault("address",""),m.get("abn"),m.get("total"),m.get("gst"),
                    m.get("category"),m.get("payment"),m.get("business_pct"),
                    String.format(Locale.US,"%.2f",parse(m.get("gst"))*pct),
                    String.format(Locale.US,"%.2f",parse(m.get("total"))*pct),
                    m.get("items"),m.get("note")});
            }
            StringBuilder sheet=new StringBuilder();
            sheet.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
              .append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData>");
            for(int r=0;r<rows.size();r++){
                sheet.append("<row r=\"").append(r+1).append("\">");
                String[] row=rows.get(r);
                for(int c=0;c<row.length;c++){
                    String ref=colName(c)+(r+1);
                    String val=row[c]==null?"":row[c];
                    boolean numeric=r>0 && (c==5||c==6||c==9||c==10||c==11);
                    if(numeric) sheet.append("<c r=\"").append(ref).append("\"><v>")
                        .append(val.length()==0?"0":val).append("</v></c>");
                    else sheet.append("<c r=\"").append(ref).append("\" t=\"inlineStr\"><is><t>")
                        .append(xmlEsc(val)).append("</t></is></c>");
                }
                sheet.append("</row>");
            }
            sheet.append("</sheetData></worksheet>");
            File dir=new File(getCacheDir(),"receipts"); dir.mkdirs();
            File out=new File(dir,"expenses.xlsx");
            java.util.zip.ZipOutputStream z=new java.util.zip.ZipOutputStream(new FileOutputStream(out));
            zipEntry(z,"[Content_Types].xml","<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
              +"<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
              +"<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
              +"<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
              +"<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>"
              +"<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/></Types>");
            zipEntry(z,"_rels/.rels","<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
              +"<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
              +"<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>");
            zipEntry(z,"xl/workbook.xml","<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
              +"<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" "
              +"xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">"
              +"<sheets><sheet name=\"消费记录\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>");
            zipEntry(z,"xl/_rels/workbook.xml.rels","<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
              +"<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
              +"<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/></Relationships>");
            zipEntry(z,"xl/worksheets/sheet1.xml",sheet.toString());
            z.close();
            Uri uri=FileProvider.getUriForFile(this,"com.zhangqun.expensebook.fileprovider",out);
            Intent i=new Intent(Intent.ACTION_SEND);
            i.setType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            i.putExtra(Intent.EXTRA_STREAM,uri);
            i.putExtra(Intent.EXTRA_SUBJECT,"expenses.xlsx");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i,"导出 Excel 给会计/邮箱"));
        }catch(Exception e){
            Toast.makeText(this,"导出失败: "+e.getMessage(),Toast.LENGTH_LONG).show();
        }
    }
    void zipEntry(java.util.zip.ZipOutputStream z,String name,String content) throws Exception {
        z.putNextEntry(new java.util.zip.ZipEntry(name));
        z.write(content.getBytes("UTF-8")); z.closeEntry();
    }
    String colName(int c){ StringBuilder sb=new StringBuilder();
        c++; while(c>0){ int m=(c-1)%26; sb.insert(0,(char)('A'+m)); c=(c-1)/26; }
        return sb.toString(); }
    String xmlEsc(String s){ return s.replace("&","&amp;").replace("<","&lt;")
        .replace(">","&gt;").replace("\"","&quot;"); }
    void exportCsv(){
        StringBuilder sb=new StringBuilder("date,time,merchant,abn,total,gst,category,payment,business_pct,claimable_gst,business_amount,items,note\n");
        for(Map<String,String> m:db.all("")){
            double pct=parse(m.get("business_pct"))/100.0;
            sb.append(csv(m.get("date"))).append(',').append(csv(m.get("time"))).append(',')
              .append(csv(m.get("merchant"))).append(',').append(csv(m.get("abn"))).append(',')
              .append(m.get("total")).append(',').append(m.get("gst")).append(',')
              .append(csv(m.get("category"))).append(',').append(csv(m.get("payment"))).append(',')
              .append(m.get("business_pct")).append(',')
              .append(String.format(Locale.US,"%.2f",parse(m.get("gst"))*pct)).append(',')
              .append(String.format(Locale.US,"%.2f",parse(m.get("total"))*pct)).append(',')
              .append(csv(m.get("items"))).append(',').append(csv(m.get("note"))).append('\n');
        }
        Intent i=new Intent(Intent.ACTION_SEND); i.setType("text/csv");
        i.putExtra(Intent.EXTRA_SUBJECT,"expenses.csv"); i.putExtra(Intent.EXTRA_TEXT,sb.toString());
        startActivity(Intent.createChooser(i,"导出 CSV 给会计/邮箱"));
    }
    String csv(String s){ return "\""+(s==null?"":s.replace("\"","\"\""))+"\""; }
}
