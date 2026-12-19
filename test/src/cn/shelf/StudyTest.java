package cn.shelf;

import com.google.gson.JsonObject;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.*;
import static cn.shelf.U.*;
import static cn.shelf.CourseworkTest.*;

/** Cross-course names, non-executable text previews and consent for multi-file submissions.
 * Two real databases and the production protocol over memory pipes, no network service. */
public class StudyTest {
    final File root=Files.createTempDirectory(Paths.get("work"),"study-").toFile();
    final Library a=open("a",false),b=open("b",true);
    StudyTest()throws Exception{}
    Library open(String name,boolean mobile)throws Exception{
        File dir=new File(root,name);return new Library(dir,new WinDb(dir),mobile);
    }
    long exchange()throws Exception{
        ExecutorService pool=Executors.newFixedThreadPool(2);
        try(PipedInputStream left=new PipedInputStream(262144);PipedInputStream right=new PipedInputStream(262144);
            PipedOutputStream x=new PipedOutputStream(left);PipedOutputStream y=new PipedOutputStream(right)){
            Future<Long> p=pool.submit(()->CourseworkTest.run(a,true,left,y));
            Future<Long> q=pool.submit(()->CourseworkTest.run(b,false,right,x));
            return p.get(15,TimeUnit.SECONDS)+q.get(15,TimeUnit.SECONDS);
        }finally{pool.shutdownNow();}
    }
    String file(String name,String data)throws Exception{
        return a.collect(new ByteArrayInputStream(bytes(data)),name,"模拟课程来源","","");
    }
    JsonObject zipRequest(String pack,String... ids){
        JsonObject revs=new JsonObject();
        for(String id:ids)revs.addProperty(id,a.require(id).revision());
        return obj("task",pack,"base",a.require(pack).revision(),"ids",ids,"revisions",revs,"stem","阶段一-作品");
    }
    void test()throws Exception{
        String template="自定要求\n\n【核对清单】\n- [ ] 成图 PDF\n- [ ] 源文件";
        String c1=a.create(obj("kind","b","name","视觉传达 · 周二班","alias","视传、ART-207","note",template));
        String c2=a.create(obj("kind","b","name","视觉传达 · 周五班","alias","视传、ART-208"));
        String project=a.create(obj("kind","p","name","阶段一","courses",Arrays.asList(c1),"note",template));
        String other=a.create(obj("kind","p","name","阶段一","courses",Arrays.asList(c2)));
        rejected(()->a.create(obj("kind","p","name","阶段一","courses",Arrays.asList(c1))));
        rejected(()->a.create(obj("kind","p","name","测试","courses",Arrays.asList(project))));
        rejected(()->change(a,c1,project,"1"));
        String file1=file("绘制.svg","<svg/>"),file2=file("绘制.svg","<svg><path/></svg>");
        String link=a.text("https://example.org/brief","简报","演示");
        String draft=file("手稿.psd","synthetic design fixture");
        String unrelated=file("工作室记录.txt","不应同步的资料");
        change(a,unrelated,c1,"1");
        for(String id:Arrays.asList(file1,file2,link,draft))change(a,id,project,"1");
        change(a,file1,"note","测试私人备注");
        change(a,file2,"tag:内部用","1");
        change(a,project,"current",file1);
        check(a.search("ａｒｔ２０７").has(file1)&&a.search("ART-208").size()==0,"course code and lookup");
        check(a.search("视传").has(draft),"inherited course alias");
        check(a.local(a.require(project)).getAsJsonArray("groups").size()==1,"course missing from snapshot");
        Archives out=new Archives(a);
        rejected(()->SubmissionZip.create(out,zipRequest(project,file1)));
        rejected(()->SubmissionZip.create(out,zipRequest(project,file1,link)));
        rejected(()->SubmissionZip.create(out,zipRequest(project,file1,unrelated)));
        JsonObject invalid=zipRequest(project,file1,draft);invalid.addProperty("stem","../name");
        rejected(()->SubmissionZip.create(out,invalid));
        JsonObject stale=zipRequest(project,file2,draft);
        change(a,draft,"tag:已确认","1");
        rejected(()->SubmissionZip.create(out,stale));
        check(a.require(project).get("current").equals(file1),"selection changed on failure");
        String zip=SubmissionZip.create(out,zipRequest(project,file1,file2,draft));
        check(a.require(zip).share==0&&a.require(zip).on(project)&&a.require(project).get("current").equals(zip),"ZIP scope/selection");
        check(a.require(project).get("handed").isEmpty(),"unconfirmed upload");
        check(zip.equals(SubmissionZip.create(out,zipRequest(project,file1,file2,draft))),"identical ZIP creation");
        Set<String> bodies=new HashSet<>(),names=new HashSet<>();
        try(ZipInputStream in=new ZipInputStream(new FileInputStream(a.blob(zip)))){
            ZipEntry item;
            while((item=in.getNextEntry())!=null){
                check(!item.isDirectory()&&!item.getName().contains("/")&&names.add(item.getName()),"unsafe/duplicate name");
                bodies.add(sha(utf(read(in,10000))));
            }
        }
        check(bodies.equals(new HashSet<>(Arrays.asList(file1,file2,draft)))&&names.size()==3,"unexpected export contents");
        System.out.println("PASS separate classes, aliases, clean ZIP, name collisions, stale edits, hash deduplication.");
        change(a,project,"handed","confirm");
        a.patch(obj("ids",Arrays.asList(zip),"share",true));
        check(exchange()==a.blob(zip).length()&&exchange()==0,"only chosen ZIP expected");
        check(b.require(project).on(c1)&&b.require(c1).get("note").equals(template),"course links did not travel");
        for(String id:Arrays.asList(other,file1,file2,link,draft,unrelated,c2))check(!b.all.containsKey(id),"unexpected scope expansion");
        check(b.require(project).get("handed").startsWith(zip+"@")&&hash(b.blob(zip)).equals(zip),"lost receipt");
        change(b,project,"note",template.replace("- [ ] 源","- [x] 源"));
        change(a,project,"note",template.replace("- [ ] 成","- [x] 成"));
        exchange();check(b.require(project).conflicts().has("note")&&a.require(project).conflicts().has("note"),"lost checklist edit");
        change(a,project,"note",template.replace("[ ]","[x]"));exchange();
        check(b.require(project).conflicts().size()==0,"resolution");
        ByteArrayOutputStream data=new ByteArrayOutputStream();out.backup(data);
        Library fresh=open("restored",true);
        try{
            new Archives(fresh).restore(new ByteArrayInputStream(data.toByteArray()));
            check(fresh.require(project).on(c1)&&fresh.require(project).get("handed").startsWith(zip+"@"),"restoration");
            check(fresh.require(project).get("note").equals(template.replace("[ ]","[x]"))&&hash(fresh.blob(zip)).equals(zip),"restore checklists or bytes");
        }finally{fresh.db.close();}
        System.out.println("PASS filtered protocol transfer, replay, conflicting checks, verified backup and restore.");
        String n=file("课堂练习.ipynb","{\"cells\":[{\"source\":[\"观测结果\\n\", \"print(3)\"],\"outputs\":[{\"text\":\"无关输出\"}]},{\"source\":\"指定变量\"}],\"metadata\":{\"token\":\"元数据示例\"}}");
        String r=file("统计分析.Rmd","回归分析讲义");
        String bib=file("文献索引.bib","文学批评索引");
        String sql=file("项目.sql","-- 数据库课程\nSELECT 42;");
        String vtt=file("听力练习.vtt","WEBVTT\n课堂音标");
        try(Indexer idx=new Indexer(a,new WinMedia(),new File("assets/models"))){
            long end=now()+15000;
            while(!a.pending().isEmpty()&&now()<end)Thread.sleep(60);
            for(String[] pair:new String[][]{{n,"观测结果"},{n,"指定变量"},{r,"回归分析"},{bib,"文学批评"},{sql,"数据库课程"},{vtt,"课堂音标"}})
                check(a.search(pair[1]).has(pair[0]),"missing "+pair[1]);
            check(!a.search("无关输出").has(n)&&!a.search("元数据示例").has(n),"notebook leaked output");
            check(a.require(draft).get("kind").equals("other")&&a.search("手稿").has(draft),"binary attachment");
        }
        check(providerName("配器","mscz").endsWith(".mscz")&&providerName("应用","exe").equals("应用"),"provider titles");
        System.out.println("PASS passive Rmd/BibTeX/SQL/WebVTT and notebook sources, no embedded output, named design files.");
    }
    public static void main(String[] args)throws Exception{
        StudyTest t=new StudyTest();
        try{t.test();}finally{t.a.db.close();t.b.db.close();}
    }
}
