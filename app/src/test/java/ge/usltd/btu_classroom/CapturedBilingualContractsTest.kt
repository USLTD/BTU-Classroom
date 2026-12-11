package ge.usltd.btu_classroom

import ge.usltd.btu_classroom.core.network.ResponseClassifier
import ge.usltd.btu_classroom.core.parsing.CourseDetailParser
import ge.usltd.btu_classroom.core.parsing.ParseResult
import ge.usltd.btu_classroom.core.parsing.SelectedCoursesParser
import ge.usltd.btu_classroom.core.portal.PortalModule
import ge.usltd.btu_classroom.core.portal.PortalPageParser
import ge.usltd.btu_classroom.core.schedule.WeeklyScheduleParser
import org.junit.Assert.*
import org.junit.Test

/**
 * Synthetic fixtures reproduce the observed December 10–11 portal structures,
 * not the contents of a real student's account.
 */
class CapturedBilingualContractsTest {
  private val portal = PortalPageParser()
  private fun fixture(name: String): String =
    requireNotNull(javaClass.getResource("/fixtures/capture-$name.html")).readText()

  private fun <T> success(result: ParseResult<T>): T {
    assertTrue("Expected a complete snapshot, got ${result::class.simpleName}", result is ParseResult.Success)
    return (result as ParseResult.Success<T>).data
  }

  @Test fun englishCoursesRecognizePtsAndCanonicalizeValidatedDetailLinks() {
    val html = fixture("courses-en")
    assertTrue(ResponseClassifier.hasAuthenticatedCoursesEvidence(html))
    val courses = success(SelectedCoursesParser().parse(html)).courses
    assertEquals(2, courses.size)
    assertEquals(42.5, courses.first().score!!, 0.001)
    assertNull(courses.last().score)
    assertEquals("/ge/student/me/course/index/9001", courses.first().detailPath)
    assertEquals("9001", courses.first().courseId)
  }

  @Test fun englishScheduleRecognizesObservedTerminology() {
    val entries = success(WeeklyScheduleParser().parse(fixture("schedule-en")))
    assertEquals(1, entries.size)
    assertEquals(1, entries.single().dayOfWeek)
    assertEquals("A-01", entries.single().room)
    assertEquals("Sample teacher", entries.single().lecturers)
  }

  @Test fun englishScoresPreserveMissingGradesEligibilityAndExplicitMaximum() {
    val detail = success(CourseDetailParser().parseScores(fixture("scores-en")))
    assertEquals(42.5, detail.totalScore!!, 0.001)
    assertEquals("/ge/student/me/course/scores/9001/47", detail.scoresPath)
    assertEquals("/ge/student/me/course/files/9001/47", detail.filesPath)
    assertEquals(5.0, detail.gradeComponents.first().maxScore!!, 0.001)
    assertNull(detail.gradeComponents[1].score)
    val eligibility = detail.gradeComponents.single { it.categoryName == "Right to Sit the Final Exam" }
    assertNull(eligibility.score)
    assertEquals("✔", eligibility.notes)
    assertFalse(detail.gradeComponents.any { it.categoryName == "Credits" })
  }

  @Test fun englishFilesRecognizeLecturerHeadingAndExcludeComposeLink() {
    val resources = success(CourseDetailParser().parseResourcesPage(fixture("files-en")))
    assertEquals(1, resources.size)
    assertEquals("https://classroom.btu.edu.ge/uploads/9001/9002.docx", resources.single().url)
  }

  @Test fun explicitEmptyNoticeIsScopedAndBilingual() {
    for (notice in listOf("ინფორმაცია არ მოიძებნა", "Information not found")) {
      for (module in listOf(PortalModule.EXAMS, PortalModule.REMAINING)) {
        assertEquals(ParseResult.Empty, portal.parse(module, "<div class='col-md-18'>$notice</div>"))
        assertTrue(portal.parse(module, "<aside>$notice</aside><div class='col-md-18'>Unknown</div>") is ParseResult.UnsupportedStructure)
      }
    }
  }

  @Test fun programOnlyAcceptsDisabledMajorFields() {
    val html = fixture("program-en")
    val fields = success(portal.parse(PortalModule.PROGRAM, html)).fields
    assertEquals(listOf("ფაკულტეტი", "პროგრამა"), fields.map { it.label })
    assertEquals(listOf("Sample faculty", "Sample programme"), fields.map { it.value })
    assertTrue(portal.parse(PortalModule.PROGRAM, html.replace("disabled", "")) is ParseResult.UnsupportedStructure)
  }

  @Test fun englishAcademicCardSupportsNonSemesterSectionsWithoutLeakingIdentifiers() {
    val content = success(portal.parse(PortalModule.ACADEMIC_CARD, fixture("card-en")))
    assertEquals(listOf("2025-2026 წლის შემოდგომის სემესტრი", "ინგლისური ენის დონე", "აღიარებული კრედიტები"),
      content.sections.map { it.title })
    assertEquals("", content.sections.last().rows.single().values[1])
    assertEquals("Sample degree", content.fields.single { it.label == "ძირითადი სპეციალობა" }.value)
    assertFalse(content.toString().contains("SYNTHETIC-PRIVATE-ID"))
  }

  @Test fun ordinarySemesterStillRejectsMissingCourseTitle() {
    val html = fixture("card-en").replace("Sample course", "")
    assertTrue(portal.parse(PortalModule.ACADEMIC_CARD, html) is ParseResult.UnsupportedStructure)
  }

  @Test fun englishStatementsKeepOnlyVerifiedReadOnlyLinks() {
    val content = success(portal.parse(PortalModule.STATEMENTS, fixture("statements-en")))
    assertEquals(listOf("https://classroom.btu.edu.ge/ge/student/me/statements/view/9001/47"),
      content.sections.single().rows.single().links.map { it.url })
  }

  @Test fun englishRatingUsesOfficialAverageLabel() {
    val content = success(portal.parse(PortalModule.RATING, fixture("rating-en")))
    assertEquals("75.5", content.fields.single().value)
    assertFalse(content.fields.single().label.contains("GPA", true))
  }
}
