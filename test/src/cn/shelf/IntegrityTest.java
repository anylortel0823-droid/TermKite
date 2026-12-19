package cn.shelf;

import static cn.shelf.U.*;
import java.io.*;
import java.util.*;
import java.nio.file.*;
import com.google.gson.*;
public class IntegrityTest {
    public static void main(String[] args)throws Exception{
        File base=Files.createTempDirectory(Paths.get("work"),"damaged-").toFile();
        File original=new File(base,"材料.txt");
        Files.write(original.toPath(),bytes("原版"));
        File home=new File(base,"local");
        Library lib=new Library(home,new WinDb(home),false);
        String id=lib.disk(original,true,"模拟文件");
        String group=lib.create(obj("kind","p","name","数分作业"));
        lib.patch(obj("ids",Arrays.asList(id),"fields",obj(group,"1")));
        lib.patch(obj("ids",Arrays.asList(group),"fields",obj("current",id)));
        lib.patch(obj("ids",Arrays.asList(group),"fields",obj("trash","1")));
        lib.patch(obj("ids",Arrays.asList(group),"fields",obj("trash","0")));
        check(lib.require(id).on(group)&&lib.require(group).get("current").equals(id),"lost assignment");
        Files.write(lib.blob(id).toPath(),bytes("错版"));
        check(original.length()==lib.blob(id).length(),"unequal fixture sizes");
        JsonObject repaired=Integrity.checkLibrary(lib,(i,n)->{});
        check(num(repaired,"repaired",0)==1&&hash(lib.blob(id)).equals(id),"failed to repair");
        File[] quarantined=new File(home,"recovery").listFiles();
        check(quarantined!=null&&quarantined.length==1&&hash(quarantined[0]).equals(sha("错版")),"damaged bytes discarded");
        check(hash(original).equals(id),"source modified");
        System.out.println("Same-size corruption detected, original intact, library repaired, suspect bytes kept.");
        String only=lib.text("课堂笔记","摘录","手机分享");
        Files.write(lib.blob(only).toPath(),bytes("错的内容"));
        JsonObject missing=Integrity.checkLibrary(lib,(i,n)->{});
        check(missing.getAsJsonArray("problems").size()==1&&!lib.own.contains(only),"managed-only damage not reported");
        check(lib.local(lib.require(only)).get("storage").getAsString().equals("missing"),"damaged copy remains available");
        lib.collect(new ByteArrayInputStream(bytes("课堂笔记")),"摘录.txt","重导入","","");
        check(hash(lib.file(only,true)).equals(only),"re-import failed");
        System.out.println("Unrecoverable copy reported as missing then recovered from re-import; group restore retains current choice.");
        lib.db.close();
    }
}
