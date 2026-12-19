package cn.shelf;

import static cn.shelf.U.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import com.google.gson.*;

/** Explicit, local maintenance. Originals are never written or removed. */
final class Integrity {
    interface Progress { void update(int i,int count); }
    static JsonObject checkLibrary(Library lib,Progress progress)throws Exception{
        List<String> ids=new ArrayList<>();
        synchronized(lib){
            for(History h:lib.all.values())if(h.file())ids.add(h.id);
        }
        int copies=0,references=0,repaired=0,position=0;
        JsonArray problems=new JsonArray();
        for(String id:ids){
            progress.update(++position,ids.size());
            try{
                boolean managed;
                File file=lib.blob(id);
                synchronized(lib){managed=lib.own.contains(id);}
                boolean badCopy=false;
                if(file.isFile()){
                    if(id.equals(hash(file))){
                        synchronized(lib){if(lib.own.add(id))lib.serial++;}
                        copies++;continue;
                    }
                    synchronized(lib){
                        // Recheck under the store lock. Sync may have repaired the object since the first read.
                        if(file.isFile()&&id.equals(hash(file))){lib.own.add(id);lib.serial++;copies++;continue;}
                        if(file.isFile()){
                            File recover=new File(lib.home,"recovery");mkdir(recover);
                            Files.move(file.toPath(),new File(recover,id+"-"+uid()+".suspect").toPath());
                        }
                        lib.own.remove(id);lib.serial++;
                    }
                    badCopy=true;
                }else if(managed){
                    synchronized(lib){if(!file.isFile()&&lib.own.remove(id))lib.serial++;}
                }
                List<String> paths;
                synchronized(lib){paths=new ArrayList<>(lib.refs.getOrDefault(id,Collections.emptyList()));}
                boolean source=false;
                for(String path:paths){
                    File original=new File(path);
                    boolean valid=false;
                    try{
                        valid=original.isFile()&&!Files.isSymbolicLink(original.toPath())&&id.equals(hash(original));
                    }catch(IOException ignored){}
                    synchronized(lib){
                        if(valid?lib.missingSources.remove(path):lib.missingSources.add(path))lib.serial++;
                    }
                    if(valid){source=true;break;}
                }
                if(source&&(managed||badCopy)){
                    lib.keep(id);repaired++;copies++;
                }else if(source)references++;
                else problems.add(obj("id",id,"reason",badCopy?"副本指纹异常，已隔离原数据":paths.isEmpty()?"缺少离线副本":"引用文件已移动或内容已改变"));
            }catch(Exception e){problems.add(obj("id",id,"reason",err(e)));}
        }
        return obj("count",ids.size(),"copies",copies,"refs",references,"repaired",repaired,"problems",problems);
    }
}
