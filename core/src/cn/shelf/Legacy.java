package cn.shelf;

import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import static cn.shelf.U.*;

/** Bounded read-only text extraction from unencrypted OLE2 documents.
 * Only selected streams and records are read. Macros and linked content are ignored.
 */
final class Legacy {
    final byte[] data;
    final int sector,mini;
    final int[] fat,miniFat;
    final byte[] root,dir;
    static int u16(byte[] a,int o){return (a[o]&255)|((a[o+1]&255)<<8);}
    static int i32(byte[] a,int o){return u16(a,o)|(u16(a,o+2)<<16);}
    static long i64(byte[] a,int o){return (i32(a,o)&0xffffffffL)|((long)i32(a,o+4)<<32);}
    static String wide(byte[] b,int i,int len){return new String(b,i,len,StandardCharsets.UTF_16LE);}
    Legacy(byte[] data)throws IOException{
        this.data=data;
        check(i32(data,0)==0xe011cfd0&&i32(data,4)==0xe11ab1a1,"无法识别旧格式文件");
        sector=1<<u16(data,30);mini=1<<u16(data,32);
        check((sector==512||sector==4096)&&mini==64,"复合文件扇区异常");
        int n=data.length/sector;
        fat=new int[n];Arrays.fill(fat,-1);
        int p=76,left=109,extra=i32(data,68),next=0;
        for(int i=0;i<i32(data,44)&&next<n;i++){
            if(left==0){
                if(extra<0)break;
                p=(extra+1)*sector;left=sector/4-1;extra=i32(data,p+left*4);
            }
            int segment=i32(data,p);p+=4;left--;
            check(segment>=0&&segment<n,"文件结构错误");
            for(int j=0;j<sector&&next<n;j+=4)fat[next++]=i32(data,(segment+1)*sector+j);
        }
        dir=chain(i32(data,48),false,4194304);
        byte[] miniTable=chain(i32(data,60),false,4194304);
        miniFat=new int[miniTable.length/4];
        for(int i=0;i<miniFat.length;i++)miniFat[i]=i32(miniTable,i*4);
        root=chain(i32(dir,116),false,i32(dir,120));
    }
    byte[] chain(int s,boolean small,int limit)throws IOException{
        int width=small?mini:sector;int[] table=small?miniFat:fat;byte[] src=small?root:data;
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        BitSet used=new BitSet();
        while(s>=0&&s<table.length&&out.size()<limit&&out.size()<33554432){
            check(!used.get(s),"循环扇区");used.set(s);
            out.write(src,(s+(small?0:1))*width,Math.min(width,limit-out.size()));s=table[s];
        }
        return out.toByteArray();
    }
    byte[] stream(String name)throws IOException{
        for(int i=0;i+128<=dir.length;i+=128)if(dir[i+66]==2){
            int len=u16(dir,i+64);
            if(len<2||len>64||!name.equalsIgnoreCase(wide(dir,i,len-2)))continue;
            int size=i32(dir,i+120);return chain(i32(dir,i+116),size<4096,size);
        }
        return new byte[0];
    }
    String word()throws Exception{
        byte[] w=stream("WordDocument");
        int flags=u16(w,10);
        check((flags&0x100)==0,"文档已加密");
        byte[] t=stream((flags&0x200)!=0?"1Table":"0Table");
        int at=i32(w,0x1a2),count=Math.min(Office.LIMIT,i32(w,76));
        while(t[at]==1)at+=3+u16(t,at+1);
        check(t[at]==2,"无法读取旧版 Word 文本表");
        int n=(i32(t,at+1)-4)/12;at+=5;
        check(n>0&&n<=50000,"分段数量异常");
        StringBuilder out=new StringBuilder();
        for(int j=0;j<n&&out.length()<Office.LIMIT;j++){
            int start=i32(t,at+4*j),end=Math.min(count,i32(t,at+4*j+4));if(end<=start)continue;
            int pos=i32(t,at+4*(n+1)+8*j+2),length=end-start;
            if((pos&0x40000000)!=0)out.append(new String(w,(pos&0x3fffffff)/2,length,"windows-1252"));
            else out.append(wide(w,pos,length*2));
        }
        return out.toString();
    }
    String slides()throws Exception{
        byte[] p=stream("PowerPoint Document");StringBuilder out=new StringBuilder();
        for(int i=0;i+8<=p.length&&out.length()<Office.LIMIT;){
            int attr=u16(p,i),type=u16(p,i+2),len=i32(p,i+4);i+=8;
            if(len<0||len>p.length-i)break;
            if((attr&15)==15)continue;
            if(type==4000||type==4026)out.append(wide(p,i,len)).append('\n');
            if(type==4008)out.append(new String(p,i,len,StandardCharsets.ISO_8859_1)).append('\n');
            i+=len;
        }
        return out.toString();
    }
    static int xstring(byte[] b,int i,List<String> strings){
        int chars=u16(b,i),flags=b[i+2]&255;i+=3;
        int spans=0,bytes=0;
        if((flags&8)!=0){spans=u16(b,i);i+=2;}
        if((flags&4)!=0){bytes=i32(b,i);i+=4;}
        boolean doubleWidth=(flags&1)!=0;
        strings.add(doubleWidth?wide(b,i,2*chars):new String(b,i,chars,StandardCharsets.ISO_8859_1));
        return i+chars*(doubleWidth?2:1)+4*spans+bytes;
    }
    String excel()throws Exception{
        byte[] b=stream("Workbook");if(b.length==0)b=stream("Book");
        List<String> sst=new ArrayList<>();StringBuilder out=new StringBuilder();
        int row=-1;
        for(int i=0;i+4<=b.length&&out.length()<Office.LIMIT;){
            int tag=u16(b,i),len=u16(b,i+2);i+=4;if(i+len>b.length)break;
            if(tag==0x2f)throw new IOException("工作簿已加密");
            if(tag==0xfc&&len>=8){
                int p=i+8,count=i32(b,i+4);
                for(int j=0;j<count&&p+3<i+len;j++)p=xstring(b,p,sst);
            }
            if((tag==0xfd||tag==0x203||tag==0x204)&&len>=8){
                if(row!=u16(b,i)){row=u16(b,i);out.append('\n');}
                if(tag==0xfd){
                    int k=i32(b,i+6);
                    if(k>=0&&k<sst.size())out.append(sst.get(k));
                }else if(tag==0x203)out.append(Double.longBitsToDouble(i64(b,i+6)));
                else{List<String> x=new ArrayList<>();xstring(b,i+6,x);out.append(x.get(0));}
                out.append('\t');
            }
            i+=len;
        }
        return out.toString();
    }
    static String extract(File f,String format)throws Exception{
        try(InputStream in=new FileInputStream(f)){
            Legacy c=new Legacy(read(in,33554432));
            String result=format.equals("doc")?c.word():format.equals("xls")?c.excel():c.slides();
            return cut(result.replace('\r','\n').replaceAll("[\\x00-\\x08\\x0B-\\x1F]"," ").trim(),Office.LIMIT);
        }catch(IndexOutOfBoundsException e){throw new IOException("旧版格式解析不完整，请用原应用打开");}
    }
}
