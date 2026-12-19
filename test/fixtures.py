"""Synthetic, offline-only coursework. No names or user documents are read."""
from pathlib import Path
from PIL import Image,ImageFont,ImageDraw
from reportlab.pdfgen.canvas import Canvas
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.lib.pagesizes import A4
from openpyxl import Workbook
from openpyxl.styles import Font, PatternFill,Alignment
from docx import Document
from pptx import Presentation
import os
base=Path('test/fixtures')
a=base/'手机'
w=base/'电脑'
for p in [a,w,base/'其他',base/'同名新稿']:p.mkdir(exist_ok=True,parents=True)
font=os.environ.get('SHELF_FIXTURE_FONT','C:/Windows/Fonts/msyh.ttc')
bold=os.environ.get('SHELF_FIXTURE_BOLD','C:/Windows/Fonts/msyhbd.ttc')
# Raster test screenshot, no text chunk, comment, alt label or EXIF.
image=Image.new('RGB',(1080,1670),'#f4f4f3')
c=ImageDraw.Draw(image)
def text(x,y,msg,sz,color='#202929',strong=False):
    c.text((x,y),msg,font=ImageFont.truetype(bold if strong else font,sz),fill=color)
text(52,28,'10:12',32,strong=True)
text(380,120,'数分答疑小组',48,strong=True)
c.line((0,226,1080,226),fill='#d6d9d8',width=2)
text(420,295,'星期一  10:10',30,'#8b9494')
for i,(speaker,body) in enumerate([('课程助教','本周习题有一处调整'),('课程助教','第 5 题改做第 6 题'),('课程助教','请在周四晚之前提交')]):
    y=405+300*i
    c.rounded_rectangle((42,y,154,y+112),22,fill='#aac5b9')
    text(72,y+18,'助',50,'#153e37',True)
    text(194,y,speaker,31,'#777e7a')
    c.rounded_rectangle((190,y+60,785,y+190),22,fill='#ffffff')
    text(220,y+90,body,52)
c.rectangle((0,1510,1080,1670),fill='#e7e8e7')
c.rounded_rectangle((86,1536,994,1639),22,fill='white')
image.save(a/'IMG_1216.png')
# The PDF contains raster-free text using a built-in non-embedded CJK CID font.
from reportlab.pdfbase.cidfonts import UnicodeCIDFont
pdfmetrics.registerFont(UnicodeCIDFont('STSong-Light'))
pdf=Canvas(str(a/'第五次习题.pdf'),pagesize=A4)
pdf.setTitle('数分第五次习题 · 虚构课程资料')
def pdfline(text,y,size=16):
    pdf.setFont('STSong-Light',size);pdf.drawString(58,y,text)
pdf.setFillColorRGB(.1,.28,.26)
pdfline('数学分析  /  第五次习题',742,28)
pdfline('一元函数的极限与连续性',682,20)
pdfline('第 5 题    用夹逼定理计算指定数列的极限。',615)
pdfline('第 6 题    证明函数在闭区间上连续时一定有界。',564)
pdfline('提示    可使用有限覆盖定理或数列紧致性。',513)
pdfline('第 1 页    虚构课堂资料，仅用于功能验证',95,12)
pdf.showPage();pdfline('补充练习',742,28);pdfline('给出一个在开区间上连续但无界的函数。',667);pdf.showPage();pdf.save()
book=Workbook();sheet=book.active;sheet.title='分组名单'
for row in [['组别','组员代号','负责内容'],['青松组','甲、乙','数列证明'],['山茶组','丙、丁','闭区间例题']]:sheet.append(row)
for col in 'ABC':sheet.column_dimensions[col].width=23
for cell in sheet[1]:cell.fill=PatternFill('solid',fgColor='23554B');cell.font=Font(color='FFFFFF',bold=True)
book.save(w/'分组表.xlsx')
for dir,ver in [(w,'提交稿'),(base/'同名新稿','校对稿')]:
    doc=Document();doc.add_heading('数分第五次作业',0)
    doc.add_paragraph('第 6 题解答 · '+ver)
    doc.add_paragraph('反证法。假设函数无界，对任意正整数 n，可在闭区间上找到一点，使该点函数值的绝对值大于 n。')
    doc.add_paragraph('由数列紧致性，所取点列存在收敛子列，且极限仍属于该闭区间。由连续性，函数值子列收敛到一个有限值，与前述条件矛盾。')
    doc.add_paragraph('结论：闭区间上的连续函数一定有界。')
    doc.save(dir/'第五次解答.docx')
ppt=Presentation()
ppt.core_properties.author=ppt.core_properties.last_modified_by='TermKite'
slide=ppt.slides.add_slide(ppt.slide_layouts[0])
slide.shapes.title.text='闭区间上的连续函数'
slide.placeholders[1].text='复习要点：一致连续性与最值定理'
ppt.save(base/'其他'/'第六周.pptx')
(base/'其他'/'重命名后的截图.png').write_bytes((a/'IMG_1216.png').read_bytes())
(base/'其他'/'读书笔记.txt').write_text("本周看完确界原理，复习单调有界定理。",encoding='utf-8')
