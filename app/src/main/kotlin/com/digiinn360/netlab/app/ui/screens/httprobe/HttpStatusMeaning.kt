package com.digiinn360.netlab.app.ui.screens.httprobe

import androidx.annotation.StringRes
import com.digiinn360.netlab.app.R

/** A one-line, plain-language reading of an HTTP status code. HTTP/2 sends no reason phrase. */
@StringRes
internal fun httpStatusMeaningRes(code: Int): Int =
    when (code) {
        200 -> R.string.http_meaning_200
        201 -> R.string.http_meaning_201
        204 -> R.string.http_meaning_204
        301, 308 -> R.string.http_meaning_301
        302, 303, 307 -> R.string.http_meaning_302
        304 -> R.string.http_meaning_304
        400 -> R.string.http_meaning_400
        401 -> R.string.http_meaning_401
        403 -> R.string.http_meaning_403
        404 -> R.string.http_meaning_404
        405 -> R.string.http_meaning_405
        408 -> R.string.http_meaning_408
        429 -> R.string.http_meaning_429
        500 -> R.string.http_meaning_500
        502 -> R.string.http_meaning_502
        503 -> R.string.http_meaning_503
        504 -> R.string.http_meaning_504
        in 200..299 -> R.string.http_meaning_2xx
        in 300..399 -> R.string.http_meaning_3xx
        in 400..499 -> R.string.http_meaning_4xx
        in 500..599 -> R.string.http_meaning_5xx
        else -> R.string.http_meaning_other
    }
