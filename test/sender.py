import sys,zipfile,secrets
from pathlib import Path
sys.path.insert(0,str(Path('build').resolve()))
from build import *
d=WORK/'sender'
fresh(d)
app=Path('test/sender')
j('javac','-encoding','UTF-8','--release','8','-classpath',PLATFORM,'-d',d,*app.glob('*.java'))
j('java','-cp',BT/'lib/d8.jar','com.android.tools.r8.D8','--min-api','28','--lib',PLATFORM,'--output',d,*d.rglob('*.class'))
run(BT/'aapt2.exe','link','-I',PLATFORM,'--manifest',app/'AndroidManifest.xml','--min-sdk-version','28','--target-sdk-version','35','-o',d/'source.apk')
with zipfile.ZipFile(d/'source.apk','a') as out:
    out.write(d/'classes.dex','classes.dex')
    for item in Path('test/fixtures/手机').iterdir():out.write(item,'assets/'+item.name)
run(BT/'zipalign.exe','-f','4',d/'source.apk',d/'aligned.apk')
ks=d/'test.p12'
pw=d/'sender-pass.txt'
pw.write_text(secrets.token_urlsafe(32), encoding='ascii')
j('keytool','-genkeypair','-storetype','PKCS12','-alias','test-only','-keyalg','RSA','-keysize','2048','-keystore',ks,'-storepass:file',pw,'-validity','10','-dname','CN=Synthetic Sender','-noprompt')
j('java','-jar',BT/'lib/apksigner.jar','sign','--ks',ks,'--ks-pass','file:'+str(pw),'--out',d/'send.apk',d/'aligned.apk')
