package cn.shelf;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import com.google.gson.JsonObject;
import static cn.shelf.U.*;

/** Two real SQLite journals and the production transfer protocol, using only in-process pipes. */
public final class CourseworkTest {
    private final File dir=Files.createTempDirectory(Paths.get("work"),"course-").toFile();
    private Library start(String label,boolean mobile)throws Exception{
        File f=new File(dir,label);return new Library(f,new WinDb(f),mobile);
    }
    private final Library pc=start("pc",false), phone=start("phone",true);
    private CourseworkTest()throws Exception{}
    static long run(Library lib,boolean desktop,InputStream in,OutputStream out)throws Exception{
        Transfer t=new Transfer(lib,new DataInputStream(in),new DataOutputStream(out),(s,n,m)->{});
        t.run(desktop,"",true);
        return t.sentBytes;
    }
    private long sync()throws Exception{
        ExecutorService pool=Executors.newFixedThreadPool(2);
        try(PipedInputStream a=new PipedInputStream(262144);PipedInputStream b=new PipedInputStream(262144);
            PipedOutputStream x=new PipedOutputStream(a);PipedOutputStream y=new PipedOutputStream(b)){
            Future<Long> p=pool.submit(()->run(pc,true,a,y));
            Future<Long> q=pool.submit(()->run(phone,false,b,x));
            return p.get(15,TimeUnit.SECONDS)+q.get(15,TimeUnit.SECONDS);
        }finally{pool.shutdownNow();}
    }
    static void change(Library l,String key,String field,String value)throws Exception{
        l.patch(obj("base",l.require(key).revision(),"ids",Collections.singletonList(key),"fields",obj(field,value)));
    }
    interface Action{void run()throws Exception;}
    static void rejected(Action x)throws Exception{
        try{x.run();throw new AssertionError("invalid operation accepted");}
        catch(IllegalArgumentException expected){}
    }
    static JsonObject request(Library l,String job,String doc,String name){
        return obj("id",doc,"task",job,"base",l.require(job).revision(),"itemRev",l.require(doc).revision(),"stem",name);
    }
    void test()throws Exception{
        String id=pc.disk(Paths.get("test/fixtures/电脑/第五次解答.docx").toFile(),true,"模拟下载");
        String other=pc.disk(Paths.get("test/fixtures/同名新稿/第五次解答.docx").toFile(),true,"修订");
        String due="1797559200000";
        String task=pc.create(obj("name","数分，作业;A,B\\C 变量与数学证明 第五次作业的补充材料 📚📚📚📚📚","kind","p","due",due));
        change(pc,id,task,"1");change(pc,other,task,"1");
        change(pc,task,"current",id);
        pc.patch(obj("ids",Arrays.asList(id,other,task),"share",true));
        check(sync()==pc.require(id).size()+pc.require(other).size(),"data count");
        check(sync()==0&&phone.require(task).get("due").equals(due),"idempotent transfer");
        JsonObject event=obj("id",task,"base",phone.require(task).revision(),"calendar",true);
        String ics=Coursework.calendar(phone,event);
        check(ics.contains("TRIGGER:-PT1H\r\n")&&ics.contains("DTSTART:"+Coursework.utc(due)+"\r\n")&&!ics.contains(id),"calendar contents");
        check(ics.contains("A\\,B\\\\C")&&ics.contains("\\;"),"calendar escaping");
        for(String line:ics.split("\r\n"))check(bytes(line).length<=75,"calendar folding");
        Archives m=new Archives(phone);
        JsonObject args=request(phone,task,id,"张同学-数分作业05");
        File sent=m.openCopy(id,args);
        check(sent.getName().equals("张同学-数分作业05.docx")&&hash(sent).equals(id),"outgoing name or digest");
        check(m.name(id).equals("第五次解答.docx")&&phone.require(task).get("handed").isEmpty(),"share must not mark as submitted");
        rejected(()->m.openCopy(id,request(phone,task,id,"../非法")));
        rejected(()->m.openCopy(other,request(phone,task,other,"另一版")));
        change(phone,task,"handed","confirm");check(sync()==0,"new receipt should transfer metadata only");
        String receipt=pc.require(task).get("handed");
        check(receipt.startsWith(id+"@"),"missing receipt");
        rejected(()->m.openCopy(id,args));
        change(pc,task,"current",other);
        sync();check(phone.require(task).get("handed").equals(receipt)&&!receipt.startsWith(other),"changed draft must not inherit prior submission");
        change(pc,task,"due","1797562800000");change(phone,task,"due","1797566400000");
        change(phone,task,"handed","confirm");change(pc,task,"handed","");
        sync();check(pc.require(task).conflicts().has("due")&&phone.require(task).conflicts().has("handed"),"lost conflicts");
        rejected(()->m.openCopy(other,request(phone,task,other,"")));
        change(pc,task,"due","1797566400000");change(pc,task,"handed","");sync();
        check(phone.require(task).conflicts().size()==0&&phone.require(task).get("handed").isEmpty(),"resolution");
        rejected(()->change(pc,id,"due",due));rejected(()->change(pc,task,"due","never"));
        rejected(()->change(pc,task,"handed",id+"@"+due));
        change(pc,task,"handed","confirm");sync();
        ByteArrayOutputStream zip=new ByteArrayOutputStream();m.backup(zip);
        Library recovered=start("fresh",false);
        try{
            new Archives(recovered).restore(new ByteArrayInputStream(zip.toByteArray()));
            check(recovered.require(task).get("due").equals("1797566400000")&&recovered.require(task).get("handed").startsWith(other+"@"),"backup fields");
            check(recovered.require(task).revision().equals(phone.require(task).revision()),"history changed");
            check(!utf(ArchivesTestData.manifest(zip.toByteArray())).contains("张同学"),"outgoing name leaked");
        }finally{recovered.db.close();}
        System.out.println("Passed: deadlines, private filenames, immutable drafts, receipts, stale actions, conflict resolution, backup and ICS.");
    }
    private static final class ArchivesTestData {
        static byte[] manifest(byte[] zip)throws IOException{
            try(java.util.zip.ZipInputStream in=new java.util.zip.ZipInputStream(new ByteArrayInputStream(zip))){
                java.util.zip.ZipEntry entry;
                while((entry=in.getNextEntry())!=null)if(Archives.INDEX.equals(entry.getName()))return read(in,1000000);
            }
            throw new IOException("missing manifest");
        }
    }
    public static void main(String[] args)throws Exception{
        CourseworkTest c=new CourseworkTest();
        try{c.test();}finally{c.pc.db.close();c.phone.db.close();}
    }
}
