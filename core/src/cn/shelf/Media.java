package cn.shelf;

import java.io.*;
import com.google.gson.*;
interface Media {
    OCR.Pixels pixels(File f,int bound)throws Exception;
    JsonObject preview(File f,boolean pdf,int page,int bound)throws Exception;
    PdfIndex pdf(File f,OCR ocr,java.util.Map<Integer,String> prior,java.util.function.Consumer<String> progress)throws Exception;
    default String imageText(File f,OCR ocr)throws Exception{return ocr.read(pixels(f,2200));}
}
