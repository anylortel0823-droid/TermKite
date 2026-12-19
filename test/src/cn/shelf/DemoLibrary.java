package cn.shelf;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.time.*;
import com.google.gson.*;
import static cn.shelf.U.*;

/** Optional fictional library, generated separately from every user database. */
public class DemoLibrary {
    final Library lib;
    DemoLibrary(File root)throws Exception{lib=new Library(root,new WinDb(root),false);}
    String group(String kind,String name,String color,String alias,String note)throws Exception{
        return lib.create(obj("kind",kind,"name",name,"alias",alias,"color",color,"note",note));
    }
    void edit(String id,JsonObject fields)throws Exception{
        lib.patch(obj("base",lib.require(id).revision(),"ids",Collections.singletonList(id),"fields",fields));
    }
    String file(String path,String origin)throws Exception{
        File f=new File("test/fixtures",path);
        try(InputStream stream=new FileInputStream(f)){
            return lib.collect(stream,f.getName(),origin,"","",f.length());
        }
    }
    void add(String id,String tag,String note,String... groups)throws Exception{
        JsonObject fields=obj("tag:示例","1","tag:"+tag,"1","note",note);
        for(String key:groups)fields.addProperty(key,"1");
        edit(id,fields);
    }
    String after(int days){
        return Long.toString(LocalDate.now().plusDays(days).atTime(20,0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli());
    }
    void create()throws Exception{
        String autumn=group("b","大一 · 秋季学期","orbit","大一上","按学期回看作业和通知");
        String book=group("b","湖畔读书会","bust","读书会","小组项目 · 每周分享一页笔记");
        String coding=group("b","程序设计基础","wire","程序设计、CS101","实验和课程报告");
        String english=group("b","英语阅读与写作","pen","大学英语、ENG105","短文和小组分享");
        String alg=group("b","高等代数","stair","高代、MATH112","答疑、分组和复习资料");
        String math=group("b","数学分析","wave","数分、MATH101","讲义、作业和复习笔记");
        String reading=group("p","周末读书分享","bust","","带上三分钟发言稿和摘录");
        String lesson=group("p","复习 · 闭区间","blue","","从定理回到例题");
        String faq=group("p","周三答疑","stair","","先看时间，再对照复习单");
        String codingPack=group("p","上机与课程报告","wire","","交稿地点在通知长图的底部");
        String ver=group("v","第五次解答 · 两版","plum","","内容不同的同名稿件");
        String job=group("p","数分第五次作业","wave","","题目、老师的更正通知和本组交稿文件");
        edit(job,obj(math,"1"));edit(lesson,obj(math,"1"));edit(faq,obj(alg,"1"));
        edit(codingPack,obj(coding,"1"));edit(reading,obj(book,"1",english,"1"));
        String report=file("图像/长截图.png","手机相册");
        add(report,"上机","查找「图书馆」试试。",coding,codingPack,autumn);
        add(lib.text("报告请写明输入、处理方法和运行结果。附一次完整的上机记录。","实验报告要求","课堂通知"),"报告","",coding,codingPack);
        add(lib.text("分享时请选书中一段描写风景的文字，准备三分钟的英文介绍。","读书分享提纲","小组通知"),"阅读","",english,book,reading);
        add(lib.text("图书信息示例 https://example.org/reading-week","阅读周 · 参考链接","小组分享"),"阅读","示意地址，链接指向的网页和网盘文件需要另行下载。",book,reading);
        String speech=lib.text("A walk by the lake\\nAt dusk a swallow skimmed the lake. The wind turned a page before I could finish it.".replace("\\n","\n"),"A walk by the lake","电脑粘贴");
        add(speech,"英语","第一段，注意过去时。",english,reading,autumn);
        add(file("图像/翻转照片.jpg","手机相册"),"复习","课堂板书",alg,faq);
        add(file("图像/扫描通知.pdf","班级通知"),"时间","",alg,faq,autumn);
        add(file("其他/第六周.pptx","课程文件"),"课件","",math,lesson,autumn);
        add(file("其他/读书笔记.txt","课堂笔记"),"笔记","",math,lesson);
        String draft=file("同名新稿/第五次解答.docx","电脑校对稿");
        add(draft,"校对稿","保留作比较，交作业时用另一版。",math,ver);
        String pdf=file("手机/第五次习题.pdf","系统分享 · 数分习题课");
        add(pdf,"题目","第二页还附了一道补充练习。",math,job,lesson,autumn);
        String pic=file("手机/IMG_1216.png","系统分享 · 课程助教");
        check(file("其他/重命名后的截图.png","手机相册").equals(pic),"duplicate fixture");
        add(pic,"通知","",math,job);
        add(file("电脑/分组表.xlsx","电脑导入"),"分组","本组负责闭区间例题。",math,job);
        String word=file("电脑/第五次解答.docx","电脑提交稿");
        add(word,"待提交","截止前交给助教，核对题号与分工表。",math,job,ver,autumn);
        edit(word,obj("favorite","1"));
        edit(reading,obj("current",speech,"due",after(-1)));
        edit(reading,obj("handed","confirm"));
        edit(codingPack,obj("due",after(3)));
        edit(job,obj("current",word,"due",after(1)));
        edit(ver,obj("current",word));
        String todo=lib.text("数分老师提醒，周五带上次习题的订正。","数分 · 本周提醒","班级通知");
        add(todo,"提醒","可从收件箱按课程建议归类。");
        check(lib.own.size()==15&&lib.all.size()==27,"demo counts");
    }
    public static void main(String[] args)throws Exception{
        File home=Files.createTempDirectory(Paths.get("work"),"sample-").toFile();
        DemoLibrary demo=new DemoLibrary(home);demo.create();
        try(OutputStream out=new FileOutputStream("work/TermKite-示例学期.shelf.zip")){
            check(new Archives(demo.lib).backup(out)==0,"missing demo file");
        }finally{demo.lib.db.close();}
        System.out.println("Created a fictional term with 15 copies, 6 books, 5 packs and 1 version group.");
    }
}
