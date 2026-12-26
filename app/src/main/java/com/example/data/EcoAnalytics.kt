package com.example.data

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

data class CountStat(
    val label: String,
    val count: Long,
    val ratio: Float,
    val secondaryCount: Int = 0,
)

data class RarefactionPoint(
    val sampleIndividuals: Int,
    val expectedSpecies: Double,
)

data class EcologicalSummary(
    val totalRecords: Int,
    val speciesRichness: Int,
    val totalIndividuals: Long,
    val shannonIndex: Double,
    val simpsonDiversity: Double,
    val simpsonDominance: Double,
    val evennessIndex: Double,
    val margalefIndex: Double,
    val bergerParkerIndex: Double,
    val rarefactionCurve: List<RarefactionPoint>,
    val topSpecies: List<CountStat>,
    val behaviorStats: List<CountStat>,
    val habitatStats: List<CountStat>,
    val taxonStats: List<CountStat>,
    val behaviorKeys: List<String>,
    val habitatKeys: List<String>,
    val speciesByBehavior: Map<String, Map<String, Long>>,
    val speciesByHabitat: Map<String, Map<String, Long>>,
    val photoCount: Int,
)

object EcoAnalytics {
    fun analyze(observations: List<Observation>): EcologicalSummary {
        if (observations.isEmpty()) {
            return EcologicalSummary(
                totalRecords = 0,
                speciesRichness = 0,
                totalIndividuals = 0L,
                shannonIndex = 0.0,
                simpsonDiversity = 0.0,
                simpsonDominance = 0.0,
                evennessIndex = 0.0,
                margalefIndex = 0.0,
                bergerParkerIndex = 0.0,
                rarefactionCurve = emptyList(),
                topSpecies = emptyList(),
                behaviorStats = emptyList(),
                habitatStats = emptyList(),
                taxonStats = emptyList(),
                behaviorKeys = emptyList(),
                habitatKeys = emptyList(),
                speciesByBehavior = emptyMap(),
                speciesByHabitat = emptyMap(),
                photoCount = 0,
            )
        }

        val speciesTotals = linkedMapOf<String, Long>()
        val speciesRecords = linkedMapOf<String, Int>()
        val behaviorTotals = linkedMapOf<String, Long>()
        val habitatTotals = linkedMapOf<String, Long>()
        val habitatSpecies = linkedMapOf<String, MutableSet<String>>()
        val taxonTotals = linkedMapOf<String, Long>()
        val taxonSpecies = linkedMapOf<String, MutableSet<String>>()
        val speciesByBehavior = linkedMapOf<String, MutableMap<String, Long>>()
        val speciesByHabitat = linkedMapOf<String, MutableMap<String, Long>>()
        var photoCount = 0

        observations.forEach { obs ->
            val sp = obs.speciesName.trim().ifBlank { "未命名物種" }
            val count = obs.totalCount.coerceAtLeast(1L)
            speciesTotals[sp] = (speciesTotals[sp] ?: 0L) + count
            speciesRecords[sp] = (speciesRecords[sp] ?: 0) + 1

            val behaviors = obs.resolvedBehaviorCounts()
            val spBehMap = speciesByBehavior.getOrPut(sp) { linkedMapOf() }
            behaviors.forEach { (beh, behCount) ->
                behaviorTotals[beh] = (behaviorTotals[beh] ?: 0L) + behCount
                spBehMap[beh] = (spBehMap[beh] ?: 0L) + behCount
            }

            val hab = obs.habitat.trim().ifBlank { "未記錄" }
            habitatTotals[hab] = (habitatTotals[hab] ?: 0L) + count
            habitatSpecies.getOrPut(hab) { mutableSetOf() }.add(sp)
            val spHabMap = speciesByHabitat.getOrPut(sp) { linkedMapOf() }
            spHabMap[hab] = (spHabMap[hab] ?: 0L) + count

            val taxon = obs.taxonGroup.trim().ifBlank { "其他" }
            taxonTotals[taxon] = (taxonTotals[taxon] ?: 0L) + count
            taxonSpecies.getOrPut(taxon) { mutableSetOf() }.add(sp)

            if (obs.photoLocalPath.isNotBlank() || obs.photoFileName.isNotBlank()) {
                photoCount++
            }
        }

        val totalIndividuals = speciesTotals.values.sum()
        val speciesRichness = speciesTotals.size
        val behaviorTotalIndividuals = behaviorTotals.values.sum().coerceAtLeast(1L)
        val maxSpeciesCount = speciesTotals.values.maxOrNull() ?: 0L

        // Shannon-Wiener diversity H' = -sum(p_i * ln(p_i))
        val shannon = if (totalIndividuals > 0L) {
            speciesTotals.values.sumOf { n ->
                val p = n.toDouble() / totalIndividuals.toDouble()
                if (p > 0.0) -p * ln(p) else 0.0
            }
        } else 0.0

        // Simpson's diversity index (1 - D) and dominance (D)
        val simpsonDominance = if (totalIndividuals > 1L) {
            val numerator = speciesTotals.values.sumOf { n -> n.toDouble() * (n.toDouble() - 1.0) }
            val denominator = totalIndividuals.toDouble() * (totalIndividuals.toDouble() - 1.0)
            (numerator / denominator).coerceIn(0.0, 1.0)
        } else if (totalIndividuals == 1L) 1.0 else 0.0
        val simpsonDiversity = (1.0 - simpsonDominance).coerceIn(0.0, 1.0)

        // Pielou's evenness J' = H' / ln(S)
        val evenness = if (speciesRichness > 1) {
            (shannon / ln(speciesRichness.toDouble())).coerceIn(0.0, 1.0)
        } else if (speciesRichness == 1) 1.0 else 0.0

        // Margalef richness index D_Mg = (S - 1) / ln(N)
        val margalef = if (totalIndividuals > 1L && speciesRichness > 1) {
            (speciesRichness - 1).toDouble() / ln(totalIndividuals.toDouble())
        } else 0.0

        // Berger-Parker dominance index d = N_max / N
        val bergerParker = if (totalIndividuals > 0L) {
            maxSpeciesCount.toDouble() / totalIndividuals.toDouble()
        } else 0.0

        // Individual-based analytical Rarefaction Curve E[S_n]
        val rarefaction = computeRarefactionCurve(speciesTotals.values.toList(), totalIndividuals)

        val topSpecies = speciesTotals.entries
            .sortedByDescending { it.value }
            .map { (name, count) ->
                CountStat(
                    label = name,
                    count = count,
                    ratio = if (totalIndividuals > 0L) count.toFloat() / totalIndividuals else 0f,
                    secondaryCount = speciesRecords[name] ?: 0,
                )
            }

        val behaviorStats = behaviorTotals.entries
            .sortedByDescending { it.value }
            .map { (beh, count) ->
                CountStat(
                    label = beh,
                    count = count,
                    ratio = count.toFloat() / behaviorTotalIndividuals,
                )
            }

        val habitatStats = habitatTotals.entries
            .sortedByDescending { it.value }
            .map { (hab, count) ->
                CountStat(
                    label = hab,
                    count = count,
                    ratio = if (totalIndividuals > 0L) count.toFloat() / totalIndividuals else 0f,
                    secondaryCount = habitatSpecies[hab]?.size ?: 0,
                )
            }

        val taxonStats = taxonTotals.entries
            .sortedByDescending { it.value }
            .map { (taxon, count) ->
                CountStat(
                    label = taxon,
                    count = count,
                    ratio = if (totalIndividuals > 0L) count.toFloat() / totalIndividuals else 0f,
                    secondaryCount = taxonSpecies[taxon]?.size ?: 0,
                )
            }

        return EcologicalSummary(
            totalRecords = observations.size,
            speciesRichness = speciesRichness,
            totalIndividuals = totalIndividuals,
            shannonIndex = shannon,
            simpsonDiversity = simpsonDiversity,
            simpsonDominance = simpsonDominance,
            evennessIndex = evenness,
            margalefIndex = margalef,
            bergerParkerIndex = bergerParker,
            rarefactionCurve = rarefaction,
            topSpecies = topSpecies,
            behaviorStats = behaviorStats,
            habitatStats = habitatStats,
            taxonStats = taxonStats,
            behaviorKeys = behaviorStats.map { it.label },
            habitatKeys = habitatStats.map { it.label },
            speciesByBehavior = speciesByBehavior,
            speciesByHabitat = speciesByHabitat,
            photoCount = photoCount,
        )
    }

    /**
     * Exact Hurlbert (1971) individual-based expected species richness E[S_n]
     * computed via log-gamma so large sample sizes never overflow.
     */
    private fun computeRarefactionCurve(counts: List<Long>, totalN: Long, maxPoints: Int = 24): List<RarefactionPoint> {
        if (totalN <= 0L || counts.isEmpty()) return emptyList()
        val nTotal = totalN.toInt().coerceAtLeast(1)
        if (nTotal == 1) {
            return listOf(RarefactionPoint(1, 1.0))
        }

        val sampleSizes = sortedSetOf<Int>()
        sampleSizes.add(1)
        sampleSizes.add(nTotal)
        val steps = (maxPoints - 1).coerceAtLeast(1)
        if (nTotal <= maxPoints) {
            for (n in 1..nTotal) sampleSizes.add(n)
        } else {
            for (i in 1 until steps) {
                val n = ((i.toDouble() / steps.toDouble()) * nTotal).toInt().coerceIn(1, nTotal)
                sampleSizes.add(n)
            }
        }

        val logDenomCache = HashMap<Int, Double>(sampleSizes.size)
        return sampleSizes.map { n ->
            val lnDenom = logDenomCache.getOrPut(n) { lnChoose(nTotal, n) }
            val expected = counts.sumOf { niLong ->
                val ni = niLong.toInt()
                if (nTotal - ni < n) {
                    1.0
                } else {
                    val lnNum = lnChoose(nTotal - ni, n)
                    val probAbsent = exp(lnNum - lnDenom).coerceIn(0.0, 1.0)
                    1.0 - probAbsent
                }
            }
            RarefactionPoint(sampleIndividuals = n, expectedSpecies = expected.coerceIn(0.0, counts.size.toDouble()))
        }
    }

    private fun lnChoose(n: Int, k: Int): Double {
        if (k < 0 || k > n) return Double.NEGATIVE_INFINITY
        if (k == 0 || k == n) return 0.0
        return lnGamma(n + 1.0) - lnGamma(k + 1.0) - lnGamma((n - k) + 1.0)
    }

    // Lanczos approximation of ln(Gamma(z)) accurate to ~1e-12 for z > 0
    private fun lnGamma(z: Double): Double {
        val g = 7
        val coeffs = doubleArrayOf(
            0.99999999999980993,
            676.5203681218851,
            -1259.1392167224028,
            771.32342877765313,
            -176.61502916214059,
            12.507343278686905,
            -0.13857109526572012,
            9.9843695780195716e-6,
            1.5056327351493116e-7,
        )
        if (z < 0.5) {
            return ln(PI) - ln(sin(PI * z)) - lnGamma(1.0 - z)
        }
        val shifted = z - 1.0
        var x = coeffs[0]
        for (i in 1 until g + 2) {
            x += coeffs[i] / (shifted + i)
        }
        val t = shifted + g + 0.5
        return 0.5 * ln(2.0 * PI) + (shifted + 0.5) * ln(t) - t + ln(x)
    }
}
