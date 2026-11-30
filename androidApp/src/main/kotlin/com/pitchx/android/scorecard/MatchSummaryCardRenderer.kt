package com.pitchx.android.scorecard

import android.content.Context
import android.content.Intent
import android.graphics.*
import android.net.Uri
import androidx.core.content.FileProvider
import com.pitchx.shared.domain.engine.InningsScorecardUiModel
import com.pitchx.shared.domain.engine.MatchAnalyticsUiModel
import com.pitchx.shared.domain.engine.MatchScorecardUiModel
import java.io.File
import java.io.FileOutputStream

object MatchSummaryCardRenderer {

    private const val WIDTH = 1080
    private const val HEIGHT = 1350

    fun launchShareSheet(
        context: Context,
        scorecard: MatchScorecardUiModel,
        analytics: MatchAnalyticsUiModel
    ) {
        val uri = saveAndGetShareUri(context, scorecard, analytics)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "${scorecard.title} — ${scorecard.resultDescription ?: "Live Match"}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share Match Summary"))
    }

    fun saveAndGetShareUri(
        context: Context,
        scorecard: MatchScorecardUiModel,
        analytics: MatchAnalyticsUiModel
    ): Uri {
        val bitmap = renderBitmap(scorecard, analytics)
        val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        val file = File(dir, "match_${scorecard.matchId}.png")
        FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun renderBitmap(scorecard: MatchScorecardUiModel, analytics: MatchAnalyticsUiModel): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.parseColor("#0F1115"))

        drawHeader(canvas, scorecard)
        var y = 260f
        scorecard.innings.take(2).forEach { inn ->
            y = drawInningsPanel(canvas, inn, y) + 28f
        }
        analytics.mvp?.let { drawMvpFooter(canvas, it.playerName, it.teamName, it.summary, y) }
        return bitmap
    }

    private fun drawHeader(canvas: Canvas, scorecard: MatchScorecardUiModel) {
        val brandPaint = paint(Color.parseColor("#00E676"), 34f, bold = true)
        val titlePaint = paint(Color.WHITE, 48f, bold = true)
        val resultPaint = paint(Color.parseColor("#00E676"), 32f, bold = true)
        canvas.drawText("PITCHX MATCH SUMMARY", 60f, 84f, brandPaint)
        canvas.drawText(scorecard.title, 60f, 150f, titlePaint)
        canvas.drawText(scorecard.resultDescription ?: "Match In Progress", 60f, 206f, resultPaint)
    }

    private fun drawInningsPanel(canvas: Canvas, inn: InningsScorecardUiModel, topY: Float): Float {
        val bottomY = topY + 380f
        val bgPaint = Paint().apply { color = Color.parseColor("#1A1D24"); isAntiAlias = true }
        canvas.drawRoundRect(RectF(56f, topY, WIDTH - 56f, bottomY), 24f, 24f, bgPaint)

        val teamPaint = paint(Color.WHITE, 34f, bold = true)
        val scorePaint = paint(Color.parseColor("#00E676"), 38f, bold = true)
        val subPaint = paint(Color.parseColor("#B0B8C4"), 26f, bold = false)

        canvas.drawText("${inn.inningsNumber}. ${inn.battingTeamName}", 90f, topY + 56f, teamPaint)
        canvas.drawText("${inn.totalRuns}/${inn.wicketsFallen} (${inn.oversFormatted} ov)", 90f, topY + 110f, scorePaint)

        val topBatters = inn.batters.sortedByDescending { it.runs }.take(2)
        val topBowlers = inn.bowlers.sortedWith(compareByDescending<com.pitchx.shared.domain.engine.ScorecardBowlerRow> { it.wickets }.thenBy { it.runs }).take(2)
        topBatters.forEachIndexed { i, b ->
            canvas.drawText("${b.name}: ${b.runs} (${b.balls})", 90f, topY + 178f + i * 42f, subPaint)
        }
        topBowlers.forEachIndexed { i, bw ->
            canvas.drawText("${bw.name}: ${bw.wickets}/${bw.runs} (${bw.overs})", 560f, topY + 178f + i * 42f, subPaint)
        }
        return bottomY
    }

    private fun drawMvpFooter(canvas: Canvas, name: String, team: String, summary: String, topY: Float) {
        val bgPaint = Paint().apply { color = Color.parseColor("#1F2B22"); isAntiAlias = true }
        val bottomY = (topY + 150f).coerceAtMost(HEIGHT - 48f)
        canvas.drawRoundRect(RectF(56f, topY, WIDTH - 56f, bottomY), 24f, 24f, bgPaint)
        canvas.drawText("PLAYER OF THE MATCH (MVP)", 90f, topY + 54f, paint(Color.parseColor("#00E676"), 26f, bold = true))
        canvas.drawText("$name ($team) • $summary", 90f, topY + 106f, paint(Color.WHITE, 32f, bold = true))
    }

    private fun paint(colorInt: Int, size: Float, bold: Boolean): Paint = Paint().apply {
        color = colorInt
        textSize = size
        isAntiAlias = true
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }
}
