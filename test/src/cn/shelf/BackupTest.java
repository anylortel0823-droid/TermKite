package cn.shelf;

import java.io.*;
import java.util.*;
import java.util.zip.*;
import java.nio.file.*;
import static cn.shelf.U.*;
public class BackupTest {
    static File fixture(File folder,String relative)throws IOException {
        Path src=Paths.get("test/fixtures").resolve(relative);
        Path dst=folder.toPath().resolve(relative);
        Files.createDirectories(dst.getParent());
        return Files.copy(src,dst).toFile();
    }
    public static void main(String[] args)throws Exception{
        File root=Files.createTempDirectory(new File("work").toPath(),"backup-").toFile();
        File originals=Files.createTempDirectory(root.toPath(),"private-originals-").toFile();
        File a=new File(root,"a"),b=new File(root,"b");
        Library source=new Library(a,new WinDb(a),false),dest=new Library(b,new WinDb(b),true);
        Archives sender=new Archives(source),receiver=new Archives(dest);
        String id=source.disk(fixture(originals,"电脑/第五次解答.docx"),true,"电脑导入");
        String alt=source.disk(fixture(originals,"同名新稿/第五次解答.docx"),true,"电脑导入");
        String ref=source.disk(fixture(originals,"其他/读书笔记.txt"),false,"监看");
        String g=source.create(obj("kind","p","name","数分第五次作业"));
        source.patch(obj("ids",Arrays.asList(id,alt,ref),"fields",obj(g,"1","tag:作业","1","note","交稿前复核")));
        source.patch(obj("ids",Collections.singletonList(g),"fields",obj("current",id)));
        source.db.set("peer","NEVER EXPORT SECRET");
        ByteArrayOutputStream memory=new ByteArrayOutputStream();
        check(sender.backup(memory)==0,"bad count");
        byte[] data=memory.toByteArray();
        ByteArrayOutputStream corrupt=new ByteArrayOutputStream();
        try(ZipOutputStream out=new ZipOutputStream(corrupt);ZipInputStream in=new ZipInputStream(new ByteArrayInputStream(data))){
            ZipEntry e;
            while((e=in.getNextEntry())!=null){
                byte[] bytes=read(in,10000000);
                if(e.getName().startsWith("objects/"))bytes[0]^=1;
                if(e.getName().equals(Archives.INDEX)) {
                    String manifest=utf(bytes);
                    check(!manifest.contains("NEVER EXPORT"),"peer credentials exported");
                    check(!manifest.contains(originals.getName())&&!manifest.contains(root.getName()),"local path exported");
                }
                Archives.put(out,e.getName(),bytes);
            }
        }
        try{receiver.restore(new ByteArrayInputStream(corrupt.toByteArray()));throw new AssertionError("corrupt backup accepted");}
        catch(IllegalArgumentException expected){System.out.println("Rejected corrupt backup: "+expected.getMessage());}
        check(dest.all.isEmpty(),"partial restore");
        String separate=dest.text("保留本机已有内容","笔记","系统分享");
        System.out.println(receiver.restore(new ByteArrayInputStream(data)));
        // Replaying a backup must not replace a correct file while another
        // reader holds it, but must repair a damaged same-length copy.
        File original=dest.file(id,true);
        java.nio.file.attribute.FileTime sentinel=java.nio.file.attribute.FileTime.fromMillis(1635681600000L);
        Files.setLastModifiedTime(original.toPath(),sentinel);
        try(RandomAccessFile open=new RandomAccessFile(original,"r")){
            receiver.restore(new ByteArrayInputStream(data));
            check(sentinel.equals(Files.getLastModifiedTime(original.toPath())),"valid duplicate replaced");
            check(open.length()==original.length(),"lost reader");
        }
        byte[] stale=Files.readAllBytes(original.toPath());
        stale[stale.length/2]^=1;
        Files.write(original.toPath(),stale);
        check(!id.equals(hash(original)),"fixture was not changed");
        receiver.restore(new ByteArrayInputStream(data));
        check(id.equals(hash(original)),"same-length damage not repaired");
        System.out.println("Verified reuse with active reader + repair of same-length damage");
        check(dest.own.size()==4&&dest.all.size()==5&&dest.own.contains(separate),"duplicate or loss");
        check(dest.require(g).get("current").equals(id)&&dest.require(id).on(g)&&dest.require(id).on("tag:作业")&&dest.require(id).get("note").equals("交稿前复核"),"metadata");
        for(String key:Arrays.asList(id,alt,ref))check(key.equals(hash(dest.file(key,true))),"hash");
        ByteArrayOutputStream zip=new ByteArrayOutputStream();receiver.export(Arrays.asList(alt,id,ref),g,zip);
        int files=0;
        try(ZipInputStream in=new ZipInputStream(new ByteArrayInputStream(zip.toByteArray()))){
            ZipEntry e;while((e=in.getNextEntry())!=null){System.out.println(e.getName());if(e.getName().endsWith(".docx")){
                String expected=files++==0?id:alt;
                check((expected.equals(id))==e.getName().equals("资料/第五次解答.docx"),"selected version should have original filename");
                check(hex(digest().digest(read(in,10000000))).equals(expected),"wrong version in export");
            }}
        }
        check(files==2,"name collision");
        System.out.println("Repeat restore safe, all bytes and metadata recovered, host paths and peer excluded");
    }
}
