package com.example.muscounter

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/** Jugador en la pantalla de equipos. [id] es el asiento que ocupaba al abrir la pantalla. */
private data class SeatedPlayer(val id: Int, val name: String)

/**
 * Pantalla de inicio: muestra la partida guardada y deja reorganizar los equipos.
 * Los nombres se arrastran directamente: al soltar uno sobre otro, intercambian sus asientos.
 */
@Composable
fun PlayerSetupScreen(
    state: MusUiState,
    onContinue: (order: List<Int>, names: List<String>, manoSeat: Int) -> Unit,
    onNewGame: (names: List<String>, manoSeat: Int) -> Unit,
    onDarkMode: (Boolean) -> Unit,
) {
    val colors = Ios.colors
    val view = LocalView.current
    val density = LocalDensity.current

    val seats = remember { state.players.mapIndexed { seat, name -> SeatedPlayer(seat, name) }.toMutableStateList() }
    var manoId by remember { mutableIntStateOf(state.manoSeat) }
    var renamingSeat by remember { mutableStateOf<Int?>(null) }
    var confirmNewGame by remember { mutableStateOf(false) }

    // ---- Arrastre: posiciones de cada fila (en coordenadas de la ventana) y desplazamiento del dedo.
    val rowBounds = remember { mutableStateMapOf<Int, Rect>() }
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    var dragFrom by remember { mutableStateOf<Int?>(null) }
    var dragDelta by remember { mutableStateOf(Offset.Zero) }

    /** Asiento sobre el que está el centro del nombre arrastrado. */
    fun dropTarget(): Int? {
        val from = dragFrom ?: return null
        val center = (rowBounds[from] ?: return null).center + dragDelta
        return rowBounds.entries.firstOrNull { (seat, bounds) -> seat != from && bounds.contains(center) }?.key
    }

    fun swap(a: Int, b: Int) {
        val moved = seats[a]
        seats[a] = seats[b]
        seats[b] = moved
    }

    val hoverSeat = dropTarget()
    val gameRunning = state.started && state.winner == null
    val manoSeat = seats.indexOfFirst { it.id == manoId }.coerceAtLeast(0)
    fun names() = seats.map { it.name }

    Box(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .onGloballyPositioned { rootOrigin = it.positionInRoot() },
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState(), enabled = dragFrom == null)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(26.dp),
            ) {
                Row(Modifier.padding(top = 28.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Mus", style = IosType.largeTitle, color = colors.label)
                        Text("Organiza los equipos antes de jugar", style = IosType.subheadline, color = colors.secondaryLabel)
                    }
                    ThemeToggle(dark = state.darkMode, onChange = onDarkMode)
                }

                if (gameRunning) SavedGameSection(state)

                Team.entries.forEach { team ->
                    IosSection(
                        header = team.label,
                        headerColor = team.color,
                        footer = if (team == Team.GREEN) {
                            "Arrastra un nombre sobre otro para intercambiarlos. Toca un nombre para cambiarlo " +
                                "y «Mano» para elegir quién sale.\nOrden en la mesa: " +
                                seats.joinToString(" → ") { it.name }
                        } else {
                            null
                        },
                    ) {
                        team.seats.forEachIndexed { index, seat ->
                            if (index > 0) IosDivider(indent = 58.dp)
                            PlayerRow(
                                seat = seat,
                                name = seats[seat].name,
                                isMano = seats[seat].id == manoId,
                                isDragged = dragFrom == seat,
                                isDropTarget = hoverSeat == seat,
                                onRename = { renamingSeat = seat },
                                onMakeMano = { manoId = seats[seat].id },
                                modifier = Modifier
                                    .onGloballyPositioned { rowBounds[seat] = it.boundsInRoot() }
                                    .pointerInput(seat) {
                                        detectDragGestures(
                                            onDragStart = {
                                                dragFrom = seat
                                                dragDelta = Offset.Zero
                                                view.haptic()
                                            },
                                            onDragEnd = {
                                                dropTarget()?.let { target ->
                                                    swap(seat, target)
                                                    view.haptic()
                                                }
                                                dragFrom = null
                                            },
                                            onDragCancel = { dragFrom = null },
                                            onDrag = { change, amount ->
                                                change.consume()
                                                dragDelta += amount
                                            },
                                        )
                                    },
                            )
                        }
                    }
                }

                if (state.results.isNotEmpty()) HistorySection(state.results)

                Spacer(Modifier.height(4.dp))
            }

            Column(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (gameRunning) {
                    IosButton(
                        "Continuar partida",
                        onClick = { onContinue(seats.map { it.id }, names(), manoSeat) },
                        modifier = Modifier.fillMaxWidth(),
                        height = 56.dp,
                    )
                    IosGrayButton("Nueva partida", onClick = { confirmNewGame = true }, modifier = Modifier.fillMaxWidth())
                } else {
                    IosButton(
                        "Empezar partida",
                        onClick = { onNewGame(names(), manoSeat) },
                        modifier = Modifier.fillMaxWidth(),
                        height = 56.dp,
                    )
                }
            }
        }

        // Copia flotante del nombre que se está arrastrando.
        val from = dragFrom
        val bounds = from?.let { rowBounds[it] }
        if (from != null && bounds != null) {
            Box(
                Modifier
                    .offset {
                        IntOffset(
                            (bounds.left - rootOrigin.x + dragDelta.x).roundToInt(),
                            (bounds.top - rootOrigin.y + dragDelta.y).roundToInt(),
                        )
                    }
                    .width(with(density) { bounds.width.toDp() })
                    .graphicsLayer {
                        scaleX = 1.04f
                        scaleY = 1.04f
                    }
                    .neonGlow(Team.ofSeat(from).color, 12.dp, radius = 14.dp, alpha = 0.3f)
                    .shadow(14.dp, RoundedCornerShape(12.dp))
                    .background(colors.card, RoundedCornerShape(12.dp))
                    .border(1.dp, if (colors.neon) Team.ofSeat(from).color else Color.Transparent, RoundedCornerShape(12.dp)),
            ) {
                PlayerRowContent(seat = from, name = seats[from].name, isMano = seats[from].id == manoId, onMakeMano = null)
            }
        }
    }

    renamingSeat?.let { seat ->
        RenameAlert(
            initial = seats[seat].name,
            onDismiss = { renamingSeat = null },
            onSave = { newName ->
                seats[seat] = seats[seat].copy(name = newName.trim().ifEmpty { defaultPlayerName(seat) })
                renamingSeat = null
            },
        )
    }

    if (confirmNewGame) {
        IosAlert(
            title = "¿Empezar una partida nueva?",
            message = "Se perderá el marcador actual (Azul ${state.score.blue} – ${state.score.green} Verde).",
            onDismissRequest = { confirmNewGame = false },
            actions = listOf(
                IosAlertAction("Cancelar") { confirmNewGame = false },
                IosAlertAction("Nueva partida", IosAlertAction.Style.Destructive) {
                    confirmNewGame = false
                    onNewGame(names(), manoSeat)
                },
            ),
        )
    }
}

@Composable
private fun PlayerRow(
    seat: Int,
    name: String,
    isMano: Boolean,
    isDragged: Boolean,
    isDropTarget: Boolean,
    onRename: () -> Unit,
    onMakeMano: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Ios.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                when {
                    isDropTarget -> Team.ofSeat(seat).color.copy(alpha = 0.18f)
                    pressed -> colors.cardPressed
                    else -> Color.Transparent
                },
            )
            .clickable(interaction, null, onClick = onRename)
            // El hueco del nombre que se arrastra queda atenuado.
            .graphicsLayer { alpha = if (isDragged) 0.25f else 1f },
    ) {
        PlayerRowContent(seat, name, isMano, onMakeMano)
    }
}

@Composable
private fun PlayerRowContent(seat: Int, name: String, isMano: Boolean, onMakeMano: (() -> Unit)?) {
    val colors = Ios.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val seatColor = Team.ofSeat(seat).color
        Box(
            Modifier
                .size(30.dp)
                .neonGlow(seatColor, 15.dp, radius = 6.dp, alpha = 0.4f)
                .clip(CircleShape)
                .background(seatColor),
            contentAlignment = Alignment.Center,
        ) {
            Text("${seat + 1}", style = IosType.footnote, fontWeight = FontWeight.Bold, color = colors.onAccent)
        }
        Text(
            name,
            style = IosType.body,
            color = colors.label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        ManoToggle(isMano, onMakeMano)
        Icon(Icons.Filled.Menu, contentDescription = "Arrastrar", tint = colors.tertiaryLabel, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun ManoToggle(isMano: Boolean, onClick: (() -> Unit)?) {
    val colors = Ios.colors
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier
            .clip(CircleShape)
            .background(if (isMano) colors.orange else colors.fill)
            .then(if (onClick != null) Modifier.clickable(interaction, null, onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            if (isMano) "✋ Mano" else "Mano",
            style = IosType.footnote,
            fontWeight = FontWeight.SemiBold,
            color = if (isMano) colors.onAccent else colors.secondaryLabel,
        )
    }
}

@Composable
private fun RenameAlert(initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var value by remember { mutableStateOf(TextFieldValue(initial, selection = TextRange(0, initial.length))) }
    val focus = remember { FocusRequester() }

    IosAlert(
        title = "Nombre del jugador",
        onDismissRequest = onDismiss,
        actions = listOf(
            IosAlertAction("Cancelar", onClick = onDismiss),
            IosAlertAction("Guardar", IosAlertAction.Style.Preferred) { onSave(value.text) },
        ),
    ) {
        val colors = Ios.colors
        BasicTextField(
            value = value,
            onValueChange = { value = it },
            singleLine = true,
            textStyle = IosType.body.copy(color = colors.label),
            cursorBrush = SolidColor(colors.blue),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onSave(value.text) }),
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
            decorationBox = { innerField ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.fill)
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                ) {
                    innerField()
                }
            },
        )
        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    }
}

@Composable
private fun SavedGameSection(state: MusUiState) {
    val colors = Ios.colors
    val round = state.round
    IosSection(
        header = "Partida guardada",
        footer = "Si cambias a alguien de equipo, cada equipo conserva sus piedras.",
    ) {
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            SavedScore(Team.BLUE, state.score.blue, Modifier.weight(1f))
            Text("–", style = IosType.title2, color = colors.tertiaryLabel)
            SavedScore(Team.GREEN, state.score.green, Modifier.weight(1f))
        }
        IosDivider()
        IosRow(
            title = when {
                round.isFresh -> "Entre manos"
                else -> "Mano en curso · ${round.nameOf(round.stage)}"
            },
            subtitle = "Es mano: ${state.manoName}",
        )
    }
}

@Composable
private fun SavedScore(team: Team, points: Int, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(team.shortName, style = IosType.footnote, fontWeight = FontWeight.SemiBold, color = team.color)
        Text("$points", style = IosType.title1, color = Ios.colors.label)
    }
}

@Composable
private fun HistorySection(results: List<GameResult>) {
    val colors = Ios.colors
    val dateFormat = remember { SimpleDateFormat("d MMM · HH:mm", Locale.forLanguageTag("es-ES")) }
    IosSection(header = "Partidas anteriores") {
        results.take(10).forEachIndexed { index, result ->
            if (index > 0) IosDivider(indent = 40.dp)
            val winner = result.winner
            val date = dateFormat.format(Date(result.finishedAt))
            IosRow(
                title = "Azul ${result.score.blue} – ${result.score.green} Verde",
                subtitle = if (winner != null) "Ganan ${result.playersOf(winner).joinToString(" y ")} · $date" else date,
                leading = {
                    Box(Modifier.size(12.dp).background(winner?.let { colors.team(it) } ?: colors.gray, CircleShape))
                },
            )
        }
    }
}
