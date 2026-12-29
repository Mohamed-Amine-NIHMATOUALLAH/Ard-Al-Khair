package ma.ardalkhair.history.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import java.util.Base64;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

class PdfReportServiceTest {
  private static final String ONE_PIXEL_PNG = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=";

  @Test
  void reportEmbedsTheAnalyzedImageWhenProvided() throws Exception {
    var body = new ObjectMapper().writeValueAsString(Map.of(
        "image", "leaf.png",
        "imageDataUrl", "data:image/png;base64," + ONE_PIXEL_PNG,
        "prediction", Map.of("maladie", "Bacterial_spot", "score", 0.8)
    ));
    var pdf = new PdfReportService(new ObjectMapper()).generate("Diagnostic", body);

    try (PDDocument document = Loader.loadPDF(pdf)) {
      var imageCount = 0;
      for (var page : document.getPages()) {
        for (var name : page.getResources().getXObjectNames()) {
          if (page.getResources().getXObject(name) instanceof PDImageXObject) imageCount++;
        }
      }
      assertTrue(imageCount >= 1);
    }
  }

  @Test
  void irrigationReportUsesItsOwnResultAndForecast() throws Exception {
    var body = new ObjectMapper().writeValueAsString(Map.of(
        "parcelName", "Parcelle Meknes", "operation", "FORECAST", "scientificOutcome", "COMPLETED",
        "result", Map.of("model_information", Map.of("model_id", "TimesFM"),
            "soil_moisture_forecast", java.util.List.of(Map.of(
                "horizon_hours", 24, "q10", 0.12, "q50", 0.15, "q90", 0.18)))));
    var pdf = new PdfReportService(new ObjectMapper()).generate("Rapport irrigation", body);
    try (PDDocument document = Loader.loadPDF(pdf)) {
      var text = new PDFTextStripper().getText(document);
      assertTrue(text.contains("IRRIGATION"));
      assertTrue(text.contains("Parcelle Meknes"));
      assertTrue(text.contains("TimesFM"));
      assertTrue(text.contains("0.15"));
      assertTrue(text.contains("ne calcule pas de dose"));
      assertTrue(!text.contains("Dose nette"));
      assertTrue(!text.contains("MALADIE PRINCIPALE"));
      assertTrue(text.contains("Le modele prevoit l'humidite regionale du sol"));
    }
  }

  @Test
  void irrigationAbstentionExplainsThatNoReliableDoseExists() throws Exception {
    var body = new ObjectMapper().writeValueAsString(Map.of(
        "parcelName", "Champ nord", "scientificOutcome", "ABSTAINED",
        "result", Map.of("recommendation", Map.of("decision", "INSUFFICIENT_DATA"),
            "warnings", java.util.List.of("Aucun historique SMAP regional qualifie", "Aucune mesure locale qualifiee"))));
    try (PDDocument document = Loader.loadPDF(new PdfReportService(new ObjectMapper())
        .generate("Rapport irrigation", body))) {
      var text = new PDFTextStripper().getText(document);
      assertTrue(text.contains("Les donnees ne permettent pas de conseiller un arrosage"));
      assertTrue(text.contains("Aucune dose fiable n'a ete calculee"));
      assertTrue(text.contains("Historique d'humidite du sol insuffisant"));
      assertTrue(text.contains("Mesure d'humidite locale manquante"));
      assertTrue(!text.contains("INSUFFICIENT_DATA"));
    }
  }

  @Test
  void rejectedDiseaseReportShowsTheHumanExplanationBeforeTables() throws Exception {
    var note = "Photo trop floue pour agir. Refaire une image de la feuille en lumiere naturelle avant tout traitement.";
    var body = new ObjectMapper().writeValueAsString(Map.of(
        "record", Map.of("humanDecision", "REJECTED", "humanNote", note),
        "prediction", Map.of("result", Map.of("abstention", true))));
    try (PDDocument document = Loader.loadPDF(new PdfReportService(new ObjectMapper())
        .generate("Diagnostic", body))) {
      var text = new PDFTextStripper().getText(document);
      assertTrue(text.contains("Cette analyse a ete rejetee"));
      assertTrue(text.contains("Ne traitez pas la culture"));
      assertTrue(text.contains("Photo trop floue pour agir"));
      assertTrue(text.replaceAll("\\s+", " ").contains("avant tout traitement"));
    }
  }
}
