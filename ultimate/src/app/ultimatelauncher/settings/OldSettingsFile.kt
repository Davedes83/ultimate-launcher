package app.ultimatelauncher.settings

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.core.content.edit
import app.ultimatelauncher.util.readFields
import app.ultimatelauncher.util.readMessage
import com.google.protobuf.CodedInputStream
import java.io.File
import java.io.IOException

/**
 * Until version 0.7.0 most settings were in a file of androidx.datastore, and backups from then have it.
 * This takes such a file over once, and then deletes it.
 */
internal class OldSettingsFile(context: Context, name: String) {

    private val file = File(context.filesDir, "datastore/$name.preferences_pb")

    /** Everything in [target] is replaced, since the old file can come from a backup. */
    fun moveTo(target: SharedPreferences) {
        if (!file.exists()) return
        try {
            val values = file.inputStream().use { read(CodedInputStream.newInstance(it)) }
            val isSaved = target.edit().clear().apply { values.forEach { (key, value) -> put(key, value) } }.commit()
            if (isSaved) file.delete()
            Log.i(TAG, "Took over ${values.size} settings from ${file.name}: $isSaved")
        } catch (e: IOException) {
            Log.e(TAG, "Couldn't read ${file.name}", e)
            // Otherwise it would replace the new settings if it could be read later
            file.renameTo(File("${file.path}.broken"))
        }
    }

    /** The file is a list of entries. */
    private fun read(input: CodedInputStream): Map<String, Any> = buildMap {
        input.readFields { field ->
            if (field != 1) return@readFields false
            input.readMessage {
                var key = ""
                var value: Any? = null
                input.readFields {
                    when (it) {
                        1 -> key = input.readString()
                        2 -> value = input.readMessage { readValue(input) }
                        else -> return@readFields false
                    }
                    true
                }
                value?.let { put(key, it) }
            }
            true
        }
    }

    /** The number of the field is the type of the value. */
    private fun readValue(input: CodedInputStream): Any? {
        var value: Any? = null
        input.readFields { field ->
            value = when (field) {
                1 -> input.readBool()
                2 -> input.readFloat()
                3 -> input.readInt32()
                4 -> input.readInt64()
                5 -> input.readString()
                6 -> input.readMessage { readTexts(input) }
                else -> return@readFields false
            }
            true
        }
        return value
    }

    private fun readTexts(input: CodedInputStream): Set<String> = buildSet {
        input.readFields { field -> (field == 1).also { if (it) add(input.readString()) } }
    }

    private companion object {
        const val TAG = "OldSettingsFile"
    }
}
