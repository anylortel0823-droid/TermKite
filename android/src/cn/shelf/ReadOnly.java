package cn.shelf;

import android.content.*;
import android.net.Uri;
import android.database.*;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.webkit.MimeTypeMap;
import java.io.*;
import java.util.List;

/** Grants read access only to per-request outgoing copies. Managed objects are unreachable. */
public final class ReadOnly extends ContentProvider {
    static final String AUTH="cn.shelf.bookcase.out";
    public boolean onCreate(){return true;}
    static Uri uri(File f){return new Uri.Builder().scheme("content").authority(AUTH).appendPath(f.getParentFile().getName()).appendPath(f.getName()).build();}
    static String mime(String name){
        if(U.ext(name).equals("ics"))return "text/calendar";
        String type=MimeTypeMap.getSingleton().getMimeTypeFromExtension(U.ext(name));return type==null?"application/octet-stream":type;
    }
    File file(Uri uri){
        try{
            List<String> parts=uri.getPathSegments();
            if(parts.size()!=2||!parts.get(0).matches(U.UID))throw new SecurityException();
            File root=new File(getContext().getFilesDir(),"library/outgoing/"+parts.get(0)).getCanonicalFile();
            File file=new File(root,parts.get(1)).getCanonicalFile();
            if(!root.equals(file.getParentFile())||!file.isFile())throw new SecurityException();
            return file;
        }catch(IOException e){throw new SecurityException(e);}
    }
    public String getType(Uri uri){return mime(file(uri).getName());}
    public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
        if(!"r".equals(mode))throw new SecurityException();
        return ParcelFileDescriptor.open(file(uri),ParcelFileDescriptor.MODE_READ_ONLY);
    }
    public Cursor query(Uri uri,String[] cols,String s,String[] args,String sort){
        File f=file(uri);
        if(cols==null)cols=new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE};
        MatrixCursor c=new MatrixCursor(cols,1);
        MatrixCursor.RowBuilder row=c.newRow();
        for(String k:cols)if(k.equals(OpenableColumns.DISPLAY_NAME))row.add(f.getName());else if(k.equals(OpenableColumns.SIZE))row.add(f.length());else row.add(null);
        return c;
    }
    public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
    public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
    public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
}
