package ge.usltd.btu_classroom

import ge.usltd.btu_classroom.core.parsing.CourseDetailParser
import ge.usltd.btu_classroom.core.parsing.ParseResult
import ge.usltd.btu_classroom.core.parsing.ParsedCourseDetail
import org.junit.Assert.*
import org.junit.Test

class VariableAssessmentParserTest {
  private val parser = CourseDetailParser()

  private fun scores(rows: String, headings: String = "<th>Assessment Components</th><th>Evaluation</th>"): String =
    "<div class='col-md-18'><fieldset><legend>Sample course</legend><table><thead><tr>$headings</tr></thead><tbody>$rows</tbody></table></fieldset></div>"

  private fun parse(html: String): ParsedCourseDetail {
    val result = parser.parseScores(html)
    assertTrue(result is ParseResult.Success)
    return (result as ParseResult.Success).data
  }

  @Test fun courseWithoutExamsDoesNotAcquireInventedExamRows() {
    val detail = parse(scores("""
      <tr><td>Portfolio (max. 60)</td><td>48</td></tr>
      <tr><td>Project demonstration (max. 40)</td><td></td></tr>
      <tr><td>Total</td><td>48</td></tr>
    """.trimIndent()))
    assertEquals(listOf("Portfolio (max. 60)", "Project demonstration (max. 40)"), detail.gradeComponents.map { it.categoryName })
    assertEquals(60.0, detail.gradeComponents[0].maxScore)
    assertNull(detail.gradeComponents[1].score)
    assertEquals(48.0, detail.totalScore)
  }

  @Test fun duplicateNamesAndArbitraryOrderArePreservedWithoutAssumedLimits() {
    val detail = parse(scores("""
      <tr><td>Field work</td><td>2</td></tr>
      <tr><td>Field work</td><td>0</td></tr>
      <tr><td>Participation</td><td></td></tr>
    """.trimIndent()))
    assertEquals(listOf("Field work", "Field work", "Participation"), detail.gradeComponents.map { it.categoryName })
    assertTrue(detail.gradeComponents.all { it.maxScore == null })
    assertEquals(0.0, detail.gradeComponents[1].score)
    assertNull(detail.gradeComponents[2].score)
    assertNull(detail.totalScore)
  }

  @Test fun retakeAndOrdinaryEvaluationAreNotSummedToInventATotal() {
    val detail = parse(scores("""
      <tr><td>Final evaluation (min. 10, max. 40)</td><td>20</td></tr>
      <tr><td>Remediation exam (min. 10, max. 40)</td><td>32</td></tr>
      <tr><td>Total</td><td>72</td></tr>
    """.trimIndent()))
    assertEquals(2, detail.gradeComponents.size)
    assertEquals(72.0, detail.totalScore)
  }

  @Test fun explicitMaximumColumnAndLabelMustNotConflict() {
    val html = scores("<tr><td>Project (max. 60)</td><td>40</td><td>50</td></tr>",
      "<th>Assessment Components</th><th>Evaluation</th><th>Maximum</th>")
    assertTrue(parser.parseScores(html) is ParseResult.UnsupportedStructure)
  }
}
