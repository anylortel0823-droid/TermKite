package cn.shelf;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.*;
import com.google.gson.stream.*;
import static cn.shelf.U.*;

/** Passive reading and catalogue rules. Never run a notebook, script or embedded document. */
final class StudyFormats {
    private StudyFormats(){}
    private static final Pattern TEXT=Pattern.compile(
        "r|rmd|qmd|rtex|bib|rst|org|markdown|srt|vtt|lrc|sql|sas|do|jl|m|ino|ipynb|"
        +"go|rs|swift|kt|kts|dart|cs|scala|lua|hs|hpp|cc|cxx|f90|asm|vhd|sv|v|"
        +"jsx|tsx|vue|yml|toml|jsonl|geojson|gpx|kml|smi|fasta|fa|cif|mol|abc|ly|musicxml|textgrid|typ");
    private static final Pattern ATTACHMENT=Pattern.compile(
        "zip|rar|7z|m4a|mp3|mp4|mov|epub|wav|aac|flac|ogg|opus|webm|mkv|avi|mid|midi|mxl|mscz|"
        +"dwg|dxf|stp|step|iges|igs|stl|3dm|sldprt|sldasm|skp|rvt|blend|fbx|glb|gltf|"
        +"psd|ai|indd|fig|xd|eps|svg|procreate|sai|kra|afdesign|"
        +"dta|sav|zsav|opju|mat|rds|rdata|sps|shp|qgz|apkg|caj");
    static boolean readable(String extension){return TEXT.matcher(extension).matches();}
    static boolean attachment(String extension){return ATTACHMENT.matcher(extension).matches();}

    private static final Pattern CODE=Pattern.compile("(?<![a-z0-9])([a-z]{1,12})[ ._\\-–—]*([0-9]{1,8}[a-z]?)(?![a-z0-9])");
    // A query can use CS101, CS-101 or a full-width equivalent without losing its hit explanation.
    static String courseCode(String groups,String q){
        Matcher needle=CODE.matcher(q);
        if(!needle.matches())return "";
        String key=needle.group(1)+needle.group(2);
        Matcher found=CODE.matcher(Normalizer.normalize(groups,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT));
        while(found.find())if((found.group(1)+found.group(2)).equals(key))
            return found.group()+" · "+q;
        return "";
    }

    /** Only source strings from code/markdown/raw cells, no outputs, attachments or metadata. */
    static String notebook(File f)throws IOException{
        StringBuilder text=new StringBuilder();
        try(JsonReader r=new JsonReader(new BufferedReader(new InputStreamReader(new FileInputStream(f),StandardCharsets.UTF_8)))){
            r.beginObject();
            while(r.hasNext()){
                if(!r.nextName().equals("cells")||r.peek()!=JsonToken.BEGIN_ARRAY){r.skipValue();continue;}
                r.beginArray();
                while(r.hasNext()){
                    if(r.peek()!=JsonToken.BEGIN_OBJECT){r.skipValue();continue;}
                    r.beginObject();
                    while(r.hasNext()){
                        if(!r.nextName().equals("source")){r.skipValue();continue;}
                        boolean array=r.peek()==JsonToken.BEGIN_ARRAY;
                        if(array)r.beginArray();
                        while(!array||r.hasNext()){
                            if(r.peek()==JsonToken.STRING){
                                text.append(cut(r.nextString(),Office.LIMIT-text.length()));
                                if(text.length()>=Office.LIMIT)return text.toString();
                            }else r.skipValue();
                            if(!array)break;
                        }
                        if(array)r.endArray();
                        text.append('\n');
                        if(text.length()>=Office.LIMIT)return text.toString();
                    }
                    r.endObject();
                }
                r.endArray();
            }
            r.endObject();
        }
        return text.toString();
    }
}
