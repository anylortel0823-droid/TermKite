package cn.shelf.synthetic;
import android.content.*;
import android.os.ParcelFileDescriptor;
import android.net.Uri;
import android.database.*;
import java.io.*;
public class Fixtures extends ContentProvider{
    String filename(Uri u){return !"img".equals(u.getLastPathSegment())?"第五次习题.pdf":"IMG_1216.png";}
    public boolean onCreate(){return true;}
    public String getType(Uri u){return filename(u).endsWith("pdf")?"application/pdf":"image/png";}
    public ParcelFileDescriptor openFile(Uri u,String mode)throws FileNotFoundException{
        File f=new File(getContext().getCacheDir(),filename(u));
        try(InputStream in=getContext().getAssets().open(f.getName());OutputStream out=new FileOutputStream(f)){
            byte[] b=new byte[32768];int n;while((n=in.read(b))>0)out.write(b,0,n);
        }catch(IOException x){throw new FileNotFoundException(x.getMessage());}
        return ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY);
    }
    public Cursor query(Uri u,String[] p,String s,String[] a,String sort){
        MatrixCursor c=new MatrixCursor(new String[]{"_display_name","_size"});c.addRow(new Object[]{"bare".equals(u.getLastPathSegment())?"习题补发":filename(u),null});return c;
    }
    public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
    public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
    public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
}
