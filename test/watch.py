from pathlib import Path
from subprocess import Popen,PIPE
import shutil, time, json, tempfile
root=Path('work').resolve()
test=Path(tempfile.mkdtemp(dir=root,prefix='watched-'))
a=test/'模拟群附件';b=test/'模拟下载'
a.mkdir();b.mkdir()
(a/'初始.txt').write_text('高等代数',encoding='utf-8')
(a/'不能导入.pdf.crdownload').write_text('未完成',encoding='utf-8')
proc=Popen([str(root/'desktop/runtime/bin/java.exe'),'-Djava.awt.headless=true','-Dfile.encoding=UTF-8','-cp','lib/*','cn.shelf.Desktop',str(test/'db')],cwd=root/'desktop',stdin=PIPE,stdout=PIPE,text=True,encoding="utf-8")
def cmd(op,**args):
    proc.stdin.write(json.dumps(dict(seq=1,op=op,args=args),ensure_ascii=False)+'\n')
    proc.stdin.flush()
    msg=json.loads(proc.stdout.readline());assert 'error' not in msg,msg
    return msg.get('value')
def wait(n):
    for i in range(26):
        items=cmd('snapshot')['items']
        if len(items)==n:return items
        time.sleep(.8)
    raise RuntimeError((items,cmd('roots')))
try:
    cmd("rootAdd",path=str(a),copy=False)
    cmd("rootAdd",path=str(b),copy=True)
    first=wait(1)[0];assert first['storage']=='ref';print('existing reference OK',flush=True)
    def storage(expected):
        cmd('scan')
        for _ in range(30):
            if cmd('snapshot')['items'][0]['storage']==expected:return
            time.sleep(.4)
        raise RuntimeError('source status mismatch '+expected)
    (a/'初始.txt').rename(test/'暂存.txt')
    storage('missing')
    assert not cmd('detail',id=first['id'])['available']
    (test/'暂存.txt').rename(a/'初始.txt')
    storage('ref')
    assert cmd('detail',id=first['id'])['available']
    print('missing source detected, reattached after return',flush=True)
    (b/'稿.txt').write_text('甲稿',encoding='utf-8')
    cmd('scan')
    x=wait(2)
    assert x[-1]['storage']=='copy';print('auto collect OK',flush=True)
    (b/'稿.txt').write_text('乙稿',encoding='utf-8')
    x=wait(3);assert len({z['id'] for z in x})==3;print('new version OK',flush=True)
    cmd("rootMode",path=str(a),copy=True)
    storage("copy")
    cmd("rootMode",path=str(a),copy=False)
    storage("copy")
    print('existing reference promoted to managed copy and retained after changing back',flush=True)
    cmd('keep',ids=[first['id']])
    (a/'初始.txt').unlink();(b/'稿.txt').unlink()
    print(cmd('roots'))
    for z in x:
        d=cmd('detail',id=z['id']);assert d['available'] and not d['sourceAvailable']
    print('all three copies kept, original sources removed, temporary files ignored',flush=True)
    (b/'课堂记录.Rmd').write_text('# 复核光谱读数',encoding='utf8')
    (b/'总平图.dwg').write_bytes(b'Fictional non-CAD test only')
    (b/'采访.wav').write_bytes(b'Fictional non-audio test only')
    (b/'调研.zip.part').write_bytes(b'Partial temporary file')
    items=wait(6)
    extra=[i for i in items if i['name'] in ['课堂记录.Rmd','总平图.dwg','采访.wav']]
    assert len(extra)==3 and all(i['storage']=='copy' for i in extra)
    for _ in range(16):
        if len(cmd('search',q='光谱读数'))==1:break
        time.sleep(.5)
    else:raise RuntimeError('course text not indexed')
    assert len(cmd('search',q='总平图'))==1
    print('Rmd text, CAD and audio file names collected. Incomplete ZIP ignored.',flush=True)
finally:
    proc.stdin.close();proc.wait(20)
