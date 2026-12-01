package com.pitchx.android.account

import android.content.Context
import android.content.Intent
import android.graphics.*
import androidx.core.content.FileProvider
import com.pitchx.shared.domain.model.social.PlayerCertificate
import java.io.File
import java.io.FileOutputStream

object CertificateCardRenderer {

    private const val WIDTH = 1080
    private const val HEIGHT = 720

    fun launchShareCertificate(context: Context, cert: PlayerCertificate, playerName: String) {
        val bitmap = renderBitmap(cert, playerName)
        val dir = File(context.cacheDir, "shared_certs").apply { mkdirs() }
        val file = File(dir, "cert_${cert.id}.png")
        FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "PitchX Certificate: ${cert.title} — $playerName")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Certificate"))
    }

    fun launchShareJson(context: Context, jsonText: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_TEXT, jsonText)
            putExtra(Intent.EXTRA_SUBJECT, "PitchX Player Data Export")
        }
        context.startActivity(Intent.createChooser(intent, "Export PitchX Data"))
    }

    fun renderBitmap(cert: PlayerCertificate, playerName: String): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.parseColor("#000000"))

        val cardPaint = Paint().apply { color = Color.parseColor("#08291C"); isAntiAlias = true }
        val borderPaint = Paint().apply {
            color = Color.parseColor("#00E676")
            style = Paint.Style.STROKE
            strokeWidth = 5f
            isAntiAlias = true
        }
        val rect = RectF(44f, 44f, WIDTH - 44f, HEIGHT - 44f)
        canvas.drawRoundRect(rect, 44f, 44f, cardPaint)
        canvas.drawRoundRect(rect, 44f, 44f, borderPaint)

        canvas.drawText("PITCHX CERTIFICATE • ${cert.category.name}", 96f, 130f, paint("#00E676", 28f, true))
        canvas.drawText(cert.title, 96f, 240f, paint("#FFFFFF", 60f, true))
        canvas.drawText("Awarded to $playerName", 96f, 340f, paint("#E2E8F0", 36f, true))
        canvas.drawText(cert.detail.ifBlank { "Verified Cricket Milestone" }, 96f, 430f, paint("#94A3B8", 28f, false))
        canvas.drawText("PitchX Official Milestone Record", 96f, 610f, paint("#00E676", 24f, true))
        return bitmap
    }

    private fun paint(hex: String, size: Float, bold: Boolean): Paint = Paint().apply {
        color = Color.parseColor(hex)
        textSize = size
        isAntiAlias = true
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }
}
