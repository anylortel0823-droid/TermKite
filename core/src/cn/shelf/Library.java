package cn.shelf;

import static cn.shelf.U.*;
import com.google.gson.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Local state is deliberately outside the immutable journal. No filesystem path travels in an edit. */
final class Library {
    final Db db;
    final File home, objects, scratch, exchange;
    final Map<String,History> all=new LinkedHashMap<>();
    final Map<String,List<String>> refs=new HashMap<>();
    // Updated by the directory scanner. Avoid network/removable disk I/O on every snapshot.
    final Set<String> missingSources=new HashSet<>();
    final Map<String,String[]> index=new HashMap<>();
    final Set<String> own=new HashSet<>();
    final String device;
    final boolean mobile;
    volatile long serial=1;
    Runnable notifyIndex=()->{};
    interface Work<T>{T run()throws Exception;}

    Library(File home,Db db,boolean mobile)throws IOException{
        this.home=home;this.db=db;this.mobile=mobile;
        mkdir(home);mkdir(objects=new File(home,"objects"));mkdir(scratch=new File(home,"staging"));
        mkdir(exchange=new File(home,"outgoing"));
        db.init();
        device=db.get("device",uid());db.set("device",device);
        reload();
    }
    private void reload(){
        all.clear();refs.clear();missingSources.clear();index.clear();own.clear();
        long seq=0;
        for(;;){
            List<String[]> rows=db.rows("SELECT seq,body FROM ops WHERE seq>? ORDER BY seq LIMIT 500",String.valueOf(seq));
            if(rows.isEmpty())break;
            for(String[] r:rows){
                History.Op op=JSON.fromJson(r[1],History.Op.class);
                all.computeIfAbsent(op.target,History::new).add(op);seq=Long.parseLong(r[0]);
            }
        }
        for(String[] r:db.rows("SELECT id,share,hidden FROM device")){
            History h=all.get(r[0]);if(h==null)continue;
            h.share=Integer.parseInt(r[1]);h.hidden="1".equals(r[2]);
        }
        for(String[] r:db.rows("SELECT id,path FROM refs"))refs.computeIfAbsent(r[0],k->new ArrayList<>()).add(r[1]);
        for(String[] r:db.rows("SELECT id,status,kind,info,rev FROM idx")){
            History h=all.get(r[0]);
            if(h!=null&&"name".equals(r[1])&&StudyFormats.readable(h.get("format"))&&blob(h.id).isFile())continue;
            if(h!=null&&h.get("kind").equals("pdf")&&!"2".equals(r[4])&&blob(h.id).isFile())continue;
            index.put(r[0],r);
        }
        for(History h:all.values())if(h.file()&&blob(h.id).isFile()&&blob(h.id).length()==h.size())own.add(h.id);
        serial++;
    }
    synchronized <T> T transaction(Work<T> fn)throws Exception{
        db.begin();boolean ok=false;
        try{T result=fn.run();ok=true;return result;}
        finally{
            try{db.end(ok);}catch(RuntimeException ex){ok=false;throw ex;}
            finally{if(!ok)reload();serial++;}
        }
    }
    File blob(String id){
        check(id!=null&&id.matches(HASH),"文件标识无效");
        return new File(new File(objects,id.substring(0,2)),id);
    }
    synchronized History require(String id){
        History h=all.get(id);check(h!=null,"找不到这份资料，请刷新后重试");return h;
    }
    synchronized boolean auto(){return "1".equals(db.get("auto",mobile?"1":"0"));}
    synchronized void auto(boolean v){db.set("auto",v?"1":"0");serial++;}
    void saveLocal(History h){
        db.run("INSERT OR REPLACE INTO device(id,share,hidden) VALUES(?,?,?)",h.id,h.share,h.hidden?1:0);
    }
    private void apply(History.Op op){
        if(op==null)return;
        History h=all.computeIfAbsent(op.target,History::new);
        if(h.events.contains(op.id))return;
        db.run("INSERT INTO ops(id,target,body) VALUES(?,?,?)",op.id,op.target,JSON.toJson(op));
        h.add(op);
    }
    void edit(History h,Map<String,String> p){apply(h.edit(device,p));}
    void set(History h,String k,String v){edit(h,Collections.singletonMap(k,v));}
    synchronized void receive(String id,List<History.Op> ops,File staged,boolean sync)throws Exception{
        transaction(()->{
            merge(id,ops,staged,sync);return null;
        });
        notifyIndex.run();
    }
    void merge(String id,List<History.Op> ops,File staged,boolean sync)throws Exception{
        check(id.matches(ID),"资料标识无效");
        boolean fresh=!all.containsKey(id);
        if(sync&&!fresh&&all.get(id).share<0)return;
        for(History.Op op:ops){
            check(id.equals(op.target),"资料与变更不匹配");op.validate();apply(op);
        }
        History h=require(id);
        check(!h.get("name").isEmpty(),"资料名称缺失");
        if(h.file()){
            if(staged!=null){
                check(staged.isFile()&&staged.length()==h.size(),"文件大小校验失败");
                File destination=blob(id);
                // A Windows PDF reader can hold a file open while the same
                // backup is merged again. Keep only byte-verified copies.
                // Archives cleans skipped staging files in its finally block.
                boolean keep=!sync&&destination.isFile()&&destination.length()==h.size()
                        &&id.equals(hash(destination));
                if(!keep)move(staged,destination);
                own.add(id);recheckIndex(id);
            }
            if(sync)check(own.contains(id)&&blob(id).length()==h.size(),"未收到完整副本，稍后将重试");
        }
        // A matching private document must never start sending its private notes just
        // because a paired peer happened to import the same bytes.
        if(sync&&fresh)h.share=1;
        saveLocal(h);
    }
    // A digest of what is actually offered. The previous round is only cached if
    // both endpoints confirmed it. Hidden flags, search indexes and paths stay local.
    private long digestAt=-1;
    private String scopeDigest="";
    synchronized String syncDigest(){
        if(digestAt==serial)return scopeDigest;
        java.security.MessageDigest md=digest();
        for(String id:new TreeSet<>(all.keySet())){
            History h=all.get(id);
            if(h.share!=1)continue;
            md.update(bytes(id));md.update(bytes(h.revision()));
            md.update((byte)(!h.file()||own.contains(id)?1:0));
        }
        digestAt=serial;return scopeDigest=hex(md.digest());
    }
    synchronized List<History.Op> changes(String id){
        List<History.Op> list=new ArrayList<>();
        for(String[] row:db.rows("SELECT body FROM ops WHERE target=? ORDER BY seq",id))list.add(JSON.fromJson(row[0],History.Op.class));
        return list;
    }
    synchronized void ensureScope(History h){
        if(h.share==1)for(String gid:h.groups()){
            History g=all.get(gid);
            if(g!=null&&g.share==0){g.share=1;saveLocal(g);}
            // A chosen file in a linked pack needs the course label on the peer.
            // Never walk from a course down into its other packs or their files.
            if(h.file()&&gid.startsWith("p")&&g!=null&&g.share==1)ensureScope(g);
        }
    }
    File temp()throws IOException{return File.createTempFile(TEMP_PREFIX,".part",scratch);}
    String collect(InputStream stream,String name,String source,String kind,String link)throws Exception{
        return collect(stream,name,source,kind,link,-1);
    }
    String collect(InputStream stream,String name,String source,String kind,String link,long expected)throws Exception{
        check(expected<=MAX_FILE,"单份资料超过 16 GiB");
        File tmp=temp();
        try{
            String hash=stage(stream,tmp,MAX_FILE);
            check(expected<=0||tmp.length()==expected,"收到的文件长度不完整，请在来源应用下载完成后重试");
            return accept(hash,tmp,name,source,kind,link,null,tmp.length(),0);
        }finally{tmp.delete();}
    }
    String text(String raw,String name,String source)throws Exception{
        String body=raw.trim();
        check(!body.isEmpty(),"请输入文字或链接");
        check(body.length()<=1000000,"文字太长，请改用文件导入");
        String url=firstLink(body);
        if(name.trim().isEmpty()){
            if(!url.isEmpty()){
                String before=cut(body.substring(0,body.indexOf(url)).trim(),54).replaceFirst("[ ,，。:：·\\s]*(?:链接|地址|网址|下载地址|提取链接)?[ ,，。:：·\\s]*$","");
                name=before.isEmpty()?new java.net.URI(url).getHost():before;
            }else name=cut(body.split("\\R",2)[0],55);
        }
        return collect(new ByteArrayInputStream(bytes(body)),name+(ext(name).equals("txt")?"":".txt"),source,url.isEmpty()?"text":"link",url);
    }
    String disk(File file,boolean managed,String source)throws Exception{
        check(file.isFile()&&!Files.isSymbolicLink(file.toPath()),"路径不可读或是符号链接");
        File f=file.getCanonicalFile();
        check(!f.toPath().startsWith(home.getCanonicalFile().toPath()),"不能将 TermKite 自身的数据目录再次导入");
        long size=f.length(),stamp=f.lastModified();
        check(size<=MAX_FILE,"文件大于 16 GiB，已跳过");
        File tmp=managed?temp():null;
        try(InputStream in=new BufferedInputStream(new FileInputStream(f))){
            String hash=managed?stage(in,tmp,MAX_FILE):hash(f);
            check(f.isFile()&&f.length()==size&&f.lastModified()==stamp,"文件正在写入，稍后会重新扫描");
            return accept(hash,tmp,f.getName(),source,"","",f.getPath(),size,stamp);
        }finally{if(tmp!=null)tmp.delete();}
    }
    String retain(File draft,String expected)throws Exception{
        File tmp=temp();
        try(InputStream in=new BufferedInputStream(new FileInputStream(draft))){
            String hash=stage(in,tmp,MAX_FILE);
            check(hash.equals(expected),"文件刚刚又被编辑过，请关闭编辑器并重新检查");
            return accept(hash,tmp,draft.getName(),"电脑修改稿","","",null,tmp.length(),0);
        }finally{tmp.delete();}
    }
    private String accept(String hash,File tmp,String name,String source,String kind,String link,String path,long size,long stamp)throws Exception{
        transaction(()->{
            admit(hash,tmp,name,source,kind,link,path,size,stamp,auto());
            return null;
        });
        notifyIndex.run();return hash;
    }
    // May also be called within the atomic "create submission ZIP and select it" edit.
    History admit(String hash,File tmp,String name,String source,String kind,String link,String path,long size,long stamp,boolean include)throws Exception{
            String filename=safeName(name);
            String origin=clean(source,120)+" · "+clean(name,380);
            boolean fresh=!all.containsKey(hash);
            History h=all.computeIfAbsent(hash,History::new);
            Map<String,String> p=new LinkedHashMap<>();
            if(fresh){
                p.put("name",filename);p.put("size",Long.toString(size));
                p.put("format",ext(filename));p.put("kind",kind.isEmpty()?type(filename):kind);
                if(!link.isEmpty())p.put("link",link);
            }
            p.put("src:"+sha(origin),origin);
            edit(h,p);
            if(tmp!=null){
                File dest=blob(hash);
                if(!dest.exists()||dest.length()!=size||!hash.equals(hash(dest)))move(tmp,dest);
                own.add(hash);
                if(fresh&&include)h.share=1;
                h.hidden=false;
            }
            if(path!=null){
                String old=db.one("SELECT id FROM refs WHERE path=?",path);
                if(old!=null&&!hash.equals(old)&&refs.containsKey(old))refs.get(old).remove(path);
                db.run("INSERT OR REPLACE INTO refs(path,id,stamp,size) VALUES(?,?,?,?)",path,hash,stamp,size);
                List<String> paths=refs.computeIfAbsent(hash,k->new ArrayList<>());
                if(!paths.contains(path))paths.add(path);missingSources.remove(path);
            }
            saveLocal(h);recheckIndex(hash);return h;
    }
    synchronized void sourceStatus(Set<String> watched,Set<String> online){
        boolean changed=false;
        for(String path:watched)changed|=online.contains(path)?missingSources.remove(path):missingSources.add(path);
        if(changed)serial++;
    }
    synchronized String ref(String id,boolean valid){
        for(String path:refs.getOrDefault(id,Collections.emptyList())){
            File f=new File(path);
            if(!missingSources.contains(path)&&(!valid||f.isFile()&&f.length()==require(id).size()))return path;
        }
        return "";
    }
    File file(String id,boolean strict)throws IOException{
        File f;
        synchronized(this){
            History h=require(id);check(h.file(),"这不是文件");
            f=blob(id);
            if(own.contains(id)&&f.isFile()&&f.length()==h.size())return f;
            if(own.remove(id))serial++;
            String path=ref(id,true);
            if(path.isEmpty())throw new IOException("原件不可用，请找回原件或从另一端重新获取副本");
            f=new File(path);
        }
        if(strict&&!hash(f).equals(id))throw new IOException("原件内容已变化，旧版本没有副本。请重新导入或从备份恢复");
        return f;
    }
    void keep(String id)throws Exception{
        File tmp=temp();
        try{
            File from=file(id,true);
            if(from.equals(blob(id)))return;
            try(InputStream in=new FileInputStream(from)){
                check(id.equals(stage(in,tmp,MAX_FILE)),"收藏时原件已更改，请重新扫描");
            }
            synchronized(this){move(tmp,blob(id));own.add(id);recheckIndex(id);serial++;}
            notifyIndex.run();
        }finally{tmp.delete();}
    }
    synchronized JsonObject local(History h){
        JsonObject item=obj("id",h.id,"name",h.get("name"),"time",h.first,"updated",h.last,"rev",h.revision(),
            "share",h.share,"hidden",h.hidden,"trash",h.on("trash"),"conflicts",h.conflicts());
        if(h.file()){
            item.addProperty("size",h.size());item.addProperty("kind",h.get("kind"));
            item.addProperty("ext",h.get("format"));item.addProperty("link",h.get("link"));
            item.addProperty("note",h.get("note"));item.addProperty("favorite",h.on("favorite"));item.addProperty("sorted",h.on("sorted"));
            item.addProperty("storage",own.contains(h.id)?"copy":(ref(h.id,false).isEmpty()?"missing":"ref"));
            item.add("tags",JSON.toJsonTree(h.keys("tag:",false)));item.add("groups",JSON.toJsonTree(h.groups()));
            item.add("sources",JSON.toJsonTree(h.keys("src:",false)));
            String[] idx=index.get(h.id);item.addProperty("status",idx==null?"wait":idx[1]);
            item.addProperty("via",idx==null?"":idx[2]);item.addProperty("info",idx==null?"":idx[3]);
        }else{
            item.add("groups",JSON.toJsonTree(h.groups()));
            item.addProperty("kind",h.id.substring(0,1));item.addProperty("color",h.get("color"));item.addProperty("alias",h.get("alias"));
            item.addProperty("current",h.get("current"));item.addProperty("note",h.get("note"));
            item.addProperty("due",h.get("due"));item.addProperty("handed",h.get("handed"));
            item.addProperty("auto",db.get("scope:"+h.id,"0").equals("1"));
        }
        return item;
    }
    synchronized JsonObject snapshot(){
        JsonArray items=new JsonArray(),groups=new JsonArray();
        for(History h:all.values())(h.file()?items:groups).add(local(h));
        return obj("serial",serial,"mobile",mobile,"items",items,"groups",groups,"auto",auto(),"device",device.substring(0,6));
    }
    private void checkCourse(String kind,String id){
        check("p".equals(kind)&&id.matches("b"+UID),"资料包只能关联到书架");
        History shelf=require(id);
        check(!shelf.hidden&&!shelf.on("trash"),"请重新选择仍在使用的书架");
    }
    synchronized String create(JsonObject a)throws Exception{
        String k=str(a,"kind"),name=clean(str(a,"name"),100);
        check(k.matches("[bpv]")&&!name.isEmpty(),"请填写名称");
        Set<String> books=new LinkedHashSet<>(arr(a,"courses"));
        for(String book:books)checkCourse(k,book);
        for(History g:all.values())if(!g.file()&&g.id.startsWith(k)&&!g.on("trash")&&g.get("name").equals(name)){
            if(k.equals("p")&&!books.isEmpty()&&!g.groups().isEmpty()&&Collections.disjoint(books,g.groups()))continue;
            throw new IllegalArgumentException(k.equals("b")?"已有同名书架，可加上学期或班级区分":"已有同名集合，请直接选择或补充名称");
        }
        return transaction(()->{
            History h=new History(k+uid());all.put(h.id,h);
            Map<String,String> p=new LinkedHashMap<>();
            p.put("name",name);p.put("color",clean(str(a,"color"),20));p.put("alias",clean(str(a,"alias"),320));
            p.put("note",cut(str(a,"note"),5000));
            for(String book:books)p.put(book,"1");
            if(k.equals("p")&&!str(a,"due").isEmpty())p.put("due",str(a,"due"));
            edit(h,p);
            return h.id;
        });
    }
    synchronized void patch(JsonObject a)throws Exception{
        List<String> ids=arr(a,"ids");
        check(!ids.isEmpty(),"请先选择资料");
        transaction(()->{
            for(String id:ids){
                History h=require(id);
                if(a.has("base"))check(str(a,"base").equals(h.revision()),"这条资料刚刚有了更新。你的输入仍保留，请复制后重新打开核对");
                Map<String,String> p=new LinkedHashMap<>();
                if(a.has("fields"))for(Map.Entry<String,JsonElement> e:a.getAsJsonObject("fields").entrySet()){
                    String k=e.getKey(),v=e.getValue().getAsString();
                    if(k.matches("kind|format|link")){
                        History.Cell c=h.cells.get(k);
                        check(c!=null&&c.choices(k).size()>1&&c.choices(k).contains(v),"仅能从已有格式中选择");
                    }else check(k.matches("name|note|favorite|sorted|alias|color|current|due|handed|trash|tag:.{1,64}|"+GROUP),"不可编辑此字段");
                    if(k.equals("name")){
                        v=clean(v,240);check(!v.isEmpty(),"名称不能为空");
                    }
                    if(k.equals("handed")){
                        check(a.has("base")&&id.startsWith("p"),"请先打开交稿核对页");
                        v=Coursework.log(this,h,v);
                    }
                    if(k.equals("current")&&!v.isEmpty()){
                        check(!h.file()&&require(v).on(h.id),"请先把提交稿加入该资料包");
                    }
                    if(k.matches(GROUP)&&v.equals("1")){
                        if(!h.file())checkCourse(h.id.substring(0,1),k);
                        History g=require(k);
                        if(h.file()&&h.share==0&&own.contains(id)&&db.get("scope:"+g.id,"0").equals("1"))h.share=1;
                    }
                    if(k.matches(GROUP)&&v.equals("0")&&all.containsKey(k)&&id.equals(require(k).get("current")))set(require(k),"current","");
                    p.put(k,v);
                }
                edit(h,p);
                if(a.has("hidden"))h.hidden=yes(a,"hidden");
                if(a.has("share")){
                    h.share=yes(a,"share")?1:-1;
                    check(!h.file()||h.share!=1||own.contains(id),"请先收藏副本，再开启同步");
                    if(!h.file())db.set("scope:"+id,h.share==1?"1":"0");
                }
                saveLocal(h);ensureScope(h);
            }
            return null;
        });
        if(a.has("hidden")||a.has("fields")&&a.getAsJsonObject("fields").has("trash"))notifyIndex.run();
    }
    synchronized List<String> pending(){
        List<String> out=new ArrayList<>();
        for(History h:all.values())if(h.file()&&!index.containsKey(h.id)&&!h.hidden&&!h.on("trash"))out.add(h.id);
        return out;
    }
    // Retry failed reads when an offline copy or a deleted source reappears.
    void recheckIndex(String id){
        String[] previous=index.get(id);
        if(previous!=null&&"error".equals(previous[1])){
            db.run("DELETE FROM idx WHERE id=?",id);index.remove(id);
        }
    }
    synchronized void retry(String id){
        require(id);db.run("DELETE FROM idx WHERE id=?",id);index.remove(id);serial++;notifyIndex.run();
    }
    synchronized Map<Integer,String> pdfMemory(String id){
        Map<Integer,String> data=new LinkedHashMap<>();
        for(String[] row:db.rows("SELECT page,body FROM pdf_pages JOIN parts USING(id,part) WHERE id=? AND ocr=1 ORDER BY part",id)){
            int p=Integer.parseInt(row[0]);data.put(p,data.getOrDefault(p,"")+row[1]);
        }
        return data;
    }
    synchronized void indexedPdf(String id,PdfIndex pdf)throws Exception{
        transaction(()->{
            db.run("DELETE FROM parts WHERE id=?",id);
            db.run("DELETE FROM pdf_pages WHERE id=?",id);
            int next=0;
            for(PdfIndex.Page page:pdf.pages){
                String body=page.text;
                int i=0;
                do{
                    int end=Math.min(i+12000,body.length());
                    if(end<body.length()&&Character.isHighSurrogate(body.charAt(end-1)))end--;
                    String prefix=cut(body.substring(i,Math.min(body.length(),end+258)),end-i+256);
                    db.run("INSERT INTO parts VALUES(?,?,?,?)",id,next,body.substring(i,end),fold(prefix));
                    db.run("INSERT INTO pdf_pages VALUES(?,?,?,?)",id,next,page.number,page.scan?1:0);
                    i=end;next++;
                }while(i<body.length());
            }
            db.run("INSERT OR REPLACE INTO idx VALUES(?,?,?,?,?)",id,pdf.status(),pdf.via(),pdf.info(),2);
            index.put(id,new String[]{id,pdf.status(),pdf.via(),pdf.info()});return null;
        });
    }
    synchronized void indexed(String id,String status,String via,String info,String body)throws Exception{
        transaction(()->{
            db.run("DELETE FROM parts WHERE id=?",id);
            db.run("DELETE FROM pdf_pages WHERE id=?",id);
            for(int i=0,page=0;i<body.length();page++){
                int end=Math.min(i+12000,body.length());
                if(end<body.length()&&Character.isHighSurrogate(body.charAt(end-1)))end--;
                String part=body.substring(i,end);
                db.run("INSERT INTO parts VALUES(?,?,?,?)",id,page,part,fold(body.substring(i,Math.min(end+256,body.length()))));
                i=end;
            }
            db.run("INSERT OR REPLACE INTO idx VALUES(?,?,?,?,?)",id,status,via,info,1);
            index.put(id,new String[]{id,status,via,info});return null;
        });
    }
    synchronized JsonObject detail(String id){
        History h=require(id);
        StringBuilder t=new StringBuilder();
        String previousPage=null;
        for(String[] r:db.rows("SELECT body,page FROM parts LEFT JOIN pdf_pages USING(id,part) WHERE id=? ORDER BY part LIMIT 350",id)){
            if(r[1]!=null&&!r[1].equals(previousPage)&&!r[0].isEmpty()){
                if(t.length()>0)t.append("\n\n");
                t.append("第 ").append(r[1]).append(" 页\n");previousPage=r[1];
            }
            t.append(r[0]);
        }
        String path=ref(id,true);if(path.isEmpty()&&!refs.getOrDefault(id,Collections.emptyList()).isEmpty())path=refs.get(id).get(0);
        return obj("body",t.toString(),"path",path,"sourceAvailable",!ref(id,true).isEmpty(),"paths",refs.get(id),
            "available",own.contains(id)&&blob(id).isFile()||!ref(id,true).isEmpty(),"edits",h.events.size());
    }
    static String excerpt(String body,String query){
        String plain=body.replaceAll("[\\r\\n\\t]+"," ").trim();
        int at=plain.toLowerCase(Locale.ROOT).indexOf(query);
        if(at<0){plain=fold(plain);at=plain.indexOf(query);}
        int start=Math.max(0,at-28);
        return (start>0?"…":"")+plain.substring(start,Math.min(plain.length(),start+106))+(plain.length()>start+106?"…":"");
    }
    synchronized JsonObject search(String raw){
        String s=cut(raw.trim(),140);
        JsonObject out=new JsonObject();
        if(s.isEmpty())return out;
        Set<String> terms=new LinkedHashSet<>();
        for(String x:s.split("[\\s\\p{Z}]+")){String term=fold(x);if(!term.isEmpty())terms.add(term);}
        if(terms.isEmpty())return out;
        Map<String,JsonObject> found=new LinkedHashMap<>();
        Set<String> missed=new HashSet<>();
        for(String q:terms){
            Set<String> hits=new HashSet<>();
            for(History h:all.values())if(h.file()&&!missed.contains(h.id)){
                Map<String,String> fields=new LinkedHashMap<>();
                fields.put("文件名",h.get("name"));fields.put("备注",h.get("note"));fields.put("标签",String.join(" ",h.keys("tag:",false)));
                StringBuilder groups=new StringBuilder();
                Set<String> visibleGroups=new LinkedHashSet<>(h.groups());
                for(String gid:h.groups())if(gid.startsWith("p")&&all.containsKey(gid)&&!require(gid).on("trash")&&!require(gid).hidden)
                    for(String book:require(gid).groups())if(book.startsWith("b"))visibleGroups.add(book);
                for(String gid:visibleGroups)if(all.containsKey(gid)&&!require(gid).on("trash")&&!require(gid).hidden){
                    History g=require(gid);
                    groups.append(g.get("name")).append(" ").append(g.get("alias")).append(" ");
                }
                fields.put("集合",groups.toString());fields.put("来源",String.join(" ",h.keys("src:",false)));
                if(!visibleGroups.isEmpty()) {
                    String code=StudyFormats.courseCode(groups.toString(),q);
                    if(!code.isEmpty())fields.put("课程号",code);
                }
                for(Map.Entry<String,String> e:fields.entrySet())if(fold(e.getValue()).contains(q)){
                    hits.add(h.id);found.putIfAbsent(h.id,obj("by",e.getKey(),"text",excerpt(e.getValue(),q)));break;
                }
            }
            for(String[] r:db.rows("SELECT id,min(part) FROM parts WHERE instr(norm,?)>0 GROUP BY id",q)){
                String id=r[0];if(missed.contains(id)||!hits.add(id))continue;
                if(!found.containsKey(id)||!"文件名".equals(str(found.get(id),"by"))){
                    StringBuilder text=new StringBuilder();
                    String[] detail=index.get(id);String via=detail==null?"正文":detail[2];
                    int page=0;
                    if(via.startsWith("PDF")||via.equals("扫描识别")){
                        for(String[] b:db.rows("SELECT body,page,ocr FROM parts LEFT JOIN pdf_pages USING(id,part) WHERE id=? AND part>=? ORDER BY part LIMIT 2",id,r[1])){
                            if(b[1]!=null){
                                int current=Integer.parseInt(b[1]);
                                if(page>0&&page!=current)break;
                                page=current;via=("1".equals(b[2])?"扫描识别":"PDF 正文")+" · 第 "+page+" 页";
                            }
                            text.append(b[0]);
                        }
                    }else for(String[] b:db.rows("SELECT body FROM parts WHERE id=? AND part>=? ORDER BY part LIMIT 2",id,r[1]))text.append(b[0]);
                    found.put(id,obj("by",via,"page",page,"text",excerpt(text.toString(),q)));
                }
            }
            for(String id:all.keySet())if(!hits.contains(id))missed.add(id);
        }
        for(Map.Entry<String,JsonObject> e:found.entrySet())if(!missed.contains(e.getKey()))out.add(e.getKey(),e.getValue());
        return out;
    }
}
