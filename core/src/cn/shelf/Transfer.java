package cn.shelf;

import com.google.gson.*;
import java.io.*;
import java.util.*;
import static cn.shelf.U.*;

final class Transfer {
    final Library lib;
    final DataInputStream in;
    final DataOutputStream out;
    interface Report{void status(String label,long done,long total)throws IOException;}
    final Report report;
    int sent,received;
    long sentBytes,receivedBytes,resumed;

    Transfer(Library lib,DataInputStream in,DataOutputStream out,Report report){
        this.lib=lib;this.in=in;this.out=out;this.report=report;
    }
    void write(Object o)throws IOException{
        byte[] msg=bytes(JSON.toJson(o));check(msg.length<=16777216,"同步元数据过大，请分批处理");
        out.writeInt(msg.length);out.write(msg);out.flush();
    }
    JsonObject read()throws IOException{
        int size=in.readInt();check(size>0&&size<=16777216,"无效的数据帧");
        byte[] buf=new byte[size];in.readFully(buf);
        return JsonParser.parseString(utf(buf)).getAsJsonObject();
    }
    String run(boolean desktop,String confirmed,boolean force)throws Exception{
        String local=lib.syncDigest();
        out.writeUTF(local);out.flush();
        String other=in.readUTF();check(other.matches(HASH),"摘要格式无效");
        String pair=sha(desktop?local+other:other+local);
        boolean cached=!force&&(local.equals(other)||pair.equals(confirmed));
        out.writeBoolean(cached);out.flush();
        boolean skip=in.readBoolean()&&cached;
        if(!skip){
            if(desktop){receive();send();}else{send();receive();}
        }
        out.writeInt(0x53484C46);out.flush();check(in.readInt()==0x53484C46,"对端未确认完成");
        return pair;
    }
    void send()throws Exception{
        report.status("比对本机变更",0,0);
        JsonArray manifest=new JsonArray();
        synchronized(lib){
            for(History h:lib.all.values())if(h.share==1&&(!h.file()||lib.own.contains(h.id))){
                manifest.add(obj("id",h.id,"rev",h.revision(),"size",h.size()));
            }
        }
        write(obj("manifest",manifest));
        Set<String> offered=new HashSet<>();
        for(JsonElement e:manifest)offered.add(str(e.getAsJsonObject(),"id"));
        while(true){
            JsonObject request=read();String id=str(request,"id");
            if(id.isEmpty())return;
            check(offered.remove(id),"请求的资料不在本轮范围");
            String name;long size;boolean file;
            List<History.Op> changes=new ArrayList<>();
            synchronized(lib){
                History h=lib.require(id);check(h.share==1,"同步范围刚刚变化，稍后重试");
                name=h.get("name");size=h.size();file=h.file();
                Set<String> known=new HashSet<>(arr(request,"known"));
                for(History.Op o:lib.changes(id))if(!known.contains(o.id))changes.add(o);
            }
            write(obj("id",id,"count",changes.size()));
            for(History.Op op:changes)write(op);
            if(yes(request,"body")){
                long offset=request.get("offset").getAsLong();
                check(file&&offset>=0&&offset<=size,"无效的续传位置");
                report.status("发送 · "+name,offset,size);
                try(RandomAccessFile raf=new RandomAccessFile(lib.blob(id),"r")){
                    check(raf.length()==size,"本机副本长度异常，请从来源重新收藏");
                    raf.seek(offset);byte[] buf=new byte[131072];
                    while(offset<size){
                        int n=raf.read(buf,0,(int)Math.min(size-offset,buf.length));
                        if(n<0)throw new EOFException();
                        synchronized(lib){check(lib.require(id).share==1,"同步范围已改变，停止发送");}
                        out.write(buf,0,n);offset+=n;sentBytes+=n;
                        report.status("发送 · "+name,offset,size);
                    }
                    out.flush();
                }
            }
            check(yes(read(),"ok"),"对端未能保存文件，请检查空间后重试");if(!changes.isEmpty()||yes(request,"body"))sent++;
        }
    }
    void receive()throws Exception{
        report.status("检查对端更新",0,0);
        JsonArray offer=read().getAsJsonArray("manifest");check(offer!=null&&offer.size()<=100000,"资料清单无效");
        Set<String> unique=new HashSet<>();
        for(JsonElement it:offer){
            JsonObject row=it.getAsJsonObject();
            String id=str(row,"id"),rev=str(row,"rev");
            long size=row.get("size").getAsLong();
            check(id.matches(ID)&&rev.matches(HASH)&&size>=0&&size<=MAX_FILE&&unique.add(id),"收到不完整的资料信息");
            boolean need;List<String> known=new ArrayList<>();
            synchronized(lib){
                History h=lib.all.get(id);
                if(h!=null&&h.share<0)continue;
                need=id.length()==64&&(!lib.own.contains(id)||!lib.blob(id).isFile()||lib.blob(id).length()!=size);
                if(h!=null){
                    if(!need&&h.revision().equals(rev))continue;
                    known.addAll(h.events);
                }
            }
            File part=need?new File(lib.scratch,"sync-"+id+".part"):null;
            long offset=need?part.length():0;
            if(offset>size)offset=0;
            write(obj("id",id,"known",known,"body",need,"offset",offset));
            JsonObject meta=read();
            int count=num(meta,"count",-1);
            check(id.equals(str(meta,"id"))&&count>=0&&count<=100000,"传输顺序错误");
            List<History.Op> ops=new ArrayList<>();
            String name="离线副本";int budget=0;
            for(int j=0;j<count;j++){
                JsonObject raw=read();budget+=raw.toString().length();check(budget<=16000000,"单份资料变更过多");
                History.Op o=JSON.fromJson(raw,History.Op.class);o.validate();
                check(id.equals(o.target),"资料标识不匹配");ops.add(o);
                if(o.fields.containsKey("name"))name=o.fields.get("name").val;
            }
            if(need){
                check(part.getParentFile().getUsableSpace()>size-offset+4194304,"本机空间不足，腾出空间后可续传");
                resumed+=offset;report.status("接收 · "+name,offset,size);
                try(RandomAccessFile raf=new RandomAccessFile(part,"rw")){
                    raf.setLength(offset);raf.seek(offset);byte[] buf=new byte[131072];
                    while(offset<size){
                        int n=in.read(buf,0,(int)Math.min(size-offset,buf.length));
                        if(n<0)throw new EOFException("连接已中断，保留进度");
                        raf.write(buf,0,n);offset+=n;receivedBytes+=n;
                        report.status("接收 · "+name,offset,size);
                    }
                    raf.getFD().sync();
                }
                if(!hash(part).equals(id)){
                    part.delete();throw new IOException("文件指纹校验失败，将从头重试");
                }
            }
            if(!ops.isEmpty()||need){lib.receive(id,ops,part,true);received++;}write(obj("ok",true));
        }
        write(obj("id",""));
    }
}
