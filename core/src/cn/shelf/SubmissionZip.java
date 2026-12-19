package cn.shelf;

import com.google.gson.JsonObject;
import java.io.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;
import static cn.shelf.U.*;

/** Build a clean file-only hand-in. A ZIP is one immutable draft and uses the
 * same hash, version guard, receipt and recovery paths as any other draft. */
final class SubmissionZip {
    private SubmissionZip(){}
    private static History verify(Library lib,JsonObject args,List<String> ids){
        History pack=lib.require(str(args,"task"));
        Coursework.verify(pack,args);
        check(pack.conflicts().size()==0,"请先核对资料包的不同修改");
        JsonObject revs=args.getAsJsonObject("revisions");
        long remaining=MAX_FILE;
        for(String id:ids){
            History item=lib.require(id);
            check(item.file()&&item.on(pack.id)&&!item.on("trash")&&!item.hidden,"有资料已移出，请重新选择");
            check(item.revision().equals(str(revs,id))&&item.conflicts().size()==0,"有资料刚刚修改，请重新核对");
            check(!"link".equals(item.get("kind"))&&lib.own.contains(id),"只可选择已离线保存的文件");
            check(remaining>=item.size(),"所选文件总计超过 16 GiB，请分开提交");
            remaining-=item.size();
        }
        return pack;
    }
    static String create(Archives archive,JsonObject args)throws Exception{
        Library lib=archive.lib;
        List<String> ids=new ArrayList<>(new LinkedHashSet<>(arr(args,"ids")));
        check(ids.size()>1&&args.has("revisions"),"请至少选择两份文件");
        String stem=str(args,"stem").trim();
        check(!stem.isEmpty()&&stem.length()<=66&&!stem.startsWith(".")&&!stem.endsWith(".")&&
            safeName(stem+".zip").equals(stem+".zip"),"请使用简短的有效文件名，不含路径和特殊符号");
        List<String> names=new ArrayList<>();
        List<Long> stamps=new ArrayList<>();
        Set<String> used=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        synchronized(lib){
            verify(lib,args,ids);
            for(String id:ids){
                String base=archive.name(id);
                check(!base.startsWith(".")&&!base.equalsIgnoreCase("desktop.ini")&&!base.equalsIgnoreCase("autorun.inf"),
                    "有不适合直接提交的文件名，请先改名");
                String unique=base;
                for(int i=2;!used.add(unique);i++)unique=safeName(i+"-"+base);
                names.add(unique);
                stamps.add(lib.require(id).first);
            }
        }
        // Stream to staging outside the library lock. File names are basenames only.
        File tmp=lib.temp();
        try{
            try(ZipOutputStream zip=new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(tmp)))){
                zip.setLevel(1);
                for(int i=0;i<ids.size();i++){
                    ZipEntry e=new ZipEntry(names.get(i));
                    e.setTime(stamps.get(i));zip.putNextEntry(e);
                    String id=ids.get(i);
                    MessageDigest md=digest();
                    try(InputStream in=new FileInputStream(lib.blob(id))){copy(in,zip,MAX_FILE,md);}
                    check(id.equals(hex(md.digest())),"文件内容校验失败，未更换提交稿");
                    zip.closeEntry();
                }
            }
            String hash=hash(tmp);
            lib.transaction(()->{
                History pack=verify(lib,args,ids);
                History old=lib.all.get(hash);
                check(old==null||(!old.hidden&&!old.on("trash")&&old.conflicts().size()==0&&old.get("format").equals("zip")),
                    "相同内容已有移除、回收或冲突记录，请先核对");
                History bundle=lib.admit(hash,tmp,stem+".zip","合成提交包","other","",null,tmp.length(),0,yes(args,"include"));
                lib.set(bundle,pack.id,"1");
                lib.set(pack,"current",hash);
                lib.ensureScope(bundle);
                return null;
            });
            lib.notifyIndex.run();
            return hash;
        }finally{tmp.delete();}
    }
}
