package ge.usltd.btu_classroom

import ge.usltd.btu_classroom.core.parsing.ParseResult
import ge.usltd.btu_classroom.core.portal.PortalModule
import ge.usltd.btu_classroom.core.portal.PortalPageParser
import org.junit.Assert.*
import org.junit.Test

class AllCoursesParserTest {
  private val parser = PortalPageParser()
  private val header = "<tr><th colspan='2'></th><th>Code</th><th>Course Name</th><th>Credit Type</th><th>Pts</th><th>Min. Credit</th><th>Credits</th></tr>"
  private val row = "<tr><td></td><td class='text-success'></td><td>TEST</td><td><a href='/en/student/me/course/index/9001'>Sample course</a></td><td>Mandatory</td><td></td><td>3</td><td>6</td></tr>"

  private fun html(rows: String, headings: String = header) =
    "<div class='col-md-18'><fieldset><legend>My Courses</legend><table><thead>$headings</thead><tbody>$rows</tbody></table></fieldset></div>"

  @Test fun englishAllCoursesPreserveBlankScoreAndValidateCourseLink() {
    val result = parser.parse(PortalModule.ALL_COURSES, html(row))
    assertTrue(result is ParseResult.Success)
    val content = (result as ParseResult.Success).data
    val course = content.sections.single().rows.single()
    assertEquals(listOf("Sample course", "TEST", "Mandatory", "", "3", "6"), course.values)
    assertEquals("https://classroom.btu.edu.ge/ge/student/me/course/index/9001", course.links.single().url)
  }

  @Test fun georgianAllCoursesUseTheSameColumnContract() {
    val ge = "<tr><th colspan='2'></th><th>კოდი</th><th>კურსის დასახელება</th><th>კრედიტის ტიპი</th><th>ქულა</th><th>მინ. კრედ</th><th>კრედ</th></tr>"
    assertTrue(parser.parse(PortalModule.ALL_COURSES, html(row.replace("/en/", "/ge/"), ge)) is ParseResult.Success)
  }

  @Test fun validEmptyTableIsNotAnUnknownResponse() {
    assertEquals(ParseResult.Empty, parser.parse(PortalModule.ALL_COURSES, html("")))
    assertTrue(parser.parse(PortalModule.ALL_COURSES, html("", header.replace("Credit Type", "Unknown"))) is ParseResult.UnsupportedStructure)
  }

  @Test fun malformedOrMutationLinksRejectTheSnapshot() {
    assertTrue(parser.parse(PortalModule.ALL_COURSES, html(row.replace("/course/index/", "/course/register/"))) is ParseResult.UnsupportedStructure)
    assertTrue(parser.parse(PortalModule.ALL_COURSES, html(row.replace("'/en/", "'https://example.org/en/"))) is ParseResult.UnsupportedStructure)
    assertTrue(parser.parse(PortalModule.ALL_COURSES, html(row.replace("<td>6</td>", ""))) is ParseResult.UnsupportedStructure)
  }
}
