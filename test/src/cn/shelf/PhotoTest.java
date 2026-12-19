package cn.shelf;

import java.awt.*;
import java.awt.image.*;
import java.io.*;
import java.nio.file.*;
import javax.imageio.*;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import static cn.shelf.U.*;

public class PhotoTest{
    static final File base=new File("test/fixtures/图像");
    static BufferedImage page(int w,int h){
        BufferedImage im=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=im.createGraphics();g.setColor(Color.WHITE);g.fillRect(0,0,w,h);g.dispose();
        return im;
    }
    static Graphics2D brush(BufferedImage im){
        Graphics2D g=im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(29,42,45));g.setFont(new Font("Microsoft YaHei",Font.PLAIN,39));
        return g;
    }
    static void generate()throws Exception{
        mkdir(base);
        BufferedImage im=page(840,5500);
        Graphics2D g=brush(im);
        g.drawString("第一周上机安排",68,110);
        g.drawString("请准备课程报告",68,2430);
        g.drawString("交稿地点改为图书馆",68,5380);
        g.dispose();ImageIO.write(im,"png",new File(base,"长截图.png"));
        BufferedImage sideways=page(590,932);
        g=brush(sideways);g.translate(0,932);g.rotate(-Math.PI/2);
        g.drawString("课堂板书与照片",120,230);g.drawString("高等代数复习",120,340);g.dispose();
        ByteArrayOutputStream b=new ByteArrayOutputStream();ImageIO.write(sideways,"jpg",b);
        byte[] jpeg=b.toByteArray();
        try(OutputStream out=new FileOutputStream(new File(base,"翻转照片.jpg"))){
            out.write(jpeg,0,2);
            out.write(new byte[]{-1,-31,0,34,'E','x','i','f',0,0,73,73,42,0,8,0,0,0,1,0,18,1,3,0,1,0,0,0,6,0,0,0,0,0,0,0});
            out.write(jpeg,2,jpeg.length-2);
        }
        BufferedImage scan=page(900,1260);
        g=brush(scan);g.drawString("选课通知",90,149);g.drawString("下周参加线性代数答疑",90,326);g.dispose();
        try(PDDocument pdf=new PDDocument()){
            PDPage pg=new PDPage(new PDRectangle(450,630));pdf.addPage(pg);
            try(PDPageContentStream stream=new PDPageContentStream(pdf,pg)){
                stream.drawImage(LosslessFactory.createFromImage(pdf,scan),0,0,450,630);
            }
            pdf.save(new File(base,"扫描通知.pdf"));
        }
    }
    public static void main(String[] args)throws Exception{
        if(args.length>0)generate();
        WinMedia media=new WinMedia();OCR ocr=new OCR(new File("assets/models"));
        String a=media.imageText(new File(base,"长截图.png"),ocr);
        System.out.println(a);
        check(a.contains("上机安排")&&a.contains("课程报告")&&a.indexOf("课程报告")==a.lastIndexOf("课程报告")&&a.contains("图书馆"),"long screenshot did not reach last tile");
        File rotated=new File(base,"翻转照片.jpg");check(Photo.orientation(rotated)==6,"exif");
        String b=media.imageText(rotated,ocr);System.out.println(b);
        check(b.contains("高等代数复习"),"JPEG EXIF orientation");
        PdfIndex scanned=media.pdf(new File(base,"扫描通知.pdf"),ocr,java.util.Collections.emptyMap(),s->{});
        String c=scanned.pages.get(0).text;System.out.println(c);
        check(c.contains("线性代数")&&scanned.hasScan,"scan OCR");
        String d=media.imageText(new File(base,"聊天转存.webp"),ocr);
        check(d.contains("改做"),"WebP");
        System.out.println("Tall screenshot, JPEG orientation, scanned PDF, WebP passed.");
    }
}
