package cn.shelf;

import java.io.*;
import java.util.*;
import com.google.gson.*;
import static cn.shelf.U.*;

/** Shared request API. Only the native host can turn a selection into a path or content URI. */
final class Engine implements AutoCloseable {
    final Library lib;
    final Media media;
    final Indexer index;
    final Lan lan;
    final Archives archives;
    volatile String work="",notice="";
    volatile long messageId;
    Engine(Library lib,Media media,File models,Lan.Certificate cert){
        this.lib=lib;this.media=media;archives=new Archives(lib);
        index=new Indexer(lib,media,models);lan=new Lan(lib,cert);
        if(lib.mobile)archives.clear(7L*86400000);
    }
    synchronized void message(String text){notice=text;messageId++;}
    JsonObject pulse(){
        return obj("serial",lib.serial,"lan",lan.status(),"index",index.label,"work",work,"notice",notice,"messageId",messageId);
    }
    Object call(String action,JsonObject a)throws Exception{
        String id=str(a,"id");
        switch(action){
            case "snapshot":return lib.snapshot();
            case "status":return pulse();
            case "search":return lib.search(str(a,"q"));
            case "detail":return lib.detail(id);
            case "preview":{
                History h=lib.require(id);
                return media.preview(lib.file(id,true),"pdf".equals(h.get("kind")),Math.max(0,num(a,"page",0)),Math.min(2200,Math.max(180,num(a,"bound",1450))));
            }
            case "text":return lib.text(str(a,"text"),str(a,"name"),lib.mobile?"手机粘贴":"电脑粘贴");
            case "group":return lib.create(a);
            case "submissionZip":{
                try{work="正在合成提交包";return SubmissionZip.create(archives,a);}
                finally{work="";}
            }
            case "outName":return archives.outputName(a);
            case "patch":lib.patch(a);return true;
            case "keep":case "scope":{
                List<String> ids=arr(a,"ids");
                if(action.equals("keep")||yes(a,"share")){
                    try{
                        int total=ids.size(),pos=0;
                        for(String key:ids){
                            History h=lib.require(key);
                            work="保存副本 "+(++pos)+" / "+total;
                            if(h.file())lib.keep(key);
                        }
                    }finally{work="";}
                }
                if(action.equals("scope"))lib.patch(a);
                return true;
            }
            case "auto":lib.auto(yes(a,"value"));return true;
            case "retry":lib.retry(id);return true;
            case "verify":{
                try{
                    return Integrity.checkLibrary(lib,(i,n)->work="核对文件指纹 "+i+" / "+n);
                }finally{work="";}
            }
            case "clear":return archives.clear(0);
            case "offer":lan.offer();return lan.status();
            case "connect":lan.connect(str(a,"address").trim(),str(a,"code"));return true;
            case "reconnect":lan.reconnect(str(a,"address").trim());return true;
            case "forget":lan.forget();return true;
            case "sync":lan.instant();return true;
            case "discover":return lan.discover();
            default:throw new IllegalArgumentException("此端暂不支持这项操作");
        }
    }
    int write(String mode,JsonObject a,OutputStream out)throws Exception{
        try{
            work=mode.equals("backup")?"正在校验并备份":"正在导出资料";
            if(mode.equals("backup"))return archives.backup(out);
            if(mode.equals("save")){
                if(yes(a,"calendar")){out.write(bytes(Coursework.calendar(lib,a)));return 0;}
                if(a.has("task"))archives.outputName(a);
                String id=str(a,"id");java.security.MessageDigest md=digest();
                try(InputStream stream=new FileInputStream(lib.file(id,true))){copy(stream,out,MAX_FILE,md);}
                check(hex(md.digest()).equals(id),"文件内容校验失败");
            }else archives.export(arr(a,"ids"),str(a,"group"),out);
            return 0;
        }finally{work="";}
    }
    String restore(InputStream input)throws Exception{
        try{
            work="正在核对备份和文件指纹";
            JsonObject r=archives.restore(input);
            int missing=num(r,"missing",0);
            return "已合并 "+str(r,"count")+" 份资料、"+str(r,"copies")+" 份副本"+(missing>0?"。另有 "+missing+" 份仅保留记录，备份时原件已不可用":"");
        }finally{work="";}
    }
    public void close()throws Exception{
        lan.close();index.close();synchronized(lib){lib.db.close();}
    }
}
