package io.github.toaakash.timeline.ui

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.JournalEntry
import io.github.toaakash.timeline.timeline.Person
import io.github.toaakash.timeline.timeline.buildYearReview
import io.github.toaakash.timeline.timeline.yearsWithContent
import java.io.IOException
import java.io.OutputStream
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A year of the open timeline and the journal on one page, to save as a PDF or an image (F118). */
@Composable
internal fun YearReviewScreen(
    cards: List<Card>,
    entries: List<JournalEntry>,
    people: List<Person>,
    today: LocalDate,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val images = rememberImageStore()
    val renderer = remember(context) { ReviewRenderer(context, images) }
    var year by rememberSaveable { mutableIntStateOf(yearsWithContent(cards, entries, today).firstOrNull() ?: today.year) }
    val review = remember(year, cards, entries, people) { buildYearReview(year, cards, entries, people) }
    val picture by produceState<Bitmap?>(null, review) {
        value = null
        if (!review.isEmpty) value = renderer.toImage(review)
    }

    fun save(uri: Uri?, write: suspend (OutputStream) -> Unit) {
        if (uri == null) return
        scope.launch {
            val worked = withContext(Dispatchers.IO) {
                runCatching {
                    val out = context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("Could not open the file")
                    out.use { write(it) }
                }.isSuccess
            }
            Toast.makeText(context, if (worked) R.string.saved else R.string.export_failed, Toast.LENGTH_SHORT).show()
        }
    }

    val savePdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        save(uri) { renderer.writePdf(review, it) }
    }
    val saveImage = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        save(uri) { out ->
            if (!renderer.toImage(review).compress(Bitmap.CompressFormat.PNG, 100, out)) throw IOException("Could not write the image")
        }
    }

    SubScreen(stringResource(R.string.year_review), onBack) { padding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
        ) {
            YearStepper(year, { year = it }, latest = today.year)
            if (review.isEmpty) {
                Text(stringResource(R.string.year_review_empty, year))
                return@Column
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { savePdf.launch("timeline-$year.pdf") }) { Text(stringResource(R.string.save_pdf)) }
                OutlinedButton(onClick = { saveImage.launch("timeline-$year.png") }) { Text(stringResource(R.string.save_image)) }
            }
            // The picture is all drawn, so a screen reader gets its words here.
            val words = listOf(
                stringResource(R.string.year_review_title, year),
                stringResource(R.string.year_review_stats, review.cardCount, review.photoCount, review.journalDays),
            ) + review.top.map { it.title }
            picture?.let {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = words.joinToString(". "),
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)),
                )
            }
        }
    }
}
