package si.farmshare.util

import android.content.Context
import si.farmshare.R
import si.farmshare.databinding.ViewLanguageSwitchBinding

object LanguageSwitch {

    fun bind(switch: ViewLanguageSwitchBinding, context: Context, showLabel: Boolean = true) {
        switch.label.visible(showLabel)
        switch.group.check(if (AppLanguage.isSlovenian) R.id.btnLangSl else R.id.btnLangEn)
        switch.group.addOnButtonCheckedListener { _, id, checked ->
            if (!checked) return@addOnButtonCheckedListener
            AppLanguage.set(context, if (id == R.id.btnLangEn) AppLanguage.ENGLISH else AppLanguage.SLOVENIAN)
        }
    }
}
