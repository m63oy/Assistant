package com.smartassist.offline.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.smartassist.offline.R
import com.smartassist.offline.translation.LanguageModelInfo
import com.smartassist.offline.translation.ModelState
import java.util.Locale

class LanguageAdapter(
    private val onDownloadOrResume: (String) -> Unit,
    private val onPause: (String) -> Unit,
    private val onDelete: (String) -> Unit
) : RecyclerView.Adapter<LanguageAdapter.LangViewHolder>() {

    private var items: List<LanguageModelInfo> = emptyList()

    fun submitList(newItems: List<LanguageModelInfo>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): LangViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_language_model, parent, false)
        return LangViewHolder(view)
    }

    override fun onBindViewHolder(holder: LangViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    inner class LangViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvLangName: TextView = itemView.findViewById(R.id.tvLangName)
        private val tvLangSizeStatus: TextView = itemView.findViewById(R.id.tvLangSizeStatus)
        private val btnAction: MaterialButton = itemView.findViewById(R.id.btnAction)
        private val pbDownload: ProgressBar = itemView.findViewById(R.id.pbDownload)

        fun bind(item: LanguageModelInfo) {
            val ctx = itemView.context
            tvLangName.text = "${item.displayNameAr} (${item.displayNameNative})"

            val downloadedStr = String.format(Locale.US, "%.1f", item.downloadedMb)
            val totalStr = String.format(Locale.US, "%.0f", item.approxSizeMb)
            val remainingStr = String.format(Locale.US, "%.1f", item.remainingMb)

            pbDownload.progress = item.progressPercent

            when (item.state) {
                ModelState.NOT_DOWNLOADED -> {
                    tvLangSizeStatus.text = "الحجم: $totalStr ميجابايت • غير منزّل"
                    tvLangSizeStatus.setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
                    btnAction.text = ctx.getString(R.string.btn_download)
                    btnAction.isEnabled = true
                    btnAction.setOnClickListener { onDownloadOrResume(item.code) }
                }

                ModelState.DOWNLOADING -> {
                    tvLangSizeStatus.text =
                        "تم تنزيل $downloadedStr / $totalStr ميجابايت (متبقي $remainingStr م.ب)"
                    tvLangSizeStatus.setTextColor(ContextCompat.getColor(ctx, R.color.gemini_blue))
                    btnAction.text = ctx.getString(R.string.btn_pause)
                    btnAction.isEnabled = true
                    btnAction.setOnClickListener { onPause(item.code) }
                }

                ModelState.PAUSED -> {
                    tvLangSizeStatus.text =
                        "متوقف مؤقتاً عند $downloadedStr / $totalStr م.ب (متبقي $remainingStr م.ب) — التقدم محفوظ"
                    tvLangSizeStatus.setTextColor(ContextCompat.getColor(ctx, R.color.status_warn))
                    btnAction.text = ctx.getString(R.string.btn_resume)
                    btnAction.isEnabled = true
                    btnAction.setOnClickListener { onDownloadOrResume(item.code) }
                }

                ModelState.ERROR -> {
                    tvLangSizeStatus.text =
                        "تعذّر الاتصال عند $downloadedStr / $totalStr م.ب — التقدم محفوظ"
                    tvLangSizeStatus.setTextColor(ContextCompat.getColor(ctx, R.color.status_error))
                    btnAction.text = ctx.getString(R.string.btn_resume)
                    btnAction.isEnabled = true
                    btnAction.setOnClickListener { onDownloadOrResume(item.code) }
                }

                ModelState.DOWNLOADED -> {
                    tvLangSizeStatus.text = "$totalStr ميجابايت • جاهز للعمل بدون إنترنت ✓"
                    tvLangSizeStatus.setTextColor(ContextCompat.getColor(ctx, R.color.status_ok))
                    btnAction.text = ctx.getString(R.string.btn_delete)
                    btnAction.isEnabled = true
                    btnAction.setOnClickListener { onDelete(item.code) }
                }
            }
        }
    }
}
