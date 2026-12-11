package ge.usltd.btu_classroom.core.portal

import ge.usltd.btu_classroom.core.parsing.ParseResult
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** Whitelists academic summary fields and parses observed transcript section types. */
internal object AcademicCardParser {
  fun parse(document: Document): ParseResult<PortalContent> {
    val main = document.selectFirst(".col-md-18") ?: return unsupported("Academic record content was not found")
    val tables = main.select("table.table_custom").filter { table ->
      table.select("tbody > tr").any { isTranscriptHeading(cells(it).map { cell -> normalize(cell.text()) }) }
    }
    if (tables.size != 1) return unsupported("Academic transcript headings changed or are ambiguous")
    val table = tables.single()
    val fields = linkedMapOf<String, PortalField>()
    val sections = mutableListOf<PortalSection>()
    var transcriptStarted = false
    var semester: String? = null
    var semesterRows = mutableListOf<PortalRow>()
    fun finishSemester() {
      semester?.let { title ->
        sections += PortalSection(title = title, columns = TRANSCRIPT_HEADINGS, rows = semesterRows.toList())
      }
      semesterRows = mutableListOf()
    }

    for (row in table.select("tbody > tr")) {
      val rowCells = cells(row)
      val values = rowCells.map { normalize(it.text()) }
      if (values.isEmpty() || values.all(String::isBlank)) continue
      if (isTranscriptHeading(values)) {
        if (transcriptStarted || hasMergedCells(rowCells)) return unsupported("Academic transcript headings repeated or changed")
        transcriptStarted = true
        continue
      }
      if (!transcriptStarted) {
        val label = PortalMarkup.label(values.first())
        if (label in ACADEMIC_FIELDS) {
          if (values.size < 2 || label in fields) return unsupported("Academic summary fields changed")
          fields[label] = PortalField(label, values[1])
        }
        continue
      }
      if (rowCells.size != 4 || hasMergedCells(rowCells)) return unsupported("Academic transcript row structure changed")
      if (values[0].isBlank() && values[1].isNotBlank() && values[2].isBlank() && values[3].isBlank()) {
        val label = PortalMarkup.label(values[1])
        val section = PortalMarkup.semester(values[1]) ?: label.takeIf { it in SPECIAL_SECTIONS }
          ?: return unsupported("Unrecognized academic transcript section")
        finishSemester()
        semester = section
        continue
      }
      if (values[0].isBlank() && values[1].isBlank() && values[3].isBlank() &&
        DECIMAL.matches(values[2]) && rowCells[2].selectFirst("b") != null
      ) continue
      // The observed admitted-credit section can contain a blank course name.
      // Ordinary semester and English-level rows still require a nonempty title.
      if (semester == null || !COURSE_INDEX.matches(values[0]) ||
        (values[1].isBlank() && semester != ADMITTED_CREDITS) ||
        !isAcademicNumber(values[2]) || !isAcademicScore(values[3])
      ) return unsupported("Academic transcript course data changed")
      semesterRows += PortalRow(values)
    }
    if (!transcriptStarted || semester == null) return unsupported("Academic transcript has no recognized sections")
    finishSemester()
    return ParseResult.Success(
      PortalContent(title = "სასწავლო ბარათი", fields = fields.values.toList(), sections = sections),
    )
  }

  private fun isTranscriptHeading(values: List<String>): Boolean =
    values.size == 4 && values[0].isBlank() && values.drop(1).map(PortalMarkup::label) == TRANSCRIPT_HEADINGS.drop(1)

  private fun isAcademicNumber(value: String): Boolean = value in MISSING_VALUES || DECIMAL.matches(value)

  private fun isAcademicScore(value: String): Boolean = isAcademicNumber(value) || value in GRADE_LETTERS


  private fun cells(row: Element) = PortalMarkup.cells(row)
  private fun hasMergedCells(cells: List<Element>) = PortalMarkup.hasMergedCells(cells)
  private fun normalize(value: String) = PortalMarkup.normalize(value)
  private fun unsupported(reason: String) = ParseResult.UnsupportedStructure(reason)

  private val TRANSCRIPT_HEADINGS = listOf("#", "კურსის დასახელება", "კრედიტი", "ქულა")
  private val ACADEMIC_FIELDS = setOf("ძირითადი სპეციალობა", "დამატებითი სპეციალობა", "საშუალო ქულა", "GPA")
  private const val ADMITTED_CREDITS = "აღიარებული კრედიტები"
  private val SPECIAL_SECTIONS = setOf("ინგლისური ენის დონე", ADMITTED_CREDITS)
  private val DECIMAL = Regex("\\d+(?:[.,]\\d+)?")
  private val COURSE_INDEX = Regex("[1-9]\\d*")
  private val MISSING_VALUES = setOf("", "-", "—", "–", "N/A", "n/a")
  private val GRADE_LETTERS = setOf("A", "B", "C", "D", "E", "FX", "F")
}
