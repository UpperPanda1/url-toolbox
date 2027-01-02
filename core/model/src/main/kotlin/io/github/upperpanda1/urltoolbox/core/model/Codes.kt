package io.github.upperpanda1.urltoolbox.core.model

/**
 * The symbology a code was read from. The scanner maps its decoder's formats to these, so the rest of
 * the app never sees a decoder type (ADR-0002). Stored by name in the library (data-model.md §2), so a
 * name, once released, is never changed.
 */
enum class BarcodeFormat(
    /** EAN and UPC codes carry product numbers with a check digit. */
    val isProductCode: Boolean = false,
) {
    QR_CODE,
    MICRO_QR_CODE,
    RMQR_CODE,
    DATA_MATRIX,
    AZTEC,
    PDF_417,
    MAXICODE,
    EAN_13(isProductCode = true),
    EAN_8(isProductCode = true),
    UPC_A(isProductCode = true),
    UPC_E(isProductCode = true),
    CODE_128,
    CODE_39,
    CODE_93,
    CODABAR,
    ITF,
    DATA_BAR,
    DATA_BAR_EXPANDED,
    DATA_BAR_LIMITED,
    OTHER,
}

/** What a code's text is about (data-model.md §2 `contentType`). Stored by name, like [BarcodeFormat]. */
enum class ContentType {
    URL,
    TEXT,
    WIFI,
    CONTACT,
    EMAIL,
    SMS,
    PHONE,
    GEO,
    EVENT,
    PRODUCT,
    LOGIN_KEY,
    ESIM,
    PAYMENT,
    BOARDING_PASS,
}
