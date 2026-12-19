package cn.shelf;

import java.io.*;
import java.nio.charset.*;
import java.util.*;
import java.util.zip.*;
import javax.xml.parsers.*;
import org.xml.sax.*;
import org.xml.sax.helpers.DefaultHandler;
import static cn.shelf.U.*;

/** Text only. External relationships, scripts, styles and embedded executables are never followed. */
final class Office {
    static final int LIMIT=400000;
    static String extract(File f,String format)throws Exception{
        if(format.matches("doc|xls|ppt"))return Legacy.extract(f,format);
        StringBuilder out=new StringBuilder();
        List<String> shared=new ArrayList<>();
        int budget=48*1024*1024;
        try(ZipFile z=new ZipFile(f)){
            ArrayList<? extends ZipEntry> entries=Collections.list(z.entries());
            check(entries.size()<30000,"压缩包目录过大");
            entries.removeIf(e->!e.getName().matches("word/(document|footnotes|endnotes|header[0-9]+|footer[0-9]+)\\.xml|xl/(sharedStrings|worksheets/sheet[0-9]+)\\.xml|ppt/(slides/slide|notesSlides/notesSlide)[0-9]+\\.xml|content\\.xml"));
            entries.sort(Comparator.comparingInt(e->order(e.getName())));
            for(ZipEntry e:entries){
                if(out.length()>=LIMIT)break;
                byte[] bytes;
                try(InputStream in=z.getInputStream(e)){bytes=read(in,budget);budget-=bytes.length;}
                String key=e.getName();
                boolean dictionary=key.equals("xl/sharedStrings.xml"),sheet=key.startsWith("xl/worksheets"),odf=key.equals("content.xml");
                if(!dictionary&&out.length()>0)out.append("\n\n");
                SAXParserFactory factory=SAXParserFactory.newInstance();
                factory.setNamespaceAware(true);
                for(String feature:new String[]{"http://xml.org/sax/features/external-general-entities","http://xml.org/sax/features/external-parameter-entities","http://apache.org/xml/features/nonvalidating/load-external-dtd"}){
                    try{factory.setFeature(feature,false);}catch(Exception ignored){}
                }
                try{factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);}catch(Exception ignored){}
                // All supported OOXML XML parts use UTF-8. Reject DTDs even on parsers with missing features.
                String xml=utf(bytes);
                check(!xml.contains("<!DOCTYPE")&&!xml.contains("<!ENTITY")&&xml.indexOf('\0')<0,"不支持带 DTD 的文档");
                factory.newSAXParser().parse(new InputSource(new StringReader(xml)),new DefaultHandler(){
                    StringBuilder cell=new StringBuilder();
                    boolean inText,lookup;
                    int depth,odfP;
                    @Override public InputSource resolveEntity(String a,String b)throws SAXException{throw new SAXException("外部实体已阻止");}
                    public void startElement(String ns,String name,String q,Attributes attrs)throws SAXException{
                        if(++depth>180)throw new SAXException("文档结构过深");
                        if((sheet&&name.equals("c"))||dictionary&&name.equals("si")){
                            cell.setLength(0);lookup="s".equals(attrs.getValue("t"));
                        }
                        if(odf&&(name.equals("p")||name.equals("h")))odfP++;
                        if(name.equals("t")||sheet&&name.equals("v"))inText=true;
                        if(name.equals("tab"))out.append('\t');
                        if(name.equals("br"))out.append('\n');
                    }
                    public void characters(char[] c,int start,int len){
                        if(out.length()>=LIMIT||!inText&&odfP<=0)return;
                        if(dictionary||sheet)cell.append(c,start,len);
                        else out.append(c,start,len);
                    }
                    public void endElement(String ns,String name,String q)throws SAXException{
                        depth--;
                        if(odf&&(name.equals("p")||name.equals("h")))odfP--;
                        if(name.equals("t")||name.equals("v"))inText=false;
                        if(dictionary&&name.equals("si")){
                            if(shared.size()>300000)throw new SAXException("共享字符串过多");
                            shared.add(cell.toString());
                        }
                        if(out.length()>=LIMIT)return;
                        if(sheet&&name.equals("c")){
                            String val=cell.toString();
                            if(lookup&&!val.isEmpty()){
                                try{val=shared.get(Integer.parseInt(val));}catch(RuntimeException ignored){}
                            }
                            out.append(val).append('\t');
                        }
                        if(name.equals("p")||name.equals("row")||name.equals("h")||name.equals("tr"))out.append('\n');
                    }
                });
            }
        }
        return cut(out.toString().replaceAll("\\n{3,}","\n\n").trim(),LIMIT);
    }
    static int order(String s){
        if(s.contains("sharedStrings"))return -1;
        if(s.equals("word/document.xml"))return 0;
        try{return (s.contains("notesSlides")?100000:0)+Integer.parseInt(s.replaceAll("[^0-9]",""));}
        catch(NumberFormatException e){return 200000;}
    }
    static String plain(File file)throws IOException{
        byte[] b=new byte[(int)Math.min(file.length(),LIMIT*4L)];
        try(DataInputStream stream=new DataInputStream(new FileInputStream(file))){stream.readFully(b);}
        String s;
        if(b.length>1&&((b[0]==-1&&b[1]==-2)||(b[0]==-2&&b[1]==-1)))s=new String(b,StandardCharsets.UTF_16);
        else{
            s=utf(b);
            if(s.contains("\uFFFD"))try{s=new String(b,"GB18030");}catch(Exception ignored){}
        }
        return cut(s.replace("\0","").replace("\ufeff",""),LIMIT);
    }
}
