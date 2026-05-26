package com.kiril.voiceconcierge.data.repository

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.kiril.voiceconcierge.domain.model.ContactLookupResult
import com.kiril.voiceconcierge.domain.model.ContactMatch
import com.kiril.voiceconcierge.domain.repository.ContactsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Singleton
class AndroidContactsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) : ContactsRepository {

    override suspend fun findContacts(query: String): ContactLookupResult = withContext(Dispatchers.IO) {
        if (!hasContactsPermission()) {
            return@withContext ContactLookupResult.PermissionDenied
        }

        val normalizedQuery = query.trim().lowercase()
        val normalizedDigits = normalizedQuery.filter(Char::isDigit)
        val queryTokens = normalizedQuery.tokenizeForMatching()
        val contacts = linkedMapOf<String, ContactMatch>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )

        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            null,
            null,
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
        )?.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
            val nameIndex = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numberIndex = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)

            while (cursor.moveToNext()) {
                val id = cursor.getString(idIndex)
                val name = cursor.getString(nameIndex).orEmpty()
                val number = cursor.getString(numberIndex).orEmpty()
                val numberDigits = number.filter(Char::isDigit)
                val nameTokens = name.lowercase().tokenizeForMatching()

                val matches = name.lowercase().contains(normalizedQuery) ||
                    matchesNameTokens(queryTokens, nameTokens) ||
                    (normalizedDigits.isNotBlank() && numberDigits.contains(normalizedDigits))

                if (matches) {
                    contacts["$id-$number"] = ContactMatch(
                        id = "$id-$number",
                        displayName = name,
                        phoneNumber = number
                    )
                }
            }
        }

        if (contacts.isEmpty()) {
            ContactLookupResult.NoMatches
        } else {
            ContactLookupResult.Success(contacts.values.toList())
        }
    }

    private fun hasContactsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun matchesNameTokens(queryTokens: List<String>, nameTokens: List<String>): Boolean {
        if (queryTokens.isEmpty() || nameTokens.isEmpty()) return false

        return queryTokens.all { queryToken ->
            nameTokens.any { nameToken ->
                tokensLookSimilar(queryToken, nameToken)
            }
        }
    }

    private fun tokensLookSimilar(queryToken: String, nameToken: String): Boolean {
        if (queryToken == nameToken) return true
        if (queryToken.length < 2 || nameToken.length < 2) return false
        if (nameToken.contains(queryToken) || queryToken.contains(nameToken)) return true

        val sharedPrefix = queryToken.commonPrefixWith(nameToken).length
        val querySuffixLength = queryToken.length - sharedPrefix
        val nameSuffixLength = nameToken.length - sharedPrefix

        return sharedPrefix >= 3 &&
            querySuffixLength <= 2 &&
            nameSuffixLength <= 2
    }

    private fun String.tokenizeForMatching(): List<String> {
        return split(Regex("[^\\p{L}\\p{Nd}]+"))
            .map { it.trim() }
            .filter { it.isNotBlank() }
    }
}
