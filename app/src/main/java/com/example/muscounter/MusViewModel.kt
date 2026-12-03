package com.example.muscounter

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

const val WINNING_POINTS = 40
const val PLAYER_COUNT = 4

/** Pasos que se pueden deshacer (también se guardan en caché). */
private const val MAX_UNDO = 60

/** Partidas terminadas que se conservan en el historial. */
private const val MAX_RESULTS = 30

fun defaultPlayerName(seat: Int): String = "Jugador ${seat + 1}"

enum class Team(val shortName: String) {
    BLUE("Azul"), GREEN("Verde");

    val label: String get() = "Equipo $shortName"
    val rival: Team get() = if (this == BLUE) GREEN else BLUE

    /** Asientos en el orden de la mesa: 1 y 3 son Azul, 2 y 4 son Verde. */
    val seats: List<Int> get() = if (this == BLUE) listOf(0, 2) else listOf(1, 3)

    companion object {
        fun ofSeat(seat: Int): Team = if (seat % 2 == 0) BLUE else GREEN
    }
}

data class Score(val blue: Int = 0, val green: Int = 0) {
    fun of(team: Team): Int = if (team == Team.BLUE) blue else green

    fun plus(team: Team, delta: Int): Score {
        val value = (of(team) + delta).coerceIn(0, WINNING_POINTS)
        return if (team == Team.BLUE) copy(blue = value) else copy(green = value)
    }

    val winner: Team?
        get() = when {
            blue >= WINNING_POINTS -> Team.BLUE
            green >= WINNING_POINTS -> Team.GREEN
            else -> null
        }
}

/** Fases de una mano de Mus, en orden. */
enum class LanceStage(val label: String) {
    GRANDE("Grande"),
    CHICA("Chica"),
    PARES("Pares"),
    JUEGO("Juego"),
    RECUENTO_Y_COBRO("Recuento");

    val next: LanceStage get() = entries[(ordinal + 1).coerceAtMost(entries.lastIndex)]
}

/** En la fase JUEGO: o hay juego en la mesa, o se disputa el punto. */
enum class JuegoMode { JUEGO, PUNTO }

/** Lo que ocurrió en un lance durante la mano. */
sealed interface LanceOutcome {
    /** Nadie envidó (o no se aceptó ningún envite): se cobra en el recuento. */
    data object Paso : LanceOutcome

    /**
     * Se rechazó el envite: [beneficiary] ya cobró [stones] en el momento
     * (1 si no hubo subidas; si las hubo, lo que estaba en juego antes de la última).
     */
    data class NoQuiero(val beneficiary: Team, val stones: Int = 1) : LanceOutcome

    /** Envite aceptado (con todas sus subidas), pendiente de cobro en el recuento. */
    data class Querido(val stones: Int, val ordago: Boolean = false) : LanceOutcome

    /** Pares: nadie en la mesa tenía pares, el lance no se juega. */
    data object SinJugadas : LanceOutcome
}

/** Mínimo de piedras de un envite y de cada subida ("N más"). */
const val MIN_ENVITE = 2

/** Una apuesta dentro de un envite: el envite inicial o una subida ("N más"), o un órdago. */
data class Bet(val team: Team, val stones: Int, val ordago: Boolean = false)

/** Piedras en juego tras estas apuestas. El órdago no suma piedras: se juega el juego entero. */
fun List<Bet>.total(): Int = filterNot { it.ordago }.sumOf { it.stones }

/**
 * Lo que cobra quien hizo la última apuesta si el rival no la quiere: 1 piedra si fue el envite
 * inicial; si hubo subidas, lo que estaba en juego antes de la última subida.
 * Ej.: Azul 2, Verde 10 más, no quiere Azul → Verde cobra 2. Si Azul sube 15 más y no quiere Verde → Azul cobra 12.
 */
fun List<Bet>.noQuieroStones(): Int = if (size <= 1) 1 else dropLast(1).total()

enum class ParesBonus(val label: String, val points: Int) {
    NADA("Nada", 0), PAR("Par", 1), TRIOS("Tríos", 2), DUPLES("Duples", 3)
}

enum class JuegoBonus(val label: String, val points: Int) {
    NADA("Nada", 0), JUEGO("Juego", 2), TREINTA_Y_UNA("La 31", 3)
}

/** Estado temporal de la mano en curso. Nada de aquí suma al marcador hasta cerrar la mano. */
data class RoundState(
    val stage: LanceStage = LanceStage.GRANDE,
    val paresDeclared: Boolean = false,
    val juegoMode: JuegoMode? = null,
    val outcomes: Map<LanceStage, LanceOutcome> = emptyMap(),
    val lanceWinners: Map<LanceStage, Team> = emptyMap(),
    /** Jugadas de los dos jugadores de la pareja que cobra Pares. */
    val paresBonus: List<ParesBonus> = listOf(ParesBonus.PAR, ParesBonus.NADA),
    /** Jugadas de los dos jugadores de la pareja que cobra Juego. */
    val juegoBonus: List<JuegoBonus> = listOf(JuegoBonus.JUEGO, JuegoBonus.NADA),
) {
    val awaitingParesQuestion: Boolean get() = stage == LanceStage.PARES && !paresDeclared
    val awaitingJuegoQuestion: Boolean get() = stage == LanceStage.JUEGO && juegoMode == null
    val isRecuento: Boolean get() = stage == LanceStage.RECUENTO_Y_COBRO

    /** La mano aún no ha empezado (no se ha decidido nada). */
    val isFresh: Boolean get() = this == RoundState()

    /** Lances que se liquidan en el recuento. Con un órdago querido solo cuenta ese lance. */
    val settledLances: List<LanceStage>
        get() {
            val ordago = outcomes.entries.firstOrNull { (it.value as? LanceOutcome.Querido)?.ordago == true }
            return if (ordago != null) listOf(ordago.key) else outcomes.keys.sortedBy { it.ordinal }
        }

    val readyToClose: Boolean
        get() = isRecuento && settledLances.all { !needsWinner(it) || lanceWinners[it] != null }

    fun nameOf(lance: LanceStage): String =
        if (lance == LanceStage.JUEGO && juegoMode == JuegoMode.PUNTO) "Punto" else lance.label

    /** Pares y Juego (no Punto) cobran además el valor de las jugadas. */
    fun hasCardBonus(lance: LanceStage): Boolean =
        lance == LanceStage.PARES || (lance == LanceStage.JUEGO && juegoMode == JuegoMode.JUEGO)

    /** Hay que elegir ganador en el recuento: no si el lance se cerró con un "no quiero". */
    fun needsWinner(lance: LanceStage): Boolean = when (outcomes[lance]) {
        null, LanceOutcome.SinJugadas, is LanceOutcome.NoQuiero -> false
        LanceOutcome.Paso, is LanceOutcome.Querido -> true
    }

    /**
     * Equipo que cobra el lance en el recuento. Tras un "no quiero" en Pares o Juego,
     * cobra las jugadas la pareja que se llevó el +1.
     */
    fun collectorOf(lance: LanceStage): Team? = when (val outcome = outcomes[lance]) {
        is LanceOutcome.NoQuiero -> if (hasCardBonus(lance)) outcome.beneficiary else null
        else -> lanceWinners[lance]
    }

    fun isOrdago(lance: LanceStage): Boolean = (outcomes[lance] as? LanceOutcome.Querido)?.ordago == true

    private fun cardBonus(lance: LanceStage): Int = when {
        !hasCardBonus(lance) -> 0
        lance == LanceStage.PARES -> paresBonus.sumOf { it.points }
        else -> juegoBonus.sumOf { it.points }
    }

    /** Piedras que cobra [collectorOf] en el recuento. */
    fun pointsFor(lance: LanceStage): Int = when (val outcome = outcomes[lance]) {
        null, LanceOutcome.SinJugadas -> 0
        is LanceOutcome.NoQuiero -> cardBonus(lance)
        LanceOutcome.Paso -> if (hasCardBonus(lance)) cardBonus(lance) else 1
        is LanceOutcome.Querido -> if (outcome.ordago) WINNING_POINTS else outcome.stones + cardBonus(lance)
    }

    /** Total pendiente de cobro por equipo (vista previa, sin tope de 40). */
    fun pendingFor(team: Team): Int =
        settledLances.filter { collectorOf(it) == team }.sumOf { pointsFor(it) }

    /** Lances que piden algo en el recuento: ganador y/o jugadas. Un "no quiero" en Grande o Chica ya está cobrado. */
    val recuentoLances: List<LanceStage>
        get() = settledLances.filter { needsWinner(it) || (hasCardBonus(it) && collectorOf(it) != null) }

    /** Liquida la mano en orden (Grande, Chica, Pares, Juego); quien llegue antes a 40 gana. */
    fun settle(score: Score): Score {
        var result = score
        for (lance in settledLances) {
            val team = collectorOf(lance) ?: continue
            result = result.plus(team, pointsFor(lance))
            if (result.winner != null) break
        }
        return result
    }
}

data class MusUiState(
    /** Nombres en el orden de la mesa: asientos 0 y 2 son Azul, 1 y 3 son Verde. */
    val players: List<String> = List(PLAYER_COUNT, ::defaultPlayerName),
    /** Hay una partida empezada (aunque vaya 0 - 0). */
    val started: Boolean = false,
    /** Pantalla de equipos: es lo primero que se ve al abrir la app. */
    val showSetup: Boolean = true,
    val manoSeat: Int = 0,
    val score: Score = Score(),
    val round: RoundState = RoundState(),
    val canUndo: Boolean = false,
    /** Partidas terminadas, la más reciente primero. */
    val results: List<GameResult> = emptyList(),
    /** Modo oscuro neón (luna) o claro (sol). Se recuerda entre sesiones. */
    val darkMode: Boolean = false,
) {
    val winner: Team? get() = score.winner
    val manoTeam: Team get() = Team.ofSeat(manoSeat)
    val manoName: String get() = players.getOrElse(manoSeat) { defaultPlayerName(manoSeat) }

    /**
     * La mano pasa al siguiente asiento de la mesa al cerrar cada mano. Como los asientos alternan
     * equipo (Azul, Verde, Azul, Verde), la mano va siempre de un equipo al otro.
     */
    val nextManoSeat: Int get() = (manoSeat + 1) % PLAYER_COUNT
    val nextManoName: String get() = players.getOrElse(nextManoSeat) { defaultPlayerName(nextManoSeat) }

    fun playersOf(team: Team): List<String> =
        team.seats.map { seat -> players.getOrElse(seat) { defaultPlayerName(seat) } }
}

class MusViewModel(application: Application) : AndroidViewModel(application) {

    private val store = MusStore(application)
    private val history = ArrayDeque<Snapshot>()
    private var initialManoSeat = 0

    private val _state = MutableStateFlow(restore())
    val state: StateFlow<MusUiState> = _state.asStateFlow()

    private val current: MusUiState get() = _state.value

    /** Recupera de la caché la última partida y el historial. La app siempre arranca en la pantalla de equipos. */
    private fun restore(): MusUiState {
        val results = store.loadResults()
        val darkMode = store.loadDarkMode()
        val saved = store.loadGame() ?: return MusUiState(results = results, darkMode = darkMode)
        history.addAll(saved.history.takeLast(MAX_UNDO))
        initialManoSeat = saved.initialManoSeat.coerceIn(0, PLAYER_COUNT - 1)
        return MusUiState(
            players = cleanNames(saved.players),
            started = saved.started,
            manoSeat = saved.manoSeat.coerceIn(0, PLAYER_COUNT - 1),
            score = saved.score,
            round = saved.round,
            canUndo = history.isNotEmpty(),
            results = results,
            darkMode = darkMode,
        )
    }

    fun setDarkMode(dark: Boolean) {
        if (dark == current.darkMode) return
        store.saveDarkMode(dark)
        _state.value = current.copy(darkMode = dark)
    }

    // ---- Jugadores -------------------------------------------------------------------------

    fun openSetup() = update(current.copy(showSetup = true))

    /**
     * Sigue la partida guardada con la mesa reorganizada. [order] indica, para cada asiento nuevo,
     * qué asiento ocupaba antes ese jugador. El marcador sigue siendo de cada equipo.
     */
    fun continueGame(order: List<Int>, names: List<String>, manoSeat: Int) {
        if (!current.started || current.winner != null) return startNewGame(names, manoSeat)

        val newSeatOf = IntArray(PLAYER_COUNT) { it }
        order.forEachIndexed { newSeat, oldSeat -> if (oldSeat in 0 until PLAYER_COUNT) newSeatOf[oldSeat] = newSeat }
        // La mano guardada para deshacer sigue a la persona, no al asiento.
        val remapped = history.map { it.copy(manoSeat = newSeatOf[it.manoSeat]) }
        history.clear()
        history.addAll(remapped)
        initialManoSeat = newSeatOf[initialManoSeat]

        update(
            current.copy(
                players = cleanNames(names),
                manoSeat = manoSeat.coerceIn(0, PLAYER_COUNT - 1),
                showSetup = false,
            ),
        )
    }

    fun startNewGame(names: List<String>, manoSeat: Int) {
        archiveIfFinished()
        initialManoSeat = manoSeat.coerceIn(0, PLAYER_COUNT - 1)
        history.clear()
        update(
            MusUiState(
                players = cleanNames(names),
                started = true,
                showSetup = false,
                manoSeat = initialManoSeat,
                results = current.results,
                darkMode = current.darkMode,
            ),
        )
    }

    /** Vuelve a la pantalla de equipos para empezar una partida nueva. */
    fun changePlayers() {
        archiveIfFinished()
        history.clear()
        update(
            current.copy(
                started = false,
                showSetup = true,
                score = Score(),
                round = RoundState(),
                manoSeat = initialManoSeat,
            ),
        )
    }

    // ---- Marcador manual -------------------------------------------------------------------

    /** Corrección manual (+/-). Devuelve true si el marcador cambió. */
    fun addPoints(team: Team, delta: Int): Boolean {
        if (current.winner != null) return false
        val newScore = current.score.plus(team, delta)
        if (newScore == current.score) return false
        commit(newScore, current.round)
        return true
    }

    // ---- Preguntas previas -----------------------------------------------------------------

    fun declarePares(anyone: Boolean) {
        val round = current.round
        if (!canAct() || !round.awaitingParesQuestion) return
        if (anyone) {
            commit(current.score, round.copy(paresDeclared = true))
        } else {
            commit(current.score, round.advanceWith(LanceOutcome.SinJugadas))
        }
    }

    fun declareJuego(mode: JuegoMode) {
        val round = current.round
        if (!canAct() || !round.awaitingJuegoQuestion) return
        commit(current.score, round.copy(juegoMode = mode))
    }

    // ---- Acciones del lance activo ---------------------------------------------------------

    fun pasoGeneral() {
        if (!canBet()) return
        commit(current.score, current.round.advanceWith(LanceOutcome.Paso))
    }

    /** El rival de [beneficiary] no quiere: [beneficiary] cobra [stones] en el momento. */
    fun noQuiero(beneficiary: Team, stones: Int = 1) {
        if (!canBet()) return
        val penalty = stones.coerceAtLeast(1)
        commit(
            current.score.plus(beneficiary, penalty),
            current.round.advanceWith(LanceOutcome.NoQuiero(beneficiary, penalty)),
        )
    }

    fun enviteQuerido(stones: Int, ordago: Boolean) {
        if (!canBet()) return
        val outcome = LanceOutcome.Querido(stones.coerceAtLeast(MIN_ENVITE), ordago)
        commit(current.score, current.round.advanceWith(outcome))
    }

    // ---- Recuento --------------------------------------------------------------------------
    // Estas selecciones son el "formulario" del recuento: no generan entradas en el histórico.

    fun setLanceWinner(lance: LanceStage, team: Team) {
        val round = current.round
        if (!round.isRecuento) return
        publish(current.score, round.copy(lanceWinners = round.lanceWinners + (lance to team)))
    }

    /** Empate de cartas: gana el equipo del jugador que es mano. */
    fun setTieToMano(lance: LanceStage) = setLanceWinner(lance, current.manoTeam)

    fun setParesBonus(player: Int, bonus: ParesBonus) {
        val round = current.round
        if (!round.isRecuento) return
        publish(current.score, round.copy(paresBonus = round.paresBonus.replace(player, bonus)))
    }

    fun setJuegoBonus(player: Int, bonus: JuegoBonus) {
        val round = current.round
        if (!round.isRecuento) return
        publish(current.score, round.copy(juegoBonus = round.juegoBonus.replace(player, bonus)))
    }

    /** Suma el recuento al marcador y la mano pasa al siguiente jugador de la mesa (del otro equipo). */
    fun closeHand() {
        val round = current.round
        if (!round.readyToClose || current.winner != null) return
        commit(round.settle(current.score), RoundState(), manoSeat = current.nextManoSeat)
    }

    // ---- Global ----------------------------------------------------------------------------

    fun undo() {
        val previous = history.removeLastOrNull() ?: return
        publish(previous.score, previous.round, previous.manoSeat)
    }

    /** Marcador a 0-0 con los mismos jugadores; la mano vuelve a quien se eligió al empezar. */
    fun reset() {
        archiveIfFinished()
        history.clear()
        publish(Score(), RoundState(), initialManoSeat)
    }

    // ---- Internos --------------------------------------------------------------------------

    private fun canAct(): Boolean = current.winner == null && !current.round.isRecuento

    private fun canBet(): Boolean {
        val round = current.round
        return canAct() && !round.awaitingParesQuestion && !round.awaitingJuegoQuestion
    }

    private fun RoundState.advanceWith(outcome: LanceOutcome): RoundState {
        val ordago = (outcome as? LanceOutcome.Querido)?.ordago == true
        return copy(
            outcomes = outcomes + (stage to outcome),
            stage = if (ordago) LanceStage.RECUENTO_Y_COBRO else stage.next,
        )
    }

    private fun <T> List<T>.replace(index: Int, value: T): List<T> =
        mapIndexed { i, old -> if (i == index) value else old }

    private fun cleanNames(names: List<String>): List<String> =
        List(PLAYER_COUNT) { i -> names.getOrNull(i)?.trim().orEmpty().ifEmpty { defaultPlayerName(i) } }

    /** Si la partida actual está ganada, la apunta en el historial antes de descartarla. */
    private fun archiveIfFinished() {
        if (current.winner == null) return
        val result = GameResult(System.currentTimeMillis(), current.score, current.players)
        val results = (listOf(result) + current.results).take(MAX_RESULTS)
        store.saveResults(results)
        _state.value = current.copy(results = results)
    }

    private fun commit(score: Score, round: RoundState, manoSeat: Int = current.manoSeat) {
        history.addLast(Snapshot(current.score, current.round, current.manoSeat))
        while (history.size > MAX_UNDO) history.removeFirstOrNull()
        publish(score, round, manoSeat)
    }

    private fun publish(score: Score, round: RoundState, manoSeat: Int = current.manoSeat) {
        update(current.copy(score = score, round = round, manoSeat = manoSeat))
    }

    /** Publica el estado y lo guarda en caché para recuperarlo al volver a abrir la app. */
    private fun update(state: MusUiState) {
        _state.value = state.copy(canUndo = history.isNotEmpty())
        store.saveGame(
            SavedGame(
                players = state.players,
                started = state.started,
                manoSeat = state.manoSeat,
                initialManoSeat = initialManoSeat,
                score = state.score,
                round = state.round,
                history = history.toList(),
            ),
        )
    }
}
