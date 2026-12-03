package com.example.muscounter

import android.graphics.BlurMaskFilter
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

// ---- Colores del sistema de iOS ----------------------------------------------------------------

@Immutable
data class IosColors(
    /** Modo oscuro neón: fondo negro puro (OLED) y colores neón con un brillo suave. */
    val neon: Boolean,
    /** systemGroupedBackground */
    val background: Color,
    /** secondarySystemGroupedBackground: tarjetas y filas de lista. */
    val card: Color,
    val cardPressed: Color,
    /** Contorno de tarjetas: en negro puro es lo que separa una tarjeta del fondo. */
    val cardBorder: Color,
    val label: Color,
    val secondaryLabel: Color,
    val tertiaryLabel: Color,
    val separator: Color,
    /** Relleno de controles: segmentados, steppers, botones secundarios. */
    val fill: Color,
    val segmentSelected: Color,
    /** Botón principal y su texto. */
    val primary: Color,
    val onPrimary: Color,
    /** Texto sobre un relleno de color (equipo, naranja, rojo...). */
    val onAccent: Color,
    val blue: Color,
    val green: Color,
    val red: Color,
    val orange: Color,
    val gray: Color,
    val scrim: Color,
) {
    fun team(team: Team): Color = if (team == Team.BLUE) blue else green
}

private val LightColors = IosColors(
    neon = false,
    background = Color(0xFFF2F2F7),
    card = Color.White,
    cardPressed = Color(0xFFD1D1D6),
    cardBorder = Color.Transparent,
    label = Color.Black,
    secondaryLabel = Color(0x993C3C43),
    tertiaryLabel = Color(0x4D3C3C43),
    separator = Color(0x4A3C3C43),
    fill = Color(0x1F767680),
    segmentSelected = Color.White,
    primary = Color.Black,
    onPrimary = Color.White,
    onAccent = Color.White,
    blue = Color(0xFF007AFF),
    green = Color(0xFF34C759),
    red = Color(0xFFFF3B30),
    orange = Color(0xFFFF9500),
    gray = Color(0xFF8E8E93),
    scrim = Color(0x66000000),
)

/** Negro puro para que la pantalla OLED apague sus píxeles; solo se iluminan textos, bordes y acentos. */
private val NeonColors = IosColors(
    neon = true,
    background = Color.Black,
    card = Color.Black,
    cardPressed = Color(0xFF161618),
    cardBorder = Color(0xFF2A2A2E),
    label = Color(0xFFF5F5F7),
    secondaryLabel = Color(0x99EBEBF5),
    tertiaryLabel = Color(0x4DEBEBF5),
    separator = Color(0xFF2A2A2E),
    fill = Color(0xFF1C1C1F),
    segmentSelected = Color(0xFF3A3A3E),
    primary = Color(0xFFFF2BD6),
    onPrimary = Color.Black,
    onAccent = Color.Black,
    blue = Color(0xFF00C8FF),
    green = Color(0xFF39FF88),
    red = Color(0xFFFF2D6F),
    orange = Color(0xFFFFB020),
    gray = Color(0xFF8E8E93),
    scrim = Color(0xB3000000),
)

private val LocalIosColors = staticCompositionLocalOf { LightColors }

object Ios {
    val colors: IosColors
        @Composable @ReadOnlyComposable get() = LocalIosColors.current
}

val Team.color: Color
    @Composable @ReadOnlyComposable get() = Ios.colors.team(this)

/**
 * Halo neón difuminado alrededor del elemento (solo en modo oscuro). Va antes del `clip`
 * para que el brillo pueda salir de los bordes. Es intencionadamente tenue.
 */
@Composable
fun Modifier.neonGlow(color: Color, cornerRadius: Dp, radius: Dp = 10.dp, alpha: Float = 0.35f): Modifier {
    if (!Ios.colors.neon) return this
    return drawBehind {
        val paint = Paint().asFrameworkPaint().apply {
            isAntiAlias = true
            this.color = color.copy(alpha = alpha).toArgb()
            maskFilter = BlurMaskFilter(radius.toPx(), BlurMaskFilter.Blur.NORMAL)
        }
        val corner = cornerRadius.toPx()
        drawIntoCanvas { it.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, corner, corner, paint) }
    }
}

/** Texto con brillo neón suave (solo en modo oscuro). */
@Composable
@ReadOnlyComposable
fun TextStyle.neon(color: Color, blur: Float = 16f): TextStyle =
    if (Ios.colors.neon) copy(shadow = Shadow(color.copy(alpha = 0.6f), Offset.Zero, blur)) else this

@Composable
fun IosTheme(dark: Boolean, content: @Composable () -> Unit) {
    val colors = if (dark) NeonColors else LightColors
    val scheme = if (colors.neon) {
        darkColorScheme(primary = colors.blue, background = colors.background, surface = colors.card)
    } else {
        lightColorScheme(primary = colors.blue, background = colors.background, surface = colors.card)
    }
    CompositionLocalProvider(LocalIosColors provides colors) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

/** Fondo de tarjeta con su contorno (el contorno solo se ve en modo oscuro). */
@Composable
fun Modifier.iosCard(shape: Shape): Modifier {
    val colors = Ios.colors
    return clip(shape).background(colors.card).border(1.dp, colors.cardBorder, shape)
}

// ---- Selector claro / oscuro -------------------------------------------------------------------

/** Sol = modo claro, luna = modo oscuro neón. */
@Composable
fun ThemeToggle(dark: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val colors = Ios.colors
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(colors.fill)
            .border(1.dp, colors.cardBorder, CircleShape)
            .padding(2.dp),
    ) {
        ThemeOption(selected = !dark, description = "Modo claro", onClick = { onChange(false) }) { tint ->
            SunIcon(tint)
        }
        ThemeOption(selected = dark, description = "Modo oscuro", onClick = { onChange(true) }) { tint ->
            MoonIcon(tint)
        }
    }
}

@Composable
private fun ThemeOption(
    selected: Boolean,
    description: String,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit,
) {
    val colors = Ios.colors
    val background by animateColorAsState(
        if (selected) colors.segmentSelected else Color.Transparent,
        label = "themeOption",
    )
    val tint = when {
        !selected -> colors.secondaryLabel
        colors.neon -> colors.blue
        else -> colors.orange
    }
    Box(
        modifier = Modifier
            .size(width = 40.dp, height = 30.dp)
            .shadow(if (selected && !colors.neon) 1.dp else 0.dp, CircleShape)
            .background(background, CircleShape)
            .clickable(remember { MutableInteractionSource() }, null, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        icon(tint)
    }
}

@Composable
private fun SunIcon(tint: Color) {
    val glow = Ios.colors.neon
    Canvas(Modifier.size(18.dp)) {
        val c = center
        val unit = size.minDimension
        if (glow) drawCircle(tint.copy(alpha = 0.25f), radius = unit * 0.36f, center = c)
        drawCircle(tint, radius = unit * 0.2f, center = c)
        repeat(8) { i ->
            val angle = Math.toRadians(i * 45.0)
            val dir = Offset(kotlin.math.cos(angle).toFloat(), kotlin.math.sin(angle).toFloat())
            drawLine(
                tint,
                start = c + dir * (unit * 0.32f),
                end = c + dir * (unit * 0.47f),
                strokeWidth = unit * 0.09f,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun MoonIcon(tint: Color) {
    Canvas(Modifier.size(18.dp)) {
        val r = size.minDimension * 0.42f
        val moon = Path().apply {
            op(
                Path().apply { addOval(Rect(center, r)) },
                Path().apply { addOval(Rect(Offset(center.x + r * 0.55f, center.y - r * 0.45f), r * 0.85f)) },
                PathOperation.Difference,
            )
        }
        drawPath(moon, tint)
    }
}

// ---- Tipografía (escala de Apple) --------------------------------------------------------------

object IosType {
    val largeTitle = TextStyle(fontSize = 34.sp, lineHeight = 41.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.2.sp)
    val title1 = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold)
    val title2 = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold)
    val title3 = TextStyle(fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold)
    val headline = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp)
    val body = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, letterSpacing = (-0.2).sp)
    val subheadline = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, letterSpacing = (-0.1).sp)
    val footnote = TextStyle(fontSize = 13.sp, lineHeight = 18.sp)
    val caption = TextStyle(fontSize = 11.sp, lineHeight = 13.sp)
    val score = TextStyle(
        fontSize = 76.sp,
        lineHeight = 80.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-2).sp,
        fontFeatureSettings = "tnum",
    )
}

// ---- Botones -----------------------------------------------------------------------------------

/** Botón relleno de iOS. Al pulsarlo se atenúa en vez de mostrar un ripple. */
@Composable
fun IosButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    container: Color = Ios.colors.primary,
    contentColor: Color = Ios.colors.onPrimary,
    enabled: Boolean = true,
    height: Dp = 52.dp,
    glow: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = modifier
            .height(height)
            .graphicsLayer { alpha = if (!enabled) 0.35f else if (pressed) 0.7f else 1f }
            .then(if (glow && enabled) Modifier.neonGlow(container, 14.dp) else Modifier)
            .clip(RoundedCornerShape(14.dp))
            .background(container)
            .clickable(interaction, null, enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = IosType.headline,
            color = contentColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Botón secundario gris de iOS. */
@Composable
fun IosGrayButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, height: Dp = 52.dp) {
    IosButton(
        text,
        onClick,
        modifier,
        container = Ios.colors.fill,
        contentColor = Ios.colors.label,
        height = height,
        glow = false,
    )
}

/** Botón de texto de barra de navegación. */
@Composable
fun IosTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Ios.colors.blue,
    enabled: Boolean = true,
    bold: Boolean = false,
    backChevron: Boolean = false,
    style: TextStyle = IosType.body,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val tint = when {
        !enabled -> Ios.colors.tertiaryLabel
        pressed -> color.copy(alpha = 0.4f)
        else -> color
    }
    Row(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clickable(interaction, null, enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (backChevron) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(30.dp).offset(x = (-6).dp),
            )
        }
        Text(
            text,
            style = if (bold) style.copy(fontWeight = FontWeight.SemiBold) else style,
            color = tint,
            maxLines = 1,
        )
    }
}

/** Stepper − / + de iOS. */
@Composable
fun IosStepper(
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier,
    minusEnabled: Boolean = true,
    plusEnabled: Boolean = true,
) {
    Row(
        modifier = modifier.height(38.dp).clip(RoundedCornerShape(9.dp)).background(Ios.colors.fill),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StepperHalf("−", onMinus, minusEnabled)
        Box(Modifier.width(0.5.dp).height(20.dp).background(Ios.colors.separator))
        StepperHalf("+", onPlus, plusEnabled)
    }
}

@Composable
private fun StepperHalf(symbol: String, onClick: () -> Unit, enabled: Boolean) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = Modifier
            .width(54.dp)
            .fillMaxHeight()
            .background(if (pressed) Ios.colors.fill else Color.Transparent)
            .clickable(interaction, null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            symbol,
            fontSize = 24.sp,
            fontWeight = FontWeight.Medium,
            color = if (enabled) Ios.colors.label else Ios.colors.tertiaryLabel,
        )
    }
}

/** Interruptor de iOS. */
@Composable
fun IosSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val colors = Ios.colors
    val thumbX by animateDpAsState(if (checked) 22.dp else 2.dp, label = "switchThumb")
    val track by animateColorAsState(if (checked) colors.green else colors.fill, label = "switchTrack")
    Box(
        modifier = Modifier
            .size(width = 51.dp, height = 31.dp)
            .clip(CircleShape)
            .background(track)
            .clickable(remember { MutableInteractionSource() }, null) { onCheckedChange(!checked) },
    ) {
        Box(
            Modifier
                .offset(x = thumbX, y = 2.dp)
                .size(27.dp)
                .shadow(2.dp, CircleShape)
                .background(Color.White, CircleShape),
        )
    }
}

/** Control segmentado de iOS. [tint] colorea la opción elegida (p. ej. con el color del equipo). */
@Composable
fun <T> IosSegmented(
    options: List<T>,
    selected: T?,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    tint: (T) -> Color? = { null },
) {
    val colors = Ios.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(colors.fill)
            .padding(2.dp),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            val optionTint = tint(option)
            val background by animateColorAsState(
                if (isSelected) optionTint ?: colors.segmentSelected else Color.Transparent,
                label = "segment",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .shadow(if (isSelected) 1.dp else 0.dp, RoundedCornerShape(7.dp))
                    .background(background, RoundedCornerShape(7.dp))
                    .clickable(remember { MutableInteractionSource() }, null) { onSelect(option) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(option),
                    style = IosType.footnote,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (isSelected && optionTint != null) colors.onAccent else colors.label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

// ---- Listas agrupadas --------------------------------------------------------------------------

/** Sección de lista "inset grouped": cabecera en versalitas, tarjeta redondeada y pie opcional. */
@Composable
fun IosSection(
    modifier: Modifier = Modifier,
    header: String? = null,
    headerColor: Color = Ios.colors.secondaryLabel,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        if (header != null) {
            Text(
                header.uppercase(),
                style = IosType.footnote,
                color = headerColor,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 7.dp),
            )
        }
        Column(
            modifier = Modifier.fillMaxWidth().iosCard(RoundedCornerShape(12.dp)),
            content = content,
        )
        if (footer != null) {
            Text(
                footer,
                style = IosType.footnote,
                color = Ios.colors.secondaryLabel,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 7.dp),
            )
        }
    }
}

@Composable
fun IosDivider(indent: Dp = 16.dp) {
    Box(
        Modifier
            .padding(start = indent)
            .fillMaxWidth()
            .height(0.5.dp)
            .background(Ios.colors.separator),
    )
}

@Composable
fun IosRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    titleColor: Color = Ios.colors.label,
    leading: @Composable (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
    showChevron: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val colors = Ios.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(if (pressed) colors.cardPressed else Color.Transparent)
            .then(if (onClick != null) Modifier.clickable(interaction, null, onClick = onClick) else Modifier)
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f)) {
            Text(title, style = IosType.body, color = titleColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Text(subtitle, style = IosType.footnote, color = colors.secondaryLabel)
            }
        }
        trailing?.invoke()
        if (showChevron) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.tertiaryLabel,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/** Icono cuadrado redondeado, como en Ajustes. */
@Composable
fun IosIconTile(text: String, color: Color) {
    val neon = Ios.colors.neon
    val shape = RoundedCornerShape(7.dp)
    Box(
        Modifier
            .size(30.dp)
            .neonGlow(color, 7.dp, radius = 6.dp, alpha = 0.3f)
            .clip(shape)
            .background(if (neon) Color.Black else color)
            .border(if (neon) 1.5.dp else 0.dp, if (neon) color else Color.Transparent, shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold).neon(color, blur = 10f),
            color = if (neon) color else Color.White,
            maxLines = 1,
        )
    }
}

@Composable
fun IosBadge(text: String, color: Color, contentColor: Color = Ios.colors.onAccent) {
    Box(
        Modifier
            .neonGlow(color, 14.dp, radius = 8.dp, alpha = 0.3f)
            .clip(CircleShape)
            .background(color)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(text, style = IosType.footnote, fontWeight = FontWeight.SemiBold, color = contentColor, maxLines = 1)
    }
}

// ---- Hoja modal y alertas ----------------------------------------------------------------------

/**
 * Hoja modal que sube desde abajo, como las de iOS. Se dibuja encima del contenido de la pantalla,
 * así que debe colocarse al final de un Box que ocupe toda la pantalla.
 */
@Composable
fun IosSheet(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    dismissOnScrimTap: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    BackHandler(enabled = visible, onBack = onDismissRequest)
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Ios.colors.scrim)
                    .clickable(remember { MutableInteractionSource() }, null) {
                        if (dismissOnScrimTap) onDismissRequest()
                    },
            )
        }
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.BottomCenter).statusBarsPadding().padding(top = 28.dp),
            enter = slideInVertically(spring(dampingRatio = 0.9f, stiffness = 450f)) { it },
            exit = slideOutVertically { it },
        ) {
            val sheetShape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(sheetShape)
                    .background(Ios.colors.background)
                    .border(1.dp, Ios.colors.cardBorder, sheetShape)
                    // Evita que los toques atraviesen la hoja hasta el fondo.
                    .clickable(remember { MutableInteractionSource() }, null) {}
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                Box(
                    Modifier
                        .padding(top = 6.dp)
                        .size(width = 36.dp, height = 5.dp)
                        .clip(CircleShape)
                        .background(Ios.colors.tertiaryLabel)
                        .align(Alignment.CenterHorizontally),
                )
                content()
            }
        }
    }
}

class IosAlertAction(
    val text: String,
    val style: Style = Style.Default,
    val onClick: () -> Unit,
) {
    enum class Style { Default, Preferred, Destructive }
}

/** Alerta centrada de iOS. Con dos acciones se muestran en fila; con más, apiladas. */
@Composable
fun IosAlert(
    title: String,
    actions: List<IosAlertAction>,
    onDismissRequest: () -> Unit,
    message: String? = null,
    content: @Composable (() -> Unit)? = null,
) {
    Dialog(onDismissRequest = onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val colors = Ios.colors
        Column(Modifier.width(280.dp).iosCard(RoundedCornerShape(14.dp))) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(title, style = IosType.headline, color = colors.label, textAlign = TextAlign.Center)
                if (message != null) {
                    Text(message, style = IosType.footnote, color = colors.label, textAlign = TextAlign.Center)
                }
                if (content != null) {
                    Spacer(Modifier.height(10.dp))
                    content()
                }
            }
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(colors.separator))
            if (actions.size == 2) {
                Row(Modifier.fillMaxWidth().height(46.dp)) {
                    AlertButton(actions[0], Modifier.weight(1f).fillMaxHeight())
                    Box(Modifier.width(0.5.dp).fillMaxHeight().background(colors.separator))
                    AlertButton(actions[1], Modifier.weight(1f).fillMaxHeight())
                }
            } else {
                actions.forEachIndexed { index, action ->
                    if (index > 0) Box(Modifier.fillMaxWidth().height(0.5.dp).background(colors.separator))
                    AlertButton(action, Modifier.fillMaxWidth().height(46.dp))
                }
            }
        }
    }
}

@Composable
private fun AlertButton(action: IosAlertAction, modifier: Modifier) {
    val colors = Ios.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = modifier
            .background(if (pressed) colors.cardPressed else Color.Transparent)
            .clickable(interaction, null, onClick = action.onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            action.text,
            style = IosType.body,
            fontWeight = if (action.style == IosAlertAction.Style.Preferred) FontWeight.SemiBold else FontWeight.Normal,
            color = if (action.style == IosAlertAction.Style.Destructive) colors.red else colors.blue,
            maxLines = 1,
        )
    }
}
