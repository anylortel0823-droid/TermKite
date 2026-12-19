package cn.shelf;

import java.io.*;
import java.util.*;
import java.util.function.Consumer;
import static cn.shelf.U.*;

/** Bounded per-page PDF text collector shared by both PDFBox variants.
 * Text stays in the private search database. A later OCR pass reuses pages already read. */
final class PdfIndex extends Writer {
    interface Raster { OCR.Pixels page(int zeroBased)throws Exception; }
    static final int MAX_PAGES=300, FIRST_PASS=8, BATCH=16;
    static final class Page {
        final int number;
        final boolean scan;
        final String text;
        Page(int number,boolean scan,String text){this.number=number;this.scan=scan;this.text=text;}
    }
    final List<Page> pages=new ArrayList<>();
    private final StringBuilder[] collected=new StringBuilder[MAX_PAGES];
    private int cursor=-1,written;
    int remaining,failed,chars,total;
    boolean truncated,hasScan,hasText;

    void start(int number){cursor=number-1;}
    public void write(char[] text,int start,int len){
        if(cursor<0||cursor>=MAX_PAGES||len<=0||written>=Office.LIMIT)return;
        int n=Math.min(Office.LIMIT-written,len);
        if(collected[cursor]==null)collected[cursor]=new StringBuilder();
        collected[cursor].append(text,start,n);written+=n;
    }
    public void flush(){}
    public void close(){}
    PdfIndex finish(int count,OCR ocr,Map<Integer,String> prior,Consumer<String> progress,Raster image)throws Exception{
        total=count;int budget=prior.isEmpty()?FIRST_PASS:BATCH;
        for(int i=0;i<Math.min(count,MAX_PAGES);i++){
            if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("暂停识别");
            if(chars>=Office.LIMIT){truncated=true;break;}
            String content=collected[i]==null?"":collected[i].toString().trim();
            if(!content.isEmpty()&&Character.isHighSurrogate(content.charAt(content.length()-1)))content=content.substring(0,content.length()-1);
            int n=i+1;
            // Covers, slide numbers and running page numbers often hide scanned pages.
            boolean scan=content.isEmpty()||content.matches("(?i)[\\s-]*(?:第|page)?\\s*\\d{1,5}\\s*(?:页|/\\s*\\d{1,5})?[\\s-]*");
            if(scan){
                if(prior.containsKey(n))content=prior.get(n);
                else if(budget<=0){remaining++;continue;}
                else{
                    progress.accept("扫描识别 · 第 "+n+" / "+count+" 页");
                    try{
                        String extracted=ocr.read(image.page(i)).trim();
                        if(!extracted.isEmpty())content=extracted;
                        budget--;
                    }catch(Exception | LinkageError e){
                        failed++;if(failed>=3)budget=0;
                        if(Boolean.getBoolean("shelf.trace"))e.printStackTrace(System.err);
                        continue;
                    }
                }
                hasScan=true;
            }else hasText=true;
            content=cut(content,Office.LIMIT-chars);
            chars+=content.length();
            pages.add(new Page(n,scan,content));
        }
        if(written>=Office.LIMIT||chars>=Office.LIMIT)truncated=true;
        return this;
    }
    String via(){return hasScan?hasText?"PDF 正文与扫描识别":"扫描识别":"PDF 正文";}
    String status(){
        if(failed>0&&chars==0)return "error";
        if(remaining>0||failed>0)return "more";
        return chars>0?"ok":"empty";
    }
    String info(){
        List<String> notes=new ArrayList<>();
        if(remaining>0)notes.add("另有 "+remaining+" 页待识别");
        if(failed>0)notes.add(failed+" 页读取失败");
        if(truncated)notes.add("仅索引前 40 万字符");
        if(total>MAX_PAGES)notes.add("仅检查前 "+MAX_PAGES+" 页");
        if(notes.isEmpty()&&chars==0)notes.add("没有读到文字，可查看原件或补充备注");
        return String.join(" · ",notes);
    }
}
