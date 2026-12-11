package ge.usltd.btu_classroom.core.portal

import ge.usltd.btu_classroom.core.network.BtuRoutes
import ge.usltd.btu_classroom.core.parsing.ParseResult
import org.jsoup.nodes.Document
import java.net.URI

/**
 * The unfiltered My Courses page has two leading status cells under a single
 * blank colspan=2 heading. Do not mix it with the selected-courses contract or
 * the unrelated course-registration tables on filtered pages.
 */
internal object AllCoursesParser {
  private val headings = listOf("კოდი", "კურსის დასახელება", "კრედიტის ტიპი", "ქულა", "მინ. კრედ", "კრედ")
  private val englishHeadings = listOf("Code", "Course Name", "Credit Type", "Pts", "Min. Credit", "Credits")
  private val columns = listOf("კურსის დასახელება", "კოდი", "კრედიტის ტიპი", "ქულა", "მინ. კრედ", "კრედ")
  private val coursePath = Regex("/ge/student/me/course/index/\\d+/?")

  fun parse(document: Document): ParseResult<PortalContent> {
    val main = document.selectFirst(".col-md-18") ?: return unsupported("All-courses content was not found")
    val tables = main.select("table").filter { table ->
      val header = table.select("thead > tr").singleOrNull() ?: return@filter false
      val cells = PortalMarkup.cells(header)
      if (cells.size != 7 || cells.first().text().isNotBlank() ||
        cells.first().attr("colspan") != "2" ||
        cells.first().hasAttr("rowspan") ||
        PortalMarkup.hasMergedCells(cells.drop(1))
      ) return@filter false
      val names = cells.drop(1).map { PortalMarkup.normalize(it.text()) }
      names == headings || names == englishHeadings
    }
    val table = tables.singleOrNull() ?: return unsupported("All-courses table was not found or is ambiguous")
    val body = table.select("tbody").singleOrNull() ?: return unsupported("All-courses rows were not found")
    val rows = mutableListOf<PortalRow>()
    for (row in body.children().filter { it.tagName() == "tr" }) {
      val cells = PortalMarkup.cells(row)
      if (cells.size != 8 || PortalMarkup.hasMergedCells(cells)) {
        return unsupported("All-courses row structure changed")
      }
      val titleCell = cells[3]
      val anchor = titleCell.select("a[href]").singleOrNull()
        ?: return unsupported("All-courses row lacks a unique course link")
      val title = PortalMarkup.normalize(anchor.text())
      val code = PortalMarkup.normalize(cells[2].text())
      val link = verifiedCourseUrl(anchor.attr("href"))
      if (title.isBlank() || code.isBlank() || link == null) {
        return unsupported("All-courses row has invalid course identity")
      }
      val values = listOf(title, code) + cells.drop(4).map { PortalMarkup.normalize(it.text()) }
      rows += PortalRow(values, listOf(PortalLink(title, link)))
    }
    if (rows.isEmpty()) return ParseResult.Empty
    return ParseResult.Success(PortalContent(
      title = "ჩემი კურსები",
      sections = listOf(PortalSection(columns = columns, rows = rows)),
    ))
  }

  fun verifiedCourseUrl(href: String): String? {
    val url = BtuRoutes.resolveSafeBtuUrl(href) ?: return null
    val uri = URI(url)
    if (uri.rawQuery != null) return null
    val path = BtuRoutes.canonicalLocalePath(uri.rawPath ?: return null)
    return (BtuRoutes.BASE_ORIGIN + path.trimEnd('/')).takeIf { coursePath.matches(path) }
  }

  private fun unsupported(reason: String) = ParseResult.UnsupportedStructure(reason)
}
