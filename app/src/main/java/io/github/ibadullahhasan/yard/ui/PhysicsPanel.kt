package io.github.ibadullahhasan.yard.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.ibadullahhasan.yard.physics.Category
import io.github.ibadullahhasan.yard.physics.ParamCatalog
import io.github.ibadullahhasan.yard.physics.ParamSpec
import io.github.ibadullahhasan.yard.physics.PhysicsMode
import io.github.ibadullahhasan.yard.physics.Provenance
import kotlin.math.abs

@Composable
internal fun PhysicsSettings(model: YardViewModel) {
    val revision = model.physicsRevision
    val mode = model.physicsMode
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text(
            "FLIGHT PHYSICS",
            color = Color(0xFF9AA4AD),
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            for (preset in PhysicsMode.entries) {
                PresetChip(
                    label = presetLabel(preset),
                    selected = mode == preset,
                    modified = mode == preset && model.physicsDiffers(),
                    modifier = Modifier.weight(1f),
                ) { model.selectPhysicsPreset(preset) }
            }
        }
        TextButton(onClick = model::resetPhysicsPreset) { Text("Reset preset") }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("Unlock spec values", color = Color.White, modifier = Modifier.weight(1f))
            Switch(
                checked = model.unlockSpec,
                onCheckedChange = model::allowSpecEdits,
            )
        }
        if (ParamCatalog.dragExceedsTilt(model.physicsParams)) {
            Text(
                "Drag at the speed cap is steeper than the tilt cap, so that speed is not reachable.",
                color = Color(0xFFE2B340),
                modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
            )
        }
        for (category in Category.entries) {
            Text(
                category.title.uppercase(),
                color = Color(0xFF9AA4AD),
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
            )
            for (spec in ParamCatalog.all) {
                if (spec.category != category) continue
                ParamRow(model, spec, revision)
            }
        }
        Text(
            "LIVE TELEMETRY",
            color = Color(0xFF9AA4AD),
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
        )
        val live = model.telemetry
        Text("Speed  ${fmt(live.speed)} m/s", color = Color.White)
        Text("Vertical  ${fmt(live.vz)} m/s", color = Color.White, modifier = Modifier.padding(top = 2.dp))
        Text("Tilt  ${fmt(live.tiltDeg)} deg", color = Color.White, modifier = Modifier.padding(top = 2.dp))
        Text("Yaw rate  ${fmt(live.yawRateDeg)} deg/s", color = Color.White, modifier = Modifier.padding(top = 2.dp))
        Text(live.modeLabel, color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
        Text("Rotors  ${live.rpm.toInt()} rpm", color = Color.White, modifier = Modifier.padding(top = 2.dp))
        if (live.thrustLimited) {
            LimitChip("Thrust limit")
        }
    }
}

@Composable
private fun ParamRow(model: YardViewModel, spec: ParamSpec, revision: Int) {
    val value = model.physicsValue(spec.id)
    val locked = model.physicsParams.locked(spec, model.unlockSpec) || value.isNaN()
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp).alpha(if (locked) 0.55f else 1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(spec.label, color = Color.White, modifier = Modifier.weight(1f))
            ProvenanceChip(spec.provenance)
        }
        if (value.isNaN()) {
            Text("n/a in this preset", color = Color(0xFF9AABBA))
            return
        }
        val unit = if (spec.unit.isEmpty()) "" else " ${spec.unit}"
        Text("${fmt(value)}$unit", color = Color(0xFFC5D0D8))
        Slider(
            value = value.toFloat(),
            onValueChange = { model.setPhysicsParam(spec.id, it.toDouble()) },
            valueRange = spec.min.toFloat()..spec.max.toFloat(),
            enabled = !locked,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            var focused by remember(spec.id) { mutableStateOf(false) }
            var text by remember(spec.id, model.physicsMode) { mutableStateOf(fmt(value)) }
            LaunchedEffect(revision, fmt(value), focused, model.physicsMode) {
                if (!focused) text = fmt(value)
            }
            BasicTextField(
                value = text,
                onValueChange = { raw ->
                    text = raw
                    raw.toDoubleOrNull()?.let { model.setPhysicsParam(spec.id, it) }
                },
                enabled = !locked,
                textStyle = TextStyle(color = Color.White),
                cursorBrush = SolidColor(Color.White),
                modifier = Modifier
                    .weight(1f)
                    .background(Color(0xFF2A2A2E), RoundedCornerShape(4.dp))
                    .onFocusChanged { focused = it.isFocused }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
            TextButton(onClick = { model.resetPhysicsParam(spec.id) }, enabled = !locked) { Text("Reset") }
        }
    }
}

@Composable
private fun PresetChip(
    label: String,
    selected: Boolean,
    modified: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier
            .background(if (selected) Color.White else Color(0xFF2A2A2E), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            color = if (selected) Color(0xFF172026) else Color.White,
            fontWeight = FontWeight.SemiBold,
        )
        if (modified) {
            Spacer(Modifier.size(4.dp))
            Canvas(Modifier.size(6.dp)) { drawCircle(Color(0xFFE2B340)) }
        }
    }
}

@Composable
private fun ProvenanceChip(provenance: Provenance) {
    val (label, color) = when (provenance) {
        Provenance.DJI_SPEC -> "DJI" to Color(0xFFD7E4EA)
        Provenance.DERIVED -> "Derived" to Color(0xFF8FB4C9)
        Provenance.FORUM -> "Forum" to Color(0xFFE2B340)
        Provenance.ASSUMED -> "Assumed" to Color(0xFF9AABBA)
    }
    Text(
        label,
        color = Color(0xFF172026),
        modifier = Modifier
            .background(color, RoundedCornerShape(4.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

@Composable
private fun LimitChip(label: String) {
    Text(
        label,
        color = Color(0xFF172026),
        modifier = Modifier
            .padding(top = 4.dp)
            .background(Color(0xFFE2B340), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

private fun presetLabel(mode: PhysicsMode): String = when (mode) {
    PhysicsMode.SPORT -> "Sport"
    PhysicsMode.NORMAL -> "Normal"
    PhysicsMode.CINE -> "Cine"
    PhysicsMode.ATTI -> "ATTI"
}

private fun fmt(value: Double): String = when {
    value.isNaN() -> "n/a"
    abs(value) > 0.0 && abs(value) < 0.001 -> "%.2e".format(value)
    abs(value) >= 100.0 -> "%.0f".format(value)
    else -> "%.3f".format(value)
}
