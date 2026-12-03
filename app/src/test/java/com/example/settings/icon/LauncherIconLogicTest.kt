package com.example.settings.icon

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherIconLogicTest {

    private val optionA = LAUNCHER_ICON_OPTIONS.first { it.isDefault }
    private val optionB = LAUNCHER_ICON_OPTIONS.first { !it.isDefault }

    @Test
    fun defaultStatesResolvesToDefault() {
        val states = mapOf(
            optionA.aliasClassName to ALIAS_STATE_DEFAULT,
            optionB.aliasClassName to ALIAS_STATE_DISABLED
        )
        assertEquals(optionA, resolveCurrentLauncherIcon(states))
    }

    @Test
    fun bEnabledResolvesToOptionB() {
        val states = mapOf(
            optionA.aliasClassName to ALIAS_STATE_DISABLED,
            optionB.aliasClassName to ALIAS_STATE_ENABLED
        )
        assertEquals(optionB, resolveCurrentLauncherIcon(states))
    }

    @Test
    fun bothEnabledResolvesToDefault() {
        val states = mapOf(
            optionA.aliasClassName to ALIAS_STATE_ENABLED,
            optionB.aliasClassName to ALIAS_STATE_ENABLED
        )
        assertEquals(optionA, resolveCurrentLauncherIcon(states))
    }

    @Test
    fun noneEnabledResolvesToDefault() {
        val states = mapOf(
            optionA.aliasClassName to ALIAS_STATE_DISABLED,
            optionB.aliasClassName to ALIAS_STATE_DISABLED
        )
        assertEquals(optionA, resolveCurrentLauncherIcon(states))
    }

    @Test
    fun defaultStateInterpretsManifestFlag() {
        val states = mapOf(
            optionA.aliasClassName to ALIAS_STATE_DEFAULT,
            optionB.aliasClassName to ALIAS_STATE_DEFAULT
        )
        assertEquals(optionA, resolveCurrentLauncherIcon(states))
    }

    @Test
    fun selectEnablesTargetBeforeDisablingOthers() {
        val calls = mutableListOf<Pair<String, Int>>()
        applyLauncherIconSelection(optionB, LAUNCHER_ICON_OPTIONS) { aliasClassName, state ->
            calls.add(aliasClassName to state)
        }
        assertEquals(
            listOf(
                optionB.aliasClassName to ALIAS_STATE_ENABLED,
                optionA.aliasClassName to ALIAS_STATE_DISABLED
            ),
            calls
        )
        assertTrue(LAUNCHER_ICON_OPTIONS.all { it.aliasClassName.startsWith("com.example.") })
        assertFalse(LAUNCHER_ICON_OPTIONS.any { it.aliasClassName.startsWith("com.workoutfitness.app") })
    }
}
