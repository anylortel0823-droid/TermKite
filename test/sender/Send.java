package cn.shelf.synthetic;
import android.app.Activity;
import android.os.Bundle;
import android.net.Uri;
import android.content.*;
import android.widget.*;
import java.util.*;
public class Send extends Activity{
    public void onCreate(Bundle b){
        super.onCreate(b);LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);layout.setPadding(40,140,40,40);
        setContentView(layout);
        int i=0;
        for(String name:new String[]{"分享 PDF 和截图","分享 PDF","分享截图","分享文字","分享链接","分享无后缀 PDF"}){
            Button button=new Button(this);button.setText(name);final int index=i++;
            button.setOnClickListener(v->send(index));layout.addView(button);
        }
    }
    void send(int i){
        Intent intent=new Intent(i==0?Intent.ACTION_SEND_MULTIPLE:Intent.ACTION_SEND);
        if(i<3||i==5){
            Uri pdf=Uri.parse("content://cn.shelf.synthetic.fixtures/"+(i==5?"bare":"pdf"));
            Uri img=Uri.parse("content://cn.shelf.synthetic.fixtures/img");
            if(i==0){
                intent.setType("*/*");
                intent.putParcelableArrayListExtra(Intent.EXTRA_STREAM,new ArrayList<Uri>(Arrays.asList(pdf,img)));
            }else {intent.setType(i!=2?"application/pdf":"image/png");intent.putExtra(Intent.EXTRA_STREAM,i!=2?pdf:img);}
            ClipData clip=ClipData.newUri(getContentResolver(),"作业",i==2?img:pdf);
            if(i==0)clip.addItem(new ClipData.Item(img));
            intent.setClipData(clip);intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        }else{intent.setType("text/plain");intent.putExtra(Intent.EXTRA_TEXT,i==3?"周四交纸质版，记得附上分工说明。":"https://example.org/math/5");}
        startActivity(Intent.createChooser(intent,"系统分享测试"));
    }
}
