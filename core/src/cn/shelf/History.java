package cn.shelf;

import com.google.gson.*;
import java.util.*;
import java.security.*;
import static cn.shelf.U.*;

/**
 * Immutable observed-overwrite registers. An edit supersedes exactly the field
 * heads the writer saw. A field can have several live heads after a partition.
 * Neither timestamp nor arrival order is evidence of causality.
 */
final class History {
    static final class Change {
        String val;
        String[] seen;
        Change(String v,String[] s){val=v;seen=s;}
    }
    static final class Op {
        String id, target, author;
        long time;
        Map<String,Change> fields=new LinkedHashMap<>();
        void validate(){
            check(id!=null&&id.matches(UID)&&target!=null&&target.matches(ID)&&author!=null&&author.matches(UID),"无效的变更标识");
            check(time>0&&time<32503680000000L&&fields!=null&&!fields.isEmpty()&&fields.size()<=1024,"变更格式无效");
            for(Map.Entry<String,Change> e:fields.entrySet()){
                String k=e.getKey();Change c=e.getValue();
                check(k.matches("name|note|format|size|favorite|sorted|trash|current|due|handed|kind|alias|color|link|[bpv][a-f0-9]{32}|src:[a-f0-9]{64}|tag:.{1,64}"),"存在不支持的字段");
                check(c!=null&&c.val!=null&&c.val.length()<=(k.equals("note")?32768:2048)&&c.seen!=null&&c.seen.length<=1024,"字段过长或缺失");
                Coursework.validate(target,k,c.val);
                if(k.equals("current"))check(c.val.isEmpty()||c.val.matches(HASH),"版本引用无效");
                if(k.equals("link"))check(c.val.isEmpty()||U.link(c.val),"无效的网页地址");
                if(k.equals("size"))check(c.val.matches("[0-9]{1,12}")&&Long.parseLong(c.val)<=MAX_FILE,"资料大小无效");
                for(String a:c.seen)check(a.matches(UID)&&!id.equals(a),"变更父项无效");
            }
            check(bytes(JSON.toJson(this)).length<524288,"单条变更过大");
        }
    }
    static final class Cell {
        final Map<String,Op> live=new TreeMap<>();
        final Set<String> removed=new HashSet<>();
        void apply(Op op,Change c){
            for(String old:c.seen){removed.add(old);live.remove(old);}
            if(!removed.contains(op.id))live.put(op.id,op);
        }
        String[] heads(){return live.keySet().toArray(new String[0]);}
        Set<String> choices(String key){
            Set<String> values=new LinkedHashSet<>();
            for(Op o:live.values())values.add(o.fields.get(key).val);
            return values;
        }
    }
    final String id;
    final Map<String,Cell> cells=new TreeMap<>();
    final Set<String> events=new TreeSet<>();
    long first=Long.MAX_VALUE,last;
    int share;
    boolean hidden;
    String hash;
    History(String id){this.id=id;}
    boolean file(){return id.length()==64;}
    void add(Op op){
        if(!events.add(op.id))return;
        hash=null;first=Math.min(first,op.time);last=Math.max(last,op.time);
        for(Map.Entry<String,Change> e:op.fields.entrySet())
            cells.computeIfAbsent(e.getKey(), k->new Cell()).apply(op,e.getValue());
    }
    String revision(){
        if(hash==null){
            MessageDigest md=digest();for(String s:events)md.update(bytes(s));
            hash=hex(md.digest());
        }
        return hash;
    }
    String get(String key){
        Cell c=cells.get(key);
        if(c==null||c.live.isEmpty())return "";
        if(c.live.size()==1)return c.live.values().iterator().next().fields.get(key).val;
        // Add wins membership, keep a conflicting deletion visible.
        Set<String> vs=c.choices(key);
        if(key.equals("trash")&&vs.contains("0"))return "0";
        if((key.startsWith("tag:")||key.matches(GROUP))&&vs.contains("1"))return "1";
        return vs.iterator().next();
    }
    boolean on(String key){return "1".equals(get(key));}
    long size(){return get("size").isEmpty()?0:Long.parseLong(get("size"));}
    List<String> keys(String prefix,boolean includeKey){
        List<String> values=new ArrayList<>();
        for(String key:cells.keySet())if(key.startsWith(prefix)){
            String v=get(key);
            if(prefix.equals("src:")&&!v.isEmpty())values.add(v);
            else if("1".equals(v))values.add(includeKey?key:key.substring(prefix.length()));
        }
        return values;
    }
    List<String> groups(){
        List<String> ids=new ArrayList<>();
        for(String k:cells.keySet())if(k.length()==33&&k.matches(GROUP)&&on(k))ids.add(k);
        return ids;
    }
    JsonObject conflicts(){
        JsonObject conflicts=new JsonObject();
        for(Map.Entry<String,Cell> e:cells.entrySet()){
            if(e.getValue().live.size()<2)continue;
            Set<String> vs=e.getValue().choices(e.getKey());
            if(vs.size()>1)conflicts.add(e.getKey(),JSON.toJsonTree(vs));
        }
        return conflicts;
    }
    Op edit(String device,Map<String,String> patch){
        Op op=new Op();op.target=id;op.id=uid();op.author=device;op.time=now();
        for(Map.Entry<String,String> entry:patch.entrySet()){
            String k=entry.getKey(),v=entry.getValue();
            Cell cell=cells.get(k);
            if(v==null||cell==null&&v.isEmpty())continue;
            if(cell!=null&&v.equals(get(k))&&cell.choices(k).size()==1)continue;
            op.fields.put(k,new Change(v,cell==null?new String[0]:cell.heads()));
        }
        if(op.fields.isEmpty())return null;
        op.validate();return op;
    }
}
