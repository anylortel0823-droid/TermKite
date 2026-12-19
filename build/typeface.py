"""Optional rebuild of the OFL font subset, independent of the client build."""
import hashlib, sys, subprocess
from pathlib import Path
from fontTools import subset
from fontTools.ttLib import TTFont
ROOT=Path(__file__).resolve().parents[1]
font=ROOT/"work/dl/SourceHanSerifCN-SemiBold.otf"
font.parent.mkdir(parents=True,exist_ok=True)
if not font.exists():
    url="https://raw.githubusercontent.com/adobe-fonts/source-han-serif/7889f11bf31170b5d092a083b357c8c8130f89e0/SubsetOTF/CN/SourceHanSerifCN-SemiBold.otf"
    subprocess.run(["curl.exe","-fLsS","--retry","3",url,"-o",str(font)],check=True)
if hashlib.sha256(font.read_bytes()).hexdigest()!="50d3f12201ce2dd840650b6bfa47ebb8572ecf767eec0e5ccb20a247b5bfa805":
    sys.exit("Unexpected font hash")
f=TTFont(font,recalcTimestamp=False)
chars=set(range(32,127))
for row in range(161,248):
    for col in range(161,255):
        chars.update(map(ord,bytes([row,col]).decode('gb2312','ignore')))
chars.update(map(ord,"“”‘’…·「」『』〉〈《》—–〇"))
opts=subset.Options()
opts.name_IDs=['*']
opts.name_languages=['*']
opts.hinting=False
opts.layout_features=['kern','liga','locl']
ss=subset.Subsetter(options=opts)
ss.populate(unicodes=chars)
ss.subset(f)
# Keep copyright, license and trademark statements. Rename the derivative throughout.
names={1:"Lakeside Serif",2:"SemiBold",3:"Lakeside Serif SemiBold 1.000",
    4:"Lakeside Serif SemiBold",6:"LakesideSerif-SemiBold",16:"Lakeside Serif",17:"SemiBold",
    18:"Lakeside Serif SemiBold",21:"Lakeside Serif",22:"SemiBold",25:"LakesideSerif"}
for n in f['name'].names:
    if n.nameID in names:n.string=names[n.nameID].encode(n.getEncoding())
if 'CFF ' in f:
    cff=f['CFF '].cff
    cff.fontNames[0]=names[6]
    top=cff.topDictIndex[0]
    top.FamilyName=names[1]
    top.FullName=names[4]
    for i,entry in enumerate(getattr(top,'FDArray',[])):
        entry.FontName=names[6]+"-FD"+str(i)
f.flavor='woff2'
out=ROOT/'ui/src/prints/lakeside.woff2'
out.parent.mkdir(parents=True,exist_ok=True)
f.save(out)
print(out, out.stat().st_size)
