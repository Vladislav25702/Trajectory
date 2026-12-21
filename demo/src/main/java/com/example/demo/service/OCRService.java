package com.example.demo.service;

import net.sourceforge.tess4j.ITesseract;
import net.sourceforge.tess4j.Tesseract;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.awt.image.BufferedImage;

@Service
public class OCRService {
    
    private static final String TESSDATA_PATH = "C:/Program Files/Tesseract-OCR/tessdata";
    
    public String extractText(MultipartFile file) throws Exception {
        StringBuilder result = new StringBuilder();
        
        ITesseract tesseract = new Tesseract();
        tesseract.setDatapath(TESSDATA_PATH);
        tesseract.setLanguage("rus+eng");
        tesseract.setPageSegMode(6);      
        tesseract.setOcrEngineMode(1);    
        
        try (PDDocument doc = PDDocument.load(file.getInputStream())) {
            PDFRenderer renderer = new PDFRenderer(doc);
            int totalPages = doc.getNumberOfPages();
            
            System.out.println("🔍 OCR: " + totalPages + " страниц");
            
            for (int page = 0; page < totalPages; page++) {
               
                BufferedImage image = renderer.renderImageWithDPI(page, 300);
                
                long start = System.currentTimeMillis();
                String pageText = tesseract.doOCR(image);
                long elapsed = (System.currentTimeMillis() - start) / 1000;
                
                result.append(pageText).append("\n\n");
                System.out.println("  Страница " + (page + 1) + ": " + 
                                   pageText.length() + " символов за " + elapsed + " сек");
            }
        }
        
        System.out.println("✅ OCR готово. Всего: " + result.length() + " символов");
        return result.toString();
    }
}