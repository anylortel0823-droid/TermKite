package cn.shelf;

import java.io.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import com.google.gson.JsonObject;
import static cn.shelf.U.*;

/** A receipt is a user's own assertion about a particular file, never inferred from sharing. */
final class Coursework {
    private Coursework(){}
    static boolean instant(String v) {
        if(!v.matches("[0-9]{12,13}"))return false;
        long n=Long.parseLong(v);
        return n>=915148800000L&&n<7289654400000L;
    }
    static void validate(String target,String field,String v){
        if(!field.equals("due")&&!field.equals("handed"))return;
        check(target.startsWith("p"),"作业记录仅用于资料包");
        if(v.isEmpty())return;
        if(field.equals("due"))check(instant(v),"截止时间无效");
        else check(v.matches(HASH+"@[0-9]{12,13}")&&instant(v.substring(65)),"交稿记录无效");
    }
    static String log(Library lib,History pack,String value){
        if(value.isEmpty())return "";
        if(!value.equals("confirm")){
            History.Cell cell=pack.cells.get("handed");
            check(cell!=null&&cell.choices("handed").size()>1&&cell.choices("handed").contains(value),"先核对提交记录");
            return value;
        }
        String id=pack.get("current");
        check(!id.isEmpty(),"请先选定提交稿");
        ready(lib,pack,lib.require(id));
        return id+"@"+now();
    }
    static void ready(Library lib,History pack,History file){
        check(pack.id.startsWith("p")&&!pack.hidden&&!pack.on("trash"),"请先恢复这个资料包");
        check(pack.conflicts().size()==0,"资料包有两端修改，请先核对");
        check(file.file()&&!file.on("trash")&&!file.hidden&&file.on(pack.id)&&file.id.equals(pack.get("current")),"提交稿已变化，请重新核对");
        check(!"link".equals(file.get("kind")),"链接只保存了网址，请先导入文件");
        check(lib.own.contains(file.id)&&lib.blob(file.id).length()==file.size()&&lib.blob(file.id).isFile(),"请先保存一份可用的离线副本");
        check(file.conflicts().size()==0,"提交稿有两端修改，请先核对");
    }
    // One-off export names never enter the library, edit history, logs or sync metadata.
    static String filename(Archives archive,Library lib,JsonObject args){
        synchronized(lib){
            String id=str(args,"id");
            History g=lib.require(str(args,"task")), f=lib.require(id);
            verify(g,args);
            check(f.revision().equals(str(args,"itemRev")),"文件刚刚更新，请重新核对");
            ready(lib,g,f);
            String original=archive.name(id), stem=str(args,"stem").trim();
            if(stem.isEmpty())return original;
            String suffix=ext(original);
            check(suffix.matches("[a-z0-9]{1,12}"),"请保留原文件名");
            String custom=stem+"."+suffix;
            check(stem.length()<=66&&custom.equals(safeName(custom))&&!stem.endsWith(".")&&!stem.startsWith("."),"请使用简短的有效文件名，不含路径和特殊符号");
            return custom;
        }
    }
    static void verify(History pack,JsonObject args){
        check(pack.id.startsWith("p")&&pack.revision().equals(str(args,"base"))&&!pack.on("trash")&&!pack.hidden,
            "作业状态已更新，请关闭核对页后重新打开");
    }
    private static final DateTimeFormatter UTC=DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'",Locale.ROOT).withZone(ZoneOffset.UTC);
    static String utc(String ms){return UTC.format(Instant.ofEpochMilli(Long.parseLong(ms)));}
    // Fold iCalendar content lines by UTF-8 octets without splitting Unicode characters.
    static String line(String s){
        StringBuilder b=new StringBuilder();int n=0;
        for(int i=0;i<s.length();){
            int ch=s.codePointAt(i),size=ch<0x80?1:ch<0x800?2:ch<0x10000?3:4;
            if(n+size>75){b.append("\r\n ");n=1;}
            b.appendCodePoint(ch);i+=Character.charCount(ch);n+=size;
        }
        return b.append("\r\n").toString();
    }
    static String calendar(Library lib,JsonObject args){
        synchronized(lib){
            History g=lib.require(str(args,"id"));verify(g,args);
            check(instant(g.get("due"))&&!g.conflicts().has("due"),"请先核对并设置截止时间");
            String title=clean(g.get("name"),100).replace("\\","\\\\").replace(";","\\;").replace(",","\\,");
            return "BEGIN:VCALENDAR\r\nVERSION:2.0\r\nPRODID:-//TermKite//Assignments//ZH\r\nCALSCALE:GREGORIAN\r\nBEGIN:VEVENT\r\n"
                +line("UID:"+g.id+"@termkite.invalid")+line("DTSTAMP:"+utc(String.valueOf(now())))
                +line("DTSTART:"+utc(g.get("due")))+"DURATION:PT5M\r\n"
                +line("SUMMARY:作业截止 · "+title)+"TRANSP:TRANSPARENT\r\nBEGIN:VALARM\r\nTRIGGER:-PT1H\r\nACTION:DISPLAY\r\n"
                +line("DESCRIPTION:作业还有一小时截止")+"END:VALARM\r\nEND:VEVENT\r\nEND:VCALENDAR\r\n";
        }
    }
}
