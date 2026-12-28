package dev.sagor.mika.util

/**
 * Case-insensitive natural (alphanumeric) comparator so numbered tracks like
 * "Track 1/16", "Track 2/16", ..., "Track 10/16", "Track 11/16" sort in serial order.
 */
object NaturalSort : Comparator<String> {
    override fun compare(a: String, b: String): Int = naturalCompare(a, b)
}

fun naturalCompare(a: String, b: String): Int {
    var ia = 0
    var ib = 0
    val na = a.length
    val nb = b.length

    while (ia < na && ib < nb) {
        val ca = a[ia]
        val cb = b[ib]

        if (ca.isDigit() && cb.isDigit()) {
            // Skip leading zeros while tracking count for tie-breaking
            val startA = ia
            while (ia < na && a[ia] == '0') ia++
            val startB = ib
            while (ib < nb && b[ib] == '0') ib++
            val zerosA = ia - startA
            val zerosB = ib - startB

            val digitStartA = ia
            while (ia < na && a[ia].isDigit()) ia++
            val digitStartB = ib
            while (ib < nb && b[ib].isDigit()) ib++

            val lenA = ia - digitStartA
            val lenB = ib - digitStartB
            if (lenA != lenB) return lenA - lenB

            for (k in 0 until lenA) {
                val diff = a[digitStartA + k] - b[digitStartB + k]
                if (diff != 0) return diff
            }
            if (zerosA != zerosB) return zerosA - zerosB
        } else {
            val lca = ca.lowercaseChar()
            val lcb = cb.lowercaseChar()
            if (lca != lcb) return lca - lcb
            ia++
            ib++
        }
    }
    return (na - ia) - (nb - ib)
}
