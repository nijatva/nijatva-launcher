package com.nijatva.launcher.data

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * One setting: its key, its default, its current value, and what to do when it changes.
 *
 * The alternative — a `var` plus a `fun setSomething()` — gives Kotlin two declarations with
 * the same JVM signature, and the build fails. Keeping the value and the writer in one object
 * makes that impossible, and puts the side effect (clearing a cache, redrawing the grid) next
 * to the setting it belongs to instead of inside every caller.
 *
 * The value lives in a Compose state, so reading [get] from a composable subscribes it: the
 * screen redraws when the setting changes, with no observer to register.
 */
sealed class Pref<T>(
    val key: String,
    val defaultValue: T,
    private val onChange: (() -> Unit)? = null,
) {
    private var state by mutableStateOf(defaultValue)
    private var loaded = false

    /** The current value, read from disk the first time. */
    fun get(): T {
        if (!loaded) {
            state = read()
            loaded = true
        }
        return state
    }

    /**
     * Forgets the cached value, so the next read comes from disk again.
     *
     * A backup restore writes straight to SharedPreferences, and the objects here would
     * otherwise keep serving what they read before it.
     */
    fun invalidate() {
        loaded = false
    }

    /** Writes the value and runs the side effect this setting carries. */
    fun set(value: T) {
        state = value
        loaded = true
        write(value)
        onChange?.invoke()
    }

    protected abstract fun read(): T
    protected abstract fun write(value: T)

    abstract class Base<T>(
        key: String,
        defaultValue: T,
        onChange: (() -> Unit)?,
        protected val prefs: SharedPreferences,
    ) : Pref<T>(key, defaultValue, onChange)
}

/** A true/false setting. */
class BoolPref(
    key: String,
    defaultValue: Boolean,
    prefs: SharedPreferences,
    onChange: (() -> Unit)? = null,
) : Pref.Base<Boolean>(key, defaultValue, onChange, prefs) {
    override fun read(): Boolean = prefs.getBoolean(key, defaultValue)
    override fun write(value: Boolean) = prefs.edit().putBoolean(key, value).apply()
}

/** A whole-number setting, clamped to the range it declares. */
class IntPref(
    key: String,
    defaultValue: Int,
    prefs: SharedPreferences,
    private val range: IntRange = Int.MIN_VALUE..Int.MAX_VALUE,
    onChange: (() -> Unit)? = null,
) : Pref.Base<Int>(key, defaultValue, onChange, prefs) {
    override fun read(): Int = prefs.getInt(key, defaultValue).coerceIn(range)
    override fun write(value: Int) = prefs.edit().putInt(key, value.coerceIn(range)).apply()
}

/** A percentage or a slider value. */
class FloatPref(
    key: String,
    defaultValue: Float,
    prefs: SharedPreferences,
    onChange: (() -> Unit)? = null,
) : Pref.Base<Float>(key, defaultValue, onChange, prefs) {
    override fun read(): Float = prefs.getFloat(key, defaultValue)
    override fun write(value: Float) = prefs.edit().putFloat(key, value).apply()
}

/** Text, and anything stored as text. */
class StringPref(
    key: String,
    defaultValue: String,
    prefs: SharedPreferences,
    onChange: (() -> Unit)? = null,
) : Pref.Base<String>(key, defaultValue, onChange, prefs) {
    override fun read(): String = prefs.getString(key, defaultValue) ?: defaultValue
    override fun write(value: String) = prefs.edit().putString(key, value).apply()
}
