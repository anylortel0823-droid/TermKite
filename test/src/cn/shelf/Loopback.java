package cn.shelf;

import java.io.*;
import java.util.*;
import java.nio.file.*;
import static cn.shelf.U.*;

public class Loopback {
    static void waitFor(Lan a,Lan w)throws Exception{
        long deadline=now()+30000,prev=a.lastOK;
        do{
            Thread.sleep(100);
            if(a.state.equals("error"))throw new IOException(a.reason+" / "+w.reason);
            if(a.lastOK>prev&&a.paired()&&!a.busy.get())return;
        }while(now()<deadline);
        throw new Exception("timeout "+a.status()+" "+w.status());
    }
    public static void main(String[] args)throws Exception{
        File base=Files.createTempDirectory(new File("work").toPath(),"loop-").toFile();
        File phone=new File(base,"phone"), desktop=new File(base,"desktop");
        Library a=new Library(phone,new WinDb(phone),true),w=new Library(desktop,new WinDb(desktop),false);
        String text=a.text("第 5 题改做第 6 题","课堂通知","系统分享");
        String secret=w.text("仅电脑可见","私有资料","文件选择");
        try(Lan pc=new Lan(w,new WinKey(w));Lan cell=new Lan(a,null)){
            pc.offer();Thread.sleep(4000);
            cell.connect("127.0.0.1",pc.code);
            waitFor(cell,pc);
            check(w.own.contains(text)&&!a.all.containsKey(secret),"scope error");
            System.out.println("Phone -> desktop, pairing and private scope verified");
            String group=w.create(obj("kind","p","name","数分第五次作业"));
            w.patch(obj("ids",Arrays.asList(text),"fields",obj(group,"1","note","A")));
            String other=w.text("分组 甲乙丙","组表","文件选择");
            w.patch(obj("ids",Arrays.asList(other),"fields",obj(group,"1"),"share",true));
            cell.instant();waitFor(cell,pc);
            check(a.require(text).on(group)&&a.own.contains(other)&&a.all.containsKey(group),"return metadata");
            check(hash(a.blob(other)).equals(other),"return file hash");
            System.out.println("Desktop -> phone, files and group metadata verified");
            a.patch(obj("ids",Arrays.asList(text),"fields",obj("note","手机稿")));
            w.patch(obj("ids",Arrays.asList(text),"fields",obj("note","电脑稿")));
            cell.instant();waitFor(cell,pc);
            check(a.require(text).conflicts().has("note")&&w.require(text).conflicts().has("note"),"missing conflict");
            check(a.require(text).revision().equals(w.require(text).revision()),"non convergent");
            cell.instant();waitFor(cell,pc);
            check(cell.bytesOut+cell.bytesIn==0,"unnecessary file transfer");
            System.out.println("Two conflicting notes retained, next sync zero payload");
        }
    }
}
