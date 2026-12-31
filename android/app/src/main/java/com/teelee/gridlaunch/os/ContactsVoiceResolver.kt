package com.teelee.gridlaunch.os

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract

data class ContactPhoneNumber(
    val number: String,
    val typeLabel: String,
    val isPrimary: Boolean
)

data class ResolvedContact(
    val displayName: String,
    val numbers: List<ContactPhoneNumber>
) {
    val primaryOrBestNumber: ContactPhoneNumber
        get() = numbers.firstOrNull { it.isPrimary } ?: numbers.first()
}

sealed interface ContactLookupResult {
    data class Matched(val contact: ResolvedContact) : ContactLookupResult
    data object PermissionMissing : ContactLookupResult
    data object NotFound : ContactLookupResult
}

/**
 * Fuzzy contact lookup + phone calling helper using ContactsContract.
 */
object ContactsVoiceResolver {

    private val mainHandler = Handler(Looper.getMainLooper())

    fun findBestContact(context: Context, spokenName: String): ContactLookupResult {
        if (!LauncherPermissionsManager.hasReadContactsPermission(context)) {
            return ContactLookupResult.PermissionMissing
        }
        val cleanQuery = FuzzyStringMatcher.stripLeadingArticles(
            FuzzyStringMatcher.normalizeSpeech(spokenName)
        )
        if (cleanQuery.isBlank()) return ContactLookupResult.NotFound

        val grouped = LinkedHashMap<String, MutableList<ContactPhoneNumber>>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.TYPE,
            ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.IS_PRIMARY
        )

        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY} DESC, ${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val typeIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.TYPE)
                val superIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY)
                val primIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.IS_PRIMARY)

                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameIdx)?.trim().orEmpty()
                    val rawNum = cursor.getString(numIdx)?.trim().orEmpty()
                    if (name.isBlank() || rawNum.isBlank()) continue

                    val typeInt = if (typeIdx >= 0) cursor.getInt(typeIdx) else ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE
                    val typeLabel = when (typeInt) {
                        ContactsContract.CommonDataKinds.Phone.TYPE_HOME -> "Home"
                        ContactsContract.CommonDataKinds.Phone.TYPE_WORK -> "Work"
                        ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE -> "Mobile"
                        else -> "Other"
                    }
                    val isPrim = (superIdx >= 0 && cursor.getInt(superIdx) > 0) ||
                        (primIdx >= 0 && cursor.getInt(primIdx) > 0)

                    val list = grouped.getOrPut(name) { ArrayList(2) }
                    val normalizedDigits = normalizePhoneDigits(rawNum)
                    if (list.none { normalizePhoneDigits(it.number) == normalizedDigits }) {
                        list += ContactPhoneNumber(
                            number = rawNum,
                            typeLabel = typeLabel,
                            isPrimary = isPrim
                        )
                    }
                }
            }
        }

        var bestName: String? = null
        var bestScore = Int.MAX_VALUE
        for (name in grouped.keys) {
            val score = FuzzyStringMatcher.scoreCandidate(cleanQuery, name) ?: continue
            if (score < bestScore) {
                bestScore = score
                bestName = name
                if (score == 0) break
            }
        }

        val matchedName = bestName ?: return ContactLookupResult.NotFound
        val numbers = grouped[matchedName].orEmpty()
        if (numbers.isEmpty()) return ContactLookupResult.NotFound
        return ContactLookupResult.Matched(ResolvedContact(matchedName, numbers))
    }

    fun looksLikePhoneNumber(raw: String): Boolean {
        val stripped = raw.replace(Regex("[\\s\\-().]"), "")
        return stripped.length >= 4 && stripped.removePrefix("+").all { it.isDigit() }
    }

    fun normalizePhoneDigits(raw: String): String {
        val hasPlus = raw.trim().startsWith("+")
        val digits = raw.filter { it.isDigit() }
        return if (hasPlus) "+$digits" else digits
    }

    fun formatDigitsForWhatsApp(raw: String): String =
        raw.filter { it.isDigit() }

    fun placeCall(context: Context, number: String, speakerphone: Boolean): Boolean {
        val clean = normalizePhoneDigits(number).ifBlank { number.trim() }
        val action = if (LauncherPermissionsManager.hasCallPhonePermission(context)) {
            Intent.ACTION_CALL
        } else {
            Intent.ACTION_DIAL
        }
        val intent = Intent(action, Uri.parse("tel:${Uri.encode(clean)}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val started = runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)

        if (started && speakerphone) {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            mainHandler.postDelayed({
                runCatching { audio.isSpeakerphoneOn = true }
            }, 1400L)
            mainHandler.postDelayed({
                runCatching { audio.isSpeakerphoneOn = true }
            }, 2800L)
        }
        return started
    }
}
