package com.personal.tracker.domain

/** Splits exercises into those sharing a main muscle with [main], most shared first, and the rest in the order given. */
fun <T> alike(main: List<String>, all: List<Pair<T, List<String>>>): Pair<List<Pair<T, List<String>>>, List<Pair<T, List<String>>>> {
    val (same, others) = all.partition { (_, muscles) -> muscles.any { it in main } }
    // Of two that share as much, the one that trains less besides is the closer match.
    return same.sortedWith(compareByDescending<Pair<T, List<String>>> { (_, muscles) -> muscles.count { it in main } }.thenBy { it.second.size }) to others
}
