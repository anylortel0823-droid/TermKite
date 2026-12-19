package cn.shelf;

import java.io.*;
import java.nio.file.*;
import static cn.shelf.U.*;
public class IndexTest{
    public static void main(String[] args)throws Exception{
        File root=Files.createTempDirectory(new File("work").toPath(),"index-").toFile();
        Library book=new Library(root,new WinDb(root),false);
        try(Indexer index=new Indexer(book,new WinMedia(),new File("assets/models"))){
            for(String name:new String[]{"手机","电脑","其他","同名新稿"})for(File f:new File("test/fixtures/"+name).listFiles())book.disk(f,true,"测试");
            long start=now();while(!book.pending().isEmpty()&&now()-start<60000)Thread.sleep(100);
            for(String s:new String[]{"改做","夹逼定理","山茶组","函数值子列","最值定理","确界原理"}){
                System.out.println(s+" "+book.search(s));check(book.search(s).size()>0,"missing term "+s);
            }
            System.out.println("unique: "+book.all.size());
        }
    }
}
