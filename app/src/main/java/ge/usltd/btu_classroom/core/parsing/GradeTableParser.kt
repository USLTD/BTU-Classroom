package ge.usltd.btu_classroom.core.parsing

import org.jsoup.nodes.Element

/**
 * Parses the course's published assessment rows in source order. Component names,
 * count, thresholds, status indicators and score availability may vary per course.
 * Never synthesize missing assessment rows or calculate the university total.
 */
internal object GradeTableParser {
  fun recognizes(table: Element): Boolean {
    if ((sequenceOf(table) + table.parents().asSequence()).any {
        it.hasClass("grades") || it.hasClass("grade-components") || it.hasAttr("data-grades")
      }
    ) return true
    val headerCells = table.select("thead tr").lastOrNull()?.select("> th, > td")
      ?: table.selectFirst("tr")?.select("> th")
      ?: return false
    if (headerCells.size < 2 && table.selectFirst("thead") == null) return false
    val headerText = headerCells.joinToString(" ") { it.text().lowercase() }
    return listOf("კომპონენტ", "component", "შეფასებ", "activity", "category", "ქულ", "score", "grade")
      .any { headerText.contains(it) }
  }

  data class GradeSnapshot(
    val present: Boolean,
    val components: List<ParsedGradeComponent>,
    val totalScore: Double?,
  )

  fun parse(doc: Element): ParseResult<GradeSnapshot> {
    val components = mutableListOf<ParsedGradeComponent>()
    var hasGradeTable = false
    var totalScore: Double? = null
    for (table in doc.select("table")) {
      if (!recognizes(table)) continue
      hasGradeTable = true
      val headerRow = table.select("thead tr").lastOrNull() ?: table.selectFirst("tr")
        ?: return ParseResult.UnsupportedStructure("Course grade table has no column headings")
      val headerCells = headerRow.select("> th, > td")
      if (headerCells.any { it.hasUnsupportedSpan() }) {
        return ParseResult.UnsupportedStructure("Course grade headings contain unsupported merged columns")
      }

      var nameIdx: Int? = null
      var scoreIdx: Int? = null
      var maxIdx: Int? = null
      var noteIdx: Int? = null

      headerCells.forEachIndexed { idx, cell ->
        val h = cell.text().trim().lowercase()
        when {
          nameIdx == null && (h.contains("კომპონენტ") || h.contains("კრიტერიუმ") || h.contains("დასახელებ") || h.contains("აქტივობ") || h.contains("component") || h.contains("category") || h.contains("name") || h.contains("activity")) ->
            nameIdx = idx
          maxIdx == null && (h.contains("მაქს") || h.contains("max") || h.contains("limit")) ->
            maxIdx = idx
          scoreIdx == null && (h.contains("ქულ") || h.contains("შეფასებ") || h.contains("score") || h.contains("earned") || h == "evaluation" || h.contains("grade")) ->
            scoreIdx = idx
          noteIdx == null && (h.contains("შენიშვნ") || h.contains("კომენტარ") || h.contains("note") || h.contains("comment")) ->
            noteIdx = idx
        }
      }

      val requiredNameIdx = nameIdx
        ?: return ParseResult.UnsupportedStructure("Course grade table has no recognized component column")
      val requiredScoreIdx = scoreIdx
        ?: return ParseResult.UnsupportedStructure("Course grade table has no recognized score column")

      val rows = table.select("> tbody > tr, > tfoot > tr, > tr")
      for (row in rows) {
        if (row === headerRow) continue
        val cells = row.select("> td, > th")
        if (cells.size != headerCells.size || cells.any { it.hasUnsupportedSpan() }) {
          return ParseResult.UnsupportedStructure("Course grade table contains incomplete or merged rows")
        }
        val name = cells[requiredNameIdx].text().trim().ifBlank { null }
          ?: return ParseResult.UnsupportedStructure("Course grade table contains an unnamed component")
        val rawScore = cells[requiredScoreIdx].text().trim()
        val earned = parseGradeNumber(rawScore)
        val normalizedName = name.trim().trimEnd(':').lowercase()
        if (normalizedName in TOTAL_LABELS) {
          if (rawScore.isNotBlank() && earned == null && !isMissingScore(rawScore)) {
            return ParseResult.UnsupportedStructure("Course total contains an unsupported score value")
          }
          if (earned != null && totalScore != null && earned != totalScore) {
            return ParseResult.UnsupportedStructure("Course grade tables report conflicting totals")
          }
          if (earned != null) totalScore = earned
          continue
        }
        if (normalizedName in CREDIT_LABELS) continue
        if (earned == null && !isMissingScore(rawScore) && rawScore !in STATUS_VALUES) {
          return ParseResult.UnsupportedStructure("Course grade table contains an unsupported score value")
        }
        val rawMax = maxIdx?.let { cells[it].text().trim() }
        val columnMax = rawMax?.let(::parseGradeNumber)
        if (rawMax != null && columnMax == null && !isMissingScore(rawMax)) {
          return ParseResult.UnsupportedStructure("Course grade table contains an unsupported maximum")
        }
        // Limits are optional and supplied by the university, not derived from
        // a fixed course template. Preserve the full published component name.
        val labelMax = MAX_IN_LABEL.find(name)?.groupValues?.get(1)?.let(::parseGradeNumber)
        if (columnMax != null && labelMax != null && columnMax != labelMax) {
          return ParseResult.UnsupportedStructure("Course grade row reports conflicting maximums")
        }
        val max = columnMax ?: labelMax
        val explicitNotes = noteIdx?.let { cells[it].text().trim().ifBlank { null } }
        val statusNotes = rawScore.takeIf { it in STATUS_VALUES }
        val notes = listOfNotNull(explicitNotes, statusNotes).joinToString(" · ").ifBlank { null }
        components.add(
          ParsedGradeComponent(
            categoryName = name,
            score = earned,
            maxScore = max,
            notes = notes,
          ),
        )
      }
    }
    return ParseResult.Success(GradeSnapshot(present = hasGradeTable, components = components, totalScore = totalScore))
  }

  private fun Element.hasUnsupportedSpan(): Boolean =
    (hasAttr("colspan") && attr("colspan").toIntOrNull() != 1) ||
      (hasAttr("rowspan") && attr("rowspan").toIntOrNull() != 1)

  private fun parseGradeNumber(raw: String): Double? =
    raw.trim().takeIf { SCORE_NUMBER.matches(it) }?.replace(',', '.')?.toDoubleOrNull()?.takeIf(Double::isFinite)

  private fun isMissingScore(raw: String): Boolean = raw.isBlank() ||
    raw.lowercase() in setOf("-", "—", "–", "n/a", "none", "ungraded", "pending", "not graded") ||
    raw.contains("შეუფასებ", ignoreCase = true)

  private val SCORE_NUMBER = Regex("[+-]?\\d+(?:[.,]\\d+)?")
  private val MAX_IN_LABEL = Regex("(?:max\\.?|მაქს\\.?)[\\s.:]*(\\d+(?:[.,]\\d+)?)", RegexOption.IGNORE_CASE)
  private val TOTAL_LABELS = setOf("სულ", "ჯამური ქულა", "total", "total score")
  private val CREDIT_LABELS = setOf("კრედიტი", "კრედიტები", "credit", "credits")
  private val STATUS_VALUES = setOf("✘", "✗", "✓", "✔", "×", "დიახ", "არა", "Yes", "No", "yes", "no")
}
