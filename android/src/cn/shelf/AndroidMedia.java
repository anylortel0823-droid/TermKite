package cn.shelf;

import android.graphics.*;
import android.graphics.pdf.PdfRenderer;
import android.os.ParcelFileDescriptor;
import com.google.gson.*;
import com.tom_roush.pdfbox.pdmodel.PDDocument;
import com.tom_roush.pdfbox.text.PDFTextStripper;
import java.io.*;
import static cn.shelf.U.*;

final class AndroidMedia implements Media {
    Bitmap load(File f,int bound)throws Exception{
        BitmapFactory.Options opt=new BitmapFactory.Options();opt.inJustDecodeBounds=true;
        BitmapFactory.decodeFile(f.getPath(),opt);
        check(opt.outWidth>0&&opt.outHeight>0,"无法预览这张图片");
        opt.inJustDecodeBounds=false;
        int size=Math.max(opt.outWidth,opt.outHeight);opt.inSampleSize=1;
        while(size/opt.inSampleSize>bound*1.5f)opt.inSampleSize*=2;
        Bitmap original=BitmapFactory.decodeFile(f.getPath(),opt);check(original!=null,"无法解码图片");
        int orientation=Photo.orientation(f);
        if(orientation!=1){
            Matrix m=new Matrix();
            switch(orientation){
                case 2:m.setScale(-1,1);break;
                case 3:m.setRotate(180);break;
                case 4:m.setScale(1,-1);break;
                case 5:m.setRotate(90);m.postScale(-1,1);break;
                case 6:m.setRotate(90);break;
                case 7:m.setRotate(90);m.postScale(1,-1);break;
                case 8:m.setRotate(-90);break;
            }
            Bitmap fixed=Bitmap.createBitmap(original,0,0,original.getWidth(),original.getHeight(),m,true);
            if(fixed!=original)original.recycle();original=fixed;
        }
        return flatten(original);
    }
    Bitmap flatten(Bitmap original){
        if(original.hasAlpha()){
            Bitmap copy=Bitmap.createBitmap(original.getWidth(),original.getHeight(),Bitmap.Config.ARGB_8888);
            Canvas c=new Canvas(copy);c.drawColor(Color.WHITE);c.drawBitmap(original,0,0,null);original.recycle();return copy;
        }
        return original;
    }
    public String imageText(File f,OCR ocr)throws Exception{
        BitmapFactory.Options dims=new BitmapFactory.Options();dims.inJustDecodeBounds=true;
        BitmapFactory.decodeFile(f.getPath(),dims);
        if(Photo.strip(dims.outWidth,dims.outHeight)&&Photo.orientation(f)==1){
            BitmapRegionDecoder decoder;
            try{decoder=BitmapRegionDecoder.newInstance(f.getPath(),false);}
            catch(IOException unsupported){return Media.super.imageText(f,ocr);}
            if(decoder!=null)try{
                return Photo.readStrip(ocr,dims.outWidth,dims.outHeight,(top,height)->{
                    Bitmap b=decoder.decodeRegion(new Rect(0,top,dims.outWidth,top+height),new BitmapFactory.Options());
                    check(b!=null,"无法读取长图");return pixels(flatten(b));
                });
            }finally{decoder.recycle();}
        }
        return Media.super.imageText(f,ocr);
    }
    OCR.Pixels pixels(Bitmap b){
        int w=b.getWidth(),h=b.getHeight();int[] rgb=new int[w*h];
        b.getPixels(rgb,0,w,0,0,w,h);b.recycle();return new OCR.Pixels(w,h,rgb);
    }
    public OCR.Pixels pixels(File f,int bound)throws Exception{return pixels(load(f,bound));}
    Bitmap page(PdfRenderer renderer,int i,int bound)throws Exception{
        try(PdfRenderer.Page page=renderer.openPage(i)){
            float scale=(float)bound/Math.max(page.getWidth(),page.getHeight());
            Bitmap b=Bitmap.createBitmap(Math.max(1,Math.round(page.getWidth()*scale)),Math.max(1,Math.round(page.getHeight()*scale)),Bitmap.Config.ARGB_8888);
            b.eraseColor(Color.WHITE);page.render(b,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
            return b;
        }
    }
    PdfRenderer renderer(File f)throws Exception{return new PdfRenderer(ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY));}
    public JsonObject preview(File f,boolean pdf,int index,int bound)throws Exception{
        Bitmap b;int pages=1;
        if(pdf)try(PdfRenderer renderer=renderer(f)){
            pages=renderer.getPageCount();check(index>=0&&index<pages,"页面不存在");b=page(renderer,index,bound);
        }else b=load(f,bound);
        ByteArrayOutputStream out=new ByteArrayOutputStream();b.compress(Bitmap.CompressFormat.JPEG,89,out);b.recycle();
        return obj("src",data("image/jpeg",out.toByteArray()),"pages",pages);
    }
    public PdfIndex pdf(File f,OCR ocr,java.util.Map<Integer,String> prior,java.util.function.Consumer<String> progress)throws Exception{
        PdfIndex result=new PdfIndex();
        try(PDDocument doc=PDDocument.load(f)){
            PDFTextStripper stripper=new PDFTextStripper(){
                @Override protected void startPage(com.tom_roush.pdfbox.pdmodel.PDPage page)throws IOException{
                    result.start(getCurrentPageNo());super.startPage(page);
                }
            };
            stripper.setEndPage(PdfIndex.MAX_PAGES);
            stripper.writeText(doc,result);
        }catch(IOException e){android.util.Log.w("Shelf","PDF text unavailable, trying the system renderer");}
        try(PdfRenderer doc=renderer(f)){
            return result.finish(doc.getPageCount(),ocr,prior,progress,i->pixels(page(doc,i,1700)));
        }
    }
}
