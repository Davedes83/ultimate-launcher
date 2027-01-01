# Privacy and permissions
Ultimate Launcher has no account, no ads, no analytics and no server of its own. What it learns about how you use your
phone stays on your phone.

## When it goes online
Only [`online/Http.kt`](../ultimate/src/app/ultimatelauncher/online/Http.kt) opens connections, and none if you turn off
"Use the internet" in the settings.

| What | Sent to | When |
|---|---|---|
| Web suggestions | The search engine that you chose: Google, DuckDuckGo, Startpage, Kagi or your own address | While you type in the search, if web suggestions are on. It gets what you type |
| Exchange rates | `api.frankfurter.dev` | When you type an amount of money, at most every 3 hours. It gets a request for all rates, not your amount |
| Weather | `api.open-meteo.com`, or the weather service whose key you added | At most every 30 minutes, if you chose a place. It gets the place, rounded to about 1 km |
| New versions | `api.github.com` | Once a day, if "New versions" is on. It gets a request for the newest version, and nothing about you or your phone. Not if the launcher came from Google Play |
| Search for a place | `geocoding-api.open-meteo.com` | When you look for a town in the weather settings. It gets the name |

If you choose an online font, Google Play services downloads it, not the launcher. If the weather follows
your location, a service of Android finds the name of the place. The Ko-fi and PayPal buttons only open your browser.

## Permissions that you are asked for
Each one belongs to a feature, and everything else works without it.

| Permission | Used for |
|---|---|
| Notifications | Telling you about a crash |
| Contacts, phone | Finding contacts in the search, calling and texting from it |
| Calendar | Your next appointment in At a Glance |
| Location | The weather where you are, if you choose that instead of a town (roughly is enough). Modes that start on a Wi-Fi network need the exact one, because Android only then tells an app the name of the network |
| Breezy Weather | The weather and your places from that app, if you choose it as the weather service. They stay on your phone |
| Photos, videos, music, all files | Finding files in the search. Android also only shows the wallpaper to apps with access to all files, and glass needs to see it to blur or bend it |
| Usage access | Recent apps in the search, app suggestions, sorting by use, and the pause before apps that you want to open less |
| Notification access | Dots and numbers on icons, the notifications widget, the song that is playing |
| Accessibility, "gestures" | Actions such as "lock the screen", "screenshot" and "recent apps", and the dynamic panel in other apps. It ignores everything that Android tells it about other apps ([`PhoneService.kt`](../ultimate/src/app/ultimatelauncher/gestures/PhoneService.kt)) |
| Accessibility, "copy a home screen" | A second service, only for moving over from another launcher: it reads the pages of that launcher once and then turns itself off ([`ScreenCopyService.kt`](../ultimate/src/app/ultimatelauncher/copying/ScreenCopyService.kt)) |
| Change system settings | The brightness slider |

## Permissions that Android gives by itself
Seeing which apps are installed (a launcher can't work without it), the state of the network, setting alarms and
wallpapers, fingerprint for locked apps, vibration, opening the notifications, starting with the phone, and asking to
uninstall an app. The list also has two that Android only gives to launchers that came with the phone, so they do nothing
here.

## What is kept on the phone
- Which apps you open from the launcher and when, for recent apps and suggestions
- Recent searches, at most 50, and only if you turn them on
- Copies of the pictures and videos that you chose for icons, the dock or the wallpaper
- Copies of earlier home screens, so that you can undo a mistake

All of it goes away when you remove the app. Backups go only where you save them. If you use the backup of Android itself,
it includes the layout of your home screen.
