package me.TadanoMoyasi.VibeClock

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

enum class VibeMode(val label: String, val description: String) {
    EXACT("数字通り", "10ごとに長い振動、残り1ごとに短い振動で「時間」と「分」を伝えます"),
    APPROXIMATE("おおよそ", "5ごとに長い振動、残り1ごとに短い振動で「時間」を伝え、15分ごとに長い振動で目安を伝えます"),
    MINUTE_ONLY("分だけ", "10分ごとに長い振動、1分ごとに短い振動で「分」だけを伝えます"),
    MORSE("モールス", "時刻の各桁をモールス信号の短点と長点の振動で伝えます")
}

private fun morsePatternForDigit(digit: Char): String = when (digit) {
    '0' -> "-----"
    '1' -> ".----"
    '2' -> "..---"
    '3' -> "...--"
    '4' -> "....-"
    '5' -> "....."
    '6' -> "-...."
    '7' -> "--..."
    '8' -> "---.."
    '9' -> "----."
    else -> ""
}

private fun appendMorseDigits(
    digits: String,
    dotMs: Long,
    dashMs: Long,
    symbolGap: Long,
    digitGap: Long,
    timings: MutableList<Long>,
    amplitudes: MutableList<Int>
) {
    var addedAnySymbol = false
    digits.forEachIndexed { digitIndex, ch ->
        if (digitIndex > 0 && addedAnySymbol) {
            timings.add(digitGap)
            amplitudes.add(0)
            addedAnySymbol = false
        }
        val code = morsePatternForDigit(ch)
        code.forEach { symbol ->
            if (addedAnySymbol) {
                timings.add(symbolGap)
                amplitudes.add(0)
            }
            when (symbol) {
                '.' -> {
                    timings.add(dotMs)
                    amplitudes.add(255)
                    addedAnySymbol = true
                }
                '-' -> {
                    timings.add(dashMs)
                    amplitudes.add(255)
                    addedAnySymbol = true
                }
            }
        }
    }
}

fun vibrateByMode(
    context: Context,
    hour: Int,
    minute: Int,
    mode: VibeMode = VibeMode.EXACT,
    use24Hour: Boolean = true
) {
    val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
        manager.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    }

    if (vibrator?.hasVibrator() != true) return

    val dotMs = 130L      // 短い振動
    val dashMs = 360L     // 長い振動
    val pulseGap = 140L   // 振動と振動の間の短い休止
    val groupGap = 550L   // 単位（「時」と「分」など）の間の休止

    val displayHour = if (use24Hour) {
        hour
    } else {
        when (val h12 = hour % 12) {
            0 -> 12
            else -> h12
        }
    }

    val timings = mutableListOf<Long>(0L)
    val amplitudes = mutableListOf<Int>(0)

    fun appendPattern(longCount: Int, shortCount: Int) {
        var hasAny = false

        repeat(longCount) {
            if (hasAny) {
                timings.add(pulseGap)
                amplitudes.add(0)
            }
            timings.add(dashMs)
            amplitudes.add(255)
            hasAny = true
        }

        repeat(shortCount) {
            if (hasAny) {
                timings.add(pulseGap)
                amplitudes.add(0)
            }
            timings.add(dotMs)
            amplitudes.add(255)
            hasAny = true
        }
    }

    fun appendGap(gapMs: Long) {
        timings.add(gapMs)
        amplitudes.add(0)
    }

    when (mode) {
        VibeMode.EXACT -> {
            // 時：10ごと長、1ごと短
            appendPattern(longCount = displayHour / 10, shortCount = displayHour % 10)
            // 分：10ごと長、1ごと短
            appendGap(groupGap)
            appendPattern(longCount = minute / 10, shortCount = minute % 10)
        }

        VibeMode.APPROXIMATE -> {
            // 時：5ごと長、1ごと短
            appendPattern(longCount = displayHour / 5, shortCount = displayHour % 5)
            // 分：15分ごと長
            val quarterCount = minute / 15
            if (quarterCount > 0) {
                appendGap(groupGap)
                appendPattern(longCount = quarterCount, shortCount = 0)
            }
        }

        VibeMode.MINUTE_ONLY -> {
            // 分だけ：10ごと長、1ごと短
            appendPattern(longCount = minute / 10, shortCount = minute % 10)
        }

        VibeMode.MORSE -> {
            // 例: 14:35 -> "14" の各桁をモールス、区切り休止、"35" の各桁をモールス
            val hourStr = displayHour.toString()
            val minuteStr = String.format("%02d", minute)

            appendMorseDigits(
                digits = hourStr,
                dotMs = dotMs,
                dashMs = dashMs,
                symbolGap = pulseGap,
                digitGap = 350L,
                timings = timings,
                amplitudes = amplitudes
            )

            appendGap(groupGap)

            appendMorseDigits(
                digits = minuteStr,
                dotMs = dotMs,
                dashMs = dashMs,
                symbolGap = pulseGap,
                digitGap = 350L,
                timings = timings,
                amplitudes = amplitudes
            )
        }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val effect = VibrationEffect.createWaveform(
            timings.toLongArray(),
            amplitudes.toIntArray(),
            -1
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val attrs = android.os.VibrationAttributes.Builder()
                .setUsage(android.os.VibrationAttributes.USAGE_MEDIA)
                .build()
            vibrator.vibrate(effect, attrs)
        } else {
            vibrator.vibrate(effect)
        }
    } else {
        @Suppress("DEPRECATION")
        vibrator.vibrate(timings.toLongArray(), -1)
    }
}