package ai.nasken.thoughtlog.ui.components

import ai.nasken.thoughtlog.R
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes

/** The four kinds of entry (design doc section 3), with the word and the icon shown for each. */
enum class EntryType(@param:StringRes val label: Int, @param:DrawableRes val icon: Int) {
    TYPED(R.string.entry_type_typed, R.drawable.ic_type_typed),
    HANDWRITTEN(R.string.entry_type_handwritten, R.drawable.ic_type_handwritten),
    VOICE(R.string.entry_type_voice, R.drawable.ic_type_voice),
    PDF(R.string.entry_type_pdf, R.drawable.ic_type_pdf),
}
