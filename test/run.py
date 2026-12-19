"""Offline suite with isolated libraries. Explicit tests Loopback and PairingTest bind only to the loopback interface."""
import sys, subprocess, os
from pathlib import Path
sys.path.insert(0,str(Path('build').resolve()))
from build import WORK,ROOT,compile_java,desktop_jars,cp,JDK
os.environ['TERMKITE_LOOPBACK_ONLY']='1'
tests=sys.argv[1:] or ['ContentTest','OcrCheck','PhotoTest','PageTest','LegacyTest','IndexTest','BackupTest','DraftTest','IntegrityTest','ProtocolCheck','CourseworkTest','StudyTest','SearchBench']
jar=compile_java('windows',desktop_jars(),WORK/'qa-classes',('test',))
for test in tests:
    if test=='watch':
        subprocess.run([sys.executable,"-X","utf8","test/watch.py"],check=True)
    else:
        print(">>> "+test,flush=True)
        subprocess.run([str(JDK/'bin/java.exe'),'-Dfile.encoding=UTF-8','-Djava.awt.headless=true','-Xmx768m','-cp',cp([*desktop_jars(),jar]),'cn.shelf.'+test],check=True)
print('All selected tests passed.',flush=True)
