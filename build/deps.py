"""Fetch only pinned artifacts. No installed Gradle or system-wide Android tooling required."""
from pathlib import Path
import concurrent.futures, subprocess, hashlib, json, sys
ROOT=Path(__file__).resolve().parents[1]
DEST=ROOT/'work'/'deps'
LOCK=ROOT/'build'/'dependencies.lock.json'
ARTIFACTS = {
    'gson.jar': 'com.google.code.gson:gson:2.12.1',
    'bcprov.jar': 'org.bouncycastle:bcprov-jdk15to18:1.83',
    'android-pdf.aar': 'com.tom-roush:pdfbox-android:2.0.27.0',
    'android-ort.aar':'com.microsoft.onnxruntime:onnxruntime-android:1.22.0',
    'win-ort.jar': 'com.microsoft.onnxruntime:onnxruntime:1.22.0',
    'win-sqlite.jar':'org.xerial:sqlite-jdbc:3.49.1.0',
    **{f'win-{a}.jar':f'com.twelvemonkeys.imageio:{a}:3.12.0' for a in ['imageio-webp','imageio-core','imageio-metadata']},
    **{f'win-{a}.jar':f'com.twelvemonkeys.common:{a}:3.12.0' for a in ['common-io','common-lang','common-image']},
    'win-pdf.jar':'org.apache.pdfbox:pdfbox:3.0.5',
    'win-pdfio.jar':'org.apache.pdfbox:pdfbox-io:3.0.5',
    'win-fontbox.jar':'org.apache.pdfbox:fontbox:3.0.5',
    'win-logging.jar':'commons-logging:commons-logging:1.3.5',
    'win-slf4j.jar':'org.slf4j:slf4j-api:2.0.17',
    'win-slf4j-nop.jar':'org.slf4j:slf4j-nop:2.0.17',
    'webview2.zip':'https://api.nuget.org/v3-flatcontainer/microsoft.web.webview2/1.0.3405.78/microsoft.web.webview2.1.0.3405.78.nupkg',
    'nsis.7z':'https://github.com/electron-userland/electron-builder-binaries/releases/download/nsis-3.0.4.1/nsis-3.0.4.1.7z',
    '7zip.tgz':'https://registry.npmjs.org/7zip-bin/-/7zip-bin-5.2.0.tgz',
}
def digest(f):
    with f.open('rb') as stream: return hashlib.file_digest(stream,'sha256').hexdigest()
def resolve(k,coord):
    if coord.startswith("https:"): return coord
    group,artifact,version=coord.split(':')
    return 'https://repo.maven.apache.org/maven2/{}/{}/{}/{}-{}.{}'.format(group.replace('.','/'),artifact,version,artifact,version,k.split('.')[-1])
def fetch(k):
    url=resolve(k,ARTIFACTS[k])
    f=DEST/k
    if not f.exists():
        part=f.with_suffix(f.suffix+'.part')
        subprocess.run(["curl.exe","-fLsS","--retry","3","--max-time","420",url,"-o",str(part)],check=True)
        part.replace(f)
    sha=digest(f)
    print(k, f.stat().st_size,sha,flush=True)
    return k,{'url':url,'sha256':sha}
def main():
    DEST.mkdir(exist_ok=True,parents=True)
    with concurrent.futures.ThreadPoolExecutor(5) as pool:
        result=dict(pool.map(fetch,ARTIFACTS.keys()))
    if '--init-lock' in sys.argv:
        LOCK.write_text(json.dumps(result,indent=2,sort_keys=True)+'\n',encoding='utf8')
    elif result!=json.loads(LOCK.read_text()):
        sys.exit("Dependency verification failed. Inspect work/deps.")
if __name__=='__main__':main()
