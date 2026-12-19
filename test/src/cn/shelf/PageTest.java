package cn.shelf;

import static cn.shelf.U.*;
import java.util.*;
import java.io.*;
import java.nio.file.*;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.*;
import com.google.gson.*;

public class PageTest {
    static final File file=new File("work/MixedPages.pdf");
    static void create()throws Exception{
        try(PDDocument out=new PDDocument();
            PDDocument doc=Loader.loadPDF(new File("test/fixtures/手机/第五次习题.pdf"));
            PDDocument scan=Loader.loadPDF(new File("test/fixtures/图像/扫描通知.pdf"))){
            out.importPage(doc.getPage(0));
            out.importPage(scan.getPage(0));
            out.importPage(doc.getPage(1));
            out.save(file);
        }
    }
    static void hit(Library lib,String id,String term,int expected,boolean ocr){
        JsonObject record=lib.search(term).getAsJsonObject(id);
        System.out.println(term+" => "+record);
        check(record!=null&&num(record,"page",0)==expected&&str(record,"by").startsWith(ocr?"扫描识别":"PDF 正文"),"incorrect PDF location "+term);
    }
    public static void main(String[] args)throws Exception{
        create();
        File home=Files.createTempDirectory(Paths.get("work"),"paged-").toFile();
        Library lib=new Library(home,new WinDb(home),false);
        String id=lib.disk(file,true,"虚构混排讲义");
        WinMedia media=new WinMedia();
        OCR ocr=new OCR(new File("assets/models"));
        PdfIndex result=media.pdf(file,ocr,lib.pdfMemory(id),s->System.out.println(s));
        check(result.pages.size()==3&&result.hasScan&&result.hasText,"missing one type of content");
        lib.indexedPdf(id,result);
        hit(lib,id,"夹逼定理",1,false);
        hit(lib,id,"线性代数",2,true);
        hit(lib,id,"开区间",3,false);
        check(lib.pdfMemory(id).size()==1&&lib.pdfMemory(id).get(2).contains("线性代数"),"OCR cache");
        lib.db.close();
        lib=new Library(home,new WinDb(home),false);
        hit(lib,id,"答疑",2,true);
        final int[] renders={0};
        PdfIndex more=media.pdf(file,ocr,lib.pdfMemory(id),s->renders[0]++);
        check(more.hasScan&&renders[0]==0,"repeated OCR");
        PdfIndex longPdf=new PdfIndex();
        OCR.Pixels blank=new OCR.Pixels(256,256,new int[256*256]);
        longPdf.finish(10,ocr,Collections.emptyMap(),s->{},p->blank);
        check(longPdf.remaining==2&&longPdf.pages.size()==8&&longPdf.status().equals("more"),"initial batch");
        lib.indexedPdf(id,longPdf);
        Map<Integer,String> seen=lib.pdfMemory(id);
        check(seen.size()==8,"blank OCR pages lost");
        PdfIndex rest=new PdfIndex().finish(10,ocr,seen,s->renders[0]++,p->blank);
        check(rest.remaining==0&&rest.pages.size()==10&&renders[0]==2,"wrong resumed page count");
        System.out.println("Mixed text and scanned pages, page navigation data and continuation after first eight scans passed.");
        lib.db.close();
    }
}
