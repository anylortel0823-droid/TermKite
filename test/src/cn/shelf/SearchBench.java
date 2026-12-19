package cn.shelf;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import static cn.shelf.U.*;
public final class SearchBench {
    static long millis(long n){return (System.nanoTime()-n)/1000000;}
    public static void main(String[] args)throws Exception{
        File root=Files.createTempDirectory(Paths.get("work"),"bench-").toFile();
        Library lib=new Library(root,new WinDb(root),false);
        int n=args.length>0?Integer.parseInt(args[0]):2500;
        String group=lib.create(obj("name","数学分析","kind","b","alias","数分 高数"));
        long t=System.nanoTime();
        lib.transaction(()->{
            for(int i=0;i<n;i++){
                String id=sha("file"+i);
                History h=new History(id);lib.all.put(id,h);
                Map<String,String> patch=new LinkedHashMap<>();
                patch.put("name","数学分析上册-"+i+".pdf");patch.put("kind","pdf");patch.put("format","pdf");
                patch.put("note","本学期第 "+(i%15+1)+" 周的讲义");patch.put("src:"+sha(id),"电脑导入 · 课程-"+i);
                patch.put(group,"1");patch.put("tag:讲义","1");lib.edit(h,patch);
                String body=String.join("",Collections.nCopies(32,"已知函数在有界闭区间上连续，则函数有界且能够取到最大值和最小值。极限与导数课堂笔记第 "+i+" 页。"))+
                        (i%400==0?"这是唯一检索词":"");
                lib.db.run("INSERT INTO parts VALUES(?,?,?,?)",id,0,body,fold(body));
            }
            return null;
        });
        System.out.println("generated "+n+" records in "+millis(t)+" ms");
        for(int i=0;i<3;i++){
            long t1=System.nanoTime();
            byte[] data=bytes(JSON.toJson(lib.snapshot()));
            long time=millis(t1);t1=System.nanoTime();
            int rare=lib.search("唯一检索词").size();
            long rt=millis(t1);t1=System.nanoTime();
            int common=lib.search("有界闭区间").size();
            long ct=millis(t1);t1=System.nanoTime();
            int both=lib.search("数分 唯一检索词").size();
            long combo=millis(t1);
            check(rare==(n+399)/400&&common==n&&both==rare,"search mismatch");
            System.out.printf(Locale.ROOT,"snapshot %d ms / %d bytes, rare %d ms, common %d ms, combined %d ms%n",time,data.length,rt,ct,combo);
        }
        lib.db.close();
    }
}
