package ge.usltd.btu_classroom

import ge.usltd.btu_classroom.core.parsing.ParseResult
import ge.usltd.btu_classroom.core.parsing.SelectedCoursesParser
import org.junit.Assert.*
import org.junit.Test

class SelectedCreditsFooterTest {
  private val parser = SelectedCoursesParser()

  private fun page(english: Boolean, footer: String): String {
    val headings = if (english) listOf("", "Code", "Course Name", "Pts", "Min. Credit", "Credits")
      else listOf("", "კოდი", "კურსის დასახელება", "ქულა", "მინ. კრედ", "კრედ")
    val language = if (english) "en" else "ge"
    return """<div class="col-md-18"><fieldset><table><thead><tr>
      ${headings.joinToString("") { "<th>$it</th>" }}
      </tr></thead><tbody><tr><td></td><td>TEST</td>
      <td><a href="/$language/student/me/course/index/9001">Sample course</a></td>
      <td>35</td><td>3</td><td>6</td></tr>$footer</tbody></table></fieldset></div>"""
  }

  @Test fun recognizesExactObservedFooterInBothLanguages() {
    for ((english, label) in listOf(false to "სულ არჩეული კურსების კრედიტების ჯამი:", true to "Choosed credits total:")) {
      val result = parser.parse(page(english, """<tr><td></td><td colspan="4">$label</td><td>6</td></tr>"""))
      assertTrue(result is ParseResult.Success)
      val courses = (result as ParseResult.Success).data.courses
      assertEquals(1, courses.size)
      assertEquals(35.0, courses.single().score!!, 0.001)
      assertEquals(6.0, courses.single().credits!!, 0.001)
    }
  }

  @Test fun unknownMergedRowsAndInvalidTotalsRemainRejected() {
    for (row in listOf(
      """<tr><td></td><td colspan="4">Unknown</td><td>6</td></tr>""",
      """<tr><td></td><td colspan="4">Choosed credits total:</td><td>invalid</td></tr>""",
      """<tr><td></td><td colspan="4">Choosed credits total: <a href="/en/student/me/course/index/9002">Other</a></td><td>6</td></tr>"""
    )) assertTrue(parser.parse(page(true, row)) is ParseResult.UnsupportedStructure)
  }
}
