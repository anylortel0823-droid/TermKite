package cn.shelf;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.*;
import java.util.*;

final class AndroidDb implements Db {
    final SQLiteDatabase db;
    AndroidDb(File home)throws Exception{
        U.mkdir(home);
        db=SQLiteDatabase.openOrCreateDatabase(new File(home,"shelf.db"),null);
        db.enableWriteAheadLogging();
    }
    public List<String[]> rows(String sql,String... args){
        List<String[]> list=new ArrayList<>();
        try(Cursor cursor=db.rawQuery(sql,args)){
            while(cursor.moveToNext()){
                String[] row=new String[cursor.getColumnCount()];
                for(int i=0;i<row.length;i++)row[i]=cursor.getString(i);
                list.add(row);
            }
        }
        return list;
    }
    public void run(String sql,Object... args){db.execSQL(sql,args);}
    public void begin(){db.beginTransaction();}
    public void end(boolean ok){try{if(ok)db.setTransactionSuccessful();}finally{db.endTransaction();}}
    public void close(){db.close();}
}
