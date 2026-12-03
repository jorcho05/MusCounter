package com.example.muscounter

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Foto del marcador para poder deshacer. */
data class Snapshot(val score: Score, val round: RoundState, val manoSeat: Int)

/** Partida terminada que se guarda en el historial. */
data class GameResult(val finishedAt: Long, val score: Score, val players: List<String>) {
    val winner: Team? get() = score.winner

    fun playersOf(team: Team): List<String> =
        team.seats.map { seat -> players.getOrElse(seat) { defaultPlayerName(seat) } }
}

/** Todo lo necesario para retomar la partida al volver a abrir la app. */
data class SavedGame(
    val players: List<String>,
    val started: Boolean,
    val manoSeat: Int,
    val initialManoSeat: Int,
    val score: Score,
    val round: RoundState,
    val history: List<Snapshot>,
)

/** Caché local de la partida en curso y del historial de resultados. */
class MusStore(context: Context) {

    private val prefs = context.getSharedPreferences("mus_counter", Context.MODE_PRIVATE)

    fun loadGame(): SavedGame? = read(KEY_GAME) { JSONObject(it).toSavedGame() }

    fun saveGame(game: SavedGame) {
        prefs.edit().putString(KEY_GAME, game.toJson().toString()).apply()
    }

    fun loadResults(): List<GameResult> =
        read(KEY_RESULTS) { raw -> JSONArray(raw).objects().map { it.toResult() } }.orEmpty()

    fun saveResults(results: List<GameResult>) {
        val json = JSONArray().apply { results.forEach { put(it.toJson()) } }
        prefs.edit().putString(KEY_RESULTS, json.toString()).apply()
    }

    fun loadDarkMode(): Boolean = prefs.getBoolean(KEY_DARK_MODE, false)

    fun saveDarkMode(dark: Boolean) {
        prefs.edit().putBoolean(KEY_DARK_MODE, dark).apply()
    }

    /** Si lo guardado no se puede leer (p. ej. de una versión anterior), se ignora. */
    private fun <T> read(key: String, parse: (String) -> T): T? {
        val raw = prefs.getString(key, null) ?: return null
        return try {
            parse(raw)
        } catch (e: Exception) {
            null
        }
    }

    private companion object {
        const val KEY_GAME = "game"
        const val KEY_RESULTS = "results"
        const val KEY_DARK_MODE = "darkMode"
    }
}

// ---- JSON ----------------------------------------------------------------------------------

private fun JSONArray.objects(): List<JSONObject> = List(length()) { getJSONObject(it) }

private fun JSONArray.strings(): List<String> = List(length()) { getString(it) }

private fun SavedGame.toJson() = JSONObject().apply {
    put("players", JSONArray(players))
    put("started", started)
    put("manoSeat", manoSeat)
    put("initialManoSeat", initialManoSeat)
    put("score", score.toJson())
    put("round", round.toJson())
    put("history", JSONArray().apply { history.forEach { put(it.toJson()) } })
}

private fun JSONObject.toSavedGame() = SavedGame(
    players = getJSONArray("players").strings(),
    started = getBoolean("started"),
    manoSeat = getInt("manoSeat"),
    initialManoSeat = getInt("initialManoSeat"),
    score = getJSONObject("score").toScore(),
    round = getJSONObject("round").toRound(),
    history = getJSONArray("history").objects().map { it.toSnapshot() },
)

private fun GameResult.toJson() = JSONObject().apply {
    put("finishedAt", finishedAt)
    put("score", score.toJson())
    put("players", JSONArray(players))
}

private fun JSONObject.toResult() = GameResult(
    finishedAt = getLong("finishedAt"),
    score = getJSONObject("score").toScore(),
    players = getJSONArray("players").strings(),
)

private fun Snapshot.toJson() = JSONObject().apply {
    put("score", score.toJson())
    put("round", round.toJson())
    put("manoSeat", manoSeat)
}

private fun JSONObject.toSnapshot() = Snapshot(
    score = getJSONObject("score").toScore(),
    round = getJSONObject("round").toRound(),
    manoSeat = getInt("manoSeat"),
)

private fun Score.toJson() = JSONObject().apply {
    put("blue", blue)
    put("green", green)
}

private fun JSONObject.toScore() = Score(blue = getInt("blue"), green = getInt("green"))

private fun RoundState.toJson() = JSONObject().apply {
    put("stage", stage.name)
    put("paresDeclared", paresDeclared)
    juegoMode?.let { put("juegoMode", it.name) }
    put("outcomes", JSONObject().apply { outcomes.forEach { (lance, outcome) -> put(lance.name, outcome.toJson()) } })
    put("winners", JSONObject().apply { lanceWinners.forEach { (lance, team) -> put(lance.name, team.name) } })
    put("paresBonus", JSONArray(paresBonus.map { it.name }))
    put("juegoBonus", JSONArray(juegoBonus.map { it.name }))
}

private fun JSONObject.toRound(): RoundState {
    val outcomesJson = getJSONObject("outcomes")
    val winnersJson = getJSONObject("winners")
    return RoundState(
        stage = LanceStage.valueOf(getString("stage")),
        paresDeclared = getBoolean("paresDeclared"),
        juegoMode = if (has("juegoMode")) JuegoMode.valueOf(getString("juegoMode")) else null,
        outcomes = outcomesJson.keys().asSequence().associate { key ->
            LanceStage.valueOf(key) to outcomesJson.getJSONObject(key).toOutcome()
        },
        lanceWinners = winnersJson.keys().asSequence().associate { key ->
            LanceStage.valueOf(key) to Team.valueOf(winnersJson.getString(key))
        },
        paresBonus = getJSONArray("paresBonus").strings().map { ParesBonus.valueOf(it) },
        juegoBonus = getJSONArray("juegoBonus").strings().map { JuegoBonus.valueOf(it) },
    )
}

private fun LanceOutcome.toJson(): JSONObject {
    val json = JSONObject()
    when (this) {
        LanceOutcome.Paso -> json.put("type", "paso")
        LanceOutcome.SinJugadas -> json.put("type", "sinJugadas")
        is LanceOutcome.NoQuiero -> json.put("type", "noQuiero").put("team", beneficiary.name).put("stones", stones)
        is LanceOutcome.Querido -> json.put("type", "querido").put("stones", stones).put("ordago", ordago)
    }
    return json
}

private fun JSONObject.toOutcome(): LanceOutcome = when (val type = getString("type")) {
    "paso" -> LanceOutcome.Paso
    "sinJugadas" -> LanceOutcome.SinJugadas
    "noQuiero" -> LanceOutcome.NoQuiero(Team.valueOf(getString("team")), optInt("stones", 1))
    "querido" -> LanceOutcome.Querido(getInt("stones"), getBoolean("ordago"))
    else -> error("Lance desconocido: $type")
}
