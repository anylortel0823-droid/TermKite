package cn.shelf;

import java.io.*;
import java.security.*;
import javax.net.ssl.*;
import static cn.shelf.U.*;

final class WinKey implements Lan.Certificate {
    private final Library lib;
    private SSLContext tls;
    WinKey(Library lib){this.lib=lib;}
    public synchronized SSLContext context()throws Exception{
        if(tls!=null)return tls;
        File file=new File(lib.home,"lan.p12");
        String password;
        synchronized(lib){password=lib.db.get("keyPassword","");}
        if(!file.exists()){
            password=hex(random(24));synchronized(lib){lib.db.set("keyPassword",password);}
            File temp=new File(lib.scratch,uid()+".p12");
            ProcessBuilder pb=new ProcessBuilder(new File(System.getProperty("java.home"),"bin/keytool.exe").getPath(),
                "-genkeypair","-storetype","PKCS12","-alias","shelf","-dname","CN=Shelf LAN","-validity","7300",
                "-keyalg","EC","-groupname","secp256r1","-keystore",temp.getPath(),
                "-storepass:env","SHELF_CERT_PASSWORD","-keypass:env","SHELF_CERT_PASSWORD","-noprompt");
            pb.environment().put("SHELF_CERT_PASSWORD",password);
            Process process=pb.redirectErrorStream(true).start();
            try(InputStream in=process.getInputStream()){read(in,65536);}
            if(process.waitFor()!=0)throw new IOException("无法创建设备证书，请检查安装目录");
            move(temp,file);
        }
        KeyStore ks=KeyStore.getInstance("PKCS12");
        try(InputStream data=new FileInputStream(file)){ks.load(data,password.toCharArray());}
        KeyManagerFactory km=KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        km.init(ks,password.toCharArray());SSLContext ctx=SSLContext.getInstance("TLS");
        ctx.init(km.getKeyManagers(),null,RANDOM);return tls=ctx;
    }
}
