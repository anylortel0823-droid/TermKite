"""Check the x64 client, release APK, bundled assets and optional installed application."""
import hashlib
import struct
import sys
import zipfile
from pathlib import Path
sys.path.insert(0,str(Path("build").resolve()))
from build import WIN, BT, APK, OUT, WIN_VER, ROOT, run, j


def check(ok, label):
    if not ok:
        raise ValueError(label)


def digest(f):
    with f.open("rb") as stream:
        return hashlib.file_digest(stream,"sha256").hexdigest()


def x64(file):
    data=file.read_bytes()
    pos=struct.unpack_from('<I', data, 60)[0]
    check(data[pos:pos+4]==b'PE\0\0' and struct.unpack_from('<H',data,pos+4)[0]==0x8664, file)
    print("PE x64",file.name)


def inspect():
    x64(WIN/"TermKite.exe")
    x64(WIN/"runtime/bin/java.exe")
    x64(WIN/"WebView2Loader.dll")
    run(BT/"zipalign.exe","-c","-P","16","4", APK)
    j("java","-jar",BT/"lib/apksigner.jar","verify","--verbose","--print-certs",APK)
    with zipfile.ZipFile(APK) as z:
        check(z.testzip() is None, "APK entries")
        check(len(z.namelist())==len(set(z.namelist())), "duplicate entry")
        for origin,name in (("ui/dist","web"),("notices","credits"),("assets/models","models")):
            files=sorted(x for x in Path(origin).rglob("*") if x.is_file())
            check(files,origin)
            for f in files:
                path=name+"/"+f.relative_to(origin).as_posix()
                check(z.read("assets/"+path)==f.read_bytes()==(WIN/path).read_bytes(),path)
            print(f"Identical on Android and Windows: {len(files)} {name}")
        for abi in ("arm64-v8a","armeabi-v7a","x86_64"):
            for so in ("libonnxruntime.so","libonnxruntime4j_jni.so"):
                data=z.read("lib/"+abi+"/"+so)
                if abi=="armeabi-v7a":
                    continue
                offset=struct.unpack_from("<Q",data,32)[0]
                step,n=struct.unpack_from("<HH",data,54)
                loads=[struct.unpack_from("<Q",data,i+48)[0] for i in range(offset,offset+n*step,step)
                       if struct.unpack_from("<I",data,i)[0]==1]
                check(loads and min(loads)>=16384,(abi,so,loads))
            print("included ABI",abi)
    if len(sys.argv)>1:
        installed=Path(sys.argv[1])
        paths=[f for f in WIN.rglob("*") if f.is_file()]
        for f in paths:
            check(digest(f)==digest(installed/f.relative_to(WIN)),f)
        print(len(paths),"installed files verified against the build")
    for f in [APK,OUT/f'TermKite-{WIN_VER}-Windows-x64-Setup.exe']:
        print(f.name,f.stat().st_size,digest(f))

if __name__=="__main__":
    inspect()
