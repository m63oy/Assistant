package com.smartassist.offline.overlay

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.RectF
import android.view.LayoutInflater
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.smartassist.offline.R
import com.smartassist.offline.translation.OfflineTranslator
import com.smartassist.offline.ui.SettingsActivity

/**
 * Inflates and controls the assistant overlay view, animations, offline OCR,
 * text selection toggle, copying, offline Arabic translation, and Settings button.
 */
class OverlayController(
    private val context: Context,
    private val onDismissRequested: () -> Unit
) {

    val rootView: View =
        LayoutInflater.from(context).inflate(R.layout.overlay_assist_root, null)

    private val edgeGlowView: GeminiEdgeGlowView = rootView.findViewById(R.id.edgeGlowView)
    private val selectableView: SelectableTextOverlayView =
        rootView.findViewById(R.id.selectableOverlayView)
    private val textSheetContainer: LinearLayout = rootView.findViewById(R.id.textSheetContainer)
    private val tvExtractedAll: TextView = rootView.findViewById(R.id.tvExtractedAll)
    private val tvOverlayStatus: TextView = rootView.findViewById(R.id.tvOverlayStatus)
    private val btnToggleView: TextView = rootView.findViewById(R.id.btnToggleView)
    private val btnCloseOverlay: TextView = rootView.findViewById(R.id.btnCloseOverlay)
    private val bottomControls: LinearLayout = rootView.findViewById(R.id.bottomControls)
    private val btnCopySelected: TextView = rootView.findViewById(R.id.btnCopySelected)
    private val btnTranslateSelectedAr: TextView =
        rootView.findViewById(R.id.btnTranslateSelectedAr)
    private val btnOpenSettings: TextView = rootView.findViewById(R.id.btnOpenSettings)

    private val textRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private var isReaderMode = false

    init {
        bindListeners()
        playEntranceAnimation()
    }

    private fun bindListeners() {
        selectableView.onSelectionChanged = { selected ->
            if (selected.isEmpty()) {
                btnCopySelected.text = context.getString(R.string.btn_copy_all)
            } else {
                btnCopySelected.text = "نسخ المحدد (${selected.size})"
            }
        }

        btnCloseOverlay.setOnClickListener {
            onDismissRequested()
        }

        btnToggleView.setOnClickListener {
            isReaderMode = !isReaderMode
            if (isReaderMode) {
                selectableView.visibility = View.GONE
                textSheetContainer.visibility = View.VISIBLE
                btnToggleView.text = context.getString(R.string.btn_overlay_view)
            } else {
                selectableView.visibility = View.VISIBLE
                textSheetContainer.visibility = View.GONE
                btnToggleView.text = context.getString(R.string.btn_text_view)
            }
        }

        btnCopySelected.setOnClickListener {
            val text = selectableView.getSelectedOrAllText()
            if (text.isBlank()) {
                Toast.makeText(context, R.string.status_no_text, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            copyToClipboard(text)
            Toast.makeText(context, R.string.status_copied, Toast.LENGTH_SHORT).show()
        }

        btnTranslateSelectedAr.setOnClickListener {
            val text = selectableView.getSelectedOrAllText()
            if (text.isBlank()) {
                Toast.makeText(context, R.string.status_no_text, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            tvOverlayStatus.text = context.getString(R.string.status_translating)
            OfflineTranslator.translateOffline(
                text = text,
                targetLang = TranslateLanguage.ARABIC,
                onSuccess = { result ->
                    tvExtractedAll.text = result.translatedText
                    isReaderMode = true
                    selectableView.visibility = View.GONE
                    textSheetContainer.visibility = View.VISIBLE
                    btnToggleView.text = context.getString(R.string.btn_overlay_view)
                    tvOverlayStatus.text = "تمت الترجمة من ${result.detectedLanguageNameAr}"
                },
                onMissingModel = { missingName ->
                    tvOverlayStatus.text = "حزمة $missingName غير منزّلة"
                    Toast.makeText(context, R.string.status_model_missing, Toast.LENGTH_LONG).show()
                },
                onError = { msg ->
                    tvOverlayStatus.text = msg
                }
            )
        }

        btnOpenSettings.setOnClickListener {
            val intent = Intent(context, SettingsActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            context.startActivity(intent)
            onDismissRequested()
        }
    }

    private fun playEntranceAnimation() {
        edgeGlowView.alpha = 0f
        edgeGlowView.animate()
            .alpha(1f)
            .setDuration(320L)
            .setInterpolator(DecelerateInterpolator())
            .start()

        bottomControls.translationY = 180f
        bottomControls.alpha = 0f
        bottomControls.animate()
            .translationY(0f)
            .alpha(1f)
            .setDuration(380L)
            .setInterpolator(DecelerateInterpolator(1.6f))
            .start()
    }

    fun processScreenshot(bitmap: Bitmap?) {
        if (bitmap == null) {
            tvOverlayStatus.text = context.getString(R.string.status_no_text)
            return
        }

        tvOverlayStatus.text = context.getString(R.string.status_scanning)
        val inputImage = InputImage.fromBitmap(bitmap, 0)

        textRecognizer.process(inputImage)
            .addOnSuccessListener { visionText ->
                val targetWidth = selectableView.width.takeIf { it > 0 } ?: bitmap.width
                val targetHeight = selectableView.height.takeIf { it > 0 } ?: bitmap.height
                val scaleX = targetWidth.toFloat() / bitmap.width.toFloat()
                val scaleY = targetHeight.toFloat() / bitmap.height.toFloat()

                val blocks = mutableListOf<ScreenTextBlock>()
                for (block in visionText.textBlocks) {
                    for (line in block.lines) {
                        val box = line.boundingBox ?: continue
                        val mappedRect = RectF(
                            box.left * scaleX,
                            box.top * scaleY,
                            box.right * scaleX,
                            box.bottom * scaleY
                        )
                        blocks.add(ScreenTextBlock(line.text, mappedRect))
                    }
                }

                selectableView.setBlocks(blocks)
                val fullText = blocks.joinToString("\n") { it.text }.trim()
                tvExtractedAll.text = if (fullText.isNotEmpty()) {
                    fullText
                } else {
                    context.getString(R.string.status_no_text)
                }

                tvOverlayStatus.text = if (blocks.isNotEmpty()) {
                    "تم استخراج ${blocks.size} سطر — اضغط على النص للتحديد"
                } else {
                    context.getString(R.string.status_no_text)
                }
            }
            .addOnFailureListener {
                tvOverlayStatus.text = "تعذر تحليل الشاشة محلياً"
            }
    }

    fun destroy() {
        try {
            textRecognizer.close()
        } catch (_: Exception) {
        }
    }

    private fun copyToClipboard(text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("ExtractedText", text))
    }
}
