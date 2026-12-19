package cn.shelf;

import java.io.*;
import java.math.BigInteger;
import java.security.*;
import javax.crypto.*;
import javax.crypto.spec.*;
import javax.net.ssl.*;
import java.security.cert.*;
import java.security.cert.Certificate;
import org.bouncycastle.crypto.agreement.jpake.*;
import static cn.shelf.U.*;

/** J-PAKE proofs bind the first-use TLS certificate to the one-time pairing code.
 * Subsequent sessions pin the certificate and authenticate both roles with fresh challenges.
 */
final class PeerAuth {
    static String pin(Certificate cert)throws Exception{return hex(digest().digest(cert.getEncoded()));}
    static SSLContext client(String expected)throws Exception{
        SSLContext ctx=SSLContext.getInstance("TLS");
        TrustManager tm=new X509TrustManager(){
            public X509Certificate[] getAcceptedIssuers(){return new X509Certificate[0];}
            public void checkClientTrusted(X509Certificate[] c,String a)throws CertificateException{throw new CertificateException();}
            public void checkServerTrusted(X509Certificate[] chain,String a)throws CertificateException{
                if(chain==null||chain.length!=1)throw new CertificateException("设备证书异常");
                String actual=hex(digest().digest(chain[0].getEncoded()));
                // Before pairing, the only traffic allowed is a code proof bound to actual.
                if(!expected.isEmpty()&&!expected.equals(actual))throw new CertificateException("设备指纹不一致，请核对电脑或重新配对");
            }
        };
        ctx.init(null,new TrustManager[]{tm},RANDOM);return ctx;
    }
    static void number(DataOutputStream out,BigInteger n)throws IOException{
        byte[] b=n.toByteArray();out.writeShort(b.length);out.write(b);
    }
    static BigInteger number(DataInputStream in)throws IOException{
        int n=in.readUnsignedShort();check(n>0&&n<=400,"无效的配对参数");
        byte[] b=new byte[n];in.readFully(b);return new BigInteger(b);
    }
    static BigInteger[] proof(DataInputStream in)throws IOException{return new BigInteger[]{number(in),number(in)};}
    static String pair(DataInputStream in,DataOutputStream out,boolean desktop,String code,String pin)throws Exception{
        String me=(desktop?"desktop:":"android:")+pin, peer=(desktop?"android:":"desktop:")+pin;
        JPAKEParticipant p=new JPAKEParticipant(me,code.toCharArray());
        JPAKERound1Payload r1=p.createRound1PayloadToSend();
        number(out,r1.getGx1());number(out,r1.getGx2());
        for(BigInteger n:r1.getKnowledgeProofForX1())number(out,n);
        for(BigInteger n:r1.getKnowledgeProofForX2())number(out,n);
        out.flush();
        p.validateRound1PayloadReceived(new JPAKERound1Payload(peer,number(in),number(in),proof(in),proof(in)));
        JPAKERound2Payload r2=p.createRound2PayloadToSend();
        number(out,r2.getA());for(BigInteger n:r2.getKnowledgeProofForX2s())number(out,n);out.flush();
        p.validateRound2PayloadReceived(new JPAKERound2Payload(peer,number(in),proof(in)));
        BigInteger key=p.calculateKeyingMaterial();
        JPAKERound3Payload r3=p.createRound3PayloadToSend(key);
        number(out,r3.getMacTag());out.flush();
        p.validateRound3PayloadReceived(new JPAKERound3Payload(peer,number(in)),key);
        return hex(mac(key.toByteArray(),"Shelf-LAN/1/pair/"+pin));
    }
    static byte[] mac(byte[] key,String text)throws Exception{
        Mac m=Mac.getInstance("HmacSHA256");m.init(new SecretKeySpec(key,"HmacSHA256"));return m.doFinal(bytes(text));
    }
    static void authenticate(DataInputStream in,DataOutputStream out,boolean desktop,String secret,String pin)throws Exception{
        check(secret.matches(HASH),"需要先配对");
        byte[] a=random(32),b=new byte[32];out.write(a);out.flush();in.readFully(b);
        String shared=":"+pin+":"+hex(desktop?a:b)+":"+hex(desktop?b:a);
        out.write(mac(bytes(secret),(desktop?"desktop":"android")+shared));out.flush();
        byte[] claimed=new byte[32];in.readFully(claimed);
        check(MessageDigest.isEqual(claimed,mac(bytes(secret),(desktop?"android":"desktop")+shared)),"配对已失效，请取消后重新连接");
    }
}
