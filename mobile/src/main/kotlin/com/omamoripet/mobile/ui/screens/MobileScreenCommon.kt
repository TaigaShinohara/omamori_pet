package com.omamoripet.mobile.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.omamoripet.mobile.R
import java.text.DateFormat
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** 改行を抑える文字（U+2060・U+200B）と改行しない空白（U+00A0）を外す。画面に出さない読み上げ文と、テストの照合に使う。 */
internal fun String.withoutLineBreakControls(): String =
    replace("\u2060", "").replace("\u200B", "").replace('\u00A0', ' ')

// 数字と午前・午後のような文字の間の空白（「2:45 PM」「午後 2:45」）。日付と時刻の間の空白は残す
private val TimeMarkerSpace = Regex("(?<=\\d) (?=\\p{L})|(?<=\\p{L}) (?=\\d)")

/**
 * 時刻を含む書式にする。「2:45 PM」が 2 行に割れないように、数字と午前・午後の間は
 * 改行しない空白にする（アート方針 §5「日本語の改行」の、数値と単位を結ぶのと同じ扱い）。
 * 時刻を画面に出す所は、[DateFormat.format] ではなくこちらを使う。
 */
internal fun DateFormat.formatUnbroken(date: Date): String =
    format(date).replace(TimeMarkerSpace, "\u00A0")

/** 0〜23 の時を、端末の書式の時刻（「7:00」「7:00 AM」）にする。 */
internal fun DateFormat.formatHourUnbroken(hour: Int): String =
    formatUnbroken(
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
        }.time
    )

/**
 * 7 列に並べる曜日の名前。短い形（Mon）が 1 列に入りきらない大きな文字では、
 * 欠けないように 1 文字の形（M）にそろえる。読み上げには、別に全部の名前を使う。
 */
@Composable
internal fun fittingWeekdayLabels(days: List<DayOfWeek>, locale: Locale, columnWidth: Dp): List<String> {
    // 今日の列は太字になるので、太字の幅で確かめる
    val style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(days, locale, columnWidth, style, measurer, density) {
        val short = days.map { it.getDisplayName(TextStyle.SHORT, locale) }
        val columnPx = with(density) { columnWidth.toPx() }
        val fits = short.all { measurer.measure(it, style, softWrap = false, maxLines = 1).size.width <= columnPx }
        if (fits) short else days.map { it.getDisplayName(TextStyle.NARROW, locale) }
    }
}

@Composable
internal fun WellnessNoticeCard(modifier: Modifier = Modifier) {
    OutlinedCard(
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_disclaimer_title),
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = stringResource(R.string.settings_disclaimer_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)
            .semantics { heading() }
    )
}
