package cn.shelf;

import com.google.gson.*;
import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.*;

public final class U {
    static final Gson JSON = new GsonBuilder().disableHtmlEscaping().create();
    static final SecureRandom RANDOM = new SecureRandom();
    static final long MAX_FILE = 16L << 30;
    static final char[] HEX = "0123456789abcdef".toCharArray();
    static final String HASH = "[a-f0-9]{64}";
    static final String GROUP = "[bpv][a-f0-9]{32}";
    static final String UID = "[a-f0-9]{32}";
    static final String ID = "("+HASH+"|"+GROUP+")";
    static final String TEMP_PREFIX = "stage-";
    static long now(){return System.currentTimeMillis();}
    static byte[] bytes(String s){return s.getBytes(StandardCharsets.UTF_8);}
    static String utf(byte[] b){return new String(b, StandardCharsets.UTF_8);}
    static String hex(byte[] b){
        char[] c=new char[b.length*2];int j=0;
        for(byte v:b){ c[j++]=HEX[(v&255)>>4];c[j++]=HEX[v&15]; }
        return new String(c);
    }
    static byte[] random(int n){byte[] v=new byte[n];RANDOM.nextBytes(v);return v;}
    static String uid(){return hex(random(16));}
    static MessageDigest digest(){
        try{return MessageDigest.getInstance("SHA-256");}catch(Exception e){throw new IllegalStateException(e);}
    }
    static String sha(String s){return hex(digest().digest(bytes(s)));}
    static String hash(File f)throws IOException{
        MessageDigest md=digest();
        try(InputStream in=new BufferedInputStream(new FileInputStream(f))){
            copy(in,null,MAX_FILE,md);
        }
        return hex(md.digest());
    }
    static long copy(InputStream in, OutputStream out,long limit, MessageDigest md)throws IOException{
        byte[] b=new byte[131072];int n;long total=0;
        while((n=in.read(b))!=-1){
            if(n==0)continue;
            total+=n;
            if(total>limit)throw new IOException("数据超过允许的大小，操作已停止");
            if(md!=null)md.update(b,0,n);
            if(out!=null)out.write(b,0,n);
        }
        return total;
    }
    static String stage(InputStream in, File f, long limit)throws IOException{
        MessageDigest md=digest();
        try(FileOutputStream out=new FileOutputStream(f)){
            copy(in,out,limit,md);out.getFD().sync();
        }
        return hex(md.digest());
    }
    static byte[] read(InputStream in, long max)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        copy(in,out,max,null);return out.toByteArray();
    }
    static void mkdir(File d)throws IOException{
        if(!d.isDirectory()&&!d.mkdirs())throw new IOException("无法创建资料目录，请确认可用空间与权限");
    }
    static void move(File from,File to)throws IOException{
        mkdir(to.getParentFile());
        try{Files.move(from.toPath(),to.toPath(), StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
        catch(AtomicMoveNotSupportedException e){Files.move(from.toPath(),to.toPath(),StandardCopyOption.REPLACE_EXISTING);}
    }
    static void check(boolean ok,String m){ if(!ok)throw new IllegalArgumentException(m); }
    static String cut(String s,int n){
        if(s==null)return "";
        if(s.length()<=n)return s;
        if(n>0&&Character.isHighSurrogate(s.charAt(n-1)))n--;
        return s.substring(0,n);
    }
    static String tail(String s,int n){
        int start=Math.max(0,s.length()-n);
        if(start<s.length()&&Character.isLowSurrogate(s.charAt(start)))start++;
        return s.substring(start);
    }
    static String clean(String s,int n){return cut(s.replaceAll("[\\p{Cc}\\u202A-\\u202E\\u2066-\\u2069]"," ").trim(),n);}
    static String safeName(String raw){
        String s=clean(raw,1024).replaceAll("[\\\\/:*?\"<>|]","_").replaceAll("[. ]+$","").trim();
        if(s.isEmpty())s="未命名资料";
        if(s.matches("(?i)^(con|prn|aux|nul|com[0-9¹²³]|lpt[0-9¹²³])(\\..*)?$"))s="_"+s;
        if(s.length()>100)s=cut(s,76)+"…"+tail(s,22);
        if(bytes(s).length>215){
            String last=tail(s,22);int n=s.length()-last.length()-1;
            while(bytes(cut(s,n)+"…"+last).length>215)n--;
            s=cut(s,n)+"…"+last;
        }
        return s;
    }
    static String ext(String name){
        int dot=name.lastIndexOf('.');
        return dot<0?"":name.substring(dot+1).toLowerCase(Locale.ROOT);
    }
    static String type(String name){
        String e=ext(name);
        if(e.matches("png|jpe?g|webp|bmp|gif|heic|heif|tiff?"))return "image";
        if(e.equals("pdf"))return "pdf";
        if(e.matches("docx?|docm|odt|rtf"))return "word";
        if(e.matches("xlsx?|xlsm|ods|csv|tsv"))return "sheet";
        if(e.matches("pptx?|pptm|odp"))return "slide";
        if(e.matches("txt|md|log|json|xml|html?|tex|srt|yaml|py|java|c|cpp|h|ts|js|css")||StudyFormats.readable(e))return "text";
        return "other";
    }
    // Android document providers sometimes return a display title without an extension.
    static String providerName(String title,String suffix){
        String name=title.trim();
        if(name.isEmpty())name="手机资料-"+now();
        if(suffix==null||!suffix.matches("[a-z0-9]{1,10}")||(type("_."+suffix).equals("other")&&!StudyFormats.attachment(suffix)))return name;
        String existing=ext(name);
        if(!existing.isEmpty()&&existing.matches("[a-z0-9]{1,10}"))return name;
        return name.replaceFirst("[. ]+$","")+"."+suffix;
    }
    static boolean link(String text){
        try{
            URI u=new URI(text);
            return ("https".equalsIgnoreCase(u.getScheme())||"http".equalsIgnoreCase(u.getScheme())) &&
                    u.getHost()!=null && u.getUserInfo()==null;
        }catch(Exception ignored){return false;}
    }
    static final Pattern URL_IN_TEXT=Pattern.compile("(?i)https?://[^\\s\\p{Z}<>\"‘’“”【】，。；、！？《》（）]{1,2040}(?=$|[\\s\\p{Z}<>\"‘’“”【】，。；、！？《》（）])");
    static String firstLink(String text){
        if(text.length()<=2048&&link(text))return text;
        Matcher m=URL_IN_TEXT.matcher(text);
        while(m.find()){
            String candidate=m.group().replaceFirst("[.,;!]+$","");
            if(link(candidate))return candidate;
        }
        return "";
    }
    private static final Pattern WHITESPACE=Pattern.compile("[\\s\\p{Z}\\u200b\\ufeff]+");
    static String fold(String s){
        return WHITESPACE.matcher(Normalizer.normalize(s, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)).replaceAll("");
    }
    static String err(Throwable t){
        String message=t.getMessage();
        if(message==null||message.isEmpty())message=t.getClass().getSimpleName();
        if(message.contains("ENOSPC")||message.toLowerCase(Locale.ROOT).contains("disk full"))return "可用空间不足，请腾出空间后重试";
        return cut(message,280);
    }
    public static JsonObject obj(Object... kv){
        JsonObject o=new JsonObject();
        for(int i=0;i<kv.length;i+=2)o.add((String)kv[i],JSON.toJsonTree(kv[i+1]));
        return o;
    }
    static String str(JsonObject o,String k){return o!=null&&o.has(k)&&!o.get(k).isJsonNull()?o.get(k).getAsString():"";}
    static int num(JsonObject o,String k,int fallback){return o.has(k)?o.get(k).getAsInt():fallback;}
    static boolean yes(JsonObject o,String k){return o!=null&&o.has(k)&&o.get(k).getAsBoolean();}
    static List<String> arr(JsonObject o,String k){
        List<String> list=new ArrayList<>();
        if(o.has(k))for(JsonElement e:o.getAsJsonArray(k))list.add(e.getAsString());
        return list;
    }
    static String data(String mime,byte[] bytes){
        return "data:"+mime+";base64,"+Base64.getEncoder().encodeToString(bytes);
    }
}
