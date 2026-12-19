package cn.shelf;

import static cn.shelf.U.*;
import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import com.google.gson.*;

/** Polling works on remote and removable download folders too. Require two stable samples. */
final class Directories implements AutoCloseable {
    final Library lib;
    final ScheduledExecutorService timer=Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r,"Shelf-Scan");t.setDaemon(true);return t;});
    final Map<String,String> pending=new HashMap<>();
    volatile int checked,added,skipped;
    volatile String status="",warn="";
    volatile long last;
    volatile boolean closed;
    final AtomicBoolean requested=new AtomicBoolean(),recheck=new AtomicBoolean();
    Directories(Library lib){this.lib=lib;timer.scheduleWithFixedDelay(this::scan,1,8,TimeUnit.SECONDS);}
    List<String[]> roots(){synchronized(lib){return lib.db.rows("SELECT path,mode FROM roots ORDER BY mode,path");}}
    JsonObject info(){return obj("roots",roots(),"status",status,"checked",checked,"added",added,"skipped",skipped,"warn",warn,"last",last);}
    void request(){
        if(requested.compareAndSet(false,true))timer.execute(()->{try{scan();}finally{requested.set(false);}});
    }
    void add(String raw,boolean managed)throws Exception{
        File f=new File(raw).getCanonicalFile();
        check(f.isDirectory()&&f.getParentFile()!=null,"请选择具体资料目录，不支持整块磁盘");
        check(!f.toPath().startsWith(lib.home.getCanonicalFile().toPath()),"不能监看 TermKite 数据目录");
        synchronized(lib){lib.db.run("INSERT OR REPLACE INTO roots VALUES(?,?)",f.getPath(),managed?"copy":"ref");}
        request();
    }
    void mode(String raw,boolean copy){
        synchronized(lib){
            check(lib.db.one("SELECT mode FROM roots WHERE path=?",raw)!=null,"目录已移除，请重新选择");
            lib.db.run("UPDATE roots SET mode=? WHERE path=?",copy?"copy":"ref",raw);
        }
        request();
    }
    void remove(String raw){synchronized(lib){lib.db.run("DELETE FROM roots WHERE path=?",raw);}}
    static boolean skip(Path p,BasicFileAttributes attrs){
        String n=p.getFileName().toString().toLowerCase(Locale.ROOT);
        if(attrs.isSymbolicLink()||attrs.isOther()||n.startsWith(".")||n.startsWith("~")||n.startsWith("$")||n.startsWith("._"))return true;
        try{
            int a=(Integer)Files.getAttribute(p,"dos:attributes",LinkOption.NOFOLLOW_LINKS);
            // Skip placeholders (offline/recall), system files and untrusted directory links.
            // A fully hydrated cloud file may still have FILE_ATTRIBUTE_REPARSE_POINT.
            if((a&(0x2|0x4|0x1000|0x40000|0x400000))!=0)return true;
            if(attrs.isDirectory()&&(a&0x400)!=0&&(a&0x80000)==0)return true;
        }catch(Exception ignored){}
        return !attrs.isDirectory()&&(n.endsWith(".tmp")||n.endsWith(".part")||n.endsWith(".crdownload")
                ||n.endsWith(".download")||n.endsWith(".partial")||n.endsWith(".shelf.zip")||type(n).equals("other")&&!StudyFormats.attachment(ext(n)));
    }
    void scan(){
        if(closed)return;
        try{
            List<String[]> roots=roots();if(roots.isEmpty())return;
            Map<String,String[]> known=new HashMap<>();
            synchronized(lib){for(String[] r:lib.db.rows("SELECT path,stamp,size,id FROM refs"))known.put(r[0],r);}
            checked=skipped=0;warn="";int before=added;
            Set<String> encountered=new HashSet<>(),watched=new HashSet<>(),online=new HashSet<>();
            for(String[] root:roots){
                Path dir=Paths.get(root[0]);boolean copy=root[1].equals("copy");
                status="扫描 "+dir.getFileName();
                for(String path:known.keySet())if(Paths.get(path).startsWith(dir))watched.add(path);
                if(!Files.isDirectory(dir)){warn="目录暂不可达 · "+dir;continue;}
                Files.walkFileTree(dir,EnumSet.noneOf(FileVisitOption.class),40,new SimpleFileVisitor<Path>(){
                    @Override public FileVisitResult preVisitDirectory(Path p,BasicFileAttributes attrs){
                        if(closed)return FileVisitResult.TERMINATE;
                        return p.startsWith(lib.home.toPath())||!p.equals(dir)&&skip(p,attrs)?FileVisitResult.SKIP_SUBTREE:FileVisitResult.CONTINUE;
                    }
                    @Override public FileVisitResult visitFileFailed(Path p,IOException ex){skipped++;return FileVisitResult.CONTINUE;}
                    @Override public FileVisitResult visitFile(Path p,BasicFileAttributes attrs){
                        if(closed)return FileVisitResult.TERMINATE;
                        if(!attrs.isRegularFile()||skip(p,attrs)||attrs.size()==0)return FileVisitResult.CONTINUE;
                        String path=p.toString();if(!encountered.add(path))return FileVisitResult.CONTINUE;
                        checked++;
                        String stamp=attrs.lastModifiedTime().toMillis()+"/"+attrs.size();
                        String[] row=known.get(path);
                        if(row!=null&&stamp.equals(row[1]+"/"+row[2])){
                            online.add(path);
                            synchronized(lib){if(!copy||lib.own.contains(row[3])){
                                pending.remove(path);return FileVisitResult.CONTINUE;
                            }}
                        }
                        String[] old=pending.getOrDefault(path,"0").split(":",2);
                        if(old.length!=2||!old[1].equals(stamp)){
                            pending.put(path,now()+":"+stamp);return FileVisitResult.CONTINUE;
                        }
                        if(now()-Long.parseLong(old[0])<1800||now()-attrs.lastModifiedTime().toMillis()<1800)return FileVisitResult.CONTINUE;
                        try{
                            synchronized(lib){
                                if(!root[1].equals(lib.db.one("SELECT mode FROM roots WHERE path=?",root[0])))return FileVisitResult.TERMINATE;
                            }
                            status="收录 "+p.getFileName();
                            lib.disk(p.toFile(),copy,"目录 · "+dir.getFileName());pending.remove(path);online.add(path);added++;
                        }catch(Exception e){warn=err(e);skipped++;}
                        return FileVisitResult.CONTINUE;
                    }
                });
            }
            lib.sourceStatus(watched,online);
            pending.keySet().retainAll(encountered);last=now();
            if(!pending.isEmpty()&&added==before&&warn.isEmpty()&&!closed&&recheck.compareAndSet(false,true))
                timer.schedule(()->{recheck.set(false);if(!closed)request();},2500,TimeUnit.MILLISECONDS);
        }catch(Exception e){warn=err(e);}
        finally{status="";}
    }
    public void close(){closed=true;timer.shutdownNow();}
}
