package cn.shelf;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import static cn.shelf.U.*;

/** Fictional six-course term. Only this opt-in sample contains these courses. */
public class WorkshopLibrary extends DemoLibrary {
    WorkshopLibrary(File root)throws Exception{super(root);}
    String fixture(String name,String body)throws Exception{
        return lib.collect(new ByteArrayInputStream(bytes(body)),name,"课程示例 · 本地导入","","");
    }
    String task(String book,String title,String plate,String note,int days)throws Exception{
        String id=group("p",title,plate,"",note);
        edit(id,obj(book,"1","due",after(days)));
        return id;
    }
    @Override void create()throws Exception{
        String atlas=group("b","人文地理学","atlas","人地、GEO-302","从步行的视角观察城市空间。");
        String law=group("b","民法总论","scales","民总、LAW-110","每周研读一份案例。");
        String lab=group("b","分析化学实验","flask","分析实验、CHEM-216","第二实验室 · 周三下午\n\n【核对清单】\n- [ ] 注明测量条件和单位\n- [ ] 附原始记录\n- [ ] 解释误差来源");
        String design=group("b","建筑设计基础","arcade","建筑初步、ARCH-204","工作室二组 · 阶段评图\n\n【核对清单】\n- [ ] 标明朝向与比例\n- [ ] 整理可编辑图纸\n- [ ] 附上设计说明");
        String music=group("b","室内乐排练","sonata","重奏、MUS-206","排练厅 B · 每周四合排");
        String plants=group("b","植物学实习","botany","植物实习、BIO-212","沿湖记录物候，整理观察笔记。\n\n【核对清单】\n- [ ] 标注样地与日期\n- [ ] 复核形态特征\n- [ ] 整理调查表");
        String city=task(atlas,"街角观察笔记","atlas","比较早晚两个时段的步行路线。",-1);
        String cases=task(law,"案例研读 · 意思表示","scales","讨论课轮值发言\n\n【完成清单】\n- [x] 梳理案情\n- [ ] 准备两分钟陈述",6);
        String experiment=task(lab,"吸光度与标准曲线","flask","练习数据 · 不用于实际实验\n\n【核对清单】\n- [x] 注明测量条件和单位\n- [x] 附原始记录\n- [ ] 解释误差来源",3);
        String exhibit=task(design,"湖边的阅读亭","arcade","把总平图和设计说明一起交到工作室。\n\n【核对清单】\n- [x] 标明朝向与比例\n- [x] 整理可编辑图纸\n- [ ] 附上设计说明",1);
        String practice=task(music,"双声部合排","sonata","周四 16:00 · 排练厅 B\n\n【完成清单】\n- [x] 核对分谱\n- [ ] 对齐第二句的呼吸\n- [ ] 完整合奏一遍",2);
        String field=task(plants,"湖畔物候调查","botany","先记录，再回到教室核对。\n\n【核对清单】\n- [x] 标注样地与日期\n- [ ] 复核形态特征\n- [ ] 整理调查表",5);

        String report=fixture("街角观察.md","# 十字街口\n\n07:40，行人沿树荫穿过广场。\n\n17:30，桥边多了停下来交谈的人。\n");
        add(report,"观察","现场手记",atlas,city);
        add(fixture("样点.geojson","{\"type\":\"FeatureCollection\",\"features\":[{\"type\":\"Feature\",\"geometry\":{\"type\":\"Point\",\"coordinates\":[0,0]},\"properties\":{\"name\":\"虚构样点，没有实际坐标\"}}]}"),"样点","地图格式练习",atlas,city);
        edit(city,obj("current",report));edit(city,obj("handed","confirm"));
        add(fixture("案例索引.bib","@misc{classroom,\n  title={虚构案例集：误寄的手稿},\n  author={湖畔研读小组},\n  note={仅供课堂讨论的虚构材料}\n}\n"),"文献","",law,cases);
        add(lib.text("甲误把未完成的手稿寄给乙。双方看到的是同一份文件吗？能从哪些话里看出双方的理解？","误寄的手稿 · 讨论提纲","课堂讨论"),"提纲","",law,cases);
        add(fixture("模拟读数.csv","浓度示例(mg/L),吸光度\n0,0.002\n1,0.103\n2,0.202\n3,0.305\n"),"原始数据","四组示例读数",lab,experiment);
        String analysis=fixture("标准曲线.Rmd","# 吸光度与标准曲线\n\n四个虚构样本，作线性拟合练习。\n\n```{r}\nconcentration <- 0:3\nabsorbance <- c(0.002,0.103,0.202,0.305)\nplot(concentration, absorbance)\n```\n");
        add(analysis,"实验报告","补上误差分析后再交。",lab,experiment);
        edit(experiment,obj("current",analysis));
        String plan=fixture("阅读亭 · 总平图.svg","<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"840\" height=\"560\" viewBox=\"0 0 840 560\">"
            +"<rect width=\"840\" height=\"560\" fill=\"#f7f4eb\"/><g fill=\"none\" stroke=\"#193d46\" stroke-width=\"3\">"
            +"<path d=\"M30 360 Q280 466 495 414T810 387M30 382 Q280 488 495 436T810 409\" stroke=\"#668e9f\"/>"
            +"<path d=\"M721 146V68l-12 34M721 68l12 34M62 486h160M62 478v16M142 478v16M222 478v16\"/>"
            +"<rect x=\"245\" y=\"130\" width=\"320\" height=\"224\"/><path d=\"M270 315V155h270v160H445M365 315H270\" stroke-width=\"7\"/>"
            +"<circle cx=\"180\" cy=\"188\" r=\"41\"/><circle cx=\"607\" cy=\"274\" r=\"27\"/><circle cx=\"625\" cy=\"218\" r=\"27\"/></g>"
            +"<g fill=\"#193d46\" font-size=\"20\"><text x=\"714\" y=\"52\">N</text><text x=\"60\" y=\"525\">0　　　 5　　　10 m</text><text x=\"600\" y=\"522\">阅读亭　/　总平图</text></g></svg>");
        add(plan,"图纸","北侧留出步行空间。",design,exhibit);
        String words=fixture("阅读亭 · 设计说明.md","# 湖边的阅读亭\n\n让屋檐沿着旧有的步道展开，开口朝向湖面。保留三棵树，借树荫围合一处室外阅读区。\n");
        add(words,"设计说明","工作室二组",design,exhibit);
        edit(words,obj("favorite","1"));
        add(lib.text("交一份压缩包，只收总平图和说明。汇报三分钟。","阶段评图要求","工作室通知"),"通知","这份通知不用一起交。",design,exhibit);
        add(fixture("湖风 · 二重奏.abc","X:1\nT:湖风\nM:4/4\nL:1/4\nK:C\nV:1\nCDEF|G2EG|FDEC|D2C2|\nV:2\nC,2E,2|G,2C2|A,2F,2|G,2C,2|\n"),"曲谱","关注两声部的呼吸。",music,practice);
        add(lib.text("第二小节稍微收住，末尾让低声部先带出结束的感觉。","合排 · 第二次记录","排练手记"),"练习","",music,practice);
        add(fixture("湖畔样地.ipynb","{\"cells\":[{\"cell_type\":\"markdown\",\"metadata\":{},\"source\":[\"# 湖畔样地调查\\n\",\"辨认叶序与叶缘，记录展叶进度。\"]},{\"cell_type\":\"code\",\"execution_count\":null,\"metadata\":{},\"outputs\":[],\"source\":[\"leaf_counts = [6, 8, 5]\\n\",\"sum(leaf_counts)\"]}],\"metadata\":{},\"nbformat\":4,\"nbformat_minor\":4}"),"观察","练习笔记本",plants,field);
        add(fixture("物候记录.tsv","样地\t植株编号\t叶数\n湖畔\t01\t6\n湖畔\t02\t8\n湖畔\t03\t5\n"),"样地","虚构记录",plants,field);
        add(lib.text("下次评图请带一份 A3 纸质草图。","ARCH-204 · 下周评图提醒","工作室通知"),"提醒","可从收件箱尝试按课程号归类。");
        add(lib.text("样地起点选在木桥西侧。先沿北岸步行，再按标记顺序记录展叶情况。","实习路线 · 北岸","实习小组"),"路线","",plants,field);
        add(lib.text("除图表外，单独写一段关于测量误差的讨论。保留原始读数。","关于报告的补充要求","教学通知"),"通知","",lab,experiment);
        check(lib.own.size()==16&&lib.all.size()==28,"workshop counts");
    }
    public static void main(String[] args)throws Exception{
        File home=Files.createTempDirectory(Paths.get("work"),"campus-").toFile();
        WorkshopLibrary demo=new WorkshopLibrary(home);demo.create();
        try(OutputStream out=new FileOutputStream("work/TermKite-跨专业示例.shelf.zip")){
            check(new Archives(demo.lib).backup(out)==0,"missing campus file");
        }finally{demo.lib.db.close();}
        System.out.println("Created 16 fictional materials, 6 independent courses and 6 assignments.");
    }
}
