package com.smartscan.core

/**
 * Every code format the generator can produce.
 * The first 13 entries are the linear (1D) formats requested for the Barcode Generator.
 */
enum class CodeFormat(
    val label: String,
    val is2D: Boolean,
    val numeric: Boolean,
    val sample: String,
) {
    EAN_13("EAN-13", false, true, "590123412345"),
    EAN_8("EAN-8", false, true, "9638507"),
    UPC_A("UPC-A", false, true, "03600029145"),
    UPC_E("UPC-E", false, true, "0123456"),
    CODE_128("Code 128", false, false, "SMART-SCAN-128"),
    CODE_39("Code 39", false, false, "SCAN39"),
    CODE_93("Code 93", false, false, "CODE-93"),
    CODABAR("Codabar", false, false, "A12345678B"),
    CODE_11("Code 11", false, true, "123-4552"),
    ITF_14("ITF-14", false, true, "1540014128876"),
    ITF("ITF", false, true, "12345678"),
    MSI("MSI", false, true, "1234567"),
    GS1_128("GS1-128", false, false, "(01)09501101530003(17)271231(10)ABC123"),
    QR_CODE("QR Code", true, false, "https://example.com"),
    DATA_MATRIX("Data Matrix", true, false, "SMART SCAN PRO"),
    AZTEC("Aztec", true, false, "SMART SCAN PRO"),
    PDF_417("PDF417", true, false, "SMART SCAN PRO WORLDWIDE"),
    ;

    companion object {
        val linear: List<CodeFormat> = entries.filter { !it.is2D }
        val quick: List<CodeFormat> = listOf(EAN_13, CODE_128, CODE_39, EAN_8, UPC_A, CODABAR, CODE_11, CODE_93)
        val more: List<CodeFormat> = listOf(GS1_128, ITF_14, ITF, MSI, CODE_11, UPC_E, DATA_MATRIX, AZTEC, PDF_417)

        fun fromName(name: String?): CodeFormat? = entries.firstOrNull { it.name == name }
    }
}
