package ma.ardalkhair.history.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.awt.Color;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.text.Normalizer;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.UUID;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.imageio.ImageIO;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Service;

/** Creates a human-readable report. The model JSON is used as input, never printed as the report. */
@Service
public class PdfReportService {
  private static final float W = PDRectangle.A4.getWidth();
  private static final float H = PDRectangle.A4.getHeight();
  private static final float M = 42;
  private static final Color GREEN = new Color(7, 78, 55);
  private static final Color LIME = new Color(119, 190, 77);
  private static final Color INK = new Color(31, 45, 38);
  private static final Color MUTED = new Color(103, 119, 110);
  private static final Color PALE = new Color(241, 247, 242);
  private static final Color AMBER = new Color(255, 206, 93);
  private static final Color RED = new Color(255, 178, 166);
  private static final Color BLUE = new Color(176, 221, 244);
  private static final PDType1Font REGULAR = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
  private static final PDType1Font BOLD = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
  private final ObjectMapper mapper;

  public PdfReportService(ObjectMapper mapper) { this.mapper = mapper; }
  // Report and user IDs are for persistence only, never for the printed document.
  public byte[] generate(String title, String body, String userSubject, UUID reportId) {
    return generate(title, body);
  }

  public byte[] generate(String title, String body) {
    try (var document = new PDDocument(); var output = new ByteArrayOutputStream()) {
      var root = parse(body);
      if ("Rapport irrigation".equalsIgnoreCase(title)) {
        drawIrrigationCover(document, root);
        drawIrrigationDetails(document, root);
      } else {
        var image = image(root.path("imageDataUrl").asText(null), document);
        drawCover(document, root, image);
        drawDetails(document, root, image);
      }
      document.save(output);
      return output.toByteArray();
    } catch (IOException e) { throw new IllegalStateException("Generation PDF impossible", e); }
  }

  private void drawIrrigationCover(PDDocument document, JsonNode root) throws IOException {
    var page = new PDPage(PDRectangle.A4); document.addPage(page);
    try (var stream = new PDPageContentStream(document, page)) {
      fill(stream, GREEN, 0, 0, W, H);
      text(stream, BOLD, 12, LIME, M, H - 70, "ARD AL KHAIR  /  EAU ET SOL");
      text(stream, BOLD, 31, Color.WHITE, M, H - 165, "RAPPORT");
      text(stream, BOLD, 31, Color.WHITE, M, H - 202, "D'IRRIGATION");
      text(stream, REGULAR, 12, new Color(232, 245, 235), M, H - 238,
          "Prevision, bilan hydrique et limites des donnees disponibles");
      pill(stream, irrigationStatus(root), M, H - 292, 310, 30, irrigationTone(root));
      info(stream, "PARCELLE", first(root, "parcelName", "parcelId"), M, H - 390, 225);
      info(stream, "CALCUL", irrigationOperation(root), M + 243, H - 390, 225);
      summaryCard(stream, irrigationSummary(root), M, 220, W - 2 * M, 142);
      text(stream, REGULAR, 9, new Color(215, 239, 220), M, 65,
          "Ce rapport ne commande pas l'arrosage de votre parcelle.");
      text(stream, REGULAR, 8, new Color(198, 223, 203), M, 42,
          "Les simulations et les donnees non qualifiees ne sont pas des observations de terrain.");
    }
  }

  private void drawIrrigationDetails(PDDocument document, JsonNode root) throws IOException {
    var page = new PDPage(PDRectangle.A4); document.addPage(page);
    var result = root.path("result");
    var decision = result.path("recommendation");
    if (!decision.isObject()) decision = result.path("planning_proposal");
    if (!decision.isObject()) decision = result.path("recalculation");
    try (var stream = new PDPageContentStream(document, page)) {
      fill(stream, GREEN, 0, H - 64, W, 64);
      text(stream, BOLD, 16, Color.WHITE, M, H - 39, "ARD AL KHAIR");
      text(stream, REGULAR, 8, new Color(215, 239, 220), W - 174, H - 37, "RAPPORT D'IRRIGATION");
      text(stream, BOLD, 18, GREEN, M, H - 100, "Details du calcul");
      table(stream, M, H - 136, W - 2 * M, 23, List.of("CHAMP", "VALEUR"), List.of(
          List.of("Parcelle", first(root, "parcelName", "parcelId")),
          List.of("Date", first(root, "createdAt", "generatedAt")),
          List.of("Operation", irrigationOperation(root)),
          List.of("Statut", irrigationStatus(root)),
          List.of("Avis humain", irrigationHumanDecision(root))));
      text(stream, BOLD, 14, GREEN, M, 548, "Eau et date conseillees");
      var decisionRows = new ArrayList<List<String>>();
      addIfPresent(decisionRows, "Conseil", irrigationDecision(first(decision, "decision")));
      addIfPresent(decisionRows, "Date conseillee", first(decision, "recommended_date"));
      addIfPresent(decisionRows, "Dose nette", quantity(decision, "net_dose_mm", "mm"));
      addIfPresent(decisionRows, "Dose brute", quantity(decision, "gross_dose_mm", "mm"));
      addIfPresent(decisionRows, "Volume", quantity(decision, "total_water_volume_m3", "m3"));
      addIfPresent(decisionRows, "Volume", quantity(decision, "water_volume_m3", "m3"));
      addIfPresent(decisionRows, "Duree estimee", quantity(decision, "duration_minutes", "min"));
      addIfPresent(decisionRows, "Duree estimee", quantity(decision, "estimated_duration_minutes", "min"));
      var window = decision.path("possible_time_window");
      if (window.isObject()) {
        addIfPresent(decisionRows, "Debut du creneau", first(window, "start_at"));
        addIfPresent(decisionRows, "Fin du creneau", first(window, "end_at"));
      }
      if (decisionRows.isEmpty()) {
        text(stream, REGULAR, 9, INK, M, 490,
            "ABSTAINED".equals(first(root, "scientificOutcome"))
                ? "Aucune dose fiable ne peut etre calculee pour cette parcelle."
                : "Cette prevision regionale ne calcule pas de dose d'irrigation parcellaire.");
      } else {
        table(stream, M, 520, W - 2 * M, 23, List.of("INDICATEUR", "RESULTAT"), decisionRows);
      }
      var forecasts = result.path("soil_moisture_forecast");
      var forecastRows = new ArrayList<List<String>>();
      if (forecasts.isArray()) {
        for (var point : forecasts) {
          if (forecastRows.size() == 3) break;
          forecastRows.add(List.of(first(point, "horizon_hours") + " h",
              decimal(point.path("q10")), decimal(point.path("q50")), decimal(point.path("q90"))));
        }
      }
      if (!forecastRows.isEmpty()) {
        text(stream, BOLD, 14, GREEN, M, 300, "Prevision regionale (m3/m3)");
        irrigationForecastTable(stream, M, 270, W - 2 * M, forecastRows);
      }
      float qualityY = forecastRows.isEmpty() ? 300 : 145;
      text(stream, BOLD, 12, GREEN, M, qualityY, "Ce qu'il faut verifier");
      var warnings = result.path("warnings");
      if (!warnings.isArray() || warnings.isEmpty()) warnings = decision.path("explanation_fr");
      if (!warnings.isArray() || warnings.isEmpty()) warnings = result.path("limitations");
      float y = qualityY - 18;
      var humanNote = first(root, "humanNote");
      if (!"-".equals(humanNote)) {
        for (var line : lines("Avis humain : " + humanNote, 94, 3)) {
          if (y < 66) break;
          text(stream, BOLD, 8, INK, M, y, line);
          y -= 15;
        }
      }
      if (warnings.isArray() && !warnings.isEmpty()) {
        var simpleWarnings = new LinkedHashSet<String>();
        for (var warning : warnings) {
          if (!warning.asText("").isBlank()) simpleWarnings.add(simpleWarning(warning.asText()));
        }
        int count = 0;
        for (var warning : simpleWarnings) {
          if (count++ == 3) break;
          if (y < 66) break;
          text(stream, REGULAR, 8, INK, M, y, fit(warning, 100));
          y -= 15;
        }
      } else {
        text(stream, REGULAR, 8, INK, M, y, "Aucune donnee qualifiee supplementaire disponible.");
      }
      text(stream, REGULAR, 8, MUTED, M, 36, "Source : " + fit(irrigationModel(root), 27) + " - avis humain avant action");
      text(stream, REGULAR, 8, MUTED, W - 80, 36, "Page 2 / 2");
    }
  }

  private void irrigationForecastTable(PDPageContentStream stream, float x, float y, float width,
      List<List<String>> rows) throws IOException {
    float rowHeight = 19;
    float[] columns = {.23f, .25f, .25f, .27f};
    fill(stream, PALE, x, y - rowHeight * rows.size(), width, rowHeight * rows.size());
    fill(stream, GREEN, x, y, width, rowHeight);
    var headers = List.of("HORIZON", "Q10", "Q50", "Q90");
    for (int row = -1; row < rows.size(); row++) {
      float left = x;
      for (int col = 0; col < columns.length; col++) {
        text(stream, row < 0 ? BOLD : REGULAR, 8, row < 0 ? Color.WHITE : INK,
            left + 8, y - rowHeight * (row + 1) + 7,
            row < 0 ? headers.get(col) : fit(rows.get(row).get(col), 18));
        left += width * columns[col];
      }
    }
  }

  private String irrigationStatus(JsonNode root) {
    if (isSimulation(root)) {
      return "Simulation - non operationnelle";
    }
    var outcome = first(root, "scientificOutcome");
    return "ABSTAINED".equals(outcome) ? "Donnees insuffisantes"
        : "COMPLETED".equals(outcome) ? "Calcul indicatif - validation humaine" : first(root, "status");
  }
  private String irrigationOperation(JsonNode root) {
    return switch (first(root, "operation")) {
      case "FORECAST" -> "Prevision TimesFM";
      case "RECOMMENDATION" -> "Recommandation";
      case "SCHEDULE" -> "Planification";
      case "WATER_NEEDS" -> "Besoins hydriques";
      default -> first(root, "operation");
    };
  }
  private String irrigationDecision(String code) {
    return switch (code) {
      case "IRRIGATE_NOW" -> "Arrosage a envisager maintenant";
      case "SCHEDULE_IRRIGATION" -> "Arrosage a planifier";
      case "POSTPONE_IRRIGATION" -> "Arrosage a reporter";
      case "NO_IRRIGATION" -> "Pas d'arrosage conseille";
      default -> "-";
    };
  }
  private String simpleWarning(String value) {
    var lower = safe(value).toLowerCase(java.util.Locale.ROOT);
    if (lower.contains("mesure locale") || lower.contains("humidite racinaire"))
      return "Mesure d'humidite locale manquante.";
    if (lower.contains("smap")) return "Historique d'humidite du sol insuffisant.";
    if (lower.contains("meteo") || lower.contains("meteorologique"))
      return "Donnees meteo manquantes ou trop anciennes.";
    return fit(value, 100);
  }
  private String irrigationModel(JsonNode root) {
    var model = first(root.path("result"), "model_information.model_id");
    if (!"-".equals(model)) return model;
    return switch (first(root, "operation")) {
      case "SCHEDULE" -> "Moteur de planification";
      case "RECOMMENDATION", "WATER_NEEDS" -> "Bilan FAO-56";
      default -> "Non renseigne";
    };
  }
  private String quantity(JsonNode node, String name, String unit) {
    var value = node.path(name);
    return value.isNumber() ? String.format(java.util.Locale.ROOT, "%.2f %s", value.asDouble(), unit) : "-";
  }
  private void addIfPresent(List<List<String>> rows, String label, String value) {
    if (!"-".equals(value)) rows.add(List.of(label, value));
  }
  private String decimal(JsonNode value) {
    return value.isNumber() ? String.format(java.util.Locale.ROOT, "%.4f", value.asDouble()) : "-";
  }

  private record Summary(String result, String action, String detail, Color tone) { }

  private Summary irrigationSummary(JsonNode root) {
    if (isSimulation(root)) return new Summary("Ceci est une simulation.",
        "N'arrosez pas une parcelle sur la base de cet exemple.", "Aucune mesure de terrain n'est utilisee ici.", BLUE);
    var humanDecision = first(root, "humanDecision");
    var humanNote = first(root, "humanNote");
    if ("REJECTED".equals(humanDecision)) return new Summary("Un avis complementaire est necessaire.",
        "Demandez l'aide du conseiller avant d'agir.",
        "Le resultat du modele n'a pas ete valide par le conseiller.", RED);
    if ("ABSTAINED".equals(first(root, "scientificOutcome"))) return new Summary(
        "Les donnees ne permettent pas de conseiller un arrosage.",
        "Verifiez l'humidite du sol et demandez un avis avant d'agir.",
        "Aucune dose fiable n'a ete calculee pour cette parcelle.", AMBER);
    var result = root.path("result");
    if (result.path("soil_moisture_forecast").isArray()
        && !result.path("soil_moisture_forecast").isEmpty()
        && !result.path("recommendation").isObject()
        && !result.path("planning_proposal").isObject()) {
      var firstPoint = result.path("soil_moisture_forecast").get(0);
      return new Summary("Le modele prevoit l'humidite regionale du sol.",
          "Consultez les valeurs prevues dans le tableau du rapport.",
          "Premiere valeur mediane prevue : " + decimal(firstPoint.path("q50")) + " m3/m3.", BLUE);
    }
    var decision = result.path("recommendation");
    if (!decision.isObject()) decision = result.path("planning_proposal");
    if (!decision.isObject()) decision = result.path("recalculation");
    var resultText = switch (first(decision, "decision")) {
      case "IRRIGATE_NOW" -> "Un arrosage est envisage maintenant.";
      case "SCHEDULE_IRRIGATION" -> "Un arrosage est a planifier.";
      case "POSTPONE_IRRIGATION" -> "L'arrosage peut etre reporte.";
      case "NO_IRRIGATION" -> "Aucun arrosage n'est conseille pour le moment.";
      default -> "Le calcul ne donne pas de consigne d'arrosage.";
    };
    var dose = quantity(decision, "gross_dose_mm", "mm");
    if ("-".equals(dose)) dose = quantity(decision, "net_dose_mm", "mm");
    var detail = "-".equals(dose) ? "Aucune dose a appliquer n'est disponible."
        : "Dose calculee : " + dose + " (a confirmer sur le terrain).";
    if ("CONFIRMED".equals(humanDecision)) return new Summary(resultText,
        "Cet avis a ete confirme. Lisez la note avant d'agir.",
        "-".equals(humanNote) ? detail : "Avis : " + fit(humanNote, 77), LIME);
    return new Summary(resultText, "Parlez-en a votre conseiller avant d'arroser.", detail, BLUE);
  }

  private Summary diseaseSummary(JsonNode root) {
    var decision = first(root, "record.humanDecision");
    var note = first(root, "record.humanNote");
    if ("REJECTED".equals(decision)) return new Summary("Cette analyse a ete rejetee.",
        "Ne traitez pas la culture sur la base de ce resultat.",
        "-".equals(note) ? "Demandez une nouvelle verification sur le terrain." : "Avis : " + fit(note, 77), RED);
    if ("CONFIRMED".equals(decision)) return new Summary("Cette analyse a ete confirmee par une personne.",
        "Lisez son avis avant toute intervention sur la culture.",
        "-".equals(note) ? "Aucune explication supplementaire n'est renseignee." : "Avis : " + fit(note, 77), LIME);
    var detected = disease(root);
    if ("Resultat indisponible".equals(detected)) return new Summary(
        "Aucune hypothese n'a pu etre extraite pour cette image.",
        "Consultez votre conseiller agricole pour un avis terrain.",
        "Le modele n'a pas retourne de classe exploitable.", AMBER);
    return new Summary("Resultat du modele : " + fit(detected, 42) + " (" + confidence(root) + ").",
        "Ce resultat doit etre verifie par un conseiller.",
        "Consultez les hypotheses detaillees en page 2.", BLUE);
  }

  private Color irrigationTone(JsonNode root) {
    return irrigationSummary(root).tone();
  }
  private String irrigationHumanDecision(JsonNode root) {
    return switch (first(root, "humanDecision")) {
      case "CONFIRMED" -> "Confirme";
      case "REJECTED" -> "Rejete";
      default -> "En attente";
    };
  }
  private Color diseaseTone(JsonNode root) { return diseaseSummary(root).tone(); }
  private boolean isSimulation(JsonNode root) {
    return root.path("metadata").path("demonstration").asBoolean(false)
        || root.path("result").path("metadata").path("demonstration").asBoolean(false);
  }
  private void summaryCard(PDPageContentStream stream, Summary summary, float x, float y,
      float width, float height) throws IOException {
    fill(stream, Color.WHITE, x, y, width, height);
    fill(stream, summary.tone(), x, y, 7, height);
    text(stream, BOLD, 11, GREEN, x + 20, y + height - 26, "A RETENIR");
    text(stream, BOLD, 13, INK, x + 20, y + height - 52, fit(summary.result(), 71));
    text(stream, REGULAR, 10, INK, x + 20, y + height - 77, fit(summary.action(), 85));
    text(stream, REGULAR, 9, MUTED, x + 20, y + height - 102, fit(summary.detail(), 88));
  }

  private void drawCover(PDDocument document, JsonNode root, PDImageXObject image) throws IOException {
    var page = new PDPage(PDRectangle.A4); document.addPage(page);
    try (var stream = new PDPageContentStream(document, page)) {
      if (image != null) {
        var opacity = new PDExtendedGraphicsState(); opacity.setNonStrokingAlphaConstant(0.30f); stream.setGraphicsStateParameters(opacity); stream.drawImage(image, 0, 0, W, H);
        var clear = new PDExtendedGraphicsState(); clear.setNonStrokingAlphaConstant(1f); stream.setGraphicsStateParameters(clear);
      }
      var overlay = new PDExtendedGraphicsState(); overlay.setNonStrokingAlphaConstant(image == null ? 1f : 0.82f); stream.setGraphicsStateParameters(overlay); fill(stream, GREEN, 0, 0, W, H);
      var clear = new PDExtendedGraphicsState(); clear.setNonStrokingAlphaConstant(1f); stream.setGraphicsStateParameters(clear);
      stream.setStrokingColor(new Color(142, 205, 105, 170)); stream.setLineWidth(2.2f);
      for (int i = 0; i < 6; i++) { float y = 120 + i * 44; stream.moveTo(0, y); stream.curveTo(135, y + 36, 320, y - 30, W, y + 18); stream.stroke(); }
      text(stream, BOLD, 12, LIME, M, H - 70, "ARD AL KHAIR  /  AGRICULTURE INTELLIGENTE");
      text(stream, BOLD, 31, Color.WHITE, M, H - 165, "RAPPORT DE"); text(stream, BOLD, 31, Color.WHITE, M, H - 202, "DIAGNOSTIC");
      text(stream, REGULAR, 12, new Color(232, 245, 235), M, H - 236, "Analyse de plante - resultat du modele et validation humaine");
      pill(stream, resultStatus(root), M, H - 292, 290, 30, diseaseTone(root));
      info(stream, "CULTURE", crop(root), M, H - 390, 150); info(stream, "RESULTAT DU MODELE", disease(root), M + 168, H - 390, 190); info(stream, "AVIS HUMAIN", humanDecision(root), M + 376, H - 390, 135);
      summaryCard(stream, diseaseSummary(root), M, 220, W - 2 * M, 142);
      text(stream, REGULAR, 8, new Color(198, 223, 203), M, 38, "Lisez la conclusion et l'avis humain avant toute decision agricole.");
    }
  }

  private void drawDetails(PDDocument document, JsonNode root, PDImageXObject image) throws IOException {
    var page = new PDPage(PDRectangle.A4); document.addPage(page);
    try (var stream = new PDPageContentStream(document, page)) {
      fill(stream, GREEN, 0, H - 64, W, 64); text(stream, BOLD, 16, Color.WHITE, M, H - 39, "ARD AL KHAIR"); text(stream, REGULAR, 8, new Color(215, 239, 220), W - 180, H - 37, "RAPPORT DE DIAGNOSTIC");
      text(stream, BOLD, 19, GREEN, M, H - 100, "Details de l'analyse"); text(stream, REGULAR, 9, MUTED, M, H - 119, "Informations du diagnostic enregistre");
      float y = H - 150;
      table(stream, M, y, W - 2 * M, 24, List.of("CHAMP", "VALEUR"), List.of(
          List.of("Date et heure", generatedAt(root)),
          List.of("Exploitation", first(root, "farmName", "farm")), List.of("Parcelle", first(root, "parcelName", "record.parcelName", "plot")),
          List.of("Culture", crop(root)), List.of("Modele", model(root))));
      y = 486; text(stream, BOLD, 14, GREEN, M, y, "Resultat du modele"); y -= 25;
      table(stream, M, y, W - 2 * M, 20, List.of("INDICATEUR", "RESULTAT"), List.of(
          List.of("Maladie / classe principale", disease(root)), List.of("Confiance du modele", confidence(root)), List.of("Statut", resultStatus(root)),
          List.of("Decision humaine", humanDecision(root)), List.of("Message", message(root))));
      y = 315; text(stream, BOLD, 14, GREEN, M, y, "Autres hypotheses du modele"); y -= 25;
      table(stream, M, y, W - 2 * M, 20, List.of("RANG", "MALADIE / CLASSE", "SCORE"), topThree(root)); y = 192;
      if (image != null) { text(stream, BOLD, 14, GREEN, M, y, "Image originale"); stream.drawImage(image, M, y - 118, 198, 100); text(stream, REGULAR, 8, MUTED, M, y - 128, first(root, "image", "record.imageFilename", "imageFilename")); }
      fill(stream, PALE, 278, 94, 275, 112);
      var note = first(root, "record.humanNote");
      text(stream, BOLD, 11, GREEN, 294, 182, "Explication de la decision");
      var noteLines = lines("-".equals(note) ? "Aucune explication humaine n'est encore renseignee." : note, 47, 4);
      for (int i = 0; i < noteLines.size(); i++) text(stream, REGULAR, 8, INK, 294, 164 - i * 16, noteLines.get(i));
      stream.setStrokingColor(new Color(210, 225, 214)); stream.moveTo(M, 54); stream.lineTo(W - M, 54); stream.stroke(); text(stream, REGULAR, 8, MUTED, M, 36, "ARD AL KHAIR - historique metier - rapport en lecture seule"); text(stream, REGULAR, 8, MUTED, W - 80, 36, "Page 2 / 2");
    }
  }

  private List<List<String>> topThree(JsonNode root) {
    var result = result(root); var candidates = new ArrayList<JsonNode>(); if (result.path("resultat_principal").isObject()) candidates.add(result.path("resultat_principal")); result.path("resultats_secondaires").forEach(candidates::add);
    candidates.sort(Comparator.comparingDouble((JsonNode n) -> -n.path("score").asDouble(0))); var rows = new ArrayList<List<String>>();
    for (int i = 0; i < Math.min(3, candidates.size()); i++) { var n = candidates.get(i); rows.add(List.of(String.valueOf(i + 1), first(n, "maladie", "classe"), percent(n.path("score").asDouble(0)))); }
    while (rows.size() < 3) rows.add(List.of(String.valueOf(rows.size() + 1), "Hypothese indisponible", "-")); return rows;
  }
  private JsonNode parse(String body) { try { return body == null || body.isBlank() ? mapper.createObjectNode() : mapper.readTree(body); } catch (Exception ignored) { return mapper.createObjectNode(); } }
  private JsonNode result(JsonNode root) { var prediction = root.path("prediction"); var raw = prediction.path("result"); if (raw.isTextual()) try { return mapper.readTree(raw.asText()); } catch (Exception ignored) { return mapper.createObjectNode(); } return raw.isObject() ? raw : prediction.isObject() ? prediction : mapper.createObjectNode(); }
  private String crop(JsonNode root) { return first(root, "culture", "record.culture", "prediction.culture", "prediction.result.culture"); }
  private String disease(JsonNode root) { var r = result(root); var p = r.path("resultat_principal"); if (p.isObject() && !p.path("maladie").asText("").isBlank()) return first(p, "maladie", "classe"); var second = r.path("resultats_secondaires"); return second.isArray() && second.size() > 0 ? first(second.get(0), "maladie", "classe") : "Resultat indisponible"; }
  private String confidence(JsonNode root) { var r = result(root); var score = r.path("resultat_principal").path("score"); if (!score.isNumber()) score = r.path("score"); return score.isNumber() ? percent(score.asDouble()) : "-"; }
  private String resultStatus(JsonNode root) { var decision = root.path("record").path("humanDecision").asText(""); if (!decision.isBlank()) return decision.equals("CONFIRMED") ? "Confirme par un humain" : "Rejete par un humain"; return "Resultat indisponible".equals(disease(root)) ? "En attente de donnees" : "Diagnostic propose - validation requise"; }
  private String humanDecision(JsonNode root) { var d = root.path("record").path("humanDecision").asText(""); return d.isBlank() ? "Non renseignee" : (d.equals("CONFIRMED") ? "Confirme" : "Rejete"); }
  private String message(JsonNode root) { var value = first(result(root), "message"); return value.equals("-") ? "Verification humaine requise avant decision" : value; }
  private String model(JsonNode root) { return first(root, "model", "record.modelVersion", "prediction.modelVersion", "prediction.result.version_modele"); }
  private String inference(JsonNode root) { var ms = result(root).path("tracabilite").path("duree_ms"); return ms.isNumber() ? String.format("%.0f ms", ms.asDouble()) : "Non renseignee"; }
  private String generatedAt(JsonNode root) { var value = first(root, "generatedAt", "record.createdAt"); return value.equals("-") ? DateTimeFormatter.ISO_INSTANT.format(Instant.now()) : value; }
  private String first(JsonNode root, String... paths) { for (var path : paths) { var n = root; for (var part : path.split("\\.")) n = n.path(part); if (!n.isMissingNode() && !n.isNull() && !n.asText("").isBlank()) return n.asText(); } return "-"; }
  private static String percent(double value) { return String.format("%.1f %%", value * 100); }

  private static PDImageXObject image(String dataUrl, PDDocument document) throws IOException { if (dataUrl == null || !dataUrl.startsWith("data:image/")) return null; try { int comma = dataUrl.indexOf(','); var source = ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(dataUrl.substring(comma + 1)))); if (source == null) return null; int max = 1200; float scale = Math.min(1f, max / (float)Math.max(source.getWidth(), source.getHeight())); int width = Math.max(1, Math.round(source.getWidth() * scale)), height = Math.max(1, Math.round(source.getHeight() * scale)); var scaled = new java.awt.image.BufferedImage(width, height, java.awt.image.BufferedImage.TYPE_INT_RGB); Graphics2D graphics = scaled.createGraphics(); graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR); graphics.drawImage(source, 0, 0, width, height, null); graphics.dispose(); var bytes = new ByteArrayOutputStream(); ImageIO.write(scaled, "jpg", bytes); return PDImageXObject.createFromByteArray(document, bytes.toByteArray(), "plant"); } catch (IllegalArgumentException ignored) { return null; } }
  private static void table(PDPageContentStream s, float x, float y, float width, float rowHeight, List<String> headers, List<List<String>> rows) throws IOException { float[] proportions = headers.size() == 3 ? new float[]{.12f,.64f,.24f} : new float[]{.38f,.62f}; float total = rowHeight * (rows.size() + 1); fill(s, PALE, x, y - total + rowHeight, width, total); fill(s, GREEN, x, y, width, rowHeight); float current = x; for (int i = 0; i < headers.size(); i++) { text(s, BOLD, 8, Color.WHITE, current + 8, y + 8, headers.get(i)); current += width * proportions[i]; } for (int r = 0; r < rows.size(); r++) { float rowY = y - rowHeight * (r + 1); if (r % 2 == 1) fill(s, new Color(249,252,249), x, rowY, width, rowHeight); current = x; for (int c = 0; c < headers.size(); c++) { text(s, REGULAR, 8, INK, current + 8, rowY + 8, fit(rows.get(r).get(c), c == 1 ? 55 : 28)); current += width * proportions[c]; } } s.setStrokingColor(new Color(215, 229, 217)); s.setLineWidth(.6f); s.addRect(x, y - total, width, total); s.stroke(); }
  private static void info(PDPageContentStream s, String label, String value, float x, float y, float width) throws IOException { fill(s, new Color(248,252,247), x, y - 62, width, 54); text(s, BOLD, 8, LIME, x + 10, y - 26, label); text(s, BOLD, 12, GREEN, x + 10, y - 46, fit(value, 24)); }
  private static void pill(PDPageContentStream s, String value, float x, float y, float width, float height, Color tone) throws IOException { fill(s, tone, x, y - height, width, height); text(s, BOLD, 9, INK, x + 12, y - 19, fit(value, 42)); }
  private static void fill(PDPageContentStream s, Color color, float x, float y, float width, float height) throws IOException { s.setNonStrokingColor(color); s.addRect(x, y, width, height); s.fill(); }
  private static void text(PDPageContentStream s, PDType1Font font, float size, Color color, float x, float y, String value) throws IOException { s.beginText(); s.setFont(font, size); s.setNonStrokingColor(color); s.newLineAtOffset(x, y); s.showText(safe(value)); s.endText(); }
  private static List<String> lines(String value, int width, int limit) {
    var words = safe(value).split("\\s+");
    var result = new ArrayList<String>();
    var current = new StringBuilder();
    for (int i = 0; i < words.length; i++) {
      var word = words[i];
      if (current.length() > 0 && current.length() + word.length() + 1 > width) {
        result.add(current.toString());
        current.setLength(0);
        if (result.size() == limit) {
          result.set(limit - 1, fit(result.get(limit - 1), width - 3) + "...");
          return result;
        }
      }
      if (current.length() > 0) current.append(' ');
      current.append(word);
    }
    if (current.length() > 0 && result.size() < limit) result.add(fit(current.toString(), width));
    return result;
  }
  private static String fit(String value, int max) { var v = safe(value); return v.length() <= max ? v : v.substring(0, Math.max(1, max - 3)) + "..."; }
  private static String safe(String value) { if (value == null) return "-"; return Normalizer.normalize(value, Normalizer.Form.NFD).replaceAll("\\p{M}", "").replace('\u2013','-').replace('\u2014','-').replaceAll("[^\\x20-\\x7E]", " "); }
}
