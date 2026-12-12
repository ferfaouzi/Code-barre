package com.smartscan.core

object Checksums {

    /** GS1 modulo-10 check digit (EAN, UPC, ITF-14, GTIN, SSCC). [body] is the number without its check digit. */
    fun gtinCheckDigit(body: String): Int {
        var sum = 0
        body.reversed().forEachIndexed { i, c ->
            val d = c.digitToInt()
            sum += if (i % 2 == 0) d * 3 else d
        }
        return (10 - sum % 10) % 10
    }

    /** Luhn modulo-10 check digit, used by MSI (Modified Plessey). */
    fun luhnCheckDigit(body: String): Int {
        var sum = 0
        body.reversed().forEachIndexed { i, c ->
            var d = c.digitToInt()
            if (i % 2 == 0) {
                d *= 2
                if (d > 9) d -= 9
            }
            sum += d
        }
        return (10 - sum % 10) % 10
    }

    /** Code 11 weighted modulo-11 check character ("-" stands for 10). */
    fun code11Check(data: String, maxWeight: Int): Char {
        var sum = 0
        data.reversed().forEachIndexed { i, c ->
            val v = if (c == '-') 10 else c.digitToInt()
            sum += v * (i % maxWeight + 1)
        }
        val r = sum % 11
        return if (r == 10) '-' else ('0' + r)
    }

    /** Expands a 7-digit UPC-E (number system + 6 digits, no check digit) to the 11-digit UPC-A body. */
    fun upcEToUpcA(upce7: String): String {
        require(upce7.length == 7) { "UPC-E body must be 7 digits" }
        val ns = upce7[0]
        val d = upce7.substring(1)
        val last = d[5]
        val manufacturerAndProduct = when (last) {
            '0', '1', '2' -> d.substring(0, 2) + last + "0000" + d.substring(2, 5)
            '3' -> d.substring(0, 3) + "00000" + d.substring(3, 5)
            '4' -> d.substring(0, 4) + "00000" + d[4]
            else -> d.substring(0, 5) + "0000" + last
        }
        return ns + manufacturerAndProduct
    }
}
