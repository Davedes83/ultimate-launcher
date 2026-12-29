package app.ultimatelauncher.search.sources

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.Contacts
import android.provider.ContactsContract.Data
import androidx.core.net.toUri
import app.ultimatelauncher.Edition
import app.ultimatelauncher.search.Place
import app.ultimatelauncher.search.ResultAction
import app.ultimatelauncher.search.ResultIcon
import app.ultimatelauncher.search.RowButton
import app.ultimatelauncher.search.RowResult
import app.ultimatelauncher.search.SearchRequest
import app.ultimatelauncher.search.SearchSource
import app.ultimatelauncher.search.Section
import app.ultimatelauncher.search.TextMatcher
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R

/** Finds people in the contacts, with buttons to call them or write to them. */
class ContactSource : SearchSource {

    private class Person(val id: Long, val key: String, val name: String, val photo: Uri?, val isStarred: Boolean) {
        var number: String? = null

        /** The line of the contact that opens the chat. */
        var chat: Long? = null
    }

    override fun isOn(settings: UltimateSettings) = settings.searchResultPeople.value && !Edition.isPlay

    override suspend fun find(request: SearchRequest): List<Section> {
        val context = request.launcher
        if (request.query.length < 2 || !mayRead(context)) return emptyList()
        val matcher = TextMatcher(request.query)
        val people = findPeople(context, request.query).sortedWith(
            compareBy({ matcher.rate(it.name) ?: Int.MAX_VALUE }, { !it.isStarred }),
        )
        addDetails(context, people)
        return listOf(
            Section(Place.CONTACTS, people.map { createRow(request, it) }, R.string.search_pref_result_people_title, request.settings.maxPeopleResultCount.value),
        )
    }

    /** Android looks at names, numbers and addresses, and knows other ways to write a name. */
    private fun findPeople(context: Context, query: String): List<Person> {
        val uri = Uri.withAppendedPath(Contacts.CONTENT_FILTER_URI, Uri.encode(query))
        val columns = arrayOf(Contacts._ID, Contacts.LOOKUP_KEY, Contacts.DISPLAY_NAME_PRIMARY, Contacts.PHOTO_THUMBNAIL_URI, Contacts.STARRED)
        return context.contentResolver.query(uri, columns, null, null, Contacts.SORT_KEY_PRIMARY)?.use { cursor ->
            buildList {
                while (cursor.moveToNext() && size < MAX_RESULTS) {
                    val name = cursor.getString(2) ?: continue
                    add(Person(cursor.getLong(0), cursor.getString(1).orEmpty(), name, cursor.getString(3)?.toUri(), cursor.getInt(4) != 0))
                }
            }
        }.orEmpty()
    }

    private fun addDetails(context: Context, people: List<Person>) {
        if (people.isEmpty()) return
        val byId = people.associateBy { it.id }
        val columns = arrayOf(Data._ID, Data.CONTACT_ID, Data.MIMETYPE, Data.DATA1)
        val selection = "${Data.CONTACT_ID} IN (${byId.keys.joinToString()}) AND ${Data.MIMETYPE} IN (?, ?)"
        // The number that the user chose as the usual one comes first
        val order = "${Data.IS_SUPER_PRIMARY} DESC, ${Data.IS_PRIMARY} DESC"
        context.contentResolver.query(Data.CONTENT_URI, columns, selection, arrayOf(Phone.CONTENT_ITEM_TYPE, CHAT_TYPE), order)?.use { cursor ->
            while (cursor.moveToNext()) {
                val person = byId[cursor.getLong(1)] ?: continue
                if (cursor.getString(2) == CHAT_TYPE) {
                    person.chat = person.chat ?: cursor.getLong(0)
                } else {
                    person.number = person.number ?: cursor.getString(3)
                }
            }
        }
    }

    private fun createRow(request: SearchRequest, person: Person): RowResult {
        val buttons = buildList {
            person.number?.let { number ->
                val message = Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null))
                add(RowButton(ResultIcon.Symbol(R.drawable.ic_phone), request.getString(R.string.command_call, person.name), ResultAction.Open(createCallIntent(request.launcher, number))))
                add(RowButton(ResultIcon.Symbol(R.drawable.ic_message), request.getString(R.string.command_text, person.name), ResultAction.Open(message)))
            }
            person.chat?.let { id ->
                val chat = Intent(Intent.ACTION_VIEW).setDataAndType(ContentUris.withAppendedId(Data.CONTENT_URI, id), CHAT_TYPE).setPackage(CHAT_PACKAGE)
                add(RowButton(ResultIcon.Package(CHAT_PACKAGE), request.getString(R.string.search_chat, person.name), ResultAction.Open(chat)))
            }
        }
        return RowResult(
            key = "contact:${person.id}",
            title = person.name,
            subtitle = person.number,
            icon = ResultIcon.Person(person.name, person.photo),
            action = ResultAction.Open(Intent(Intent.ACTION_VIEW, Contacts.getLookupUri(person.id, person.key))),
            buttons = buttons,
        )
    }

    companion object {
        private const val MAX_RESULTS = 20
        private const val CHAT_PACKAGE = "com.whatsapp"
        private const val CHAT_TYPE = "vnd.android.cursor.item/vnd.com.whatsapp.profile"

        fun mayRead(context: Context) = context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

        /** Calls at once if that's allowed, or else opens the phone app with the number. */
        fun createCallIntent(context: Context, number: String): Intent {
            val mayCall = context.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
            // Codes can change settings of the phone
            val isCode = number.any { it == '*' || it == '#' }
            val action = if (mayCall && !isCode) Intent.ACTION_CALL else Intent.ACTION_DIAL
            return Intent(action, Uri.fromParts("tel", number, null))
        }
    }
}
