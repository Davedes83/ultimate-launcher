package app.ultimatelauncher.search

import androidx.test.platform.app.InstrumentationRegistry
import app.ultimatelauncher.search.commands.Command
import app.ultimatelauncher.search.commands.CommandParser
import app.ultimatelauncher.search.commands.CommandWords
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandParserTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun parse(query: String, vararg languages: String, is24Hour: Boolean = true) =
        CommandParser.parse(query, is24Hour, 12 * 60, CommandWords.get(context, languages.toList()))

    private fun String.check(query: String, expected: Command?) =
        assertEquals("$this: $query", listOfNotNull(expected), parse(query, *split(' ').toTypedArray()))

    private fun String.timer(query: String, seconds: Int, label: String = "") = check(query, Command.Timer(seconds, label))
    private fun String.alarm(query: String, time: String, label: String = "") =
        check(query, Command.Alarm(time.substringBefore(':').toInt(), time.substringAfter(':').toInt(), label))
    private fun String.call(query: String, name: String) = check(query, Command.Call(name))
    private fun String.text(query: String, name: String) = check(query, Command.Text(name))
    private fun String.navigate(query: String, place: String) = check(query, Command.Navigate(place))
    private fun String.info(query: String, app: String) = check(query, Command.AppInfo(app))
    private fun String.uninstall(query: String, app: String) = check(query, Command.Uninstall(app))
    private fun String.nothing(vararg queries: String) = queries.forEach { check(it, null) }

    @Test
    fun englishWorksInEveryLanguage() = listOf("en", "de", "it", "fr", "pt", "nl", "ru", "zh", "ja", "es", "id", "nb", "ko", "hi", "bn", "xx").forEach {
        it.check("timer", Command.ShowTimers)
        it.check("Alarm", Command.ShowAlarms)
        it.timer("timer 10", 600)
        it.timer("timer for 10 minutes pasta", 600, "Pasta")
        it.timer("timer 90 seconds", 90)
        it.timer("timer 1 hour and 30 minutes", 5400)
        it.timer("timer 1h30", 5400)
        it.timer("timer 1:30", 90)
        it.timer("timer 1:30:00 Bread", 5400, "Bread")
        it.timer("timer 1.5 hours", 5400)
        it.timer("10 min timer", 600)
        it.alarm("alarm 7:30", "7:30")
        it.alarm("alarm 730", "7:30")
        it.alarm("alarm at 7 pm called Tea", "19:00", "Tea")
        it.alarm("wake me up at 6.15", "6:15")
        it.alarm("alarm 12 am", "0:00")
        it.alarm("alarm 1930", "19:30")
        it.call("call Mum", "Mum")
        it.call("dial +49 30 123", "+49 30 123")
        it.text("text Mum Hello", "Mum Hello")
        it.navigate("navigate to Berlin", "Berlin")
        it.info("info Maps", "Maps")
        it.uninstall("uninstall Maps", "Maps")
        it.nothing("", "timer x", "timer 10x", "alarm 25", "alarm 7x", "call a", "alarmanlage", "calling", "Maps")
    }

    @Test
    fun anAlarmWithoutTheTimeOfDayFitsTwice() {
        // At noon, the evening is next
        assertEquals(listOf(19, 7), parse("alarm 7", "en", is24Hour = false).map { (it as Command.Alarm).hour })
        assertEquals(listOf(7), parse("wecker 7 uhr morgens", "de", is24Hour = false).map { (it as Command.Alarm).hour })
    }

    @Test
    fun european() {
        "de".timer("Timer auf 10 Minuten Nudeln", 600, "Nudeln")
        "de".timer("timer 1 stunde und 30 minuten", 5400)
        "de".timer("10 minuten timer", 600)
        "de".alarm("wecker 7:30", "7:30")
        "de".alarm("Weck mich um 7 Uhr 30", "7:30")
        "de".alarm("wecker um 7.30 uhr für Arbeit", "7:30", "Arbeit")
        "de".alarm("wecker um halb 8", "7:30")
        "de".alarm("weck mich gegen 7", "7:00")
        "de".alarm("wecker 8 uhr abends", "20:00")
        "de".alarm("wecker 3 uhr nachts", "3:00")
        "de".check("Wecker", Command.ShowAlarms)
        "de".call("ruf Mama an", "Mama")
        "de".call("Mama anrufen", "Mama")
        "de".text("sms an Mama Hallo", "Mama Hallo")
        "de".navigate("navigiere zum Flughafen", "Flughafen")
        "de".info("app-info Karten", "Karten")
        "de".uninstall("Karten deinstallieren", "Karten")
        "de".uninstall("app Karten loschen", "Karten")

        "it".timer("timer di 10 minuti", 600)
        "it".timer("timer 1 ora e 15 minuti", 4500)
        "it".alarm("svegliami alle 7 di mattina", "7:00")
        "it".alarm("sveglia all'1", "1:00")
        "it".alarm("sveglia all’1 di notte", "1:00")
        "it".text("sms a mamma ciao", "mamma ciao")
        "it".uninstall("elimina l’app Maps", "Maps")

        "fr".timer("minuteur 10", 600)
        "fr".timer("compte a rebours 1 h 30", 5400)
        "fr".alarm("réveil 7h30", "7:30")
        "fr".alarm("reveil a 7 heures", "7:00")
        "fr".alarm("réveille-moi à 5 h de l’après-midi", "17:00")
        "fr".call("appeler maman", "maman")
        "fr".text("SMS à Maman salut", "Maman salut")
        "fr".uninstall("desinstaller Maps", "Maps")

        "pt".alarm("alarme às 7h30 da manhã", "7:30")
        "pt".alarm("alarme 8 da noite", "20:00")
        "pt".call("ligar para mãe", "mãe")
        "pt".navigate("navegar para aeroporto", "aeroporto")

        "nl".timer("kookwekker 5", 300)
        "nl".alarm("wekker 7u30", "7:30")
        "nl".alarm("wekker om half 8", "7:30")
        "nl".alarm("wekker 7 uur ’s avonds", "19:00")
        "nl".call("bel mama", "mama")
        "nl".uninstall("Maps verwijderen", "Maps")

        "es".timer("temporizador de 1 hora y 5 minutos", 3900)
        "es".alarm("despiértame a las 7 de la mañana", "7:00")
        "es".alarm("alarma a las 8 de la noche", "20:00")
        "es".alarm("alarma a las 12 de la noche", "0:00")
        "es".alarm("alarma a las 2 de la noche", "2:00")
        "es".alarm("alarma 8 p. m.", "20:00")
        "es".call("llamar a mamá", "mamá")
        "es".info("info de la aplicacion Mapas", "Mapas")

        "ru".timer("Таймер на 10 минут", 600)
        "ru".alarm("будильник на 7 утра", "7:00")
        "ru".alarm("разбуди меня в 7:30", "7:30")
        "ru".alarm("будильник 4 вечера", "16:00")
        "ru".alarm("будильник 12 дня", "12:00")
        "ru".alarm("будильник 2 часа ночи", "2:00")
        "ru".call("звонок мама", "мама")
        "ru".navigate("маршрут до Москва", "Москва")
        "ru".uninstall("удалить приложение Карты", "Карты")
    }

    @Test
    fun aTimerIsNotAnHour() {
        "nb".nothing("2 timer")
        "de nb".nothing("2 timer")
        "nb".timer("10 minutter timer", 600)
        "nb".timer("timer 2 timer", 7200)
        "nb".timer("timer på 1 time og 10 minutter", 4200)
        "nb".timer("nedtelling 2 t", 7200)
        "no".alarm("vekk meg kl. halv 8", "7:30")
        "nb".alarm("alarm klokka 8 om kvelden", "20:00")
        "nb".call("ring mamma", "mamma")
        "id".timer("timer 2 jam", 7200)
        "id".alarm("alarm jam 7", "7:00")
        "id".alarm("alarm jam 7 malam", "19:00")
        "id".alarm("alarm jam 12 siang", "12:00")
        "id".alarm("alarm jam 1 siang", "13:00")
        "id".call("telepon ibu", "ibu")
    }

    @Test
    fun wordsWithoutSpaces() {
        "zh".timer("倒计时10", 600)
        "zh".timer("倒计时 10 分钟", 600)
        "zh".timer("10分钟倒计时", 600)
        "zh".timer("计时器5分钟煮蛋", 300, "煮蛋")
        "zh".timer("1小时半倒计时", 5400)
        "zh".timer("半小时倒计时", 1800)
        "zh".check("计时器", Command.ShowTimers)
        "zh".alarm("闹钟 7:30", "7:30")
        "zh".alarm("闹钟７：３０", "7:30")
        "zh".alarm("设置早上7点半的闹钟", "7:30")
        "zh".alarm("晚上8点30分叫我起床", "20:30")
        "zh".alarm("中午11点叫醒我", "11:00")
        "zh".call("打电话给妈妈", "妈妈")
        "zh".call("给 妈 打电话", "妈")
        "zh".text("发短信给妈妈 你好", "妈妈 你好")
        "zh".navigate("导航到机场", "机场")
        "zh".uninstall("卸载 地图", "地图")

        "ja".timer("タイマー 10", 600)
        "ja".timer("1時間半タイマー", 5400)
        "ja".timer("タイマーを3分にセット", 180)
        "ja".alarm("アラーム7時30分", "7:30")
        "ja".alarm("午後3時のアラーム", "15:00")
        "ja".alarm("朝7時に起こして", "7:00")
        "ja".call("母に電話", "母")
        "ja".navigate("空港までナビ", "空港")
        "ja".uninstall("地図をアンインストール", "地図")

        "ko".timer("타이머 10", 600)
        "ko".timer("10분 타이머", 600)
        "ko".alarm("오전 7시 30분 알람", "7:30")
        "ko".alarm("저녁 7시 반에 깨워줘", "19:30")
        "ko".alarm("밤 12시 알람", "0:00")
        "ko".call("엄마에게 전화", "엄마")
        "ko".text("문자 엄마 안녕", "엄마 안녕")
        "ko".uninstall("지도 삭제", "지도")
    }

    @Test
    fun indian() {
        "hi".timer("टाइमर १०", 600)
        "hi".timer("5 मिनट का टाइमर लगाओ", 300)
        "hi".timer("30 सेकंड का टाइमर", 30)
        "hi".timer("1 ghanta aur 10 minute ka timer", 4200)
        "hi".alarm("सुबह 7 बजे का अलार्म", "7:00")
        "hi".alarm("रात 9 बजे का अलार्म", "21:00")
        "hi".alarm("रात को 2 बजे का अलार्म", "2:00")
        "hi".alarm("7 बजकर 30 मिनट का अलार्म", "7:30")
        "hi".alarm("shaam ko 7 baje ka alarm", "19:00")
        "hi".alarm("दोपहर 3 बजे का अलार्म", "15:00")
        "hi".call("मम्मी को कॉल करें", "मम्मी")
        "hi".call("Mummy ko call karo", "Mummy")
        "hi".text("मैसेज मम्मी नमस्ते", "मम्मी नमस्ते")
        "hi".navigate("एयरपोर्ट का रास्ता", "एयरपोर्ट")
        "hi".info("ऐप की जानकारी Maps", "Maps")
        "hi".uninstall("Maps uninstall karo", "Maps")

        "bn".timer("টাইমার ১০", 600)
        "bn".timer("10 মিনিটের টাইমার", 600)
        "bn".alarm("সকাল ৭টায় অ্যালার্ম দাও", "7:00")
        "bn".alarm("রাত 9টা অ্যালার্ম", "21:00")
        "bn".alarm("রাতে 1টায় অ্যালার্ম", "1:00")
        "bn".call("মাকে কল করুন", "মা")
        "bn".call("Ma ke call koro", "Ma")
        "bn".navigate("এয়ারপোর্ট যাওয়ার রাস্তা", "এয়ারপোর্ট")
        "bn".uninstall("Maps আনইনস্টল করুন", "Maps")
    }

    /** Each pattern in the file, with something filled in, must lead to its own command. */
    @Test
    fun everyPatternWorks() {
        val file = JSONObject(context.resources.openRawResource(com.android.launcher3.R.raw.commands).bufferedReader().use { it.readText() })
        val fails = mutableListOf<String>()
        file.keys().forEach { language ->
            val commands = file.getJSONObject(language).getJSONObject("commands")
            commands.keys().forEach { kind ->
                val patterns = commands.getJSONArray(kind)
                for (index in 0 until patterns.length()) {
                    val query = patterns.getString(index).replace("{x}", if (kind == "timer" || kind == "alarm") "7" else "Maps")
                    val expected = when (kind) {
                        "timer" -> Command.Timer(420, "")
                        "alarm" -> Command.Alarm(7, 0, "")
                        "show_timers" -> Command.ShowTimers
                        "show_alarms" -> Command.ShowAlarms
                        "call" -> Command.Call("Maps")
                        "text" -> Command.Text("Maps")
                        "navigate" -> Command.Navigate("Maps")
                        "info" -> Command.AppInfo("Maps")
                        else -> Command.Uninstall("Maps")
                    }
                    val result = parse(query, language)
                    if (result != listOf(expected)) fails += "$language: $query = $result"
                }
            }
        }
        assertTrue(fails.joinToString("\n"), fails.isEmpty())
    }
}
