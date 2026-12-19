package cn.shelf;

import java.io.*;
import java.nio.*;
import static cn.shelf.U.*;

/** Parse only the orientation value from JPEG APP1. Never copy location metadata into the index. */
final class Photo {
    static int orientation(File file){
        try(DataInputStream input=new DataInputStream(new BufferedInputStream(new FileInputStream(file)))){
            if(input.readUnsignedShort()!=0xffd8)return 1;
            for(int i=0;i<40;i++){
                int marker=input.readUnsignedShort();if(marker==0xffda||marker==0xffd9||marker<0xff00)break;
                int len=input.readUnsignedShort()-2;if(len<0)break;
                if(marker==0xffe1&&len>=16){
                    byte[] b=new byte[len];input.readFully(b);
                    if(b[0]!='E'||b[1]!='x'||b[2]!='i'||b[3]!='f'||b[4]!=0||b[5]!=0)continue;
                    ByteBuffer head=ByteBuffer.wrap(b).order(b[6]=='I'?ByteOrder.LITTLE_ENDIAN:ByteOrder.BIG_ENDIAN);
                    if(head.getShort(8)!=42)continue;
                    int at=6+head.getInt(10);if(at<14||at>=len-2)continue;
                    int count=head.getShort(at)&65535;
                    for(int j=0,pos=at+2;j<count&&pos<=len-12;j++,pos+=12){
                        if(head.getShort(pos)!=0x112||head.getShort(pos+2)!=3||head.getInt(pos+4)!=1)continue;
                        int turn=head.getShort(pos+8);if(turn>=1&&turn<=8)return turn;
                    }
                }else if(input.skipBytes(len)!=len)break;
            }
        }catch(IOException|IndexOutOfBoundsException ignored){}
        return 1;
    }
    static OCR.Pixels upright(OCR.Pixels p,int turn){
        if(turn==1)return p;
        int w=turn>=5?p.h:p.w,h=turn>=5?p.w:p.h;int[] rgb=new int[w*h];
        for(int y=0,k=0;y<p.h;y++)for(int x=0;x<p.w;x++,k++){
            int u=turn>=5?y:x,v=turn>=5?x:y;
            if(turn==2||turn==3||turn==6||turn==7)u=w-1-u;
            if(turn==3||turn==4||turn==7||turn==8)v=h-1-v;
            rgb[v*w+u]=p.rgb[k];
        }
        return new OCR.Pixels(w,h,rgb);
    }
    static boolean strip(int w,int h){return w>=240&&w<=2400&&h>=2800&&h>2.4*w&&h<=60000;}
    interface Tile{OCR.Pixels region(int top,int height)throws Exception;}
    static String readStrip(OCR ocr,int w,int h,Tile tiles)throws Exception{
        int n=Math.max(900,Math.min(2200,(int)(w*1.55f))),step=n-128;
        StringBuilder text=new StringBuilder();
        for(int start=0,i=0;start<h&&i<14;start+=step,i++){
            if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("图片识别中断");
            int height=Math.min(n,h-start);
            // Adjacent tiles overlap by 128 px for context. Assign each line by its vertical centre.
            String page=ocr.read(tiles.region(start,height),start==0?0:64,start+height==h?height:height-64);
            if(!page.isEmpty()){
                if(text.length()>0)text.append('\n');
                text.append(page);
            }
            if(start+n>=h)return text.toString();
        }
        return "[PARTIAL]\n"+text.toString();
    }
}
