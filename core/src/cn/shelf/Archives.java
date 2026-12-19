package cn.shelf;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;
import com.google.gson.*;
import static cn.shelf.U.*;

/** Backups contain immutable history and content, never SQLite, peers, credentials or local paths. */
final class Archives {
    final Library lib;
    final Drafts drafts;
    Archives(Library lib){this.lib=lib;drafts=new Drafts(lib);}
    static final String INDEX="shelf-v1.json";
    static final int META_LIMIT=48*1024*1024;
    static void put(ZipOutputStream out,String path,byte[] content)throws Exception{
        out.putNextEntry(new ZipEntry(path));out.write(content);out.closeEntry();
    }
    void writeFile(ZipOutputStream out,String path,String id)throws Exception{
        MessageDigest md=digest();out.putNextEntry(new ZipEntry(path));
        try(InputStream in=new FileInputStream(lib.file(id,true))){copy(in,out,MAX_FILE,md);}
        check(hex(md.digest()).equals(id),"有文件在导出时改变，已中止。请重新扫描");
        out.closeEntry();
    }
    int backup(OutputStream stream)throws Exception{
        Map<String,List<History.Op>> map=new LinkedHashMap<>();
        List<String> bodies=new ArrayList<>(),missing=new ArrayList<>(),hidden=new ArrayList<>();
        synchronized(lib){
            for(History h:lib.all.values()){
                map.put(h.id,lib.changes(h.id));
                if(h.hidden)hidden.add(h.id);
                if(h.file()){
                    if(lib.own.contains(h.id)||!lib.ref(h.id,true).isEmpty())bodies.add(h.id);
                    else missing.add(h.id);
                }
            }
        }
        try(ZipOutputStream out=new ZipOutputStream(new BufferedOutputStream(stream))){
            out.setLevel(1);
            List<String> verified=new ArrayList<>();
            for(String id:bodies){
                try{lib.file(id,true);}catch(IOException e){
                    if(lib.own.contains(id))throw e;
                    missing.add(id);continue;
                }
                writeFile(out,"objects/"+id,id);verified.add(id);
            }
            byte[] meta=bytes(JSON.toJson(obj("version",1,"records",map,"files",verified,"missing",missing,"hidden",hidden)));
            check(meta.length<=META_LIMIT,"备份元数据过大，请按资料包分别导出");
            put(out,INDEX,meta);put(out,"manifest.sha256",bytes(hex(digest().digest(meta))));
        }
        return missing.size();
    }
    JsonObject restore(InputStream stream)throws Exception{
        File archive=lib.temp();
        List<File> temporary=new ArrayList<>();temporary.add(archive);
        try{
            try(FileOutputStream out=new FileOutputStream(archive)){
                copy(stream,out,Math.max(0,archive.getParentFile().getUsableSpace()-8388608),null);
            }
            try(ZipFile zip=new ZipFile(archive)){
                check(zip.size()<100003&&zip.getEntry(INDEX)!=null&&zip.getEntry("manifest.sha256")!=null,"请选择 TermKite 或 Shelf 的完整备份");
                Set<String> entries=new HashSet<>();
                for(Enumeration<? extends ZipEntry> it=zip.entries();it.hasMoreElements();){
                    String key=it.nextElement().getName();
                    check(entries.add(key)&&(key.equals(INDEX)||key.equals("manifest.sha256")||key.matches("objects/"+HASH)),"备份中存在无效或重复路径");
                }
                byte[] meta;
                try(InputStream in=zip.getInputStream(zip.getEntry(INDEX))){meta=read(in,META_LIMIT);}
                try(InputStream in=zip.getInputStream(zip.getEntry("manifest.sha256"))){
                    check(utf(read(in,64)).equals(hex(digest().digest(meta))),"备份目录校验失败，未改动资料");
                }
                JsonObject doc=JsonParser.parseString(utf(meta)).getAsJsonObject();
                check(num(doc,"version",0)==1,"此备份版本暂不兼容");
                JsonObject records=doc.getAsJsonObject("records");
                Map<String,File> files=new HashMap<>();
                Set<String> missing=new HashSet<>(arr(doc,"missing")),hidden=new HashSet<>(arr(doc,"hidden"));
                for(String id:arr(doc,"files")){
                    ZipEntry e=zip.getEntry("objects/"+id);
                    check(id.matches(HASH)&&e!=null&&records.has(id)&&!files.containsKey(id),"备份文件缺失或重名");
                    File temp=lib.temp();temporary.add(temp);
                    check(e.getSize()>=0&&e.getSize()<=MAX_FILE&&e.getSize()<temp.getParentFile().getUsableSpace()-4194304,"空间不足以安全恢复备份");
                    try(InputStream input=zip.getInputStream(e)){check(id.equals(stage(input,temp,e.getSize())),"备份中有文件损坏，未改动资料");}
                    files.put(id,temp);
                }
                check(entries.size()==files.size()+2,"备份清单与内容不符");
                Map<String,List<History.Op>> accepted=new LinkedHashMap<>();
                int n=0;
                for(Map.Entry<String,JsonElement> r:records.entrySet()){
                    String id=r.getKey();
                    check(id.matches(ID)&&(!id.matches(HASH)||files.containsKey(id)||missing.contains(id)),"缺少必要记录");
                    List<History.Op> ops=new ArrayList<>();
                    for(JsonElement e:r.getValue().getAsJsonArray()){
                        History.Op op=JSON.fromJson(e,History.Op.class);op.validate();check(op.target.equals(id),"历史记录不匹配");ops.add(op);
                    }
                    check(!ops.isEmpty(),"空的资料记录");
                    accepted.put(id,ops);if(id.matches(HASH))n++;
                }
                lib.transaction(()->{
                    for(Map.Entry<String,List<History.Op>> r:accepted.entrySet()){
                        String id=r.getKey();boolean fresh=!lib.all.containsKey(id);
                        lib.merge(id,r.getValue(),files.get(id),false);
                        History h=lib.require(id);
                        if(fresh&&hidden.contains(id)){h.hidden=true;lib.saveLocal(h);}
                        if(files.containsKey(id)&&lib.index.containsKey(id)&&"error".equals(lib.index.get(id)[1])){
                            lib.db.run("DELETE FROM idx WHERE id=?",id);lib.index.remove(id);
                        }
                    }
                    return null;
                });
                lib.notifyIndex.run();return obj("count",n,"copies",files.size(),"missing",missing.size());
            }
        }catch(ZipException e){throw new IOException("备份压缩包已损坏或不完整，未改动资料");}
        finally{for(File f:temporary)f.delete();}
    }
    String name(String id){
        synchronized(lib){
            History h=lib.require(id);String title=safeName(h.get("name")),extension=h.get("format");
            if(!extension.isEmpty()&&!ext(title).equals(extension))title=safeName(title+"."+extension);
            if(ext(title).matches("exe|msi|msp|com|dll|bat|cmd|ps1|psm1|vbs|vbe|js|jse|lnk|url|scr|hta|cpl|reg|jar|wsf|wsh|pif|scf|chm|apk|application|appref-ms|gadget"))title+=".bin";
            return title;
        }
    }
    void export(List<String> ids,String group,OutputStream stream)throws Exception{
        check(!ids.isEmpty(),"请先选择资料");
        try(ZipOutputStream out=new ZipOutputStream(new BufferedOutputStream(stream))){
            out.setLevel(1);
            Set<String> used=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            StringBuilder list=new StringBuilder("\ufeffTermKite 资料清单\r\n");
            String current="";
            if(!group.isEmpty()){
                History g=lib.require(group);current=g.get("current");
                list.append(g.get("name")).append("\r\n").append(g.get("note")).append("\r\n");
                if(!g.get("due").isEmpty())list.append("截止时间  ").append(new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm Z",Locale.ROOT).format(new Date(Long.parseLong(g.get("due"))))).append("\r\n");
            }
            // The chosen submission gets the plain name even when an older draft was collected first.
            List<String> ordered=new ArrayList<>(new LinkedHashSet<>(ids));
            if(ordered.remove(current))ordered.add(0,current);
            for(String id:ordered){
                String file=name(id);
                if(!used.add(file)){file=id.substring(0,8)+"-"+file;while(!used.add(file))file="_"+file;}
                writeFile(out,"资料/"+file,id);
                synchronized(lib){
                    History h=lib.require(id);list.append("\r\n").append(current.equals(id)?"【当前采用】 ":"").append(file).append("\r\n");
                    list.append("标签  ").append(String.join("、",h.keys("tag:",false))).append("\r\n");
                    list.append("备注  ").append(h.get("note")).append("\r\n来源  ").append(String.join("、",h.keys("src:",false))).append("\r\n");
                    if(!h.get("link").isEmpty())list.append("链接  ").append(h.get("link")).append("\r\n");
                }
            }
            put(out,"资料清单.txt",bytes(list.toString()));
        }
    }
    String outputName(JsonObject args){
        if(yes(args,"calendar")){
            synchronized(lib){
                History g=lib.require(str(args,"id"));Coursework.verify(g,args);
                return safeName("作业截止-"+clean(g.get("name"),52)+".ics");
            }
        }
        return args.has("task")?Coursework.filename(this,lib,args):name(str(args,"id"));
    }
    File openCopy(String id)throws Exception{return openCopy(id,null);}
    File openCopy(String id,JsonObject request)throws Exception{
        String filename=name(id);
        if(request!=null&&request.has("task")){
            check(id.equals(str(request,"id"))&&!yes(request,"calendar"),"请仅分享选定的提交稿");
            filename=Coursework.filename(this,lib,request);
        }
        File folder=new File(lib.exchange,uid());mkdir(folder);File file=new File(folder,filename);
        try(InputStream in=new FileInputStream(lib.file(id,true))){
            check(id.equals(stage(in,file,MAX_FILE)),"资料副本异常，已停止打开");
        }
        if(!lib.mobile)drafts.track(file,id);
        return file;
    }
    long clear(long age){
        long bytes=0;
        File[] dirs=lib.exchange.listFiles();if(dirs==null)return 0;
        for(File dir:dirs){
            if(!dir.getName().matches(UID)||!dir.isDirectory()||java.nio.file.Files.isSymbolicLink(dir.toPath()))continue;
            File[] files=dir.listFiles();if(files==null)continue;
            for(File f:files)if(f.isFile()&&now()-f.lastModified()>age&&(lib.mobile||drafts.cleanCopy(f))){
                long n=f.length();if(f.delete())bytes+=n;
            }
            if(dir.delete()&&!lib.mobile)synchronized(lib){lib.db.run("DELETE FROM opened WHERE token=?",dir.getName());}
        }
        return bytes;
    }
}
