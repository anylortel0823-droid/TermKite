"""Reproducible release builder for Windows 10/11 x64 + Android. Python 3.11+, JDK 17."""
import hashlib, json, os, secrets, shutil, subprocess, sys, zipfile, tarfile
from pathlib import Path
import deps
ROOT=Path(__file__).resolve().parents[1]
os.chdir(ROOT)
WORK=ROOT/'work'
LIB=WORK/'deps'
OUT=ROOT/'release'
VER='1.1.0-beta.2'
WIN_VER=VER+'.fix.1'
JDK=Path(os.environ.get('JAVA_HOME',WORK/'jdk'))
SDK=Path(os.environ.get('ANDROID_HOME',WORK/'sdk'))
BT=SDK/'build-tools/35.0.0'
PLATFORM=SDK/'platforms/android-35/android.jar'
os.environ['PATH']=str(JDK/'bin')+os.pathsep+os.environ.get('PATH','')
TOOLS=WORK/'tools'
APK=OUT/f'TermKite-{VER}-Android.apk'
WIN=WORK/'desktop'
DEX=WORK/'android'
def run(*args,**k):
    return subprocess.run([str(a) for a in args],check=True,**k)
def j(tool,*args,**opts):
    return run(JDK/'bin'/f'{tool}.exe',*args,**opts)
def cp(paths):return os.pathsep.join(map(str,paths))
def fresh(dest):
    resolved=dest.resolve()
    if not resolved.is_relative_to(WORK.resolve()) or resolved==WORK.resolve():
        raise ValueError(f"Build directory outside of work: {resolved}")
    if dest.exists():shutil.rmtree(dest)
    dest.mkdir(parents=True)
def compile_java(platform,classpath,out,extra=()):
    fresh(out)
    src=[]
    for folder in ('core',platform,*extra):src+=sorted(Path(folder,'src').rglob('*.java'))
    j('javac','-encoding','UTF-8','--release','8','-classpath',cp(classpath),'-d',out,*src)
    jar=out.with_suffix('.jar')
    j('jar','cf',jar,'-C',out,'.')
    return jar
def base_jars():
    return [LIB/'gson.jar',LIB/'bcprov.jar']
def desktop_jars():return [*base_jars(),*sorted(LIB.glob('win-*.jar'))]
def ui():
    if not (ROOT/'ui/node_modules').exists():run("npm.cmd","ci","--ignore-scripts","--no-audit",cwd="ui")
    run("npm.cmd","run","build",cwd="ui")
def prepare_android():
    DEX.mkdir(parents=True,exist_ok=True)
    jars=base_jars()
    for name in ('pdf','ort'):
        out=DEX/f'{name}.jar'
        with zipfile.ZipFile(LIB/f'android-{name}.aar') as aar:out.write_bytes(aar.read('classes.jar'))
        jars.append(out)
    libdex=DEX/'libdex'
    mark=DEX/'libdex.sha256'
    signature=hashlib.sha256(''.join(deps.digest(x) for x in jars).encode()).hexdigest()
    if not mark.exists() or mark.read_text()!=signature or not (libdex/'classes.dex').exists():
        fresh(libdex)
        j('java','-Xmx2304m','-cp',BT/'lib/d8.jar','com.android.tools.r8.D8','--release','--min-api','28','--lib',PLATFORM,'--output',libdex,*jars)
        mark.write_text(signature)
    return jars
def signing():
    override=os.environ.get("TERMKITE_SIGNING_DIR")
    private=Path(override).resolve() if override else ROOT/'private'
    # An explicit key directory is for signed updates. Never generate a replacement in it.
    if override and not all((private/key).is_file() for key in ('shelf.p12','keystore-password.txt')):
        sys.exit("Missing TermKite signing material in the specified directory.")
    private.mkdir(exist_ok=True)
    ks=private/'shelf.p12'
    password=private/'keystore-password.txt'
    if not ks.exists():
        if password.exists():sys.exit("Signing key missing. Restore the matching private/shelf.p12 first.")
        password.write_text(secrets.token_urlsafe(32),encoding='ascii')
        j('keytool','-genkeypair','-storetype','PKCS12','-alias','shelf','-keyalg','RSA','-keysize','3072',
          '-keystore',ks,'-storepass:file',password,'-keypass:file',password,'-validity','10950','-dname','CN=TermKite local builds, O=TermKite','-noprompt')
    return ks,password
def android():
    jars=prepare_android()
    app=compile_java('android',[PLATFORM,*jars],DEX/'classes')
    appdex=DEX/'appdex';fresh(appdex)
    j('java','-Xmx1500m','-cp',BT/'lib/d8.jar','com.android.tools.r8.D8','--release','--min-api','28','--lib',PLATFORM,*[a for path in jars for a in ('--classpath',path)],'--output',appdex,app)
    unsigned=DEX/'unsigned.apk'
    run(BT/'aapt2.exe','compile','--dir','android/res','-o',DEX/'res.zip')
    run(BT/'aapt2.exe','link','-I',PLATFORM,'--manifest','android/AndroidManifest.xml','--min-sdk-version','28',
        '--target-sdk-version','35','-o',unsigned,DEX/'res.zip')
    with zipfile.ZipFile(unsigned,'a',compression=zipfile.ZIP_DEFLATED,compresslevel=6) as z:
        for i,dex in enumerate([*sorted(appdex.glob('*.dex')),*sorted((DEX/'libdex').glob('*.dex'))]):
            z.write(dex,'classes'+(str(i+1) if i else '')+'.dex')
        for src,dest in (('ui/dist','assets/web'),('assets/models','assets/models'),('notices','assets/credits')):
            for f in sorted(Path(src).rglob('*')):
                if f.is_file():z.write(f,dest+'/'+f.relative_to(src).as_posix())
        with zipfile.ZipFile(LIB/'android-pdf.aar') as pdf:
            for name in pdf.namelist():
                if name.startswith('assets/') and not name.endswith('/'):z.writestr(name,pdf.read(name))
        with zipfile.ZipFile(LIB/'android-ort.aar') as ort:
            for name in ort.namelist():
                if name.startswith(('jni/arm64-v8a/','jni/x86_64/','jni/armeabi-v7a/')) and name.endswith('.so'):
                    z.writestr('lib/'+name[4:],ort.read(name))
    aligned=DEX/'aligned.apk'
    run(BT/'zipalign.exe','-P','16','-f','4',unsigned,aligned)
    ks,pw=signing()
    def signer(*args):j('java','-jar',BT/'lib/apksigner.jar',*args)
    signer('sign','--ks',ks,'--ks-pass','file:'+str(pw),'--v4-signing-enabled','false','--out',APK,aligned)
    signer('verify','--verbose','--print-certs',APK)
    print(APK,APK.stat().st_size)
def win_runtime():
    runtime=WORK/'runtime'
    if not (runtime/'bin/keytool.exe').exists():
        if runtime.exists():fresh(runtime);runtime.rmdir()
        j('jlink','--add-modules','java.base,java.sql,java.logging,java.naming,java.xml,java.desktop,jdk.crypto.ec,jdk.charsets,jdk.unsupported,jdk.localedata,java.management,java.security.jgss',
          '--include-locales=en,zh,zh-Hans,zh-CN','--strip-debug','--no-man-pages','--no-header-files','--compress=2','--output',runtime)
    return runtime
def release_win():
    fresh(WIN)
    jar=compile_java('windows',desktop_jars(),WORK/'win-classes')
    fresh(WIN/'lib')
    shutil.copy2(jar,WIN/'lib'/'shelf.jar')
    for f in desktop_jars():
        if f.name=='win-ort.jar':
            with zipfile.ZipFile(f) as src,zipfile.ZipFile(WIN/'lib'/f.name,'w',zipfile.ZIP_DEFLATED) as dst:
                for n in src.namelist():
                    if not n.endswith('/') and ('/native/' not in n or '/win-x64/' in n and n.endswith('.dll')):dst.writestr(n,src.read(n))
        else:shutil.copy2(f,WIN/'lib')
    for src,dest in ((Path('ui/dist'),'web'),(Path('assets/models'),'models'),(Path('notices'),'credits')):
        fresh(WIN/dest)
        if src.exists():shutil.copytree(src,WIN/dest,dirs_exist_ok=True)
    if not (WIN/'runtime/bin/keytool.exe').exists():shutil.copytree(win_runtime(),WIN/'runtime',dirs_exist_ok=True)
    with zipfile.ZipFile(LIB/'webview2.zip') as z:
        for dll in ['lib/net462/Microsoft.Web.WebView2.Core.dll','lib/net462/Microsoft.Web.WebView2.WinForms.dll','build/native/x64/WebView2Loader.dll']:
            (WIN/Path(dll).name).write_bytes(z.read(dll))
    csc=Path(os.environ.get('WINDIR','C:/Windows'))/'Microsoft.NET/Framework64/v4.0.30319/csc.exe'
    run(csc,'/nologo','/target:winexe','/platform:x64','/optimize+','/codepage:65001','/utf8output','/win32icon:'+str(ROOT/'windows/shelf.ico'),'/win32manifest:'+str(ROOT/'windows/shelf.manifest'),'/out:'+str(WIN/'TermKite.exe'),
        '/r:System.dll','/r:System.Core.dll','/r:System.Drawing.dll','/r:System.Windows.Forms.dll','/r:System.Web.Extensions.dll','/r:'+str(WIN/'Microsoft.Web.WebView2.Core.dll'),'/r:'+str(WIN/'Microsoft.Web.WebView2.WinForms.dll'),ROOT/'windows/Host.cs')
    print(WIN/'TermKite.exe')
def installer():
    from installer import prepare
    prepare(WORK)
    binary=TOOLS/'7zip/package/win/x64/7za.exe'
    if not binary.exists():
        (TOOLS/'7zip').mkdir(parents=True,exist_ok=True)
        with tarfile.open(LIB/'7zip.tgz') as tar:
            binary.parent.mkdir(exist_ok=True,parents=True)
            binary.write_bytes(tar.extractfile('package/win/x64/7za.exe').read())
    nsis=TOOLS/'nsis'
    if not (nsis/'Bin/makensis.exe').exists():run(binary,'x','-y','-o'+str(nsis),LIB/'nsis.7z',stdout=subprocess.DEVNULL)
    run(nsis/'Bin/makensis.exe','/V2','/INPUTCHARSET','UTF8','/DVERSION='+WIN_VER,ROOT/'windows/installer.nsi',env={**os.environ,'NSISDIR':str(nsis)})
if __name__=='__main__':
    OUT.mkdir(exist_ok=True)
    steps=sys.argv[1:] or ['deps','ui','windows','android','installer']
    for step in steps:
        print('>>',step,flush=True)
        {'deps':deps.main,'ui':ui,'android-base':prepare_android,'android':android,'windows':release_win,'runtime':win_runtime,'installer':installer}[step]()
