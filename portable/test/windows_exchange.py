"""Exercise an existing, trusted TermKite 1.1.0-beta.2 Windows runtime using
a new scratch library. No GUI, default library, LAN client or publication."""
from pathlib import Path
import argparse, tempfile, os, subprocess, json
parser = argparse.ArgumentParser()
parser.add_argument('install',type=Path,help='Windows TermKite install root containing runtime/bin/java.exe')
parser.add_argument('archive',type=Path)
parser.add_argument('kind',choices=['selected','full','return','portable'])
args=parser.parse_args()
app=args.install.resolve(strict=True)
source=args.archive.resolve(strict=True)
assert source.is_file() and source.name.endswith('.shelf.zip')
target=Path(tempfile.mkdtemp(dir=source.parent,prefix='test-pc-')).resolve()
exe=app/'runtime/bin/java.exe'
assert exe.is_file() and (app/'lib').is_dir()
run=subprocess.Popen([str(exe),'-Dfile.encoding=UTF-8','-Djava.awt.headless=true','-Xmx640m','-cp','lib/*','cn.shelf.Desktop',str(target/'library')],
    cwd=app,env={**os.environ,'TERMKITE_LOOPBACK_ONLY':'1'},stdin=subprocess.PIPE,stdout=subprocess.PIPE,encoding='utf8',text=True)
def call(op,**params):
    run.stdin.write(json.dumps({'op':op,'seq':1,'args':params})+'\n')
    run.stdin.flush()
    reply=json.loads(run.stdout.readline())
    assert not reply.get('error'),reply
    return reply.get('value')
try:
    call('restore',path=str(source))
    first=call('snapshot')
    call('restore',path=str(source))
    snap=call('snapshot')
    docs=snap['items']
    groups=snap['groups']
    assert sorted(x['id'] for x in docs)==sorted(x['id'] for x in first['items'])
    assert all(x['storage']=='copy' for x in docs)
    if args.kind=='selected':
        assert len(docs)==4
        assignment=next(x for x in groups if x['name']=='数分第五次作业')
        expected='0c9d3b5b9bf25840cca32ebec30e88132f660405bcea21c742cb431f0c8ef177'
        assert assignment['current']==expected and assignment['handed'].startswith(expected+'@')
        assert all(assignment['id'] in doc['groups'] for doc in docs)
        print('PASS only selected documents, current draft and submission marker')
    elif args.kind=='full':
        assert len(docs)==32 and len(groups)==26
        doc=next(x for x in docs if '苹果端笔记' in x['name'])
        assert len(doc['groups'])==2 and '调查' in doc['tags'] and doc['note']=='样点一'
        call('patch',ids=[doc['id']],base=doc['rev'],fields={'note':'电脑补充：周五带上录音笔。','tag:来自电脑':'1'})
        out=target/'from-windows.shelf.zip'
        call('backup',path=str(out))
        print('PASS Windows modified the note and tags. Set WINDOWS_EXPORT='+str(out))
    elif args.kind=='return':
        assert len(docs)==33
        assert any('群内通知' in x['name'] for x in docs)
        doc=next(x for x in docs if '苹果端笔记' in x['name'])
        assert '来自电脑' in doc['tags'] and '录音笔' in doc['note']
        print('PASS second Windows import, including browser notification')
    else:
        assert len(docs)==17
        doc=next(d for d in docs if '群内通知' in d['name'])
        call('patch',ids=[doc['id']],base=doc['rev'],fields={'note':'周五记得带上录音笔','tag:来自电脑':'1'})
        out=target/'from-windows.shelf.zip'
        call('backup',path=str(out))
        print('PASS 17 copies; Windows modified note + tag and exported',out)
    print('PASS repeated import',len(docs),'files',len(groups),'collections')
finally:
    run.stdin.close()
    run.wait(25)
