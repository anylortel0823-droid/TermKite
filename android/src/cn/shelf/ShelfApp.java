package cn.shelf;

import android.app.Application;
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader;
import java.util.concurrent.*;
import java.io.*;
import static cn.shelf.U.*;

public final class ShelfApp extends Application {
    final ExecutorService commands=Executors.newSingleThreadExecutor();
    final ExecutorService queries=Executors.newFixedThreadPool(2);
    Future<Engine> ready;
    volatile boolean visible;
    public void onCreate(){
        super.onCreate();
        ready=commands.submit(()->{
            PDFBoxResourceLoader.init(this);
            File models=new File(getFilesDir(),"models");
            mkdir(models);
            String[] sums={"d2a7720d45a54257208b1e13e36a8479894cb74155a5efe29462512d42f49da9","48fc40f24f6d2a207a2b1091d3437eb3cc3eb6b676dc3ef9c37384005483683b"};
            int i=0;
            for(String name:new String[]{"det.onnx","rec.onnx"}){
                File f=new File(models,name);String sum=sums[i++];
                if(f.isFile()&&sum.equals(hash(f)))continue;
                File tmp=new File(models,name+".tmp");
                try(InputStream in=getAssets().open("models/"+name)){check(stage(in,tmp,MAX_FILE).equals(sum),"识别模型损坏，请重新安装");}
                move(tmp,f);
            }
            File home=new File(getFilesDir(),"library");
            Library lib=new Library(home,new AndroidDb(home),true);
            Engine e=new Engine(lib,new AndroidMedia(),models,null);
            e.lan.setActive(visible);return e;
        });
    }
    void active(boolean yes){
        visible=yes;queries.execute(()->{try{ready.get().lan.setActive(visible);}catch(Exception ignored){}});
    }
}
