package cn.shelf.synthetic;
import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.widget.TextView;
import java.io.*;
import java.security.*;
import java.util.*;
import java.util.zip.*;
/** Independent test-only consumer that validates the content URI and can journal its digest. */
public class CheckDoc extends Activity{
    public void onCreate(Bundle b){
        super.onCreate(b);
        Intent intent=getIntent();
        TextView view=new TextView(this);view.setPadding(60,170,60,60);view.setTextSize(17);
        setContentView(view);
        if(intent.hasExtra("clip")){
            String s=intent.getStringExtra("clip");
            getWindow().getDecorView().postDelayed(()->{
                ((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("测试",s));finish();
            },420);return;
        }
        Uri uri=intent.getData();
        if(uri==null)uri=(Uri)intent.getParcelableExtra(Intent.EXTRA_STREAM);
        try{
            if(uri==null||!"cn.shelf.bookcase.out".equals(uri.getAuthority()))throw new IOException("Not a Shelf URI");
            MessageDigest md=MessageDigest.getInstance("SHA-256");byte[] buf=new byte[65536];long size=0;int n;
            try(InputStream in=getContentResolver().openInputStream(uri)){
             while((n=in.read(buf))!=-1){md.update(buf,0,n);size+=n;}
            }
            StringBuilder hash=new StringBuilder();
            for(byte x:md.digest())hash.append(String.format(Locale.ROOT,"%02x",x));
            boolean readOnly=false;
            try{getContentResolver().openFileDescriptor(uri,"rw").close();}catch(Exception expected){readOnly=true;}
            String note="";
            if(uri.getLastPathSegment().endsWith("docx"))try(ZipInputStream zip=new ZipInputStream(getContentResolver().openInputStream(uri))){
                ZipEntry e;
                while((e=zip.getNextEntry())!=null)if(e.getName().equals("word/document.xml")){
                    ByteArrayOutputStream out=new ByteArrayOutputStream();
                    while((n=zip.read(buf))!=-1)out.write(buf,0,n);
                    String xml=out.toString("UTF-8");
                    note=xml.contains("提交稿")?"第 6 题解答 · 提交稿":"其他版本";
                }
            }
            String text="独立接收检查\n\n"+uri.getLastPathSegment()+"\n\n"+note+"\n\n大小 "+size+" 字节\n只读授权 "+readOnly+"\n\nSHA-256\n"+hash;
            view.setText(text);android.util.Log.i("ShelfReceiver",text.replace("\n"," "));
        }catch(Exception x){view.setText("FAILED "+x.getMessage());}
    }
}
