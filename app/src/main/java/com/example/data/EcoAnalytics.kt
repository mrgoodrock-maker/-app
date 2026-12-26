package com.example.data

import kotlin.math.ln

data class CountStat(
    val label: String,
    val count: Long,
    val ratio: Float,
    val secondaryCount: Int = 0, // e.g., record count or species richness
)

data class EcologicalSummary(
    val totalRecords: Int,
    val speciesRichness: Int,
    val totalIndividuals: Long,
    val shannonIndex: Double,
    val simpsonDiversity: Double,
    val evennessIndex: Double,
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
                evennessIndex = 0.0,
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

        // Shannon-Wiener diversity H' = -sum(p_i * ln(p_i))
        val shannon = if (totalIndividuals > 0L) {
            speciesTotals.values.sumOf { n ->
                val p = n.toDouble() / totalIndividuals.toDouble()
                if (p > 0.0) -p * ln(p) else 0.0
            }
        } else 0.0

        // Simpson's diversity index 1 - D = 1 - sum(n_i * (n_i - 1)) / (N * (N - 1))
        val simpson = if (totalIndividuals > 1L) {
            val numerator = speciesTotals.values.sumOf { n -> n.toDouble() * (n.toDouble() - 1.0) }
            val denominator = totalIndividuals.toDouble() * (totalIndividuals.toDouble() - 1.0)
            (1.0 - (numerator / denominator)).coerceIn(0.0, 1.0)
        } else 0.0

        // Pielou's evenness J' = H' / ln(S)
        val evenness = if (speciesRichness > 1) {
            (shannon / ln(speciesRichness.toDouble())).coerceIn(0.0, 1.0)
        } else if (speciesRichness == 1) 1.0 else 0.0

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
            simpsonDiversity = simpson,
            evennessIndex = evenness,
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
}
