package cn.shelf;

import java.io.*;
import java.nio.file.*;
import static cn.shelf.U.*;
import com.google.gson.*;
public final class DraftTest {
    public static void main(String[] args)throws Exception{
        File root=Files.createTempDirectory(Paths.get("work"),"draft-").toFile();
        File source=new File(root.getParentFile(),uid()+".txt");
        Files.write(source.toPath(),bytes("甲稿"));
        Library lib=new Library(root,new WinDb(root),false);
        Archives archive=new Archives(lib);
        String original=lib.disk(source,true,"离线稿件");
        File f=archive.openCopy(original);
        Files.write(f.toPath(),bytes("乙稿"));
        f.setLastModified(1);
        File other=new File(f.getParentFile(),"请保留.txt");
        Files.write(other.toPath(),bytes("未注册内容"));
        check(archive.clear(7L*86400000)==0&&f.isFile(),"changed copy aged out");
        check(archive.clear(0)==0&&f.isFile(),"changed copy lost on clear");
        JsonObject d=archive.drafts.list().get(0).getAsJsonObject();
        check(yes(d,"edited")&&str(d,"hash").equals(sha("乙稿")),"edit not detected");
        Files.write(f.toPath(),bytes("丙稿"));
        try{archive.drafts.retain(str(d,"token"),str(d,"hash"));throw new AssertionError("stale edit accepted");}
        catch(IllegalArgumentException expected){}
        String kept=archive.drafts.retain(str(d,"token"),sha("丙稿"));
        check(kept.equals(sha("丙稿"))&&hash(lib.blob(kept)).equals(kept),"failed to keep new draft");
        check(lib.own.size()==2&&hash(source).equals(original)&&hash(lib.blob(original)).equals(original),"overwrote original");
        Thread.sleep(35);
        check(archive.drafts.list().size()==0&&archive.clear(0)==6&&!f.exists()&&other.exists(),"cleanup outside scope");
        File copy=archive.openCopy(kept);copy.setLastModified(1);
        Files.write(lib.blob(kept).toPath(),bytes("误稿"));
        check(archive.clear(0)==0&&copy.exists(),"deleted good copy alongside damaged archive");
        check(archive.drafts.list().size()==1,"healthy temporary copy hidden when archive damaged");
        archive.drafts.retain(copy.getParentFile().getName(),kept);
        check(hash(lib.blob(kept)).equals(kept),"could not recover damaged copy");
        archive.clear(0);
        File ref=new File(root.getParentFile(),uid()+".txt");Files.write(ref.toPath(),bytes("来源"));
        String refId=lib.disk(ref,false,"只建引用");
        File temp=archive.openCopy(refId);Files.delete(ref.toPath());
        check(archive.clear(0)==0&&temp.exists(),"only surviving copy removed");
        check(archive.drafts.retain(temp.getParentFile().getName(),refId).equals(refId)&&lib.own.contains(refId),"cannot rescue vanished source");
        lib.db.close();
        System.out.println("Edited drafts, stale edit, unknown files, damaged archive and lost source all protected.");
    }
}
