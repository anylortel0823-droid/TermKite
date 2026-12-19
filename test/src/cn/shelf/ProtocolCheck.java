package cn.shelf;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import static cn.shelf.U.*;

/** Local plaintext framing test only. The actual clients always run this protocol inside TLS. */
public final class ProtocolCheck {
    static class Counter extends FilterOutputStream {
        long n;
        Counter(OutputStream out){super(out);}
        public void write(int b)throws IOException{out.write(b);n++;}
        public void write(byte[] b,int i,int len)throws IOException{out.write(b,i,len);n+=len;}
    }
    final Library pc,phone;
    String pcSeen="",phoneSeen="";
    ProtocolCheck()throws Exception{
        File root=Files.createTempDirectory(Paths.get("work"),"protocol-").toFile();
        File w=new File(root,"desktop"),a=new File(root,"phone");
        pc=new Library(w,new WinDb(w),false);phone=new Library(a,new WinDb(a),true);
    }
    long turn(Library lib,Socket socket,boolean desktop,boolean force)throws Exception{
        socket.setSoTimeout(30000);socket.setTcpNoDelay(true);
        Counter out=new Counter(socket.getOutputStream());
        Transfer t=new Transfer(lib,new DataInputStream(socket.getInputStream()),new DataOutputStream(out),(s,n,m)->{});
        String key=t.run(desktop,desktop?pcSeen:phoneSeen,force);
        if(desktop)pcSeen=key;else phoneSeen=key;
        return out.n;
    }
    long transact(boolean force)throws Exception{
        ExecutorService pool=Executors.newSingleThreadExecutor();
        InetAddress addr=InetAddress.getLoopbackAddress();
        try(ServerSocket server=new ServerSocket(0,1,addr);Socket a=new Socket(addr,server.getLocalPort());Socket w=server.accept()){
            Future<Long> win=pool.submit(()->turn(pc,w,true,force));
            return turn(phone,a,false,force)+win.get(30,TimeUnit.SECONDS);
        }finally{pool.shutdownNow();}
    }
    void run()throws Exception{
        String id=pc.text("相同内容","资料 A","目录");
        pc.patch(obj("ids",Collections.singletonList(id),"fields",obj("note","电脑未勾选的私人备注")));
        check(phone.text("相同内容","资料 B","聊天").equals(id),"dedup");
        transact(false);transact(false);transact(false);
        check(pc.require(id).share==0&&phone.require(id).get("note").isEmpty(),"private annotation leaked");
        System.out.println("Private metadata stayed private on duplicate content.");
        pc.patch(obj("ids",Collections.singletonList(id),"share",true));
        transact(false);
        check(phone.require(id).get("note").equals("电脑未勾选的私人备注"),"explicit opt-in failed");
        check(phone.require(id).keys("src:",false).size()==2,"missing origin");
        phone.patch(obj("ids",Collections.singletonList(id),"fields",obj("name","统一标题")));
        transact(false);check(pc.require(id).get("name").equals("统一标题"),"changed state not detected");
        pc.patch(obj("ids",Collections.singletonList(id),"hidden",true));transact(false);
        check(!phone.require(id).hidden,"local remove propagated");
        pc.patch(obj("ids",Collections.singletonList(id),"hidden",false,"fields",obj("trash","1")));transact(false);
        check(phone.require(id).on("trash"),"trash not shared");
        phone.patch(obj("ids",Collections.singletonList(id),"fields",obj("trash","0")));transact(false);
        check(!pc.require(id).on("trash")&&pc.blob(id).exists(),"recovery failed");
        System.out.println("Opt-in, source union, local hide, trash and recovery passed.");
        // Use real journal records, without writing arbitrary test files to a user's library.
        for(int i=0;i<1000;i++){
            String key="p"+uid();History h=new History(key);History.Op op=h.edit(pc.device,Collections.singletonMap("name","测试集合"+i));
            for(Library lib:Arrays.asList(pc,phone)){
                History copy=new History(key);copy.add(op);copy.share=1;lib.all.put(key,copy);
            }
        }
        phone.serial++;pc.serial++;
        long normal=transact(true),idle=transact(false);
        System.out.println("1001 shared records, force-compare bytes="+normal+" idle bytes="+idle+" (both ways, excludes TLS and auth)");
        check(idle<200&&normal>idle*1000,"idle protocol regression");
        pc.patch(obj("ids",Collections.singletonList(id),"fields",obj("note","唤醒后的新内容")));
        transact(false);check(phone.require(id).get("note").equals("唤醒后的新内容"),"cache hid new changes");
        System.out.println("Change after idle propagated.");
    }
    public static void main(String[] args)throws Exception{new ProtocolCheck().run();}
}
