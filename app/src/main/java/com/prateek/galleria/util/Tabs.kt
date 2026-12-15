package com.prateek.galleria.util

/**
 * The tab [by] steps from [current] (+1 next, -1 previous), or `null` at either end. From a value
 * that isn't one of the tabs, the first tab.
 */
fun <T> List<Pair<T, String>>.step(current: T, by: Int): T? {
    val index = indexOfFirst { it.first == current }
    val target = if (index < 0) 0 else index + by
    return getOrNull(target)?.first?.takeIf { it != current }
}
