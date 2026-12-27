# Add-ons
An add-on is a separate app that adds results to the search of the launcher.

## Rules
- The launcher asks; an add-on never starts anything by itself.
- An add-on is off until the user turns it on in Settings > Internet, because it gets everything that is
  typed in the search.
- Results open through a `PendingIntent`, so an add-on can't use the launcher's permissions.
- The launcher waits at most 4 seconds, and shows at most 5 results of each add-on.

## How it works
An add-on has an exported content provider with an intent filter for `app.ultimatelauncher.action.ADD_ON`.
The launcher only uses `ContentProvider.call(method, arg, extras)`, on a background thread. All names are
in `ultimate/src/app/ultimatelauncher/addon/AddOnContract.kt`. You may copy this one file into any app, also one that is
sold.

| Method | Gets | Returns |
|---|---|---|
| `describe` | | `version` (1), `capabilities` (list of methods), `settings` (PendingIntent, optional) |
| `search` | the text | `results`: a list of bundles with `title`, `intent` (PendingIntent), and optionally `subtitle` and `icon` |

## Example
```xml
<provider
    android:name=".NotesAddOn"
    android:authorities="com.example.notes.addon"
    android:exported="true">
    <intent-filter>
        <action android:name="app.ultimatelauncher.action.ADD_ON" />
    </intent-filter>
</provider>
```
```kotlin
override fun call(method: String, arg: String?, extras: Bundle?): Bundle? = when (method) {
    "describe" -> Bundle().apply {
        putInt("version", 1)
        putStringArrayList("capabilities", arrayListOf("search"))
    }

    "search" -> Bundle().apply {
        putParcelableArrayList("results", ArrayList(findNotes(arg.orEmpty()).map { note ->
            Bundle().apply {
                putString("title", note.title)
                putParcelable("intent", note.createPendingIntent(context))
            }
        }))
    }

    else -> null
}
```
An add-on should check who calls it (`Binder.getCallingUid()`) if its results are private.
