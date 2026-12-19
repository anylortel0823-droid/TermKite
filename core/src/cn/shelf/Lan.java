package cn.shelf;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import javax.net.ssl.*;
import com.google.gson.*;
import static cn.shelf.U.*;

final class Lan implements AutoCloseable {
    interface Certificate {SSLContext context()throws Exception;}
    static final int PORT=48637, MAGIC=0x53484632;
    final Library lib;
    final boolean desktop;
    // An opt-in for isolated emulator tests. Never start UDP discovery under this flag.
    final boolean loopbackOnly;
    final Certificate certificate;
    final ScheduledExecutorService pool=Executors.newScheduledThreadPool(4,r->{Thread t=new Thread(r,"Shelf-LAN");t.setDaemon(true);return t;});
    final AtomicBoolean busy=new AtomicBoolean();
    volatile String token="",pin="",host="",code="",state="idle",reason="",stage="",remote="",nextHost="";
    volatile long lastOK,expires,done,total,lastCheck,bytesOut,bytesIn,resumed,lastPersist;
    volatile int up,down,attempts;
    volatile boolean active=true,closed=false;
    volatile SSLServerSocket server;
    volatile SSLSocket current;
    volatile DatagramSocket udp;
    volatile int epoch;
    volatile long requestTime;
    private volatile String confirmed="";
    volatile JsonArray discovered=new JsonArray();
    volatile String[] addresses=new String[0];
    volatile String discoveryError="";
    volatile boolean pairing=false;
    private final Object listenLock=new Object();
    Lan(Library lib,Certificate certificate){
        this.lib=lib;desktop=!lib.mobile;this.certificate=certificate;
        loopbackOnly=desktop&&"1".equals(System.getenv("TERMKITE_LOOPBACK_ONLY"));
        synchronized(lib){
            JsonObject saved=JsonParser.parseString(lib.db.get("peer","{}")).getAsJsonObject();
            token=str(saved,"secret");pin=str(saved,"pin");host=str(saved,"host");remote=str(saved,"remote");
            lastOK=Long.parseLong(lib.db.get("lastOK","0"));
        }
        if(desktop){
            pool.scheduleWithFixedDelay(this::serve,0,2,TimeUnit.SECONDS);
            if(!loopbackOnly)pool.scheduleWithFixedDelay(this::answer,0,2,TimeUnit.SECONDS);
            pool.scheduleWithFixedDelay(()->addresses=advertisedIPs(),0,15,TimeUnit.SECONDS);
        }else pool.scheduleWithFixedDelay(this::tick,2,6,TimeUnit.SECONDS);
    }
    boolean paired(){return !token.isEmpty();}
    boolean showing(){return !code.isEmpty()&&now()<expires&&attempts<6;}
    boolean serving(){return !closed&&(paired()||showing());}
    static boolean nearby(InetAddress ip){return ip instanceof Inet4Address&&(ip.isSiteLocalAddress()||ip.isLinkLocalAddress()||ip.isLoopbackAddress());}
    static InetAddress address(String raw)throws IOException{
        check(raw.matches("\\d{1,3}(\\.\\d{1,3}){3}"),"请填写电脑上显示的局域网 IPv4 地址");
        InetAddress ip=InetAddress.getByName(raw);check(nearby(ip),"仅允许连接本地网络中的电脑");return ip;
    }
    String[] advertisedIPs(){
        return loopbackOnly?new String[]{"127.0.0.1"}:localIPs();
    }
    static String[] localIPs(){
        List<String> out=new ArrayList<>();
        try{
            for(NetworkInterface it:Collections.list(NetworkInterface.getNetworkInterfaces()))if(it.isUp()&&!it.isLoopback()){
                for(InetAddress addr:Collections.list(it.getInetAddresses()))if(nearby(addr))out.add(addr.getHostAddress());
            }
        }catch(Exception ignored){}
        out.sort(Comparator.comparingInt(s->s.startsWith("192.168.")?0:s.startsWith("169.")?2:1));
        return out.toArray(new String[0]);
    }
    synchronized void save(String secret,String cert,String address,String device,int ticket)throws Exception{
        if(ticket!=epoch||closed)throw new IOException("配对已取消");
        synchronized(lib){lib.db.set("peer",JSON.toJson(obj("secret",secret,"pin",cert,"host",address,"remote",device)));}
        pin=cert;host=address;remote=device;token=secret;code="";attempts=0;
    }
    synchronized void forget(){
        epoch++;confirmed="";nextHost="";discoveryError="";token="";code="";pin="";host="";remote="";expires=0;lastOK=0;reason="";state="idle";
        up=down=0;bytesOut=bytesIn=resumed=0;requestTime=0;
        try{if(current!=null)current.close();}catch(Exception ignored){}
        try{if(server!=null)server.close();}catch(Exception ignored){}
        if(udp!=null)udp.close();
        synchronized(lib){lib.db.set("peer","{}");lib.db.set("lastOK","0");}
    }
    synchronized void offer(){
        check(desktop&&!paired(),"请先取消现有配对");attempts=0;
        code=String.format(Locale.ROOT,"%08d",RANDOM.nextInt(100000000));
        expires=now()+300000;state="waiting";reason="";addresses=advertisedIPs();
    }
    synchronized void connect(String address,String input)throws Exception{
        check(!desktop&&!paired(),"请先取消现有配对");address(address);
        String pass=input.replaceAll("\\s","");
        check(pass.matches("[0-9]{8}"),"请输入电脑上的 8 位配对码");
        check(!busy.get(),"正在连接，请稍候");
        int ticket=epoch;pool.execute(()->{if(ticket==epoch&&!paired())client(address,pass);});
    }
    void reconnect(String address)throws Exception{
        check(!desktop&&paired(),"请先配对电脑");
        String ip=address(address).getHostAddress();
        check(!busy.get(),"正在连接，请稍后再试");
        // A new IP is only a candidate. It cannot replace the saved host until
        // both the pinned certificate and the stored peer secret have been checked.
        nextHost=ip;instant();
    }
    void setActive(boolean on){
        active=on;
        if(on&&!desktop&&paired()&&!closed)pool.execute(this::tick);
    }
    void instant(){
        check(paired(),"请先连接设备");requestTime=now();reason="";
        if(!desktop)pool.execute(this::tick);
        else if(!busy.get())state="waiting";
    }
    void tick(){
        if(active&&!closed&&paired()&&!desktop&&!busy.get()){
            final int ticket=epoch;
            String ip=host,candidate=nextHost,fingerprint=pin;
            if(!candidate.isEmpty()){ip=candidate;nextHost="";}
            else if(state.equals("error")&&now()-lastCheck>4000&&fingerprint.length()>=12){
                for(JsonElement e:discover())if(str(e.getAsJsonObject(),"tag").equals(fingerprint.substring(0,12)))ip=str(e.getAsJsonObject(),"ip");
            }
            if(ticket==epoch&&paired()&&active&&!closed)client(ip,"");
        }
    }
    void progress(String text,long done,long total,int ticket)throws IOException{
        if(ticket!=epoch||closed||Thread.interrupted())throw new IOException("同步已取消");
        this.done=done;this.total=total;stage=text;
    }
    void fail(Throwable error,int ticket,boolean pair){
        if(ticket!=epoch||closed)return;
        state="error";lastCheck=now();
        if(error instanceof BindException)reason="同步端口 48637 被占用，请关闭重复打开的 TermKite";
        else if(error instanceof ConnectException||error instanceof NoRouteToHostException||error instanceof SocketTimeoutException)
            reason="暂时连不上电脑。请确认两端已打开、在同一局域网，且 Windows 防火墙允许专用网络连接";
        else if(error instanceof SSLHandshakeException)reason="加密连接失败，请核对设备指纹，必要时重新配对";
        else if(pair)reason="配对未完成，请核对地址和配对码，或在电脑上重新生成";
        else if(error instanceof EOFException||error instanceof SocketException)reason="连接中断，已保留传输进度。对端若已取消配对，请重新连接";
        else reason=err(error);
        if(Boolean.getBoolean("shelf.trace"))error.printStackTrace(System.err);
    }
    void session(SSLSocket s,boolean pair,String pass,int ticket)throws Exception{
        current=s;stage=pair?"正在核对配对码":"建立加密连接";done=total=0;
        s.setSoTimeout(30000);s.setTcpNoDelay(true);
        List<String> protocols=new ArrayList<>();
        for(String p:s.getSupportedProtocols())if(p.equals("TLSv1.3")||p.equals("TLSv1.2"))protocols.add(p);
        s.setEnabledProtocols(protocols.toArray(new String[0]));
        s.startHandshake();
        String fingerprint=PeerAuth.pin(desktop?s.getSession().getLocalCertificates()[0]:s.getSession().getPeerCertificates()[0]);
        DataInputStream in=new DataInputStream(new BufferedInputStream(s.getInputStream()));
        DataOutputStream out=new DataOutputStream(new BufferedOutputStream(s.getOutputStream()));
        if(desktop){
            check(in.readInt()==MAGIC,"协议版本不匹配");pair=in.readBoolean();pairing=pair;
            if(pair){check(!paired()&&showing(),"配对码失效");attempts++;pass=code;}
            else check(paired()&&pin.equals(fingerprint),"请重新配对");
        }else{
            out.writeInt(MAGIC);out.writeBoolean(pair);out.flush();
        }
        String secret=pair?PeerAuth.pair(in,out,desktop,pass,fingerprint):token;
        PeerAuth.authenticate(in,out,desktop,secret,fingerprint);
        out.writeUTF(lib.device);out.flush();
        String device=in.readUTF();check(device.matches(UID),"设备标识无效");
        if(pair){
            if(desktop)check(pass.equals(code)&&now()<expires,"配对码已更新");
            save(secret,fingerprint,s.getInetAddress().getHostAddress(),device,ticket);
        }else{
            check(device.equals(remote),"设备已变更，请重新配对");
            if(!host.equals(s.getInetAddress().getHostAddress()))save(secret,fingerprint,s.getInetAddress().getHostAddress(),device,ticket);
        }
        pairing=false;state="working";reason="";
        s.setSoTimeout(120000);
        Transfer transfer=new Transfer(lib,in,out,(a,b,c)->progress(a,b,c,ticket));
        String agreed=transfer.run(desktop,confirmed,requestTime>lastOK);
        synchronized(this){
            if(ticket!=epoch)return;
            confirmed=agreed;
            if(transfer.sent+transfer.received>0||requestTime>lastOK){
                up=transfer.sent;down=transfer.received;bytesOut=transfer.sentBytes;bytesIn=transfer.receivedBytes;resumed=transfer.resumed;
            }
            lastOK=lastCheck=now();state="ok";reason="";requestTime=0;
            if(lastOK-lastPersist>30000||transfer.sent+transfer.received>0)synchronized(lib){lib.db.set("lastOK",Long.toString(lastOK));lastPersist=lastOK;}
        }
    }
    void client(String ip,String password){
        if(closed||!busy.compareAndSet(false,true))return;
        int ticket=epoch;
        pairing=!password.isEmpty();
        try{
            state="connecting";stage=pairing?"核对配对码":"正在连接电脑";reason="";
            SSLContext ctx=PeerAuth.client(pairing?"":pin);
            try(SSLSocket s=(SSLSocket)ctx.getSocketFactory().createSocket()){
                current=s;s.connect(new InetSocketAddress(address(ip),PORT),4200);
                session(s,pairing,password,ticket);
            }
        }catch(Exception e){fail(e,ticket,pairing);}
        finally{current=null;pairing=false;busy.set(false);}
    }
    void serve(){
        if(!serving())return;
        int ticket=epoch;
        synchronized(listenLock){
            try(SSLServerSocket listener=(SSLServerSocket)certificate.context().getServerSocketFactory().createServerSocket()){
                server=listener;listener.setReuseAddress(false);listener.bind(new InetSocketAddress(loopbackOnly?"127.0.0.1":"0.0.0.0",PORT));listener.setSoTimeout(1500);
                while(serving()&&ticket==epoch){
                    SSLSocket client;
                    try{client=(SSLSocket)listener.accept();}catch(SocketTimeoutException e){continue;}
                    try(SSLSocket s=client){
                        if(!nearby(s.getInetAddress()))continue;
                        busy.set(true);pairing=!paired();
                        session(s,false,"",ticket);
                    }catch(Exception e){fail(e,ticket,pairing);}
                    finally{current=null;pairing=false;busy.set(false);}
                }
            }catch(Exception e){fail(e,ticket,false);}
            finally{server=null;}
        }
    }
    void answer(){
        if(loopbackOnly||!serving())return;
        try(DatagramSocket socket=new DatagramSocket(new InetSocketAddress("0.0.0.0",PORT))){
            udp=socket;discoveryError="";socket.setSoTimeout(1500);
            while(serving()){
                DatagramPacket p=new DatagramPacket(new byte[128],128);
                try{socket.receive(p);}catch(SocketTimeoutException e){continue;}
                if(nearby(p.getAddress())&&"shelf/1?".equals(new String(p.getData(),0,p.getLength(),"US-ASCII"))){
                    String key=pin;
                    byte[] response=bytes("shelf/1!"+(key.length()>=12?key.substring(0,12):"pair"));
                    socket.send(new DatagramPacket(response,response.length,p.getSocketAddress()));
                }
            }
        }catch(Exception e){if(serving())discoveryError="自动发现不可用，请手动输入电脑地址";}
    }
    JsonArray discover(){
        JsonArray found=new JsonArray();Set<String> seen=new HashSet<>();
        if(desktop)return found;
        try(DatagramSocket socket=new DatagramSocket()){
            socket.setBroadcast(true);socket.setSoTimeout(450);
            Set<InetAddress> dst=new LinkedHashSet<>();dst.add(InetAddress.getByName("255.255.255.255"));
            for(NetworkInterface it:Collections.list(NetworkInterface.getNetworkInterfaces()))
                for(InterfaceAddress a:it.getInterfaceAddresses())if(a.getBroadcast()!=null)dst.add(a.getBroadcast());
            byte[] request=bytes("shelf/1?");
            for(InetAddress target:dst)try{socket.send(new DatagramPacket(request,request.length,target,PORT));}catch(IOException ignored){}
            long end=now()+1400;
            while(now()<end){
                DatagramPacket p=new DatagramPacket(new byte[128],128);
                try{socket.receive(p);}catch(SocketTimeoutException e){continue;}
                String text=new String(p.getData(),0,p.getLength(),"US-ASCII");String ip=p.getAddress().getHostAddress();
                if(nearby(p.getAddress())&&text.matches("shelf/1!(pair|[a-f0-9]{12})")&&seen.add(ip))found.add(obj("ip",ip,"tag",text.substring(8)));
            }
        }catch(Exception ignored){}
        discovered=found;return found;
    }
    JsonObject status(){
        String display=state;
        if(!busy.get()&&paired()&&now()-lastOK>24000&&!display.equals("error")&&(!display.equals("waiting")||now()-requestTime>18000))display="offline";
        if(!paired()&&!showing()&&!busy.get()&&!display.equals("error"))display="idle";
        return obj("paired",paired(),"state",display,"reason",reason,"stage",stage,"done",done,"total",total,
            "last",lastOK,"address",host,"ips",addresses,"code",showing()?code:"","remain",Math.max(0,(expires-now())/1000),
            "up",up,"down",down,"outBytes",bytesOut,"inBytes",bytesIn,"resumed",resumed,"fingerprint",cut(pin,16),
            "device",cut(remote,6),"finding",discoveryError);
    }
    public void close(){
        closed=true;epoch++;
        try{if(current!=null)current.close();}catch(Exception ignored){}
        try{if(server!=null)server.close();}catch(Exception ignored){}
        if(udp!=null)udp.close();pool.shutdownNow();
    }
}
