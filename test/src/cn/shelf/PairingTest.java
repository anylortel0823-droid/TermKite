package cn.shelf;

import java.io.*;
import java.util.*;
import java.nio.file.*;
import java.util.function.*;
import static cn.shelf.U.*;
public class PairingTest{
    static void until(BooleanSupplier condition,String reason)throws Exception{
        long end=now()+19000;
        while(!condition.getAsBoolean()&&now()<end)Thread.sleep(50);
        check(condition.getAsBoolean(),reason);
    }
    static void blocked(Lan phone,Lan pc,String pwd)throws Exception{
        phone.state="idle";
        phone.connect("127.0.0.1",pwd);
        until(()->phone.state.equals("error")&&!phone.busy.get()&&!pc.busy.get(),"bad code was not rejected");
        check(!phone.paired()&&!pc.paired(),"bad pair persisted");
    }
    public static void main(String[] args)throws Exception{
        File root=Files.createTempDirectory(Paths.get("work"),"pair-").toFile();
        File a=new File(root,"pc"),b=new File(root,"cell");
        Library left=new Library(a,new WinDb(a),false),right=new Library(b,new WinDb(b),true);
        String id=right.text("提醒","作业","手机分享");
        try(Lan pc=new Lan(left,new WinKey(left));Lan cell=new Lan(right,null)){
            cell.setActive(false);
            pc.offer();until(()->pc.server!=null&&pc.server.isBound(),"listener timeout");
            if("1".equals(System.getenv("TERMKITE_LOOPBACK_ONLY"))){
                check(pc.server.getInetAddress().isLoopbackAddress()&&pc.udp==null,"test listener exposed on the LAN");
                System.out.println("Loopback-only TCP verified. UDP discovery disabled.");
            }
            String wrong=pc.code.equals("99999999")?"88888888":"99999999";
            blocked(cell,pc,wrong);
            check(left.all.isEmpty()&&pc.attempts==1,"transferred before trust");
            pc.expires=now()-1000;
            check(!pc.showing(),"TTL not enforced");
            pc.offer();pc.attempts=6;check(!pc.showing(),"attempt cap not enforced");
            System.out.println("Wrong code rejected, no content received. Expiry and attempt limiter state verified.");
            pc.offer();Thread.sleep(2800);
            cell.connect("127.0.0.1",pc.code);
            until(()->cell.paired()&&!cell.busy.get()&&cell.lastOK>0,"correct pairing");
            check(left.own.contains(id)&&!pc.showing(),"content never received");
            check(!cell.pin.isEmpty()&&cell.pin.equals(pc.pin)&&pc.token.equals(cell.token),"peer binding");
            pc.forget();Thread.sleep(900);
            check(!pc.paired()&&pc.server==null&&!left.db.get("peer","").contains("secret")&&left.own.contains(id),"forget lost files or token retained");
            cell.forget();Thread.sleep(300);
            check(!cell.paired()&&right.own.contains(id),"phone forget");
            try{Lan.address("8.8.8.8");throw new AssertionError("internet destination should be rejected");}catch(IllegalArgumentException expected){}
            System.out.println("Paired after retry, credentials revoked, originals retained. Public address rejected locally.");
        }
        left.db.close();right.db.close();
    }
}
