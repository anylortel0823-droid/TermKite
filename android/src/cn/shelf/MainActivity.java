package cn.shelf;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.database.Cursor;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import com.google.gson.*;
import static cn.shelf.U.*;

public final class MainActivity extends Activity {
    static final String ORIGIN="https://shelf.invalid/";
    static final int PICK=11,PHOTO=12,WRITE=13,RESTORE=14;
    ShelfApp app;
    WebView web;
    FrameLayout frame;
    String writeMode;
    JsonObject writeArgs;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        app=(ShelfApp)getApplication();
        if(state!=null&&state.containsKey("write")){
            writeMode=state.getString("mode");writeArgs=JsonParser.parseString(state.getString("write")).getAsJsonObject();
        }
        frame=new FrameLayout(this);
        web=new WebView(this);
        frame.addView(web,new FrameLayout.LayoutParams(-1,-1));
        applyPaper(getPreferences(MODE_PRIVATE).getBoolean("nightReading",false));
        if(Build.VERSION.SDK_INT>=30){
            getWindow().setDecorFitsSystemWindows(false);
            frame.setOnApplyWindowInsetsListener((v,w)->{
                Insets i=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
                v.setPadding(i.left,i.top,i.right,i.bottom);return WindowInsets.CONSUMED;
            });
        }
        setContentView(frame);
        WebSettings settings=web.getSettings();settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);settings.setSupportMultipleWindows(false);
        settings.setCacheMode(WebSettings.LOAD_NO_CACHE);
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest req){return true;}
            @Override public WebResourceResponse shouldInterceptRequest(WebView view,WebResourceRequest req){
                String raw=req.getUrl().toString(),path=req.getUrl().getPath();
                if(raw.startsWith(ORIGIN)&&path!=null&&path.matches("/[a-zA-Z0-9_./-]+")&&!path.contains("..")){
                    try{
                        String type=path.endsWith(".js")?"application/javascript":path.endsWith(".css")?"text/css":path.endsWith(".svg")?"image/svg+xml":path.endsWith(".html")?"text/html":
                                path.endsWith(".webp")?"image/webp":path.endsWith(".png")?"image/png":path.endsWith(".woff2")?"font/woff2":"application/octet-stream";
                        return new WebResourceResponse(type,type.startsWith("image/")||type.startsWith("font/")?null:"utf-8",getAssets().open("web"+path));
                    }catch(IOException ignored){}
                }
                return new WebResourceResponse("text/plain","utf-8",403,"Blocked",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));
            }
        });
        web.addJavascriptInterface(new Bridge(),"ShelfNative");
        web.loadUrl(ORIGIN+"index.html");
        if(state==null)acceptShare(getIntent());
    }
    // Match the system insets to the local reading colour, including edge-to-edge devices.
    private void applyPaper(boolean night){
        if(web==null)return;
        int color=night?Color.rgb(18,35,48):Color.rgb(251,249,242);
        frame.setBackgroundColor(color);
        web.setBackgroundColor(color);
        Window window=getWindow();
        if(Build.VERSION.SDK_INT<35){
            window.setStatusBarColor(color);window.setNavigationBarColor(color);
        }
        if(Build.VERSION.SDK_INT>=30){
            WindowInsetsController bars=window.getInsetsController();
            int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            if(bars!=null)bars.setSystemBarsAppearance(night?0:mask,mask);
        }else{
            View decor=window.getDecorView();
            int mask=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            int previous=decor.getSystemUiVisibility();
            decor.setSystemUiVisibility(night?(previous & ~mask):(previous | mask));
        }
    }
    @Override protected void onSaveInstanceState(Bundle state){
        super.onSaveInstanceState(state);
        if(writeArgs!=null){state.putString("mode",writeMode);state.putString("write",writeArgs.toString());}
    }
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);acceptShare(intent);}
    @Override protected void onResume(){super.onResume();app.active(true);if(web!=null)web.onResume();}
    @Override protected void onPause(){app.active(false);if(web!=null)web.onPause();super.onPause();}
    @Override protected void onDestroy(){
        if(web!=null){web.removeJavascriptInterface("ShelfNative");web.destroy();web=null;}super.onDestroy();
    }
    @Override public void onBackPressed(){
        if(web==null){finish();return;}
        web.evaluateJavascript("window.shelfBack && window.shelfBack()",v->{if(!"true".equals(v))moveTaskToBack(true);});
    }
    void respond(int seq,Object value,String error){
        String reply=JSON.toJson(obj("seq",seq,"value",value,"error",error));
        runOnUiThread(()->{
            if(web!=null)web.evaluateJavascript("window.shelfReply("+reply+")",null);
        });
    }
    void toast(String msg){runOnUiThread(()->Toast.makeText(getApplicationContext(),msg,Toast.LENGTH_LONG).show());}
    final class Bridge{
        @JavascriptInterface public void send(String payload){
            JsonObject req=JsonParser.parseString(payload).getAsJsonObject();
            int seq=req.get("seq").getAsInt();String op=str(req,"op");JsonObject a=req.getAsJsonObject("args");
            if("appearance".equals(op)){
                boolean night=a.has("night")&&a.get("night").getAsBoolean();
                runOnUiThread(()->{
                    if(web==null)return;
                    applyPaper(night);
                    getPreferences(MODE_PRIVATE).edit().putBoolean("nightReading",night).apply();
                    respond(seq,true,null);
                });
                return;
            }
            (op.matches("status|snapshot|search|detail|preview")?app.queries:app.commands).execute(()->{
                try{
                    Engine e=app.ready.get();
                    switch(op){
                        case "pick":case "photo":case "save":case "export":case "backup":case "restore":
                        case "paste":case "clipboard":case "link":
                            runOnUiThread(()->{
                                try{respond(seq,system(e,op,a),null);}catch(Exception x){respond(seq,null,err(x));}
                            });return;
                        case "shareText":{
                            String id=str(a,"id");check(e.lib.require(id).get("kind").matches("link|text"),"请使用文件分享");
                            File source=e.lib.file(id,true);
                            check(source.length()<=192*1024,"文字过长，请使用文件分享");
                            final String full=Office.plain(source);
                            runOnUiThread(()->{
                                try{
                                    Intent text=new Intent(Intent.ACTION_SEND).setType("text/plain");
                                    text.putExtra(Intent.EXTRA_TEXT,full);
                                    startActivity(Intent.createChooser(text,"分享原文"));respond(seq,true,null);
                                }catch(Exception ex){respond(seq,null,"无法分享，请复制文字后粘贴");}
                            });return;
                        }
                        case "open":case "share":{
                            ArrayList<Uri> list=new ArrayList<>();
                            List<String> ids=arr(a,"ids");if(ids.isEmpty())ids=Collections.singletonList(str(a,"id"));
                            for(String id:ids)list.add(ReadOnly.uri(e.archives.openCopy(id,a)));
                            runOnUiThread(()->{
                                try{sendFiles(list,op.equals("open"));respond(seq,true,null);}
                                catch(Exception x){respond(seq,null,"没有可用的打开方式。仍可在 TermKite 内查看正文，或另存到本地");}
                            });return;
                        }
                        case "credits":{
                            String name=str(a,"file");
                            if(name.isEmpty()){respond(seq,getAssets().list("credits"),null);return;}
                            check(!name.contains("/")&&!name.contains(".."),"文件名无效");
                            try(InputStream input=getAssets().open("credits/"+name)){respond(seq,utf(read(input,3000000)),null);}
                            return;
                        }
                        default:respond(seq,e.call(op,a),null);
                    }
                }catch(Exception|LinkageError|OutOfMemoryError x){respond(seq,null,err(x));}
            });
        }
    }
    Object system(Engine e,String op,JsonObject a)throws Exception{
        switch(op){
            case "photo":case "pick":case "restore":{
                boolean image=op.equals("photo"),restore=op.equals("restore");
                Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(image?"image/*":"*/*");
                pick.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,!restore);
                if(image&&Build.VERSION.SDK_INT>=33){
                    Intent gallery=new Intent(MediaStore.ACTION_PICK_IMAGES).setType("image/*");
                    gallery.putExtra(MediaStore.EXTRA_PICK_IMAGES_MAX,Math.min(MediaStore.getPickImagesMaxLimit(),100));
                    try{startActivityForResult(gallery,PHOTO);return true;}catch(ActivityNotFoundException ignored){}
                }
                startActivityForResult(pick,restore?RESTORE:image?PHOTO:PICK);return true;
            }
            case "save":case "export":case "backup":{
                writeMode=op;writeArgs=a;
                String name=op.equals("backup")?"TermKite-"+new java.text.SimpleDateFormat("yyyyMMdd-HHmm",Locale.ROOT).format(new Date())+".shelf.zip":
                    op.equals("save")?e.archives.outputName(a):safeName(str(a,"name"))+".zip";
                Intent save=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType(ReadOnly.mime(name)).putExtra(Intent.EXTRA_TITLE,name);
                startActivityForResult(save,WRITE);return true;
            }
            case "paste":case "clipboard":{
                ClipboardManager cb=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
                if(op.equals("clipboard")){cb.setPrimaryClip(ClipData.newPlainText("TermKite",str(a,"text")));return true;}
                ClipData clip=cb.getPrimaryClip();
                if(clip==null||clip.getItemCount()==0||clip.getItemAt(0).getText()==null)return "";
                return clip.getItemAt(0).getText().toString();
            }
            case "link":{
                String url=e.lib.require(str(a,"id")).get("link");check(link(url),"链接无效");
                startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE));return true;
            }
            default:return false;
        }
    }
    void sendFiles(ArrayList<Uri> list,boolean open){
        boolean many=list.size()>1;Uri first=list.get(0);
        Intent i=new Intent(open?Intent.ACTION_VIEW:many?Intent.ACTION_SEND_MULTIPLE:Intent.ACTION_SEND);
        if(open)i.setDataAndType(first,getContentResolver().getType(first));
        else{
            i.setType(many?"*/*":getContentResolver().getType(first));
            if(many)i.putParcelableArrayListExtra(Intent.EXTRA_STREAM,list);else i.putExtra(Intent.EXTRA_STREAM,first);
        }
        ClipData data=ClipData.newUri(getContentResolver(),"TermKite",first);
        for(int n=1;n<list.size();n++)data.addItem(new ClipData.Item(list.get(n)));
        i.setClipData(data);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(open?i:Intent.createChooser(i,"分享离线副本"));
    }
    static void add(Set<Uri> uris,Uri u){
        if(u!=null&&"content".equals(u.getScheme())&&!ReadOnly.AUTH.equals(u.getAuthority()))uris.add(u);
    }
    Set<Uri> uris(Intent data){
        Set<Uri> uris=new LinkedHashSet<>();ClipData clip=data.getClipData();
        if(clip!=null)for(int j=0;j<clip.getItemCount();j++)add(uris,clip.getItemAt(j).getUri());
        if(Intent.ACTION_SEND_MULTIPLE.equals(data.getAction())){
            ArrayList<Uri> list=data.getParcelableArrayListExtra(Intent.EXTRA_STREAM);
            if(list!=null)for(Uri item:list)add(uris,item);
        }else if(Intent.ACTION_SEND.equals(data.getAction()))add(uris,(Uri)data.getParcelableExtra(Intent.EXTRA_STREAM));
        add(uris,data.getData());return uris;
    }
    void acceptShare(Intent data){
        if(data==null||(!Intent.ACTION_SEND.equals(data.getAction())&&!Intent.ACTION_SEND_MULTIPLE.equals(data.getAction())))return;
        if((data.getFlags()&Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)!=0)return;
        try{
            String origin="系统分享";
            Uri ref=getReferrer();
            if(ref!=null&&"android-app".equals(ref.getScheme())&&ref.getHost()!=null&&!ref.getHost().equals(getPackageName())){
                PackageManager pm=getPackageManager();
                try{origin+=" · "+pm.getApplicationLabel(pm.getApplicationInfo(ref.getHost(),0));}catch(Exception ignored){}
            }
            CharSequence body=data.getCharSequenceExtra(Intent.EXTRA_TEXT);
            Set<Uri> files=uris(data);
            String title=data.getStringExtra(Intent.EXTRA_SUBJECT);
            String shared=body==null?"":body.toString().trim();
            if(shared.isEmpty()&&data.getClipData()!=null&&data.getClipData().getItemCount()>0){
                CharSequence extra=data.getClipData().getItemAt(0).getText();
                if(extra!=null)shared=extra.toString().trim();
            }
            // Keep captions delivered with attachments. Do not import a provider's private URI as text.
            if(!files.isEmpty()&&(shared.startsWith("content://")||shared.startsWith("file://")||shared.equals(title)))shared="";
            collect(files,shared,title==null?"":title,origin);
        }catch(RuntimeException ex){toast("没有收到可读取的内容。请先保存到手机，再从 TermKite 选择文件");}
        setIntent(new Intent(Intent.ACTION_MAIN));
    }
    long advertisedSize(Uri uri){
        try(Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.SIZE},null,null,null)){
            if(c!=null&&c.moveToFirst()&&!c.isNull(0))return c.getLong(0);
        }catch(Exception ignored){}
        return -1;
    }
    String name(Uri uri){
        String label="";
        try(Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(c!=null&&c.moveToFirst()&&c.getString(0)!=null&&!c.getString(0).trim().isEmpty())label=c.getString(0);
        }catch(Exception ignored){}
        String suffix=null;
        try{
            String mime=getContentResolver().getType(uri);
            if(mime!=null)suffix=MimeTypeMap.getSingleton().getExtensionFromMimeType(mime.split(";",2)[0].trim().toLowerCase(Locale.ROOT));
        }catch(Exception ignored){}
        return providerName(label,suffix);
    }
    void collect(Set<Uri> uris,String text,String title,String source){
        app.commands.execute(()->{
            Engine e=null;
            try{
                e=app.ready.get();int n=0,duplicates=0,fail=0;String failure="";
                Set<String> known;
                synchronized(e.lib){known=new HashSet<>(e.lib.all.keySet());}
                if(!text.isEmpty()){
                    try{String id=e.lib.text(text,title,source);if(!known.add(id))duplicates++;n++;}
                    catch(Exception ex){failure=err(ex);fail++;}
                }
                int cursor=0;
                for(Uri uri:uris){
                    e.work="正在保存 "+(++cursor)+" / "+uris.size();
                    try(InputStream in=getContentResolver().openInputStream(uri)){
                        check(in!=null,"文件无法读取");
                        String id=e.lib.collect(in,name(uri),source,"","",advertisedSize(uri));if(!known.add(id))duplicates++;n++;
                    }catch(Exception ex){
                        if(fail++==0)failure=ex instanceof SecurityException?"来源应用未授予读取权限":ex instanceof FileNotFoundException?"文件已移动或下载未完成":err(ex);
                    }
                }
                String msg=n>0?(n==duplicates?"已合并 "+n+" 份重复资料，保留来源":"已保存 "+(n-duplicates)+" 份"+(duplicates>0?"，合并重复 "+duplicates+" 份":"，可稍后整理")):"未收到可读取的资料";
                if(fail>0||n==0)msg+="。"+(fail>0?fail+" 份读取失败，"+cut(failure,90)+"。":"")+"请先保存到手机，再用「选择文件」导入";
                e.message(msg);if(!app.visible)toast(msg);
                if(e.lan.paired()&&app.visible)e.lan.instant();
            }catch(Exception ex){toast(err(ex));}
            finally{if(e!=null)e.work="";}
        });
    }
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(result!=RESULT_OK||data==null)return;
        if(code==PICK||code==PHOTO){collect(uris(data),"","",code==PHOTO?"手机相册":"手机文件");return;}
        Uri uri=data.getData();if(uri==null||!"content".equals(uri.getScheme()))return;
        String mode=writeMode;JsonObject args=writeArgs;writeArgs=null;
        app.commands.execute(()->{
            try{
                Engine e=app.ready.get();
                if(code==RESTORE)try(InputStream in=getContentResolver().openInputStream(uri)){
                    check(in!=null,"未能打开备份");e.message(e.restore(in));
                }else if(code==WRITE&&mode!=null&&args!=null){
                    File temp=e.lib.temp();
                    try{
                        int missing;
                        try(FileOutputStream out=new FileOutputStream(temp)){missing=e.write(mode,args,out);}
                        try(OutputStream out=getContentResolver().openOutputStream(uri,"wt");InputStream input=new FileInputStream(temp)){
                            check(out!=null,"不能写入目标目录");copy(input,out,Long.MAX_VALUE,null);
                        }
                        e.message((mode.equals("backup")?"备份已保存":"导出完成")+(missing>0?"。"+missing+" 份引用无法读取，仅保留记录":""));
                    }finally{temp.delete();}
                }
            }catch(Exception ex){toast("操作未完成 · "+err(ex));}
        });
    }
}
