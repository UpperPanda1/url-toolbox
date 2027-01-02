package io.github.upperpanda1.urltoolbox.core.ui.result

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import io.github.upperpanda1.urltoolbox.core.designsystem.icon.CodeIcons
import io.github.upperpanda1.urltoolbox.core.model.ContentType
import io.github.upperpanda1.urltoolbox.core.ui.R

/** A kind's icon and name, the same on cards, in the Library and in the list of a picture's codes. */
data class KindLook(
    val icon: ImageVector,
    @param:StringRes val name: Int,
)

fun ContentType.look(): KindLook =
    when (this) {
        ContentType.URL -> KindLook(CodeIcons.Link, R.string.kind_link)
        ContentType.TEXT -> KindLook(CodeIcons.Text, R.string.kind_text)
        ContentType.WIFI -> KindLook(CodeIcons.Wifi, R.string.kind_wifi)
        ContentType.CONTACT -> KindLook(CodeIcons.Contact, R.string.kind_contact)
        ContentType.EMAIL -> KindLook(CodeIcons.Mail, R.string.kind_email)
        ContentType.SMS -> KindLook(CodeIcons.Message, R.string.kind_sms)
        ContentType.PHONE -> KindLook(CodeIcons.Phone, R.string.kind_phone)
        ContentType.GEO -> KindLook(CodeIcons.Place, R.string.kind_place)
        ContentType.EVENT -> KindLook(CodeIcons.Event, R.string.kind_event)
        ContentType.PRODUCT -> KindLook(CodeIcons.Product, R.string.kind_product)
        ContentType.LOGIN_KEY -> KindLook(CodeIcons.Key, R.string.kind_login_key)
        ContentType.ESIM -> KindLook(CodeIcons.Sim, R.string.kind_esim)
        ContentType.PAYMENT -> KindLook(CodeIcons.Pay, R.string.kind_payment)
        ContentType.BOARDING_PASS -> KindLook(CodeIcons.Ticket, R.string.kind_boarding_pass)
    }
