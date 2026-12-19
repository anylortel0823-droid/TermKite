package cn.shelf;

import java.io.*;
import java.awt.image.*;
import javax.imageio.*;
public class OcrCheck {
    public static void main(String[] a)throws Exception{
        OCR o=new OCR(new File("assets/models"));
        BufferedImage image=ImageIO.read(new File("test/fixtures/手机/IMG_1216.png"));
        int w=image.getWidth(),h=image.getHeight();
        String s=o.read(new OCR.Pixels(w,h,image.getRGB(0,0,w,h,null,0,w)));
        System.out.println(s);
        U.check(U.fold(s).contains("第5题改做第6题"),"OCR matching failed");
        U.check(s.contains("请在周四晚之前提交"),"OCR lost the first glyph");
    }
}
