package cn.shelf;

import static cn.shelf.U.*;
import java.io.*;
public class LegacyTest{
    public static void main(String[] args)throws Exception{
        String xls=Legacy.extract(new File("test/fixtures/旧格式/分工.xls"),"xls");
        check(xls.contains("白鹭小组")&&xls.contains("整理课堂板书"),"legacy xls");
        System.out.println("XLS Chinese group and task found");
        for(String[] info:new String[][]{
            {"simple.doc","4876e828e62d490fa188c7c4e47013e2e0dfdf02f5903dfd374bc0d2b2049ca1","Word 97"},
            {"base.ppt","e8fd4c38ad72ce3735acbca0b60dd5870fb60f819c169e3947d166f4f1bcc79d","test subtitle"}
        }){
            File f=new File("work/format-check",info[0]);
            if(!f.exists()){System.out.println("SKIP optional Apache POI fixture "+f.getName());continue;}
            check(info[1].equals(hash(f)),"unrecognized external test fixture");
            check(Legacy.extract(f,ext(info[0])).contains(info[2]),"legacy "+info[0]);
            System.out.println("Legacy Office text present in "+f.getName());
        }
    }
}
