package cn.shelf;

import static cn.shelf.U.*;
import com.google.gson.*;
import java.io.*;
import java.nio.channels.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/** Private child of the WebView2 shell. JSON is framed by lines on redirected pipes, never a local HTTP server. */
public final class Desktop {
    final Engine engine;
    final Directories directories;
    final Library lib;
    final PrintWriter writer=new PrintWriter(new OutputStreamWriter(System.out,StandardCharsets.UTF_8),true);
    final ExecutorService commands=Executors.newSingleThreadExecutor();
    final ExecutorService queries=Executors.newFixedThreadPool(2);
    Desktop(File dir)throws Exception{
        lib=new Library(dir,new WinDb(dir),false);
        engine=new Engine(lib,new WinMedia(),new File("models").getAbsoluteFile(),new WinKey(lib));
        directories=new Directories(lib);
        commands.execute(()->engine.archives.clear(7L*86400000));
    }
    Object windows(String method,JsonObject a)throws Exception{
        switch(method){
            case "disk":{
                int n=0,seen=0,duplicates=0;String warning="";
                List<String> paths=arr(a,"paths");
                Set<String> known;
                synchronized(lib){known=new HashSet<>(lib.all.keySet());}
                try{
                    for(String path:paths){
                        engine.work="收进书架 "+(++seen)+" / "+paths.size();
                        try{
                            File file=new File(path);
                            if(file.isDirectory()){directories.add(path,false);continue;}
                            String id=lib.disk(file,true,"电脑导入");if(!known.add(id))duplicates++;n++;
                        }catch(Exception e){warning=err(e);}
                    }
                }finally{engine.work="";}
                String text=(n>0?"已保存 "+n+" 份"+(duplicates>0?"，合并重复 "+duplicates+" 份":""):"")+(warning.isEmpty()?"":" "+warning);
                if(text.isEmpty())text="已开始监看目录，文件稳定后自动收录";
                engine.message(text);return true;
            }
            case "drafts":return engine.archives.drafts.list();
            case "keepDraft":return engine.archives.drafts.retain(str(a,"token"),str(a,"hash"));
            case "roots":return directories.info();
            case "rootAdd":directories.add(str(a,"path"),yes(a,"copy"));return true;
            case "rootMode":directories.mode(str(a,"path"),yes(a,"copy"));return true;
            case "rootRemove":directories.remove(str(a,"path"));return true;
            case "scan":directories.request();return true;
            case "copyPath":return engine.archives.openCopy(str(a,"id")).getAbsolutePath();
            case "sourcePath":{
                File file=new File(lib.ref(str(a,"id"),true));
                check(file.isFile()&&hash(file).equals(str(a,"id")),"原件已移走或内容发生了变化");return file.getCanonicalPath();
            }
            case "webAddress":{
                String url=lib.require(str(a,"id")).get("link");check(link(url),"链接无效");return url;
            }
            case "filename":return engine.archives.name(str(a,"id"));
            case "backup":case "export":case "save":{
                File dest=new File(str(a,"path")).getCanonicalFile();
                check(!dest.toPath().startsWith(lib.home.getCanonicalFile().toPath())&&!dest.exists(),"请另选一个未使用的文件名，原文件不会被覆盖");
                File tmp=File.createTempFile(".shelf-",".tmp",dest.getParentFile());
                try{
                    int missing;
                    try(FileOutputStream out=new FileOutputStream(tmp)){missing=engine.write(method,a,out);}
                    java.nio.file.Files.move(tmp.toPath(),dest.toPath());
                    String msg=(method.equals("backup")?"备份已保存":"已导出")+" · "+dest.getName();
                    if(missing>0)msg+="。"+missing+" 份本地引用失效，只保留了记录";
                    engine.message(msg);return true;
                }finally{tmp.delete();}
            }
            case "restore":{
                try(InputStream in=new FileInputStream(str(a,"path"))){String result=engine.restore(in);engine.message(result);return result;}
            }
            case "status":{JsonObject result=engine.pulse();result.addProperty("scan",directories.status);return result;}
            default:return engine.call(method,a);
        }
    }
    void handle(JsonObject req){
        String op=str(req,"op");JsonObject args=req.getAsJsonObject("args");int id=req.get("seq").getAsInt();
        try{
            Object result=windows(op,args);
            writer.println(JSON.toJson(obj("seq",id,"value",result)));
        }catch(Exception|LinkageError|OutOfMemoryError e){
            if(Boolean.getBoolean("shelf.trace"))e.printStackTrace(System.err);
            writer.println(JSON.toJson(obj("seq",id,"error",err(e))));
        }
    }
    void serve()throws Exception{
        BufferedReader in=new BufferedReader(new InputStreamReader(System.in,StandardCharsets.UTF_8));
        String line;
        while((line=in.readLine())!=null){
            JsonObject req=JsonParser.parseString(line).getAsJsonObject();
            String op=str(req,"op");
            (op.matches("snapshot|detail|status|search|roots|preview")?queries:commands).execute(()->handle(req));
        }
        directories.close();commands.shutdown();queries.shutdown();commands.awaitTermination(20,TimeUnit.SECONDS);engine.close();
    }
    public static void main(String[] args)throws Exception{
        File root=new File(args[0]).getCanonicalFile();mkdir(root);
        System.setProperty("pdfbox.fontcache",root.getPath());
        try(RandomAccessFile owner=new RandomAccessFile(new File(root,"instance.lock"),"rw");FileLock lock=owner.getChannel().tryLock()){
            check(lock!=null,"TermKite 资料库已经在使用中");
            new Desktop(root).serve();
        }finally{System.exit(0);}
    }
}
