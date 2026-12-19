package cn.shelf;

import com.google.gson.*;
import java.io.*;
import java.awt.*;
import java.awt.image.*;
import javax.imageio.*;
import javax.imageio.stream.*;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.rendering.*;
import org.apache.pdfbox.text.*;
import static cn.shelf.U.*;

final class WinMedia implements Media {
    public String imageText(File f,OCR ocr)throws Exception{
        try(ImageInputStream stream=ImageIO.createImageInputStream(f)){
            java.util.Iterator<ImageReader> readers=ImageIO.getImageReaders(stream);
            if(readers.hasNext()){
                ImageReader r=readers.next();
                try{
                    r.setInput(stream,false,true);
                    int w=r.getWidth(0),h=r.getHeight(0);
                    if(Photo.strip(w,h)&&Photo.orientation(f)==1){
                        return Photo.readStrip(ocr,w,h,(top,height)->{
                            ImageReadParam param=r.getDefaultReadParam();
                            param.setSourceRegion(new Rectangle(0,top,w,height));
                            BufferedImage img=r.read(0,param);
                            if(img.getColorModel().hasAlpha()){
                                BufferedImage bg=new BufferedImage(w,height,BufferedImage.TYPE_INT_RGB);
                                Graphics2D g=bg.createGraphics();g.setColor(Color.WHITE);g.fillRect(0,0,w,height);
                                g.drawImage(img,0,0,null);g.dispose();img.flush();img=bg;
                            }
                            return pixels(img);
                        });
                    }
                }finally{r.dispose();}
            }
        }
        return Media.super.imageText(f,ocr);
    }
    private BufferedImage load(File f,int bound)throws Exception{
        try(ImageInputStream stream=ImageIO.createImageInputStream(f)){
            java.util.Iterator<ImageReader> readers=ImageIO.getImageReaders(stream);
            if(!readers.hasNext())throw new IOException("图片格式暂不支持，可用原应用打开");
            ImageReader r=readers.next();
            try{
                r.setInput(stream,true,true);
                int w=r.getWidth(0),h=r.getHeight(0);
                int step=Math.max(1,Math.max(w,h)/bound);
                check(w>0&&h>0&&w<=60000&&h<=60000,"图片分辨率异常");
                ImageReadParam param=r.getDefaultReadParam();param.setSourceSubsampling(step,step,0,0);
                BufferedImage img=r.read(0,param);
                float s=Math.min(1f,(float)bound/Math.max(img.getWidth(),img.getHeight()));
                BufferedImage rgb=new BufferedImage(Math.max(1,Math.round(img.getWidth()*s)),Math.max(1,Math.round(img.getHeight()*s)),BufferedImage.TYPE_INT_RGB);
                Graphics2D g=rgb.createGraphics();g.setColor(Color.WHITE);g.fillRect(0,0,rgb.getWidth(),rgb.getHeight());
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(img,0,0,rgb.getWidth(),rgb.getHeight(),null);g.dispose();img.flush();
                int orientation=Photo.orientation(f);
                if(orientation==1)return rgb;
                OCR.Pixels upright=Photo.upright(pixels(rgb),orientation);
                BufferedImage fixed=new BufferedImage(upright.w,upright.h,BufferedImage.TYPE_INT_RGB);
                fixed.setRGB(0,0,upright.w,upright.h,upright.rgb,0,upright.w);
                return fixed;
            }finally{r.dispose();}
        }
    }
    static OCR.Pixels pixels(BufferedImage img){
        int w=img.getWidth(),h=img.getHeight();int[] arr=img.getRGB(0,0,w,h,null,0,w);img.flush();
        return new OCR.Pixels(w,h,arr);
    }
    public OCR.Pixels pixels(File f,int bound)throws Exception{return pixels(load(f,bound));}
    private BufferedImage page(PDDocument doc,int index,int bound)throws IOException{
        org.apache.pdfbox.pdmodel.common.PDRectangle box=doc.getPage(index).getCropBox();
        float edge=Math.max(box.getWidth(),box.getHeight());check(edge>0&&edge<100000,"页面尺寸异常");
        return new PDFRenderer(doc).renderImage(index,Math.min(4f,bound/edge),ImageType.RGB);
    }
    public JsonObject preview(File f,boolean pdf,int index,int bound)throws Exception{
        BufferedImage img;int count=1;
        if(pdf)try(PDDocument doc=Loader.loadPDF(f)){
            count=doc.getNumberOfPages();check(index>=0&&index<count,"页面不存在");img=page(doc,index,bound);
        }else img=load(f,bound);
        ByteArrayOutputStream os=new ByteArrayOutputStream();ImageIO.write(img,"jpg",os);img.flush();
        return obj("src",data("image/jpeg",os.toByteArray()),"pages",count);
    }
    public PdfIndex pdf(File f,OCR ocr,java.util.Map<Integer,String> prior,java.util.function.Consumer<String> progress)throws Exception{
        PdfIndex result=new PdfIndex();
        try(PDDocument doc=Loader.loadPDF(f)){
            try{
                PDFTextStripper stripper=new PDFTextStripper(){
                    @Override protected void startPage(PDPage page)throws IOException{
                        result.start(getCurrentPageNo());super.startPage(page);
                    }
                };
                stripper.setEndPage(PdfIndex.MAX_PAGES);
                stripper.writeText(doc,result);
            }catch(IOException ignored){ /* Try rendering pages without extracted text. */ }
            return result.finish(doc.getNumberOfPages(),ocr,prior,progress,i->pixels(page(doc,i,1700)));
        }
    }
}
