package cn.shelf;

import com.google.gson.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import static cn.shelf.U.*;

/** The editor may have saved its changes directly in our outgoing directory.
 * Only a named, registered copy identical to a healthy managed object can expire. */
final class Drafts {
    final Library lib;
    Drafts(Library lib){this.lib=lib;}
    void track(File f,String hash){
        synchronized(lib){lib.db.run("INSERT INTO opened(token,id,name) VALUES(?,?,?)",f.getParentFile().getName(),hash,f.getName());}
    }
    private File opened(String token,String name)throws IOException{
        check(token.matches(UID)&&new File(name).getName().equals(name),"临时稿标识无效");
        File dir=new File(lib.exchange,token),f=new File(dir,name);
        check(!Files.isSymbolicLink(dir.toPath())&&!Files.isSymbolicLink(f.toPath())&&
              f.getCanonicalFile().getParentFile().equals(dir.getCanonicalFile()),"临时稿位置发生变化");
        return f;
    }
    private boolean archived(String hash,File f){
        synchronized(lib){
            return lib.own.contains(hash)&&lib.blob(hash).isFile()&&lib.blob(hash).length()==f.length();
        }
    }
    JsonArray list(){
        List<String[]> rows;
        synchronized(lib){rows=lib.db.rows("SELECT token,id,name FROM opened");}
        JsonArray list=new JsonArray();
        for(String[] r:rows){
            try{
                File f=opened(r[0],r[2]);
                if(!f.isFile())continue;
                long size=f.length(),stamp=f.lastModified();
                String key=hash(f);
                boolean edited=!key.equals(r[1]);
                if(!edited&&archived(key,f)&&key.equals(hash(lib.blob(key))))continue;
                list.add(obj("token",r[0],"name",r[2],"hash",key,"edited",edited,"size",size,"time",stamp));
            }catch(Exception e){list.add(obj("name",r[2],"problem","暂时无法读取，请关闭编辑器后重试"));}
        }
        return list;
    }
    String retain(String token,String expected)throws Exception{
        String name;
        synchronized(lib){name=lib.db.one("SELECT name FROM opened WHERE token=?",token);}
        check(name!=null&&expected.matches(HASH),"没有找到这份临时稿，请重新检查");
        String kept=lib.retain(opened(token,name),expected);
        synchronized(lib){lib.db.run("UPDATE opened SET id=? WHERE token=?",kept,token);}
        return kept;
    }
    boolean cleanCopy(File f){
        try{
            String token=f.getParentFile().getName(),expected;
            synchronized(lib){expected=lib.db.one("SELECT id FROM opened WHERE token=? AND name=?",token,f.getName());}
            if(expected==null||!archived(expected,f)||!opened(token,f.getName()).equals(f))return false;
            long stamp=f.lastModified(),size=f.length();
            return expected.equals(hash(lib.blob(expected)))&&expected.equals(hash(f))&&f.lastModified()==stamp&&f.length()==size;
        }catch(Exception e){return false;}
    }
}
