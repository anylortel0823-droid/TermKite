"""Export just the audited source tree. Deliberately no wildcard over the project root."""
import os
import zipfile
from pathlib import Path

ROOT=Path(__file__).resolve().parents[1]
PATHS=['.gitignore','.gitattributes','.editorconfig','.github','LICENSE','README.md','README.en.md',
       'CHANGELOG.md','PRIVACY.md','SECURITY.md','CONTRIBUTING.md','android','assets/models','build','core','docs','notices',
       'test','ui/index.html','ui/package.json','ui/package-lock.json','ui/tsconfig.json',
       'ui/vite.config.mjs','ui/src','windows','Windows兼容修复.md',
       'portable/.gitattributes','portable/.gitignore','portable/LICENSE','portable/CHANGELOG.md',
       'portable/README.md','portable/TESTING.md','portable/插画与字体.md','portable/build.mjs',
       'portable/package.json','portable/package-lock.json','portable/tsconfig.json',
       'portable/docs','portable/public','portable/src','portable/test']
# Only these two small, reviewed fictional libraries are part of the sources.
SAMPLES={
 'portable/public/campus.shelf.zip':'7bdeb0295a1fd47b96114e43843d93a271aa43c6d7172518cc37a72d54964848',
 'portable/public/sample.shelf.zip':'56b8bc62f2624a577ad97797d052d889b60500bb3cf721c05e82496cf3eab281',
}
BLOCK={'.p12','.jks','.key','.der','.keystore','.env','.pyc','.db','.bak','.sqlite','.sqlite3',
       '.exe','.dll','.zip','.apk','.log','.pem','.class','.jar','.tmp','.dmp','.bin','.pfx','.p8','.idsig','.crt','.ovpn','.ppk','.kdbx','.keychain','.db3','.p7b','.p7c','.csr','.so','.aab','.aar','.logcat','.7z','.rar','.tar','.gz','.sqlite-wal','.sqlite-shm'}
UNPACKED='TermKite-1.1.0-beta.2'
def members():
    for portion in PATHS:
        here=ROOT/portion
        if not here.exists():
            raise FileNotFoundError(here)
        for f in sorted(here.rglob('*')) if here.is_dir() else [here]:
            if '__pycache__' in f.parts or f.is_dir():
                continue
            rel=f.relative_to(ROOT)
            sample=rel.as_posix() in SAMPLES
            if f.is_symlink() or f.resolve()!=f or (f.suffix.lower() in BLOCK and not sample) or any(x in rel.parts for x in ('private','work','release','node_modules','.git','dist','.idea','.gradle','.vscode')):
                raise ValueError(f'Unexpected input {rel}')
            if sample:
                import hashlib
                if f.stat().st_size>512*1024 or hashlib.sha256(f.read_bytes()).hexdigest()!=SAMPLES[rel.as_posix()]:
                    raise ValueError('Only the audited example libraries can be exported')
            if f.name.lower() in ('local.properties','thumbs.db','.ds_store','.npmrc','.netrc','desktop.ini') or f.name.startswith(".env") or f.suffix.lower().startswith(".db-") or f.stat().st_size>=95*1024*1024:
                raise ValueError(f'Private file or file too large for source control: {rel}')
            if any(t in f.name.lower() for t in ('keystore','secret','password','adbkey','token.txt')):
                raise ValueError(f'Unexpected input {rel}')
            yield f, UNPACKED+'/'+rel.as_posix()

def export(dest):
    dest.parent.mkdir(parents=True,exist_ok=True)
    files=list(members())
    part=dest.with_suffix('.zip.part')
    with zipfile.ZipFile(part,'w',zipfile.ZIP_DEFLATED,compresslevel=8) as out:
        for src,name in files:
            out.write(src,name)
    with zipfile.ZipFile(part) as z:
        if z.testzip() or len(z.namelist())!=len(files) or any(z.read(key)!=src.read_bytes() for src,key in files):
            raise ValueError('Source round-trip failed')
    os.replace(part,dest)
    print(dest, len(files),'files verified',dest.stat().st_size,'bytes')
if __name__=='__main__':
    export(ROOT/'release'/(UNPACKED+'-repository.zip'))
