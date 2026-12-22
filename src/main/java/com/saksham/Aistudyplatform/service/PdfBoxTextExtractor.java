package com.saksham.Aistudyplatform.service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.saksham.Aistudyplatform.dto.SyllabusPageResponse;
import com.saksham.Aistudyplatform.exception.SyllabusExtractionException;

@Service
public class PdfBoxTextExtractor implements PdfTextExtractor {

    @Override
    public List<SyllabusPageResponse> extract(MultipartFile file) {
        try (PDDocument document = Loader.loadPDF(file.getBytes())) {
            if (document.isEncrypted()) {
                throw new SyllabusExtractionException("Password-protected PDFs are not supported");
            }

            PDFTextStripper textStripper = new PDFTextStripper();
            textStripper.setSortByPosition(true);

            List<SyllabusPageResponse> pages = new ArrayList<>();
            for (int pageNumber = 1; pageNumber <= document.getNumberOfPages(); pageNumber++) {
                textStripper.setStartPage(pageNumber);
                textStripper.setEndPage(pageNumber);
                String text = normalizeText(textStripper.getText(document));
                pages.add(new SyllabusPageResponse(pageNumber, text));
            }
            return pages;
        } catch (SyllabusExtractionException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new SyllabusExtractionException(
                    "The PDF could not be read or is password protected", ex);
        }
    }

    private String normalizeText(String text) {
        return text.replace("\r\n", "\n")
                .replace('\r', '\n')
                .trim();
    }
}
