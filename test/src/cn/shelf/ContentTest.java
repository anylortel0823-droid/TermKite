package cn.shelf;

import static cn.shelf.U.*;
import java.io.*;
import java.util.*;
import java.nio.file.*;
import com.google.gson.*;
public class ContentTest{
 public static void main(String[] args)throws Exception{
    File base=Files.createTempDirectory(Paths.get("work"),"text-").toFile();
    Library lib=new Library(base,new WinDb(base),true);
    String raw="数分课件分享，链接：https://example.com/course05?pack=math#p4。提取码：5189";
    String id=lib.text(raw,"","系统分享");
    History h=lib.require(id);
    check(h.get("link").equals("https://example.com/course05?pack=math#p4"),"URL parsing");
    check(h.get("name").equals("数分课件分享.txt"),h.get("name"));
    check(utf(Files.readAllBytes(lib.blob(id).toPath())).equals(raw),"share was altered");
    check(firstLink("javascript:alert(1)").isEmpty()&&firstLink("https://example.org@other.com").isEmpty(),"untrusted scheme");
    check(lib.require(lib.text("https://example.org/test?code=abc","","粘贴")).get("name").equals("example.org.txt"),"avoid code in URL based name");
    int before=lib.own.size();
    try{lib.collect(new ByteArrayInputStream(bytes("half")),"未完成.pdf","系统分享","","",40);throw new AssertionError("partial file accepted");}
    catch(IllegalArgumentException expected){}
    check(lib.own.size()==before,"incomplete record");
    check(providerName("第 5 次作业","pdf").equals("第 5 次作业.pdf"),"missing provider extension");
    check(providerName("练习.pdf","png").equals("练习.pdf")&&providerName("原件","exe").equals("原件"),"do not replace a supplied format");
    check(providerName("","docx").endsWith(".docx")&&providerName("补充说明",null).equals("补充说明"),"missing display name or MIME");
    String longName=String.join("",Collections.nCopies(80,"论文📖"))+"-最终.docx";
    String file=safeName(longName);check(file.endsWith("最终.docx")&&!file.contains("\ufffd")&&utf(bytes(file)).equals(file)&&bytes(file).length<=215,"Unicode filename");
    String body=String.join("",Collections.nCopies(11999,"文"))+"📚第 5 题改做第 6 题\n提交版本";
    lib.indexed(id,"ok","正文","",body);
    check(str(lib.detail(id),"body").equals(body),"surrogate split");
    check(lib.search("改做 课件").size()==1&&lib.search("第5题").size()==1,"text search");
    check(lib.search("文📚第5题").size()==1,"cross-part search");
    System.out.println("Mixed URL + code, title privacy, incomplete provider, Unicode name and cross-chunk phrase passed.");
    lib.db.close();
 }
}
