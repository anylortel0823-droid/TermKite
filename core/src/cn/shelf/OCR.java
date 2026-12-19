package cn.shelf;

import java.io.*;
import java.util.*;
import java.nio.*;
import ai.onnxruntime.*;
import static cn.shelf.U.*;

/** Local CPU-only inference. Models are the registered RapidOCR conversions of PP-OCRv4 mobile. */
final class OCR {
    static final class Pixels {
        final int w,h;
        final int[] rgb;
        Pixels(int w,int h,int[] rgb){this.w=w;this.h=h;this.rgb=rgb;}
        int sample(float x,float y){
            int ix=Math.max(0,Math.min((int)x,w-1)),iy=Math.max(0,Math.min((int)y,h-1));
            int dx=Math.min(255,Math.max(0,(int)((x-ix)*256))),dy=Math.min(255,Math.max(0,(int)((y-iy)*256)));
            int a=iy*w+ix,b=iy*w+Math.min(ix+1,w-1),line=iy<h-1?w:0;
            return mix(mix(rgb[a],rgb[b],dx),mix(rgb[a+line],rgb[b+line],dx),dy);
        }
        static int mix(int a,int b,int q){
            int p=256-q;
            return ((((a&0xff00ff)*p+(b&0xff00ff)*q) >>> 8)&0xff00ff) | ((((a&0xff00)*p+(b&0xff00)*q)>>>8)&0xff00);
        }
    }
    final File dir;
    OrtEnvironment env;
    OrtSession det,rec;
    String[] dict;
    OCR(File dir){this.dir=dir;}
    private void load()throws Exception{
        if(rec!=null&&dict!=null)return;
        env=OrtEnvironment.getEnvironment();
        try(OrtSession.SessionOptions o=new OrtSession.SessionOptions()){
            o.setInterOpNumThreads(1);o.setIntraOpNumThreads(2);
            o.setCPUArenaAllocator(false);o.setMemoryPatternOptimization(false);
            det=env.createSession(new File(dir,"det.onnx").getPath(),o);
            rec=env.createSession(new File(dir,"rec.onnx").getPath(),o);
            String chars=rec.getMetadata().getCustomMetadata().get("character");
            if(chars==null)throw new IOException("识别模型缺少字表");
            dict=chars.split("\n");
        }
    }
    private OrtSession.Result infer(OrtSession s,float[] input,int w,int h)throws Exception{
        try(OnnxTensor tensor=OnnxTensor.createTensor(env,FloatBuffer.wrap(input),new long[]{1,3,h,w})){
            return s.run(Collections.singletonMap(s.getInputNames().iterator().next(),tensor));
        }
    }
    private static int grid(float x){return Math.max(32,Math.round(x/32f)*32);}
    static final class Box{
        int x,y,r,b,area;
        Box(int x,int y){this.x=this.r=x;this.y=this.b=y;}
        int height(){return 1+b-y;}
        int width(){return 1+r-x;}
        void include(int u,int v){x=Math.min(x,u);r=Math.max(r,u);y=Math.min(y,v);b=Math.max(b,v);area++;}
    }
    private List<Box> regions(Pixels image,int w,int h)throws Exception{
        int count=w*h;
        float[] in=new float[3*count];
        for(int y=0,k=0;y<h;y++){
            float iy=(y+.5f)*image.h/h-.5f;
            for(int x=0;x<w;x++,k++){
                int color=image.sample((x+.5f)*image.w/w-.5f,iy);
                in[k]=((color&255)/255f-.485f)/.229f;
                in[count+k]=(((color>>8)&255)/255f-.456f)/.224f;
                in[2*count+k]=(((color>>16)&255)/255f-.406f)/.225f;
            }
        }
        byte[] mask=new byte[count];
        try(OrtSession.Result result=infer(det,in,w,h)){
            FloatBuffer scores=((OnnxTensor)result.get(0)).getFloatBuffer();
            for(int k=0;k<count;k++)if(scores.get(k)>.31f)mask[k]=1;
        }
        List<Box> boxes=new ArrayList<>();
        int[] queue=new int[count];
        for(int n=0;n<count;n++)if(mask[n]==1){
            int j=0,end=1;queue[0]=n;mask[n]=0;
            Box box=new Box(n%w,n/w);
            while(j<end){
                int point=queue[j++],x=point%w,y=point/w;box.include(x,y);
                for(int v=Math.max(0,y-1);v<=Math.min(h-1,y+1);v++)
                    for(int u=Math.max(0,x-2);u<=Math.min(w-1,x+2);u++){
                        int t=v*w+u;
                        if(mask[t]==1){mask[t]=0;queue[end++]=t;}
                    }
            }
            if(box.area>=20&&box.height()>=3&&box.width()>=4&&box.width()>=box.height()*.55f)boxes.add(box);
        }
        boxes.sort(Comparator.comparingInt(a->a.y));if(boxes.size()>150)boxes=boxes.subList(0,150);
        return boxes;
    }
    private String decode(Pixels p,float l,float t,float right,float bottom)throws Exception{
        l=Math.max(0,l);t=Math.max(0,t);right=Math.min(p.w,right);bottom=Math.min(p.h,bottom);
        int real=Math.max(8,Math.min(1536,Math.round((right-l)*48/(bottom-t))));
        int w=Math.max(128,grid(real+16)),plane=w*48;
        float[] in=new float[plane*3];
        for(int y=0;y<48;y++)for(int x=0;x<real;x++){
            int color=p.sample(l+(x+.5f)*(right-l)/real-.5f,t+(y+.5f)*(bottom-t)/48-.5f);
            int k=y*w+x;
            in[k]=(color&255)/127.5f-1;
            in[plane+k]=((color>>8)&255)/127.5f-1;
            in[2*plane+k]=((color>>16)&255)/127.5f-1;
        }
        StringBuilder text=new StringBuilder();int n=0;float confidence=0;
        try(OrtSession.Result result=infer(rec,in,w,48)){
            OnnxTensor tensor=(OnnxTensor)result.get(0);long[] shape=tensor.getInfo().getShape();
            int classes=(int)shape[2],previous=-1;
            FloatBuffer scores=tensor.getFloatBuffer();
            for(int i=0;i<shape[1];i++){
                int best=0;float prob=-Float.MAX_VALUE;
                for(int c=0;c<classes;c++){
                    float v=scores.get();if(v>prob){prob=v;best=c;}
                }
                if(best>0&&best!=previous){
                    text.append(best<=dict.length?dict[best-1]:" ");
                    n++;confidence+=prob;
                }
                previous=best;
            }
        }
        return n>0&&confidence/n>.48?text.toString().trim():"";
    }
    synchronized String read(Pixels p)throws Exception{return read(p,0,p.h);}
    synchronized String read(Pixels p,int acceptFrom,int acceptUntil)throws Exception{
        load();
        float scale=Math.min(2f,1440f/Math.max(p.w,p.h));
        int w=grid(p.w*scale),h=grid(p.h*scale);
        List<Box> boxes=regions(p,w,h);StringBuilder out=new StringBuilder();
        for(Box b:boxes){
            int middle=(int)((b.y+b.b+1)*0.5*p.h/h);
            if(middle<acceptFrom||middle>=acceptUntil)continue;
            float pad=Math.max(2f,0.38f*b.height()),margin=Math.max(3f,0.72f*b.height());
            String s=decode(p,(b.x-margin)*p.w/w,(b.y-pad)*p.h/h,(b.r+1+margin)*p.w/w,(b.b+1+pad)*p.h/h);
            if(!s.isEmpty())out.append(s).append('\n');
        }
        if(boxes.isEmpty()&&p.w>1.6f*p.h)out.append(decode(p,0,0,p.w,p.h));
        return out.toString().trim();
    }
}
