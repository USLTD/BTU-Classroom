package ge.usltd.btu_classroom.feature.courses

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ge.usltd.btu_classroom.R
import ge.usltd.btu_classroom.design.theme.CampusMono
import ge.usltd.btu_classroom.core.database.entities.CourseWithEnrollment
import ge.usltd.btu_classroom.core.database.entities.SemesterEntity
import ge.usltd.btu_classroom.core.database.entities.SyncMetadataEntity
import ge.usltd.btu_classroom.core.parsing.ModuleCompatibilityEntry
import ge.usltd.btu_classroom.core.parsing.ModuleCompatibilityStatus
import ge.usltd.btu_classroom.design.components.EmptyStateCard
import ge.usltd.btu_classroom.design.components.FreshnessBanner
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CoursesScreen(
  semesters: List<SemesterEntity>,
  courses: List<CourseWithEnrollment>,
  syncMetadata: SyncMetadataEntity?,
  compatibility: ModuleCompatibilityEntry?,
  isSyncing: Boolean,
  isOffline: Boolean,
  onRefresh: () -> Unit,
  onCourseClick: (courseKey: String, courseId: String) -> Unit,
  modifier: Modifier = Modifier,
  onOpenAllCourses: (() -> Unit)? = null,
  officialGpa: String? = null,
) {
  var selectedSemesterKey by rememberSaveable { mutableStateOf<String?>(null) }
  var searchQuery by rememberSaveable { mutableStateOf("") }
  LaunchedEffect(semesters) {
    if (semesters.none { it.semesterKey == selectedSemesterKey }) selectedSemesterKey = null
  }

  val semesterCourses = if (selectedSemesterKey == null) {
    courses
  } else {
    courses.filter { it.course.semesterKey == selectedSemesterKey }
  }
  val filteredCourses = semesterCourses.filter {
    it.course.title.contains(searchQuery.trim(), ignoreCase = true) ||
      it.course.code.contains(searchQuery.trim(), ignoreCase = true)
  }

  PullToRefreshBox(
    isRefreshing = isSyncing,
    onRefresh = onRefresh,
    modifier = modifier.fillMaxSize(),
  ) {
    Box(
      modifier = Modifier.fillMaxSize(),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        modifier = Modifier
          .widthIn(max = 720.dp)
          .fillMaxSize()
          .testTag("courses_list"),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        val showCompatNotice = !isSyncing && compatibility != null &&
          compatibility.status in setOf(
            ModuleCompatibilityStatus.TEMPORARILY_UNAVAILABLE,
            ModuleCompatibilityStatus.PARSER_UPDATE_REQUIRED,
            ModuleCompatibilityStatus.UNEXPECTED_HTML,
          )
        if (showCompatNotice) {
          item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              EmptyStateCard(
                icon = Icons.Filled.WarningAmber,
                title = stringResource(if (compatibility?.status == ModuleCompatibilityStatus.TEMPORARILY_UNAVAILABLE) R.string.courses_unavailable_title else R.string.courses_unsupported_title),
                message = stringResource(if (courses.isEmpty()) R.string.courses_refresh_no_cache else R.string.courses_refresh_cached),
                actionLabel = stringResource(R.string.action_retry),
                onAction = onRefresh,
              )
              compatibility?.let {
                Text(stringResource(R.string.courses_diagnostic_category, it.status.name),
                  modifier = Modifier.padding(horizontal = 8.dp),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              if (courses.isEmpty() && onOpenAllCourses != null) {
                TextButton(onClick = onOpenAllCourses, modifier = Modifier.testTag("courses_all_fallback")) {
                  Text(stringResource(R.string.academic_all_courses))
                  Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(18.dp))
                }
              }
            }
          }
        } else {
          item { FreshnessBanner(syncMetadata, isSyncing, isOffline, onRefresh) }
        }
        if (courses.isNotEmpty()) {
          item { SelectedCourseSummary(semesterCourses, officialGpa) }
          item {
            OutlinedTextField(
              value = searchQuery,
              onValueChange = { searchQuery = it },
              modifier = Modifier.fillMaxWidth().testTag("courses_search"),
              singleLine = true,
              placeholder = { Text(stringResource(R.string.courses_search_label)) },
              leadingIcon = { Icon(Icons.Default.Search, null) },
              trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                  IconButton(onClick = { searchQuery = "" }) {
                    Icon(Icons.Default.Close, stringResource(R.string.action_clear_search))
                  }
                }
              },
              shape = MaterialTheme.shapes.small,
            )
          }
          item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp),
              horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Text(stringResource(R.string.courses_count, filteredCourses.size, semesterCourses.size),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
              if (onOpenAllCourses != null) TextButton(onClick = onOpenAllCourses) {
                Text(stringResource(R.string.academic_all_courses))
              }
            }
          }
        }

        // Semester selector chips when multiple semesters exist
        if (semesters.size > 1) {
          item {
            LazyRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              item {
                FilterChip(
                  selected = selectedSemesterKey == null,
                  onClick = { selectedSemesterKey = null },
                  label = { Text(stringResource(R.string.courses_filter_all)) },
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("semester_chip_all"),
                )
              }
              items(semesters, key = { it.semesterKey }) { semester ->
                FilterChip(
                  selected = selectedSemesterKey == semester.semesterKey,
                  onClick = { selectedSemesterKey = semester.semesterKey },
                  label = { Text(semester.title) },
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("semester_chip_${semester.rawSemesterKey}"),
                )
              }
            }
          }
        }

        if (filteredCourses.isEmpty() && !showCompatNotice) {
          item {
            EmptyStateCard(
              icon = Icons.Filled.Book,
              title = stringResource(if (searchQuery.isNotEmpty()) R.string.courses_search_empty_title
                else if (syncMetadata?.lastSuccessAtMillis == null) R.string.courses_not_synced_title
                else R.string.courses_empty_title),
              message = stringResource(if (searchQuery.isNotEmpty()) R.string.courses_search_empty_body
                else if (syncMetadata?.lastSuccessAtMillis == null) R.string.courses_not_synced_body
                else R.string.courses_empty_body),
              actionLabel = stringResource(if (searchQuery.isNotEmpty()) R.string.action_clear_search else R.string.action_refresh),
              onAction = { if (searchQuery.isNotEmpty()) searchQuery = "" else onRefresh() },
            )
          }
        } else {
          items(filteredCourses, key = { it.course.courseKey }) { item ->
            CourseCard(
              item = item,
              showSemesterLabel = semesters.size > 1 && selectedSemesterKey == null,
              onClick = { onCourseClick(item.course.courseKey, item.course.courseId) },
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CourseCard(
  item: CourseWithEnrollment,
  showSemesterLabel: Boolean,
  onClick: () -> Unit,
) {
  val course = item.course
  val score = item.enrollment?.totalScore

  Card(
    onClick = onClick,
    modifier = Modifier
      .fillMaxWidth()
      .testTag("course_card_${course.courseId}"),
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        if (course.code.isNotBlank()) {
          Text(course.code, style = CampusMono, color = MaterialTheme.colorScheme.primary)
        }
        Text(course.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        if (showSemesterLabel && course.semesterName.isNotBlank()) {
          Text(course.semesterName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          course.credits?.let { Text(stringResource(R.string.course_credits_label, formatNumber(it)),
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
          course.minCredit?.let { Text(stringResource(R.string.course_min_credit_label, formatNumber(it)),
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
      }
      Text(
        if (score != null) stringResource(R.string.course_score_value, formatNumber(score))
        else stringResource(R.string.course_score_ungraded),
        style = MaterialTheme.typography.titleLarge,
        color = if (score != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.widthIn(max = 100.dp),
      )
      Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(18.dp),
        tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

@Composable
private fun SelectedCourseSummary(courses: List<CourseWithEnrollment>, officialGpa: String?) {
  if (courses.isEmpty()) return
  val graded = courses.count { it.enrollment?.totalScore != null }
  val credits = courses.takeIf { list -> list.all { it.course.credits != null } }
    ?.sumOf { requireNotNull(it.course.credits) }
  Surface(Modifier.fillMaxWidth().testTag("campus_course_summary"),
    shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLowest,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
          Text(stringResource(R.string.campus_selected_credits), style = MaterialTheme.typography.labelMedium)
          Text(credits?.let { formatNumber(it) } ?: "—", style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.secondary)
        }
        officialGpa?.takeIf(String::isNotBlank)?.let {
          Column {
            Text("GPA", style = MaterialTheme.typography.labelMedium)
            Text(it, style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
          }
        }
      }
      Text(stringResource(R.string.campus_graded_progress, graded, courses.size), style = MaterialTheme.typography.bodySmall)
      LinearProgressIndicator(progress = { graded.toFloat() / courses.size }, modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.secondary)
    }
  }
}

private fun formatNumber(value: Double): String {
  return if (value % 1.0 == 0.0) {
    value.toInt().toString()
  } else {
    String.format(Locale.US, "%.1f", value)
  }
}
