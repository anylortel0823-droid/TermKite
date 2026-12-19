package cn.shelf;

import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import static cn.shelf.U.*;

final class Indexer implements AutoCloseable {
    final Library lib;
    final Media media;
    final OCR ocr;
    final ScheduledExecutorService pool=Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r,"Shelf-Index");t.setDaemon(true);return t;});
    final AtomicBoolean running=new AtomicBoolean();
    volatile String label="";
    volatile boolean closed;
    Indexer(Library lib,Media media,File models){
        this.lib=lib;this.media=media;this.ocr=new OCR(models);lib.notifyIndex=this::start;start();
    }
    void start(){
        if(!closed&&running.compareAndSet(false,true))pool.execute(()->{
            boolean delayed=false;
            try{
                while(!closed){
                    List<String> pending=lib.pending();if(pending.isEmpty())break;
                    for(String id:pending){if(closed)return;index(id);}
                }
            }catch(Exception e){delayed=true;System.err.println(err(e));}
            finally{
                label="";running.set(false);
                if(!closed&&delayed)pool.schedule(this::start,30,TimeUnit.SECONDS);
                else if(!closed&&!lib.pending().isEmpty())start();
            }
        });
    }
    void index(String id)throws Exception{
        String format,kind;
        synchronized(lib){
            History h=lib.require(id);format=h.get("format");kind=h.get("kind");label=h.get("name");
        }
        String via="正文",body="",status="ok",info="";
        try{
            File f=lib.file(id,true);
            if(kind.equals("pdf")){
                final String doc=label;
                PdfIndex result=media.pdf(f,ocr,lib.pdfMemory(id),msg->label=msg+" · "+doc);
                lib.indexedPdf(id,result);return;
            }else if(kind.equals("image")){
                via="图片文字";body=media.imageText(f,ocr);
                if(body.startsWith("[PARTIAL]\n")){info="超长图片仅识别前 14 段";body=body.substring(10);}
            }else if(format.equals("ipynb")){
                via="笔记本正文";body=StudyFormats.notebook(f);
            }else if(kind.equals("text")||kind.equals("link")||format.matches("csv|tsv|rtf")||StudyFormats.readable(format)){
                body=Office.plain(f);
            }else if(kind.matches("word|sheet|slide"))body=Office.extract(f,format);
            else{via="文件名";status="name";info="此格式可按名称、标签和备注查找";}
            if(status.equals("ok")&&body.trim().isEmpty()){status="empty";info="没有读到文字，可查看原件或补充备注";}
            if(body.length()>=Office.LIMIT)info="长文档仅索引前 40 万字符";
        }catch(Exception|LinkageError|OutOfMemoryError e){
            status="error";info="未能读取正文 · "+err(e);
            if(Boolean.getBoolean("shelf.trace"))e.printStackTrace(System.err);
        }
        lib.indexed(id,status,via,cut(info,250),cut(body,Office.LIMIT));
    }
    public void close(){closed=true;pool.shutdownNow();}
}
