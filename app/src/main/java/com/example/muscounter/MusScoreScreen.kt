package com.example.muscounter

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import androidx.lifecycle.viewmodel.compose.viewModel

internal fun View.haptic() {
    val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        HapticFeedbackConstants.CONFIRM
    } else {
        HapticFeedbackConstants.VIRTUAL_KEY
    }
    performHapticFeedback(constant)
}

@Composable
fun MusScoreScreen(viewModel: MusViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    if (state.showSetup) {
        PlayerSetupScreen(
            state = state,
            onContinue = viewModel::continueGame,
            onNewGame = viewModel::startNewGame,
            onDarkMode = viewModel::setDarkMode,
        )
    } else {
        GameScreen(state, viewModel)
    }
}

// ---- Marcador ----------------------------------------------------------------------------------

@Composable
private fun GameScreen(state: MusUiState, viewModel: MusViewModel) {
    val colors = Ios.colors
    val view = LocalView.current
    val round = state.round

    var handOpen by rememberSaveable { mutableStateOf(false) }
    var showResetAlert by remember { mutableStateOf(false) }
    // Aviso de quién pasa a ser mano al cerrar una mano.
    var newHandBanner by remember { mutableStateOf<NewHandNotice?>(null) }

    fun act(action: () -> Unit) {
        action()
        view.haptic()
    }

    val onPoints: (Team, Int) -> Unit = { team, delta -> if (viewModel.addPoints(team, delta)) view.haptic() }

    Box(Modifier.fillMaxSize().background(colors.background)) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp),
        ) {
            Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
                IosTextButton("Equipos", onClick = viewModel::openSetup, backChevron = true)
                Spacer(Modifier.weight(1f))
                IosTextButton("Deshacer", onClick = { act(viewModel::undo) }, enabled = state.canUndo)
                IosTextButton("Reiniciar", onClick = { showResetAlert = true }, color = colors.red)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Marcador", style = IosType.largeTitle, color = colors.label, modifier = Modifier.weight(1f))
                ThemeToggle(dark = state.darkMode, onChange = viewModel::setDarkMode)
            }
            Text(
                "A $WINNING_POINTS piedras · desliza la tarjeta o usa − / + para corregir",
                style = IosType.footnote,
                color = colors.secondaryLabel,
            )
            Spacer(Modifier.height(14.dp))
            ScoreCard(Team.BLUE, state, onPoints, Modifier.weight(1f))
            Spacer(Modifier.height(12.dp))
            ScoreCard(Team.GREEN, state, onPoints, Modifier.weight(1f))
            Spacer(Modifier.height(14.dp))
            ManoLine(state)
            Spacer(Modifier.height(10.dp))
            IosButton(
                text = when {
                    round.isFresh -> "Jugar mano"
                    round.isRecuento -> "Continuar · Recuento"
                    else -> "Continuar mano · ${round.nameOf(round.stage)}"
                },
                onClick = { handOpen = true },
                enabled = state.winner == null,
                modifier = Modifier.fillMaxWidth(),
                height = 56.dp,
            )
            Spacer(Modifier.height(12.dp))
        }

        HandSheet(
            visible = handOpen && state.winner == null,
            state = state,
            viewModel = viewModel,
            act = ::act,
            onHide = { handOpen = false },
            onHandClosed = { seat -> newHandBanner = NewHandNotice(seat) },
        )

        NewHandBanner(
            notice = newHandBanner,
            state = state,
            onDismiss = { newHandBanner = null },
            modifier = Modifier.align(Alignment.TopCenter),
        )

        state.winner?.let { winner ->
            WinnerOverlay(
                winner = winner,
                state = state,
                onNewGame = { act(viewModel::reset) },
                onChangePlayers = viewModel::changePlayers,
                onUndo = { act(viewModel::undo) },
            )
        }
    }

    if (showResetAlert) {
        IosAlert(
            title = "¿Reiniciar partida?",
            message = "El marcador volverá a 0 – 0 con los mismos jugadores.",
            onDismissRequest = { showResetAlert = false },
            actions = listOf(
                IosAlertAction("Cancelar") { showResetAlert = false },
                IosAlertAction("Reiniciar", IosAlertAction.Style.Destructive) {
                    showResetAlert = false
                    act(viewModel::reset)
                },
            ),
        )
    }
}

/** Quién es mano ahora y a quién le toca después (siempre del otro equipo). */
@Composable
private fun ManoLine(state: MusUiState) {
    val colors = Ios.colors
    val manoTeam = state.manoTeam
    val nextTeam = Team.ofSeat(state.nextManoSeat)
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "✋ Es mano: ${state.manoName}",
            style = IosType.subheadline.neon(manoTeam.color, blur = 10f),
            fontWeight = FontWeight.SemiBold,
            color = manoTeam.color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(Modifier.weight(0.1f))
        Text(
            "Después: ${state.nextManoName} (${nextTeam.shortName})",
            style = IosType.footnote,
            color = colors.secondaryLabel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** [id] distingue dos avisos seguidos para el mismo asiento. */
private class NewHandNotice(val manoSeat: Int, val id: Long = System.nanoTime())

@Composable
private fun NewHandBanner(
    notice: NewHandNotice?,
    state: MusUiState,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Se conserva el último aviso para poder animar su salida.
    var shown by remember { mutableStateOf(notice) }
    if (notice != null) shown = notice

    LaunchedEffect(notice?.id) {
        if (notice != null) {
            delay(3500)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = notice != null && state.winner == null,
        modifier = modifier.statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
    ) {
        val seat = shown?.manoSeat ?: return@AnimatedVisibility
        val team = Team.ofSeat(seat)
        val name = state.players.getOrElse(seat) { defaultPlayerName(seat) }
        val shape = RoundedCornerShape(18.dp)
        Row(
            Modifier
                .fillMaxWidth()
                .neonGlow(team.color, 18.dp, radius = 14.dp, alpha = 0.25f)
                .shadow(10.dp, shape)
                .iosCard(shape)
                .border(1.dp, if (Ios.colors.neon) team.color.copy(alpha = 0.6f) else Color.Transparent, shape)
                .clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IosIconTile("✋", team.color)
            Column(Modifier.weight(1f)) {
                Text("Nueva mano", style = IosType.headline, color = Ios.colors.label)
                Text(
                    "Ahora es mano $name · ${team.label}",
                    style = IosType.subheadline,
                    color = Ios.colors.secondaryLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ScoreCard(team: Team, state: MusUiState, onPoints: (Team, Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = Ios.colors
    val teamColor = team.color
    val swipeThresholdPx = with(LocalDensity.current) { 48.dp.toPx() }
    val currentOnPoints by rememberUpdatedState(onPoints)
    val locked = state.winner != null
    val currentLocked by rememberUpdatedState(locked)

    val score = state.score.of(team)
    val animatedScore by animateIntAsState(score, tween(350), label = "score")
    val progress by animateFloatAsState(score / WINNING_POINTS.toFloat(), label = "progress")

    val cardShape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .neonGlow(teamColor, 22.dp, radius = 18.dp, alpha = 0.12f)
            .clip(cardShape)
            .background(colors.card)
            .border(1.dp, if (colors.neon) teamColor.copy(alpha = 0.45f) else Color.Transparent, cardShape)
            .pointerInput(team) {
                var totalDrag = 0f
                detectVerticalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        totalDrag += dragAmount
                    },
                    onDragEnd = {
                        if (!currentLocked) {
                            when {
                                totalDrag <= -swipeThresholdPx -> currentOnPoints(team, +1)
                                totalDrag >= swipeThresholdPx -> currentOnPoints(team, -1)
                            }
                        }
                        totalDrag = 0f
                    },
                    onDragCancel = { totalDrag = 0f },
                )
            }
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).neonGlow(teamColor, 5.dp, radius = 6.dp, alpha = 0.6f).background(teamColor, CircleShape))
            Spacer(Modifier.width(8.dp))
            Text(team.label, style = IosType.headline.neon(teamColor, blur = 12f), color = teamColor)
            Spacer(Modifier.weight(1f))
            if (state.manoTeam == team) IosBadge("✋ Mano", colors.orange)
        }

        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                animatedScore.toString(),
                style = IosType.score.neon(teamColor, blur = 36f),
                color = if (colors.neon) teamColor else colors.label,
            )
            Text(
                " / $WINNING_POINTS",
                style = IosType.title3,
                color = colors.secondaryLabel,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            Spacer(Modifier.weight(1f))
            IosStepper(
                onMinus = { onPoints(team, -1) },
                onPlus = { onPoints(team, +1) },
                minusEnabled = !locked && score > 0,
                plusEnabled = !locked,
                modifier = Modifier.padding(bottom = 12.dp),
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(colors.fill)) {
                Box(
                    Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .neonGlow(teamColor, 3.dp, radius = 6.dp, alpha = 0.5f)
                        .clip(CircleShape)
                        .background(teamColor),
                )
            }
            Text(
                text = state.playersOf(team).zip(team.seats).joinToString("  ·  ") { (name, seat) ->
                    if (seat == state.manoSeat) "✋ $name" else name
                },
                style = IosType.subheadline,
                color = colors.secondaryLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ---- Hoja de la mano: un paso tras otro --------------------------------------------------------

/** Página visible en la hoja de la mano. [order] sirve para animar hacia delante o hacia atrás. */
private data class HandPage(val stage: LanceStage, val step: Step, val index: Int = 0) {
    enum class Step { QUESTION, ACTIONS, ENVITE, RECUENTO_LANCE, RECUENTO_TOTAL }

    val order: Int get() = stage.ordinal * 1000 + step.ordinal * 100 + index
}

@Composable
private fun HandSheet(
    visible: Boolean,
    state: MusUiState,
    viewModel: MusViewModel,
    act: (() -> Unit) -> Unit,
    onHide: () -> Unit,
    onHandClosed: (nextManoSeat: Int) -> Unit,
) {
    val round = state.round
    // Envite en curso: quién abrió y la cadena de apuestas (envite y subidas). Sin [opener] no hay envite.
    var opener by remember(round.stage) { mutableStateOf<Team?>(null) }
    var bets by remember(round.stage) { mutableStateOf(emptyList<Bet>()) }
    val envite = opener != null

    // Recuento: un paso por cada lance pendiente y el último es el recuento total.
    val recuentoLances = round.recuentoLances
    var recuentoStep by remember(round.stage) { mutableIntStateOf(0) }
    val recuentoIndex = recuentoStep.coerceIn(0, recuentoLances.size)

    val page = when {
        round.isRecuento && recuentoIndex < recuentoLances.size ->
            HandPage(round.stage, HandPage.Step.RECUENTO_LANCE, recuentoIndex)
        round.isRecuento -> HandPage(round.stage, HandPage.Step.RECUENTO_TOTAL, recuentoLances.size)
        round.awaitingParesQuestion || round.awaitingJuegoQuestion -> HandPage(round.stage, HandPage.Step.QUESTION)
        envite -> HandPage(round.stage, HandPage.Step.ENVITE, bets.size)
        else -> HandPage(round.stage, HandPage.Step.ACTIONS)
    }

    IosSheet(visible = visible, onDismissRequest = onHide, dismissOnScrimTap = false) {
        SheetHeader(
            canGoBack = envite || (round.isRecuento && recuentoIndex > 0) || (state.canUndo && !round.isFresh),
            onBack = {
                when {
                    envite && bets.isNotEmpty() -> bets = bets.dropLast(1)
                    envite -> opener = null
                    round.isRecuento && recuentoIndex > 0 -> recuentoStep = recuentoIndex - 1
                    else -> act(viewModel::undo)
                }
            },
            onClose = onHide,
        )
        HandProgress(round)
        MiniScore(state)

        val scroll = rememberScrollState()
        LaunchedEffect(page) { scroll.scrollTo(0) }

        Box(
            Modifier
                .weight(1f, fill = false)
                .verticalScroll(scroll)
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 20.dp),
        ) {
            AnimatedContent(
                targetState = page,
                transitionSpec = {
                    val direction = if (targetState.order >= initialState.order) 1 else -1
                    (slideInHorizontally { width -> direction * width } + fadeIn()) togetherWith
                        (slideOutHorizontally { width -> -direction * width / 3 } + fadeOut()) using
                        SizeTransform(clip = false)
                },
                label = "handPage",
            ) { current ->
                when {
                    current.step == HandPage.Step.RECUENTO_LANCE -> {
                        val lance = recuentoLances.getOrNull(current.index)
                        if (lance != null) {
                            RecuentoLancePage(
                                lance = lance,
                                position = current.index + 1,
                                count = recuentoLances.size,
                                state = state,
                                onPick = { team ->
                                    act { viewModel.setLanceWinner(lance, team) }
                                    // Sin jugadas que indicar, se pasa directamente al siguiente lance.
                                    if (!round.hasCardBonus(lance)) recuentoStep = current.index + 1
                                },
                                onParesBonus = viewModel::setParesBonus,
                                onJuegoBonus = viewModel::setJuegoBonus,
                                onNext = { recuentoStep = current.index + 1 },
                            )
                        }
                    }

                    current.step == HandPage.Step.RECUENTO_TOTAL -> RecuentoTotalPage(
                        state = state,
                        onEdit = { lance -> recuentoStep = recuentoLances.indexOf(lance).coerceAtLeast(0) },
                        onCloseHand = {
                            val nextManoSeat = state.nextManoSeat
                            act(viewModel::closeHand)
                            onHide()
                            onHandClosed(nextManoSeat)
                        },
                    )

                    current.step == HandPage.Step.QUESTION && current.stage == LanceStage.PARES -> QuestionPage(
                        title = "Pares",
                        question = "¿Alguien en la mesa tiene pares?",
                        yes = "Sí, hay pares",
                        no = "No, nadie tiene pares",
                        onAnswer = { anyone -> act { viewModel.declarePares(anyone) } },
                    )

                    current.step == HandPage.Step.QUESTION -> QuestionPage(
                        title = "Juego",
                        question = "¿Alguien tiene juego (31 o más)?",
                        yes = "Sí, hay juego",
                        no = "No, se juega al Punto",
                        onAnswer = { anyone ->
                            act { viewModel.declareJuego(if (anyone) JuegoMode.JUEGO else JuegoMode.PUNTO) }
                        },
                    )

                    current.step == HandPage.Step.ENVITE -> {
                        val enviteOpener = opener
                        if (enviteOpener != null) {
                            // Cada página muestra las apuestas hasta su paso, también mientras sale animada.
                            val pageBets = bets.take(current.index)
                            EnvitePage(
                                lanceName = round.nameOf(current.stage),
                                opener = enviteOpener,
                                bets = pageBets,
                                onBet = { bet -> bets = pageBets + bet },
                                onQuiero = {
                                    act { viewModel.enviteQuerido(pageBets.total(), pageBets.last().ordago) }
                                },
                                onNoQuiero = {
                                    act { viewModel.noQuiero(pageBets.last().team, pageBets.noQuieroStones()) }
                                },
                            )
                        }
                    }

                    else -> BetPage(
                        lanceName = round.nameOf(current.stage),
                        onPaso = { act(viewModel::pasoGeneral) },
                        onEnvida = { team ->
                            bets = emptyList()
                            opener = team
                        },
                        onNoQuiero = { beneficiary -> act { viewModel.noQuiero(beneficiary) } },
                    )
                }
            }
        }
    }
}

@Composable
private fun SheetHeader(canGoBack: Boolean, onBack: () -> Unit, onClose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            if (canGoBack) IosTextButton("Atrás", onClick = onBack, backChevron = true)
        }
        Text("Mano", style = IosType.headline, color = Ios.colors.label)
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            IosTextButton("Cerrar", onClick = onClose, bold = true)
        }
    }
}

/** Los cinco pasos de la mano: los hechos muestran su resultado, el actual va resaltado. */
@Composable
private fun HandProgress(round: RoundState) {
    val colors = Ios.colors
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        LanceStage.entries.forEach { lance ->
            val outcome = round.outcomes[lance]
            val isCurrent = round.stage == lance
            val done = round.stage.ordinal > lance.ordinal
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                val barColor = when {
                    isCurrent -> colors.orange
                    done -> colors.label.copy(alpha = 0.8f)
                    else -> colors.fill
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .then(if (isCurrent) Modifier.neonGlow(barColor, 2.dp, radius = 6.dp, alpha = 0.6f) else Modifier)
                        .clip(CircleShape)
                        .background(barColor),
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    round.nameOf(lance),
                    style = IosType.caption,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    color = if (isCurrent || done) colors.label else colors.secondaryLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = when {
                        outcome != null -> shortOutcome(outcome)
                        done -> "—"
                        else -> " "
                    },
                    style = IosType.caption,
                    fontWeight = FontWeight.SemiBold,
                    color = outcomeColor(outcome) ?: colors.secondaryLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun outcomeColor(outcome: LanceOutcome?): Color? = when (outcome) {
    is LanceOutcome.NoQuiero -> outcome.beneficiary.color
    is LanceOutcome.Querido -> Ios.colors.orange
    else -> null
}

private fun shortOutcome(outcome: LanceOutcome): String = when (outcome) {
    LanceOutcome.Paso -> "Paso"
    LanceOutcome.SinJugadas -> "No hay"
    is LanceOutcome.NoQuiero -> "+${outcome.stones} ${outcome.beneficiary.shortName}"
    is LanceOutcome.Querido -> if (outcome.ordago) "Órdago" else "${outcome.stones} piedras"
}

@Composable
private fun MiniScore(state: MusUiState) {
    val colors = Ios.colors
    Row(
        Modifier
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .fillMaxWidth()
            .iosCard(RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).background(Team.BLUE.color, CircleShape))
        Spacer(Modifier.width(6.dp))
        Text("Azul ${state.score.blue}", style = IosType.subheadline, fontWeight = FontWeight.SemiBold, color = colors.label)
        Text(
            "✋ ${state.manoName}",
            style = IosType.footnote,
            color = colors.secondaryLabel,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
        )
        Text("${state.score.green} Verde", style = IosType.subheadline, fontWeight = FontWeight.SemiBold, color = colors.label)
        Spacer(Modifier.width(6.dp))
        Box(Modifier.size(8.dp).background(Team.GREEN.color, CircleShape))
    }
}

@Composable
private fun PageTitle(title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Text(title, style = IosType.title1, color = Ios.colors.label)
        Text(subtitle, style = IosType.subheadline, color = Ios.colors.secondaryLabel)
    }
}

@Composable
private fun BetPage(
    lanceName: String,
    onPaso: () -> Unit,
    onEnvida: (Team) -> Unit,
    onNoQuiero: (Team) -> Unit,
) {
    val colors = Ios.colors
    Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
        PageTitle(lanceName, "¿Cómo ha terminado el lance?")

        IosSection {
            IosRow(
                title = "Paso",
                subtitle = "Nadie envida · se decide en el recuento",
                leading = { IosIconTile("P", colors.gray) },
                onClick = onPaso,
            )
        }

        IosSection(header = "Envite", footer = "Después se puede querer, no querer o subir (mínimo $MIN_ENVITE).") {
            Team.entries.forEachIndexed { index, team ->
                if (index > 0) IosDivider(indent = 58.dp)
                IosRow(
                    title = "Envida ${team.label}",
                    subtitle = "Mínimo $MIN_ENVITE piedras u órdago",
                    leading = { IosIconTile("E", team.color) },
                    showChevron = true,
                    onClick = { onEnvida(team) },
                )
            }
        }

        IosSection(header = "Envido y no quiero (atajo)") {
            Team.entries.forEachIndexed { index, beneficiary ->
                if (index > 0) IosDivider(indent = 58.dp)
                IosRow(
                    title = "No quiere ${beneficiary.rival.shortName}",
                    subtitle = "+1 para ${beneficiary.shortName} ahora mismo",
                    leading = { IosIconTile("+1", beneficiary.color) },
                    onClick = { onNoQuiero(beneficiary) },
                )
            }
        }
    }
}

@Composable
private fun QuestionPage(title: String, question: String, yes: String, no: String, onAnswer: (Boolean) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PageTitle(title, question)
        Spacer(Modifier.height(8.dp))
        IosButton(yes, onClick = { onAnswer(true) }, modifier = Modifier.fillMaxWidth(), height = 56.dp)
        IosGrayButton(no, onClick = { onAnswer(false) }, modifier = Modifier.fillMaxWidth(), height = 56.dp)
    }
}

/**
 * Envite en curso, paso a paso: primero quien envida elige las piedras; después el rival
 * quiere, no quiere o sube ("N más", mínimo 2) u órdago, y así hasta que alguien quiera o no quiera.
 */
@Composable
private fun EnvitePage(
    lanceName: String,
    opener: Team,
    bets: List<Bet>,
    onBet: (Bet) -> Unit,
    onQuiero: () -> Unit,
    onNoQuiero: () -> Unit,
) {
    val colors = Ios.colors
    var stones by remember(bets.size) { mutableIntStateOf(MIN_ENVITE) }
    val last = bets.lastOrNull()

    if (last == null) {
        // Primer envite.
        Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
            PageTitle("Envida ${opener.label}", "$lanceName · ¿cuántas piedras?")
            StonesPicker(stones, onChange = { stones = it })
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                IosButton(
                    "Envidar $stones",
                    onClick = { onBet(Bet(opener, stones)) },
                    container = opener.color,
                    contentColor = colors.onAccent,
                    modifier = Modifier.fillMaxWidth(),
                    height = 56.dp,
                )
                IosButton(
                    "Órdago",
                    onClick = { onBet(Bet(opener, 0, ordago = true)) },
                    container = colors.red,
                    contentColor = colors.onAccent,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        return
    }

    val responder = last.team.rival
    val total = bets.total()
    val penalty = bets.noQuieroStones()

    Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
        PageTitle("Responde ${responder.label}", lanceName)

        IosSection(header = "Apuestas") {
            bets.forEachIndexed { index, bet ->
                if (index > 0) IosDivider(indent = 40.dp)
                IosRow(
                    title = when {
                        bet.ordago -> "Órdago"
                        index == 0 -> "Envida ${bet.stones}"
                        else -> "${bet.stones} más"
                    },
                    titleColor = if (bet.ordago) colors.red else colors.label,
                    subtitle = bet.team.label,
                    leading = { Box(Modifier.size(12.dp).background(bet.team.color, CircleShape)) },
                )
            }
            IosDivider()
            IosRow(
                title = "En juego",
                trailing = {
                    Text(
                        if (last.ordago) "Órdago" else "$total piedras",
                        style = IosType.headline,
                        color = if (last.ordago) colors.red else colors.label,
                    )
                },
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            IosButton(
                if (last.ordago) "Quiero el órdago" else "Quiero · $total al recuento",
                onClick = onQuiero,
                modifier = Modifier.fillMaxWidth(),
                height = 56.dp,
            )
            IosButton(
                "No quiero · +$penalty para ${last.team.shortName} ahora",
                onClick = onNoQuiero,
                container = last.team.color,
                contentColor = colors.onAccent,
                modifier = Modifier.fillMaxWidth(),
                height = 56.dp,
            )
        }

        if (!last.ordago) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                StonesPicker(stones, onChange = { stones = it }, header = "O sube ${responder.label}")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IosButton(
                        "$stones más",
                        onClick = { onBet(Bet(responder, stones)) },
                        container = responder.color,
                        contentColor = colors.onAccent,
                        modifier = Modifier.weight(1f),
                    )
                    IosButton(
                        "Órdago",
                        onClick = { onBet(Bet(responder, 0, ordago = true)) },
                        container = colors.red,
                        contentColor = colors.onAccent,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/** Selector de piedras: − / + y atajos. Mínimo [MIN_ENVITE]. */
@Composable
private fun StonesPicker(stones: Int, onChange: (Int) -> Unit, header: String? = null) {
    val colors = Ios.colors
    IosSection(header = header) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Piedras", style = IosType.subheadline, color = colors.secondaryLabel)
                Text("$stones", style = IosType.title1, color = colors.label)
            }
            IosStepper(
                onMinus = { onChange((stones - 1).coerceAtLeast(MIN_ENVITE)) },
                onPlus = { onChange((stones + 1).coerceAtMost(WINNING_POINTS)) },
                minusEnabled = stones > MIN_ENVITE,
                plusEnabled = stones < WINNING_POINTS,
            )
        }
        IosDivider()
        IosSegmented(
            options = listOf(2, 3, 4, 5, 10),
            selected = stones,
            label = { it.toString() },
            onSelect = onChange,
            modifier = Modifier.padding(16.dp),
        )
    }
}

// ---- Recuento: un lance por página y, al final, el recuento total ------------------------------

/** Un lance del recuento: quién gana y, en Pares y Juego, qué jugadas lleva la pareja que cobra. */
@Composable
private fun RecuentoLancePage(
    lance: LanceStage,
    position: Int,
    count: Int,
    state: MusUiState,
    onPick: (Team) -> Unit,
    onParesBonus: (Int, ParesBonus) -> Unit,
    onJuegoBonus: (Int, JuegoBonus) -> Unit,
    onNext: () -> Unit,
) {
    val colors = Ios.colors
    val round = state.round
    val outcome = round.outcomes[lance] ?: return
    val collector = round.collectorOf(lance)
    val showBonus = collector != null && round.hasCardBonus(lance)

    Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
        Column {
            Text("RECUENTO · $position DE $count", style = IosType.footnote, fontWeight = FontWeight.SemiBold, color = colors.secondaryLabel)
            PageTitle(round.nameOf(lance), describe(lance, outcome, round))
        }

        if (round.needsWinner(lance)) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("¿Quién gana el lance?", style = IosType.headline, color = colors.label)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Team.entries.forEach { team ->
                        val teamColor = team.color
                        val selected = round.lanceWinners[lance] == team
                        IosButton(
                            text = (if (selected) "✓ " else "") + team.label,
                            onClick = { onPick(team) },
                            container = if (selected) teamColor else teamColor.copy(alpha = 0.15f),
                            contentColor = if (selected) colors.onAccent else teamColor,
                            glow = selected,
                            modifier = Modifier.weight(1f),
                            height = 60.dp,
                        )
                    }
                }
                IosGrayButton(
                    "Empate: gana la mano (${state.manoName})",
                    onClick = { onPick(state.manoTeam) },
                    modifier = Modifier.fillMaxWidth(),
                    height = 46.dp,
                )
            }
        }

        if (showBonus) {
            IosSection(
                header = if (lance == LanceStage.PARES) "Pares de ${collector.label}" else "Juego de ${collector.label}",
                headerColor = collector.color,
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    state.playersOf(collector).forEachIndexed { player, name ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(name, style = IosType.subheadline, fontWeight = FontWeight.SemiBold, color = colors.label)
                            if (lance == LanceStage.PARES) {
                                IosSegmented(
                                    options = ParesBonus.entries,
                                    selected = round.paresBonus[player],
                                    label = { bonusLabel(it.label, it.points) },
                                    onSelect = { onParesBonus(player, it) },
                                )
                            } else {
                                IosSegmented(
                                    options = JuegoBonus.entries,
                                    selected = round.juegoBonus[player],
                                    label = { bonusLabel(it.label, it.points) },
                                    onSelect = { onJuegoBonus(player, it) },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (collector != null) {
            Text(
                text = if (round.isOrdago(lance)) "¡${collector.label} gana la partida!"
                else "+${round.pointsFor(lance)} para ${collector.label}",
                style = IosType.title3.neon(collector.color, blur = 12f),
                color = collector.color,
            )
        }

        // Sin jugadas que indicar, elegir ganador ya pasa al siguiente paso.
        if (showBonus) {
            IosButton(
                if (position == count) "Ver recuento total" else "Siguiente",
                onClick = onNext,
                modifier = Modifier.fillMaxWidth(),
                height = 56.dp,
            )
        }
    }
}

/** Resumen de la mano antes de sumarla al marcador. */
@Composable
private fun RecuentoTotalPage(
    state: MusUiState,
    onEdit: (LanceStage) -> Unit,
    onCloseHand: () -> Unit,
) {
    val colors = Ios.colors
    val round = state.round
    val after = round.settle(state.score)
    val editable = round.recuentoLances

    Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
        PageTitle("Recuento total", "Revisa la mano y ciérrala para sumarla al marcador.")

        IosSection(header = "Lances", footer = if (editable.isEmpty()) null else "Toca un lance para corregirlo.") {
            if (round.settledLances.isEmpty()) {
                IosRow(title = "No hay nada que cobrar en esta mano")
            }
            round.settledLances.forEachIndexed { index, lance ->
                if (index > 0) IosDivider()
                val outcome = round.outcomes[lance]
                val collector = round.collectorOf(lance)
                val canEdit = lance in editable
                IosRow(
                    title = round.nameOf(lance),
                    subtitle = outcome?.let { shortOutcome(it) },
                    showChevron = canEdit,
                    onClick = if (canEdit) ({ onEdit(lance) }) else null,
                    trailing = {
                        val (text, color) = when {
                            outcome is LanceOutcome.NoQuiero && !round.hasCardBonus(lance) ->
                                "Ya cobrado" to colors.secondaryLabel
                            collector == null -> "Falta" to colors.red
                            round.isOrdago(lance) -> "Órdago ${collector.shortName}" to collector.color
                            else -> "+${round.pointsFor(lance)} ${collector.shortName}" to collector.color
                        }
                        Text(text, style = IosType.headline, color = color)
                    },
                )
            }
        }

        IosSection(header = "Total de la mano") {
            Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                PendingTotal(Team.BLUE, round, Modifier.weight(1f))
                Box(Modifier.width(0.5.dp).height(40.dp).background(colors.separator))
                PendingTotal(Team.GREEN, round, Modifier.weight(1f))
            }
        }

        IosSection(header = "Marcador al cerrar") {
            Team.entries.forEachIndexed { index, team ->
                if (index > 0) IosDivider()
                IosRow(
                    title = team.label,
                    titleColor = team.color,
                    trailing = {
                        Text(
                            "${state.score.of(team)}  →  ${after.of(team)}",
                            style = IosType.headline,
                            color = colors.label,
                        )
                    },
                )
            }
        }

        val winner = after.winner
        if (winner != null && round.readyToClose) {
            Text(
                "¡Con esta mano gana el ${winner.label}!",
                style = IosType.title3.neon(winner.color, blur = 12f),
                color = winner.color,
            )
        } else {
            IosSection(header = "Siguiente mano") {
                val nextTeam = Team.ofSeat(state.nextManoSeat)
                IosRow(
                    title = "✋ ${state.nextManoName}",
                    subtitle = "Pasa a ser mano · ${nextTeam.label}",
                    leading = { Box(Modifier.size(12.dp).background(nextTeam.color, CircleShape)) },
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            IosButton(
                "Cerrar mano",
                onClick = onCloseHand,
                enabled = round.readyToClose,
                modifier = Modifier.fillMaxWidth(),
                height = 56.dp,
            )
            if (!round.readyToClose) {
                Text(
                    "Falta marcar quién gana algún lance.",
                    style = IosType.footnote,
                    color = colors.secondaryLabel,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun PendingTotal(team: Team, round: RoundState, modifier: Modifier = Modifier) {
    val ordagoWon = round.settledLances.any { round.isOrdago(it) && round.lanceWinners[it] == team }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(team.label, style = IosType.footnote, color = team.color)
        Text(
            if (ordagoWon) "¡Órdago!" else "+${round.pendingFor(team)}",
            style = IosType.title2,
            color = Ios.colors.label,
        )
    }
}

private fun bonusLabel(label: String, points: Int) = if (points == 0) label else "$label +$points"

private fun describe(lance: LanceStage, outcome: LanceOutcome, round: RoundState): String {
    val cards = round.hasCardBonus(lance)
    return when (outcome) {
        LanceOutcome.Paso ->
            if (cards) "En paso: el ganador cobra sus jugadas." else "En paso: 1 piedra para el ganador."
        LanceOutcome.SinJugadas -> "Nadie tenía pares."
        is LanceOutcome.NoQuiero -> {
            val base = "No quiso ${outcome.beneficiary.rival.shortName}: +${outcome.stones} ${outcome.beneficiary.shortName} ya cobrado."
            if (cards) "$base Indica sus jugadas." else base
        }
        is LanceOutcome.Querido -> when {
            outcome.ordago -> "¡Órdago querido! Quien gane este lance gana la partida."
            cards -> "Envite querido: ${outcome.stones} piedras + jugadas del ganador."
            else -> "Envite querido: ${outcome.stones} piedras."
        }
    }
}

// ---- Victoria ----------------------------------------------------------------------------------

@Composable
private fun WinnerOverlay(
    winner: Team,
    state: MusUiState,
    onNewGame: () -> Unit,
    onChangePlayers: () -> Unit,
    onUndo: () -> Unit,
) {
    // Bloqueado: solo se sale con los botones.
    BackHandler {}
    val neon = Ios.colors.neon
    val teamColor = winner.color
    // En modo oscuro el fondo sigue negro (OLED) y el color del equipo brilla en el texto.
    val background = if (neon) Color.Black else teamColor
    val text = if (neon) teamColor else Color.White

    Box(
        Modifier
            .fillMaxSize()
            .background(background)
            .clickable(remember { MutableInteractionSource() }, null) {}
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("🏆", fontSize = 88.sp)
            Spacer(Modifier.height(20.dp))
            Text(
                "Gana el ${winner.label}",
                style = IosType.largeTitle.neon(teamColor, blur = 28f),
                color = text,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                state.playersOf(winner).joinToString(" y "),
                style = IosType.title3,
                color = text.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "Azul ${state.score.blue}  –  ${state.score.green} Verde",
                style = IosType.headline,
                color = text.copy(alpha = 0.85f),
            )
            Spacer(Modifier.height(44.dp))
            IosButton(
                "Nueva partida",
                onClick = onNewGame,
                container = if (neon) teamColor else Color.White,
                contentColor = if (neon) Color.Black else teamColor,
                modifier = Modifier.fillMaxWidth(),
                height = 56.dp,
            )
            Spacer(Modifier.height(12.dp))
            IosButton(
                "Cambiar jugadores",
                onClick = onChangePlayers,
                container = if (neon) Ios.colors.fill else Color.White.copy(alpha = 0.2f),
                contentColor = if (neon) Ios.colors.label else Color.White,
                modifier = Modifier.fillMaxWidth(),
                glow = false,
            )
            Spacer(Modifier.height(4.dp))
            IosTextButton("Deshacer último cambio", onClick = onUndo, color = text)
        }
    }
}
