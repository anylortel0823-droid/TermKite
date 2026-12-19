import os,subprocess,sys
from pathlib import Path

def prepare(work):
    # Only delete named payload files. Unknown files and the user's library survive uninstall.
    folder=(work/'desktop').resolve()
    assert (folder/'TermKite.exe').is_file()
    commands=[]
    for f in sorted(folder.rglob('*'),key=lambda f:-len(f.parts)):
        name=str(f.relative_to(folder)).replace('$','$$')
        commands.append(('RMDir' if f.is_dir() else 'Delete')+' "$INSTDIR\\'+name+'"')
    (work/'remove-files.nsh').write_text('\n'.join(commands)+'\n',encoding='utf-8-sig')
    dl=work/'dl';dl.mkdir(exist_ok=True)
    bootstrap=dl/'WebView2Bootstrapper.exe'
    if not bootstrap.is_file():
        subprocess.run(['curl.exe','-fsSL','--retry','2','-o',str(bootstrap),'https://go.microsoft.com/fwlink/p/?LinkId=2124703'],check=True)
    check=r"Import-Module ($PSHOME+'\Modules\Microsoft.PowerShell.Security\Microsoft.PowerShell.Security.psd1'); $a=Get-AuthenticodeSignature -LiteralPath $env:SHELF_WEBVIEW_INSTALLER; if($a.Status -ne 'Valid' -or $a.SignerCertificate.Subject -notmatch '^CN=Microsoft Corporation,'){ exit 1 }"
    subprocess.run(['powershell.exe','-NoProfile','-NonInteractive','-Command',check],env={**os.environ,'SHELF_WEBVIEW_INSTALLER':str(bootstrap)},check=True)
