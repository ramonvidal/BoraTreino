package com.boratreino.feature.today

import com.boratreino.core.model.Machine
import com.boratreino.core.model.StarterMachine
import java.text.Normalizer

private val MARKS = Regex("\\p{Mn}+")

/** [text] lower-cased with accents removed and trimmed: "Tríceps" and "triceps" become the same. */
internal fun searchKey(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(MARKS, "").lowercase().trim()

/** True when [name] contains [query], ignoring case and accents; a blank [query] matches everything. */
internal fun matchesSearch(name: String, query: String): Boolean {
    val wanted = searchKey(query)
    return wanted.isEmpty() || searchKey(name).contains(wanted)
}

/** The picker's search: the machines whose name contains [query] (case and accents ignored); all of them when it is blank. */
internal fun filterMachinesByName(machines: List<Machine>, query: String): List<Machine> =
    machines.filter { matchesSearch(it.name, query) }

/** The same search over the library machines; it matches the English and the Portuguese name. */
internal fun filterStartersByName(starters: List<StarterMachine>, query: String): List<StarterMachine> =
    starters.filter { matchesSearch(it.name, query) || matchesSearch(it.namePt, query) }
