package cn.shelf;

import java.util.*;
import java.io.*;

interface Db extends AutoCloseable {
    List<String[]> rows(String sql,String... args);
    void run(String sql,Object... args);
    void begin();
    void end(boolean commit);
    default String one(String sql,String... args){
        List<String[]> r=rows(sql,args);return r.size()>0?r.get(0)[0]:null;
    }
    default void init(){
        run("CREATE TABLE IF NOT EXISTS settings(k TEXT PRIMARY KEY,v TEXT NOT NULL)");
        run("CREATE TABLE IF NOT EXISTS ops(seq INTEGER PRIMARY KEY AUTOINCREMENT, id TEXT UNIQUE, target TEXT NOT NULL, body TEXT NOT NULL)");
        run("CREATE INDEX IF NOT EXISTS objects ON ops(target,seq)");
        run("CREATE TABLE IF NOT EXISTS device(id TEXT PRIMARY KEY, share INTEGER DEFAULT 0, hidden INTEGER DEFAULT 0)");
        run("CREATE TABLE IF NOT EXISTS refs(path TEXT PRIMARY KEY,id TEXT,stamp INTEGER,size INTEGER)");
        run("CREATE INDEX IF NOT EXISTS byid ON refs(id)");
        run("CREATE TABLE IF NOT EXISTS opened(token TEXT PRIMARY KEY,id TEXT NOT NULL,name TEXT NOT NULL)");
        run("CREATE TABLE IF NOT EXISTS roots(path TEXT PRIMARY KEY, mode TEXT NOT NULL)");
        run("CREATE TABLE IF NOT EXISTS idx(id TEXT PRIMARY KEY,status TEXT,kind TEXT,info TEXT,rev INTEGER)");
        run("CREATE TABLE IF NOT EXISTS pdf_pages(id TEXT,part INTEGER,page INTEGER,ocr INTEGER,PRIMARY KEY(id,part))");
        run("CREATE TABLE IF NOT EXISTS parts(id TEXT,part INTEGER,body TEXT,norm TEXT,PRIMARY KEY(id,part))");
    }
    default String get(String key,String fallback){
        String value=one("SELECT v FROM settings WHERE k=?",key);
        return value==null?fallback:value;
    }
    default void set(String key,String val){run("INSERT OR REPLACE INTO settings VALUES(?,?)",key,val);}
}
