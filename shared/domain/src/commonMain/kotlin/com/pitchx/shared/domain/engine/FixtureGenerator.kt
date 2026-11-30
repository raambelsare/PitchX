package com.pitchx.shared.domain.engine

import com.pitchx.shared.domain.model.tournament.TournamentFixture
import com.pitchx.shared.domain.model.tournament.TournamentFormat
import com.pitchx.shared.domain.util.IdGenerator

object FixtureGenerator {

    fun generate(
        tournamentId: String,
        format: TournamentFormat,
        teams: List<String>,
        idGenerator: IdGenerator
    ): List<TournamentFixture> {
        val cleanTeams = teams.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (cleanTeams.size < 2) return emptyList()
        return when (format) {
            TournamentFormat.ROUND_ROBIN -> generateRoundRobin(tournamentId, cleanTeams, idGenerator)
            TournamentFormat.KNOCKOUT -> generateKnockoutRound1(tournamentId, cleanTeams, idGenerator)
        }
    }

    private fun generateRoundRobin(
        tournamentId: String,
        teams: List<String>,
        idGenerator: IdGenerator
    ): List<TournamentFixture> {
        val fixtures = mutableListOf<TournamentFixture>()
        for (i in teams.indices) {
            for (j in i + 1 until teams.size) {
                fixtures.add(
                    TournamentFixture(
                        id = idGenerator.generate(),
                        tournamentId = tournamentId,
                        roundNumber = 1,
                        teamAName = teams[i],
                        teamBName = teams[j]
                    )
                )
            }
        }
        return fixtures
    }

    private fun generateKnockoutRound1(
        tournamentId: String,
        teams: List<String>,
        idGenerator: IdGenerator
    ): List<TournamentFixture> {
        var bracketSize = 1
        while (bracketSize < teams.size) bracketSize *= 2
        val byes = bracketSize - teams.size
        // First `byes` teams advance to Round 2 automatically; remaining teams play Round 1
        val round1Teams = teams.drop(byes)
        val fixtures = mutableListOf<TournamentFixture>()
        var idx = 0
        while (idx + 1 < round1Teams.size) {
            fixtures.add(
                TournamentFixture(
                    id = idGenerator.generate(),
                    tournamentId = tournamentId,
                    roundNumber = 1,
                    teamAName = round1Teams[idx],
                    teamBName = round1Teams[idx + 1]
                )
            )
            idx += 2
        }
        return fixtures
    }
}
