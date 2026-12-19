package cn.shelf;

import java.io.*;
import java.sql.*;
import java.util.*;

final class WinDb implements Db {
    final Connection conn;
    WinDb(File dir)throws Exception{
        U.mkdir(dir);
        Class.forName("org.sqlite.JDBC");
        conn=DriverManager.getConnection("jdbc:sqlite:"+new File(dir,"shelf.db").getPath());
        try(Statement s=conn.createStatement()){
            s.execute("PRAGMA journal_mode=WAL");s.execute("PRAGMA synchronous=FULL");
            s.execute("PRAGMA busy_timeout=5000");
        }
    }
    public void run(String sql,Object... args){
        try(PreparedStatement s=conn.prepareStatement(sql)){
            for(int i=0;i<args.length;i++)s.setObject(i+1,args[i]);
            s.executeUpdate();
        }catch(SQLException e){throw new IllegalStateException(e);}
    }
    public List<String[]> rows(String sql,String... args){
        List<String[]> list=new ArrayList<>();
        try(PreparedStatement s=conn.prepareStatement(sql)){
            for(int i=0;i<args.length;i++)s.setString(i+1,args[i]);
            try(ResultSet rs=s.executeQuery()){
                int size=rs.getMetaData().getColumnCount();
                while(rs.next()){
                    String[] row=new String[size];for(int j=0;j<size;j++)row[j]=rs.getString(j+1);
                    list.add(row);
                }
            }
            return list;
        }catch(SQLException e){throw new IllegalStateException(e);}
    }
    public void begin(){run("BEGIN IMMEDIATE");}
    public void end(boolean ok){run(ok?"COMMIT":"ROLLBACK");}
    public void close()throws Exception{conn.close();}
}
