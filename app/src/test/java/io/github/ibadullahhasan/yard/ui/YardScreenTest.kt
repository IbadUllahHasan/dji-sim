package io.github.ibadullahhasan.yard.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.ibadullahhasan.yard.input.Pace
import io.github.ibadullahhasan.yard.sim.AircraftState
import io.github.ibadullahhasan.yard.sim.SpeedMode
import io.github.ibadullahhasan.yard.usb.LinkPhase
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YardScreenTest {
    @Test
    fun aLiveLinkHidesTheCableParagraphAndSaysLive() {
        assertFalse(cableHintVisible(LinkPhase.Connected))
        assertEquals("Live", statusWord(LinkPhase.Connected, Pace.LIVE))
        assertFalse(statusWord(LinkPhase.Connected, Pace.LIVE).contains(' '))
    }

    @Test
    fun aSlowLinkIsOneWord() {
        assertFalse(cableHintVisible(LinkPhase.Connected))
        assertEquals("Slow", statusWord(LinkPhase.Connected, Pace.SLOW))
    }

    @Test
    fun silenceWhileConnectedSaysTheSticksAreFlying() {
        assertFalse(cableHintVisible(LinkPhase.Connected))
        assertEquals("Silent. On-screen sticks are flying.", statusWord(LinkPhase.Connected, Pace.SILENT))
        assertEquals("Silent", statusCue(LinkPhase.Connected, Pace.SILENT))
    }

    @Test
    fun anUnpluggedLinkKeepsTheCableParagraphAndTheReason() {
        assertTrue(cableHintVisible(LinkPhase.NoDevice))
        assertEquals(
            "No controller. Plug in the bottom port, then tap Connect.",
            statusWord(LinkPhase.NoDevice, Pace.SILENT),
        )
        assertEquals(CableHint, "Bottom USB-C, data cable, phone as host. Leave the clamp cable unplugged.")
        assertTrue(cableHintVisible(LinkPhase.NeedsPermission))
        assertEquals(
            "Allow USB access, then the sticks can be read.",
            statusWord(LinkPhase.NeedsPermission, Pace.SILENT),
        )
        assertTrue(cableHintVisible(LinkPhase.Probing))
        assertEquals("Looking for the sticks.", statusWord(LinkPhase.Probing, Pace.SILENT))
        assertTrue(cableHintVisible(LinkPhase.Waiting))
        assertEquals(
            "Waiting for the first stick message.",
            statusWord(LinkPhase.Waiting, Pace.SILENT),
        )
        assertTrue(cableHintVisible(LinkPhase.Failed("The cable stopped sending.")))
        assertEquals(
            "The cable stopped sending.",
            statusWord(LinkPhase.Failed("The cable stopped sending."), Pace.SILENT),
        )
    }

    @Test
    fun theTopStripReadsHeightSpeedDistanceAndMode() {
        val state = AircraftState.start().copy(x = 3f, y = 9f, z = 4f, vx = 0f, vz = 5f)
        assertEquals(5f, distanceFromPad(state), 0.001f)
        assertEquals(5f, hypot(state.vx, state.vz), 0.001f)
        assertEquals("Cine", modeName(SpeedMode.CINE))
        assertEquals("Normal", modeName(SpeedMode.NORMAL))
        assertEquals("Sport", modeName(SpeedMode.SPORT))
    }

    @Test
    fun stickPadsShrinkAndFadeWhileTheRemoteDrives() {
        assertEquals(76.dp, stickPadSize(remoteDriving = true))
        assertEquals(128.dp, stickPadSize(remoteDriving = false))
        assertTrue(stickPadSize(remoteDriving = true) < stickPadSize(remoteDriving = false))
        assertEquals(0.32f, stickPadAlpha(remoteDriving = true), 0.001f)
        assertEquals(1f, stickPadAlpha(remoteDriving = false), 0.001f)
        assertEquals(38.dp, stickPadInwardShift(remoteDriving = true))
        assertEquals(64.dp, stickPadInwardShift(remoteDriving = false))
        assertEquals(stickPadSize(remoteDriving = true) / 2, stickPadInwardShift(remoteDriving = true))
        assertEquals(stickPadSize(remoteDriving = false) / 2, stickPadInwardShift(remoteDriving = false))
    }

    @Test
    fun theGridStaysInsideTheFence() {
        val lines = yardGridSegments()
        assertTrue(lines.isNotEmpty())
        var minX = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY
        var maxZ = Float.NEGATIVE_INFINITY
        for (line in lines) {
            for ((x, z) in listOf(line.x0 to line.z0, line.x1 to line.z1)) {
                assertTrue(x in YardFenceBox.minX..YardFenceBox.maxX)
                assertTrue(z in YardFenceBox.minZ..YardFenceBox.maxZ)
                minX = kotlin.math.min(minX, x)
                maxX = kotlin.math.max(maxX, x)
                minZ = kotlin.math.min(minZ, z)
                maxZ = kotlin.math.max(maxZ, z)
            }
            assertTrue(hypot(line.x1 - line.x0, line.z1 - line.z0) <= YARD_GRID_STEP + 0.01f)
        }
        assertEquals(YardFenceBox.minX, minX, 0.01f)
        assertEquals(YardFenceBox.maxX, maxX, 0.01f)
        assertEquals(YardFenceBox.minZ, minZ, 0.01f)
        assertEquals(YardFenceBox.maxZ, maxZ, 0.01f)
        assertTrue(maxX - minX < 20f)
        assertTrue(maxZ - minZ < 20f)
        assertTrue(lines.size < 200)
    }

    @Test
    fun farGridLinesFadeOut() {
        assertTrue(gridLineAlpha(2f) > gridLineAlpha(12f))
        assertTrue(gridLineAlpha(12f) > gridLineAlpha(24f))
        assertEquals(0f, gridLineAlpha(40f), 0.001f)
    }

    @Test
    fun theYardHasAFenceAPathAnHAndThreeTrees() {
        assertTrue(YardFenceBox.minX < -1.6f && YardFenceBox.maxX > 1.6f)
        assertTrue(YardFenceBox.minZ < -1.6f && YardFenceBox.maxZ > 1.6f)
        val posts = fencePosts()
        assertTrue(posts.size >= 12)
        for ((x, z) in posts) {
            val onX = x == YardFenceBox.minX || x == YardFenceBox.maxX
            val onZ = z == YardFenceBox.minZ || z == YardFenceBox.maxZ
            assertTrue(onX || onZ)
        }
        assertEquals(posts.size, fenceEdges().size)

        for ((x, z) in YardPath) {
            assertTrue(x in YardFenceBox.minX..YardFenceBox.maxX)
            assertTrue(z in YardFenceBox.minZ..YardFenceBox.maxZ)
        }
        assertTrue(YardPath.any { it.second <= 1.6f })
        assertTrue(YardPath.any { it.second > 1.6f })

        assertEquals(3, PadHQuads.size)
        for (quad in PadHQuads) {
            for ((x, z) in quad) {
                assertTrue(kotlin.math.abs(x) < 1.6f)
                assertTrue(kotlin.math.abs(z) < 1.6f)
            }
        }

        assertEquals(3, YardTrees.size)
        for ((x, z) in YardTrees) {
            assertTrue(x in YardFenceBox.minX..YardFenceBox.maxX)
            assertTrue(z in YardFenceBox.minZ..YardFenceBox.maxZ)
            assertFalse(kotlin.math.abs(x) <= 1.6f && kotlin.math.abs(z) <= 1.6f)
        }
    }

    @Test
    fun theFourPolesStayWhereTheyWere() {
        assertEquals(listOf(0f to 10f, 7f to 18f, -7f to 18f, 0f to 28f), YardPoles)
    }

    @Test
    fun noArrowWhenThePadIsInTheView() {
        val ahead = cameraPoint(
            worldX = 0f,
            worldY = 2f,
            worldZ = 12f,
            camX = 0f,
            camY = 2f,
            camZ = 0f,
            yawDeg = 0f,
            gimbalDeg = 0f,
        )
        assertNotNull(ahead)
        assertNull(homeArrow(ahead!!, viewWidth = 1000f, viewHeight = 500f, fovHRadians = CAMERA_FOV_H_RADIANS))

        val lookingDown = cameraPoint(
            worldX = 0f,
            worldY = 0.02f,
            worldZ = 0f,
            camX = 0f,
            camY = 2f,
            camZ = 0f,
            yawDeg = 0f,
            gimbalDeg = -90f,
        )
        assertNotNull(lookingDown)
        assertTrue(lookingDown!!.z > 0.2f)
        assertNull(homeArrow(lookingDown, viewWidth = 1000f, viewHeight = 1800f, fovHRadians = CAMERA_FOV_H_RADIANS))
    }

    @Test
    fun anArrowPointsDownWhenThePadIsUnderALevelCamera() {
        val under = cameraPoint(
            worldX = 0f,
            worldY = 0f,
            worldZ = 0f,
            camX = 0f,
            camY = 2f,
            camZ = 0f,
            yawDeg = 0f,
            gimbalDeg = 0f,
        )
        assertNotNull(under)
        assertTrue(under!!.z < 0.2f)
        val arrow = homeArrow(under, viewWidth = 1080f, viewHeight = 1920f, fovHRadians = CAMERA_FOV_H_RADIANS)
        assertNotNull(arrow)
        assertTrue(arrow!!.y > 1920f * 0.8f)
        assertTrue(arrow.dirY > 0f)
    }

    @Test
    fun anArrowSitsOnTheSideWhenThePadIsBehindTheCamera() {
        val behind = cameraPoint(
            worldX = 0f,
            worldY = 0f,
            worldZ = 0f,
            camX = 0f,
            camY = 8f,
            camZ = 40f,
            yawDeg = 0f,
            gimbalDeg = 0f,
        )
        assertNotNull(behind)
        assertTrue(behind!!.z < 0f)
        val arrow = homeArrow(behind, viewWidth = 1000f, viewHeight = 500f, fovHRadians = CAMERA_FOV_H_RADIANS)
        assertNotNull(arrow)
        assertTrue(arrow!!.x < 50f || arrow.x > 950f)
        assertTrue(arrow.y in 150f..350f)
    }

    @Test
    fun anArrowSitsOnTheEdgeWhenThePadIsBesideTheView() {
        val aside = cameraPoint(
            worldX = -30f,
            worldY = 2f,
            worldZ = 8f,
            camX = 0f,
            camY = 2f,
            camZ = 0f,
            yawDeg = 0f,
            gimbalDeg = 0f,
        )
        assertNotNull(aside)
        assertTrue(aside!!.z > 0.2f)
        val arrow = homeArrow(aside, viewWidth = 1000f, viewHeight = 500f, fovHRadians = CAMERA_FOV_H_RADIANS)
        assertNotNull(arrow)
        assertTrue(arrow!!.x > 900f)
    }

    @Test
    fun connectIsNotConnectedUntilTheLinkIsLive() {
        assertEquals("Not connected", connectLabel(LinkPhase.NoDevice))
        assertEquals("Not connected", connectLabel(LinkPhase.Waiting))
        assertEquals("Not connected", connectLabel(LinkPhase.Failed("The cable stopped sending.")))
        assertEquals(NotConnectedRed, connectColor(LinkPhase.NoDevice))
        assertFalse(connectPressAsksBeforeDisconnect(LinkPhase.NoDevice))

        assertEquals("Connected", connectLabel(LinkPhase.Connected))
        assertEquals(LiveGreen, connectColor(LinkPhase.Connected))
        assertEquals(Color(0xFF128A45), LiveGreen)
        assertTrue(connectPressAsksBeforeDisconnect(LinkPhase.Connected))
    }

    @Test
    fun aWidePhonePullsTheLeftHudLeftAndTheTopHudSitsHigh() {
        assertEquals(12.dp, leftHudPadding(700))
        assertEquals(2.dp, leftHudPadding(823))
        assertEquals(2.dp, leftHudPadding(988))
        assertTrue(leftHudPadding(988) < leftHudPadding(700))
        assertTrue(TopHudPadding < 12.dp)
        assertFalse(JOYSTICK_LOGIC_OPENS_EXPANDED)
        assertEquals("1.3", APP_VERSION)
        assertTrue(ScreenChangelog.size >= 8)
        assertTrue(ScreenChangelog.none { it.contains('\n') || it.length > 120 })
        assertTrue(ScreenChangelog.any { it.contains("was 1.2") && it.contains("now 1.3, grey at the bottom") && it.contains("tap opens") })
        assertTrue(ScreenChangelog.none { it.contains("The version is 1.1") })
        assertEquals(
            "The screen had these checklist lines apart. They are now together.",
            ScreenChangelog.last(),
        )
        assertEquals(320, sidebarEnterOffsetPx(320))
        assertTrue(sidebarEnterOffsetPx(180) > 0)
        assertEquals(0, sidebarEnterOffsetPx(0))
        assertEquals(SidebarMaxWidth, sidebarWidth(900.dp))
        assertTrue(sidebarWidth(900.dp) < 900.dp)
        assertTrue(sidebarWidth(200.dp) < SidebarMaxWidth)
        assertTrue(sidebarWidth(200.dp) < 200.dp)
    }

    @Test
    fun aFarAircraftStaysInsideTheMapAndPointsOut() {
        val size = 100f
        val margin = 10f
        val glyph = minimapPoint(
            worldX = 400f,
            worldZ = 400f,
            centerX = 0f,
            centerZ = 0f,
            sizePx = size,
            marginPx = margin,
        )
        assertTrue(glyph.offMap)
        assertEquals(size - margin, glyph.x, 0.5f)
        assertEquals(margin, glyph.y, 0.5f)
        assertTrue(glyph.x in margin..size - margin)
        assertTrue(glyph.y in margin..size - margin)
        assertTrue(glyph.outX > 0.4f)
        assertTrue(glyph.outY < -0.4f)
    }

    @Test
    fun aFarPadStaysInsideTheMapAndPointsOut() {
        val size = 80f
        val margin = 8f
        val pad = minimapPoint(
            worldX = 0f,
            worldZ = 0f,
            centerX = 200f,
            centerZ = 0f,
            sizePx = size,
            marginPx = margin,
        )
        assertTrue(pad.offMap)
        assertEquals(margin, pad.x, 0.5f)
        assertTrue(pad.x in margin..size - margin)
        assertTrue(pad.y in margin..size - margin)
        assertTrue(pad.outX < -0.5f)
    }

    @Test
    fun flyingFarKeepsTheAircraftAndThePadInsideWithHeading() {
        val size = 80f
        val margin = 8f
        val layout = minimapLayout(
            aircraftX = 300f,
            aircraftZ = 0f,
            yawDeg = 90f,
            homeX = 0f,
            homeZ = 0f,
            sizePx = size,
            marginPx = margin,
        )
        for (mark in listOf(layout.aircraft, layout.pad)) {
            assertTrue(mark.x in margin..size - margin)
            assertTrue(mark.y in margin..size - margin)
            assertTrue(mark.offMap)
        }
        assertTrue(layout.aircraft.outX > 0f)
        assertTrue(layout.pad.outX < 0f)
        assertEquals(90f, layout.yawDeg, 0.01f)
    }

    @Test
    fun anOffMapHomeArrowStaysInsideTheMinimap() {
        val size = 80f
        val margin = 8f
        val layout = minimapLayout(
            aircraftX = 300f,
            aircraftZ = 0f,
            yawDeg = 90f,
            homeX = 0f,
            homeZ = 0f,
            sizePx = size,
            marginPx = margin,
        )
        assertTrue(layout.pad.offMap)
        assertTrue(layout.pad.outX < 0f)
        val origin = minimapOrigin(size, size)
        val arrow = mapEdgeArrow(
            layout.pad.x + origin.x,
            layout.pad.y + origin.y,
            layout.pad.outX,
            layout.pad.outY,
            size,
            size,
        )
        assertTrue(arrow.inside(size, size))
        assertTrue(arrow.tipX < layout.pad.x)
        assertTrue(arrow.tipX >= 0f)
        val along = layout.pad.outX * (arrow.tipX - (arrow.leftX + arrow.rightX) / 2f) +
            layout.pad.outY * (arrow.tipY - (arrow.leftY + arrow.rightY) / 2f)
        assertTrue(along > 2f)
    }

    @Test
    fun anOffMapAircraftArrowStaysInsideTheMinimap() {
        val width = 120f
        val height = 80f
        val layout = minimapLayout(
            aircraftX = 300f,
            aircraftZ = 40f,
            yawDeg = 15f,
            homeX = 0f,
            homeZ = 0f,
            sizePx = minOf(width, height),
            marginPx = 8f,
        )
        val origin = minimapOrigin(width, height)
        for (mark in listOf(layout.aircraft, layout.pad)) {
            assertTrue(mark.offMap)
            val arrow = mapEdgeArrow(
                mark.x + origin.x,
                mark.y + origin.y,
                mark.outX,
                mark.outY,
                width,
                height,
            )
            assertTrue(arrow.inside(width, height))
            val along = mark.outX * (arrow.tipX - (arrow.leftX + arrow.rightX) / 2f) +
                mark.outY * (arrow.tipY - (arrow.leftY + arrow.rightY) / 2f)
            assertTrue(along > 2f)
        }
        assertEquals(15f, layout.yawDeg, 0.01f)
    }

    @Test
    fun aShortHopLeavesBothMarksOffTheEdge() {
        val layout = minimapLayout(
            aircraftX = 4f,
            aircraftZ = 6f,
            yawDeg = 20f,
            homeX = 0f,
            homeZ = 0f,
            sizePx = 80f,
            marginPx = 8f,
        )
        assertFalse(layout.aircraft.offMap)
        assertFalse(layout.pad.offMap)
        assertTrue(layout.aircraft.x > layout.pad.x)
        assertTrue(layout.aircraft.y < layout.pad.y)
        assertEquals(20f, layout.yawDeg, 0.01f)
    }

    @Test
    fun theHorizonStaysLevel() {
        val level = horizonEnds(1000f, 500f, gimbalDeg = 0f, CAMERA_FOV_H_RADIANS)
        assertEquals(250f, level.centerY, 0.5f)
        assertEquals(level.centerY, level.leftY, 0.5f)
        assertEquals(level.centerY, level.rightY, 0.5f)

        val wheelDown = horizonEnds(1000f, 500f, gimbalDeg = -20f, CAMERA_FOV_H_RADIANS)
        assertTrue(wheelDown.centerY < level.centerY)
        assertEquals(wheelDown.leftY, wheelDown.rightY, 0.5f)

        val ahead = cameraPoint(0f, 2f, 20f, 0f, 2f, 0f, yawDeg = 0f, gimbalDeg = 0f)
        val right = cameraPoint(-10f, 2f, 10f, 0f, 2f, 0f, yawDeg = 0f, gimbalDeg = 0f)
        assertNotNull(ahead)
        assertNotNull(right)
        assertEquals(0f, ahead!!.y, 0.05f)
        assertEquals(0f, right!!.y, 0.05f)
        assertTrue(right.x > 0f)
    }

    @Test
    fun eachMapKeepsTheHomePadAndTheYardKeepsItsPieces() {
        for (map in FlightMap.entries) {
            assertTrue(builtWorld(map).hasHomePad())
        }
        val yard = builtWorld(FlightMap.YARD)
        assertEquals(4, yard.poleCount)
        assertEquals(3, yard.treeCount)
        assertTrue(yard.hasHouse)
        assertEquals("The fenced yard, the house, and the four poles.", yard.note)
        val park = builtWorld(FlightMap.PARK)
        assertTrue(park.hasPond)
        assertEquals(6, park.treeCount)
        assertFalse(park.hasHouse)
        val block = builtWorld(FlightMap.BLOCK)
        assertTrue(block.hasStreet)
        assertTrue(block.buildingWest && block.buildingEast)
    }

    @Test
    fun solidFacesDrawFartherOnesFirst() {
        assertEquals(listOf(1, 2, 0), orderByDepth(listOf(1f, 9f, 4f)))
    }

    @Test
    fun anUpwardFaceIsBrighterThanOneFacingAwayFromTheLight() {
        val up = shadeColor(Color.White, 0f, 1f, 0f)
        val away = shadeColor(Color.White, 0.55f, -0.78f, -0.36f)
        assertTrue(up.red > away.red)
    }

    @Test
    fun switchingMapReturnsToTheOpeningView() {
        val flying = AircraftState.start().copy(x = 20f, y = 9f, z = 6f, yawDeg = 40f, gimbalDeg = -30f)
        val same = chooseMap(FlightMap.YARD, FlightMap.YARD, flying)
        assertEquals(FlightMap.YARD, same.first)
        assertEquals(20f, same.second.x, 0.01f)
        val next = chooseMap(FlightMap.YARD, FlightMap.PARK, flying)
        assertEquals(FlightMap.PARK, next.first)
        assertEquals(3f, next.second.x, 0.01f)
        assertEquals(4f, next.second.y, 0.01f)
        assertEquals(-12f, next.second.z, 0.01f)
        assertEquals(0f, next.second.yawDeg, 0.01f)
        assertEquals(-10f, next.second.gimbalDeg, 0.01f)
        assertEquals(flying.homeX, next.second.homeX, 0.01f)
    }

    @Test
    fun aFingerOnThePictureDoesNotYawOrTilt() {
        val flying = AircraftState.start().copy(x = 3f, y = 6f, z = 5f, yawDeg = 25f, gimbalDeg = -40f)
        val held = poseAfterPictureDrag(flying, yawDeltaDeg = 30f, gimbalDeltaDeg = 12f, invertWheel = false)
        val reversed = poseAfterPictureDrag(flying, yawDeltaDeg = -18f, gimbalDeltaDeg = 9f, invertWheel = true)
        assertEquals(flying, held)
        assertEquals(flying, reversed)
        assertEquals(25f, held.yawDeg, 0.001f)
        assertEquals(-40f, held.gimbalDeg, 0.001f)
    }
}
