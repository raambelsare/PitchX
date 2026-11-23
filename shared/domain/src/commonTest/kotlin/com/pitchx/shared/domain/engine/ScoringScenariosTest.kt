package com.pitchx.shared.domain.engine

import com.pitchx.shared.domain.model.scoring.*
import kotlin.test.*

class ScoringScenariosTest {

    private val rules = MatchRules.STANDARD_LEATHER_BALL
    private val battingTeam = TeamRoster(
        teamId = "team_bat",
        teamName = "Batting XI",
        squad = (1..11).map { "player_$it" },
        battingOrder = (1..11).map { "player_$it" }
    )
    private val bowlingTeam = TeamRoster(
        teamId = "team_bowl",
        teamName = "Bowling XI",
        squad = (12..22).map { "player_$it" },
        battingOrder = (12..22).map { "player_$it" }
    )

    private fun startInnings(target: Int? = null): InningsState {
        val startEvent = MatchEvent.InningsStarted(
            id = "start_1",
            sequenceNumber = 1L,
            timestampEpochMs = 1000L,
            inningsNumber = if (target == null) 1 else 2,
            battingTeamId = battingTeam.teamId,
            bowlingTeamId = bowlingTeam.teamId,
            strikerId = "player_1",
            nonStrikerId = "player_2"
        )
        val prev = if (target != null) InningsState(
            inningsNumber = 1,
            battingTeamId = bowlingTeam.teamId,
            bowlingTeamId = battingTeam.teamId,
            currentRuns = target - 1,
            overState = OverState(20, rules),
            currentStrikerId = "player_12",
            currentNonStrikerId = "player_13"
        ) else null
        return ScoringEngine.initializeInnings(startEvent, rules, previousInnings = prev)
    }

    private fun selectBowler(state: InningsState, bowlerId: String): InningsState {
        val event = MatchEvent.BowlerSelected(
            id = "bowler_${state.overState.overNumber}",
            sequenceNumber = 2L,
            timestampEpochMs = 1001L,
            bowlerId = bowlerId
        )
        val res = ScoringEngine.applyEvent(state, event, rules, battingTeam)
        assertTrue(res is ScoringResult.Success, "Expected BowlerSelected success")
        return res.value
    }

    // Scenario a: 1 run off the bat on the last ball of an over
    @Test
    fun scenarioA_singleOnLastBallOfOverRotatesStrikeAndEndsOver() {
        var state = selectBowler(startInnings(), "player_12")
        // Bowl 5 dots
        repeat(5) { i ->
            val res = ScoringEngine.applyEvent(
                state,
                MatchEvent.Delivery(
                    id = "del_${i + 1}",
                    sequenceNumber = (i + 3).toLong(),
                    timestampEpochMs = 1000L + i,
                    outcome = DeliveryOutcome.Dot()
                ),
                rules,
                battingTeam
            )
            state = (res as ScoringResult.Success).value
        }
        assertEquals(5, state.overState.legalBallCount)
        assertEquals("player_1", state.currentStrikerId)
        assertEquals("player_2", state.currentNonStrikerId)

        // 6th ball: 1 run off bat ran
        val lastBallRes = ScoringEngine.applyEvent(
            state,
            MatchEvent.Delivery(
                id = "del_6",
                sequenceNumber = 8L,
                timestampEpochMs = 1010L,
                outcome = DeliveryOutcome.Runs(1),
                runsRan = 1
            ),
            rules,
            battingTeam
        )
        assertTrue(lastBallRes is ScoringResult.Success)
        val finalState = lastBallRes.value

        // Physical run: player_1 -> NS, player_2 -> S. Over completes: ends swap again -> player_1 is striker!
        assertEquals(1, finalState.currentRuns)
        assertEquals(0, finalState.wicketsFallen)
        assertEquals("player_1", finalState.currentStrikerId)
        assertEquals("player_2", finalState.currentNonStrikerId)
        assertEquals(1, finalState.overState.overNumber)
        assertTrue(finalState.overState.isOverComplete)
        assertFalse(finalState.isFreeHitActive)
        assertEquals(PendingAction.BowlerSelectionRequired, finalState.pendingAction)
    }

    // Scenario b: Boundary four on ball 1, then a single on ball 2
    @Test
    fun scenarioB_boundaryFourThenSingleRotatesStrike() {
        var state = selectBowler(startInnings(), "player_12")

        // Ball 1: Boundary 4
        val b1 = ScoringEngine.applyEvent(
            state,
            MatchEvent.Delivery(
                id = "del_1",
                sequenceNumber = 3L,
                timestampEpochMs = 1002L,
                outcome = DeliveryOutcome.Runs(4),
                runsRan = 0
            ),
            rules,
            battingTeam
        )
        state = (b1 as ScoringResult.Success).value
        assertEquals(4, state.currentRuns)
        assertEquals(0, state.wicketsFallen)
        assertEquals("player_1", state.currentStrikerId)
        assertEquals("player_2", state.currentNonStrikerId)
        assertEquals(1, state.overState.legalBallCount)

        // Ball 2: Single (runsRan = 1)
        val b2 = ScoringEngine.applyEvent(
            state,
            MatchEvent.Delivery(
                id = "del_2",
                sequenceNumber = 4L,
                timestampEpochMs = 1003L,
                outcome = DeliveryOutcome.Runs(1),
                runsRan = 1
            ),
            rules,
            battingTeam
        )
        state = (b2 as ScoringResult.Success).value
        assertEquals(5, state.currentRuns)
        assertEquals(0, state.wicketsFallen)
        assertEquals("player_2", state.currentStrikerId)
        assertEquals("player_1", state.currentNonStrikerId)
        assertEquals(2, state.overState.legalBallCount)
        assertFalse(state.isFreeHitActive)
        assertEquals(PendingAction.None, state.pendingAction)
    }

    // Scenario c: Wide with 2 byes ran on ball 3
    @Test
    fun scenarioC_wideWithTwoByesAddsThreeRunsKeepsStrike() {
        var state = selectBowler(startInnings(), "player_12")
        // Bowl 2 dots
        repeat(2) { i ->
            val res = ScoringEngine.applyEvent(
                state,
                MatchEvent.Delivery(
                    id = "del_${i + 1}",
                    sequenceNumber = (i + 3).toLong(),
                    timestampEpochMs = 1000L + i,
                    outcome = DeliveryOutcome.Dot()
                ),
                rules,
                battingTeam
            )
            state = (res as ScoringResult.Success).value
        }
        assertEquals(2, state.overState.legalBallCount)

        // Ball 3: Wide with 2 byes ran
        val wideRes = ScoringEngine.applyEvent(
            state,
            MatchEvent.Delivery(
                id = "del_wide",
                sequenceNumber = 5L,
                timestampEpochMs = 1005L,
                outcome = DeliveryOutcome.Wide(penaltyRuns = 1, byesOrOverthrows = 2),
                runsRan = 2
            ),
            rules,
            battingTeam
        )
        state = (wideRes as ScoringResult.Success).value
        assertEquals(3, state.currentRuns)
        assertEquals(0, state.wicketsFallen)
        // 2 physical runs ran = even = batters return to original ends!
        assertEquals("player_1", state.currentStrikerId)
        assertEquals("player_2", state.currentNonStrikerId)
        assertEquals(2, state.overState.legalBallCount) // unchanged
        assertFalse(state.isFreeHitActive)
        assertEquals(PendingAction.None, state.pendingAction)
    }

    // Scenario d: No-ball with 1 run, then a wide on the free hit, then a legal ball
    @Test
    fun scenarioD_noBallThenWidePreservesFreeHitThenLegalConsumesIt() {
        var state = selectBowler(startInnings(), "player_12")
        // 2 dots
        repeat(2) { i ->
            val res = ScoringEngine.applyEvent(
                state,
                MatchEvent.Delivery(
                    id = "del_${i + 1}",
                    sequenceNumber = (i + 3).toLong(),
                    timestampEpochMs = 1000L + i,
                    outcome = DeliveryOutcome.Dot()
                ),
                rules,
                battingTeam
            )
            state = (res as ScoringResult.Success).value
        }

        // 1. No-ball with 1 run off bat ran
        val nbRes = ScoringEngine.applyEvent(
            state,
            MatchEvent.Delivery(
                id = "del_nb",
                sequenceNumber = 5L,
                timestampEpochMs = 1005L,
                outcome = DeliveryOutcome.NoBall(penaltyRuns = 1, runsOffBat = 1),
                runsRan = 1
            ),
            rules,
            battingTeam
        )
        state = (nbRes as ScoringResult.Success).value
        assertEquals(2, state.currentRuns) // 1 NB penalty + 1 bat
        assertEquals(0, state.wicketsFallen)
        assertEquals("player_2", state.currentStrikerId) // 1 run ran swaps strike
        assertEquals("player_1", state.currentNonStrikerId)
        assertEquals(2, state.overState.legalBallCount)
        assertTrue(state.isFreeHitActive)

        // 2. Wide on Free Hit
        val wideRes = ScoringEngine.applyEvent(
            state,
            MatchEvent.Delivery(
                id = "del_wide",
                sequenceNumber = 6L,
                timestampEpochMs = 1006L,
                outcome = DeliveryOutcome.Wide(penaltyRuns = 1),
                runsRan = 0
            ),
            rules,
            battingTeam
        )
        state = (wideRes as ScoringResult.Success).value
        assertEquals(3, state.currentRuns)
        assertEquals(2, state.overState.legalBallCount)
        assertTrue(state.isFreeHitActive) // Wide preserves free hit!

        // 3. Legal Dot ball consumes Free Hit
        val dotRes = ScoringEngine.applyEvent(
            state,
            MatchEvent.Delivery(
                id = "del_dot",
                sequenceNumber = 7L,
                timestampEpochMs = 1007L,
                outcome = DeliveryOutcome.Dot(),
                runsRan = 0
            ),
            rules,
            battingTeam
        )
        state = (dotRes as ScoringResult.Success).value
        assertEquals(3, state.currentRuns)
        assertEquals(3, state.overState.legalBallCount)
        assertFalse(state.isFreeHitActive) // Consumed
        assertEquals(PendingAction.None, state.pendingAction)
    }

    // Scenario e: Caught on the last ball of an over, batters had crossed
    @Test
    fun scenarioE_caughtOnLastBallOfOverRotatesStrikeToSurvivingBatterAfterNewBatter() {
        var state = selectBowler(startInnings(), "player_12")
        repeat(5) { i ->
            val res = ScoringEngine.applyEvent(
                state,
                MatchEvent.Delivery(
                    id = "del_${i + 1}",
                    sequenceNumber = (i + 3).toLong(),
                    timestampEpochMs = 1000L + i,
                    outcome = DeliveryOutcome.Dot()
                ),
                rules,
                battingTeam
            )
            state = (res as ScoringResult.Success).value
        }

        // 6th ball: Caught dismissal. runsRan = 0 per ICC 33.3 // TODO verify exact clause numbering in official PDF
        val caughtRes = ScoringEngine.applyEvent(
            state,
            MatchEvent.Delivery(
                id = "del_6",
                sequenceNumber = 8L,
                timestampEpochMs = 1010L,
                outcome = DeliveryOutcome.Wicket(type = WicketType.CAUGHT),
                dismissal = DismissalDetails(
                    dismissedBatterId = "player_1",
                    type = WicketType.CAUGHT,
                    assistedById = "player_14",
                    dismissedAtEnd = PitchEnd.STRIKER_END
                )
            ),
            rules,
            battingTeam
        )
        state = (caughtRes as ScoringResult.Success).value
        assertEquals(0, state.currentRuns)
        assertEquals(1, state.wicketsFallen)
        assertEquals(6, state.overState.legalBallCount)
        assertTrue(state.overState.isOverComplete)
        assertEquals(PendingAction.NewBatterRequired(PitchEnd.STRIKER_END), state.pendingAction)

        // Apply NewBatter
        val nbRes = ScoringEngine.applyEvent(
            state,
            MatchEvent.NewBatter(
                id = "nb_3",
                sequenceNumber = 9L,
                timestampEpochMs = 1015L,
                batterId = "player_3"
            ),
            rules,
            battingTeam
        )
        state = (nbRes as ScoringResult.Success).value

        // In ICC Clause 18.11.2 // TODO verify exact clause numbering in official PDF, new batter enters at striker end, but over completion swaps ends:
        // surviving batter (player_2) takes strike for next over, player_3 is non-striker!
        assertEquals("player_2", state.currentStrikerId)
        assertEquals("player_3", state.currentNonStrikerId)
        assertEquals(PendingAction.BowlerSelectionRequired, state.pendingAction)
    }

    // Scenario f: Run out while attempting 2nd run with 1 completed (both batters tested)
    @Test
    fun scenarioF_runOutAttemptingSecondRunBothBatters() {
        // Case 1: 1 run completed, then original striker (player_1) out at STRIKER_END
        // The broken end is STRIKER_END: survivor (player_2) is placed at NON_STRIKER_END.
        // Incoming batter (player_3) takes broken end: STRIKER_END (on strike).
        run {
            var state = selectBowler(startInnings(), "player_12")
            val roRes = ScoringEngine.applyEvent(
                state,
                MatchEvent.Delivery(
                    id = "del_ro1",
                    sequenceNumber = 3L,
                    timestampEpochMs = 1002L,
                    outcome = DeliveryOutcome.Runs(1), // 1 run completed
                    runsRan = 1,
                    dismissal = DismissalDetails(
                        dismissedBatterId = "player_1",
                        type = WicketType.RUN_OUT,
                        dismissedAtEnd = PitchEnd.STRIKER_END
                    )
                ),
                rules,
                battingTeam
            )
            state = (roRes as ScoringResult.Success).value
            assertEquals(1, state.currentRuns)
            assertEquals(1, state.wicketsFallen)
            assertEquals(PendingAction.NewBatterRequired(PitchEnd.STRIKER_END), state.pendingAction)

            val nbRes = ScoringEngine.applyEvent(
                state,
                MatchEvent.NewBatter(id = "nb_3", sequenceNumber = 4L, timestampEpochMs = 1005L, batterId = "player_3"),
                rules,
                battingTeam
            )
            state = (nbRes as ScoringResult.Success).value
            // player_3 takes STRIKER_END (on strike), player_2 is at NON_STRIKER_END
            assertEquals("player_3", state.currentStrikerId)
            assertEquals("player_2", state.currentNonStrikerId)
        }

        // Case 2: 1 run completed, then original non-striker (player_2) out at NON_STRIKER_END (bowler's end)
        // The broken end is NON_STRIKER_END: survivor (player_1) is placed at STRIKER_END (on strike).
        // Incoming batter (player_3) takes broken end: NON_STRIKER_END.
        run {
            var state = selectBowler(startInnings(), "player_12")
            val roRes = ScoringEngine.applyEvent(
                state,
                MatchEvent.Delivery(
                    id = "del_ro2",
                    sequenceNumber = 3L,
                    timestampEpochMs = 1002L,
                    outcome = DeliveryOutcome.Runs(1),
                    runsRan = 1,
                    dismissal = DismissalDetails(
                        dismissedBatterId = "player_2",
                        type = WicketType.RUN_OUT,
                        dismissedAtEnd = PitchEnd.NON_STRIKER_END
                    )
                ),
                rules,
                battingTeam
            )
            state = (roRes as ScoringResult.Success).value
            assertEquals(1, state.currentRuns)
            assertEquals(1, state.wicketsFallen)
            assertEquals(PendingAction.NewBatterRequired(PitchEnd.NON_STRIKER_END), state.pendingAction)

            val nbRes = ScoringEngine.applyEvent(
                state,
                MatchEvent.NewBatter(id = "nb_3", sequenceNumber = 4L, timestampEpochMs = 1005L, batterId = "player_3"),
                rules,
                battingTeam
            )
            state = (nbRes as ScoringResult.Success).value
            // player_1 is at STRIKER_END (on strike), player_3 takes NON_STRIKER_END
            assertEquals("player_1", state.currentStrikerId)
            assertEquals("player_3", state.currentNonStrikerId)
        }
    }

    // Scenario g: 10th wicket on last ball of innings 2: Tie vs Defending team win
    @Test
    fun scenarioG_tenthWicketLastBallInningsTwoTieVsDefendingWin() {
        val teamA = battingTeam // Team A bats first
        val teamB = bowlingTeam // Team B chases second
        val toss = TossResult(wonByTeamId = teamA.teamId, electedToBat = true)

        // Sub-scenario 1: Scores level (Tie)
        run {
            val innings1 = startInnings().copy(currentRuns = 149, isInningsComplete = true, completionReason = InningsEndReason.MAX_OVERS_REACHED)
            val innings2Start = ScoringEngine.initializeInnings(
                MatchEvent.InningsStarted("s2", 1L, 2000L, 2, teamB.teamId, teamA.teamId, "player_12", "player_13"),
                rules,
                previousInnings = innings1
            )
            var state = selectBowler(innings2Start, "player_1")
            val simState = state.copy(
                currentRuns = 149,
                wicketsFallen = 9,
                overState = OverState(overNumber = 20, rules = rules).let {
                    var o = it
                    repeat(5) { o = o.recordDelivery(DeliveryOutcome.Dot()) }
                    o
                }
            )
            val wicket10Res = ScoringEngine.applyEvent(
                simState,
                MatchEvent.Delivery(
                    id = "del_last",
                    sequenceNumber = 50L,
                    timestampEpochMs = 3000L,
                    outcome = DeliveryOutcome.Wicket(type = WicketType.BOWLED),
                    dismissal = DismissalDetails(
                        dismissedBatterId = "player_12",
                        type = WicketType.BOWLED,
                        dismissedAtEnd = PitchEnd.STRIKER_END
                    )
                ),
                rules,
                teamB
            )
            val endState = (wicket10Res as ScoringResult.Success).value
            assertTrue(endState.isInningsComplete)
            assertEquals(InningsEndReason.ALL_OUT, endState.completionReason)

            val matchState = MatchState(
                matchId = "match_1",
                rules = rules,
                teamA = teamA,
                teamB = teamB,
                tossResult = toss,
                inningsList = listOf(innings1, endState)
            )
            val matchResult = ScoringEngine.deriveMatchResult(matchState)
            assertEquals(MatchResult.Tie, matchResult)
        }

        // Sub-scenario 2: Chasing team 1 run short (148 chasing 150 -> Defending team win by 1 run)
        run {
            val innings1 = startInnings().copy(currentRuns = 149, isInningsComplete = true, completionReason = InningsEndReason.MAX_OVERS_REACHED)
            val innings2Start = ScoringEngine.initializeInnings(
                MatchEvent.InningsStarted("s2", 1L, 2000L, 2, teamB.teamId, teamA.teamId, "player_12", "player_13"),
                rules,
                previousInnings = innings1
            )
            var state = selectBowler(innings2Start, "player_1")
            val simState = state.copy(
                currentRuns = 148,
                wicketsFallen = 9,
                overState = OverState(overNumber = 20, rules = rules).let {
                    var o = it
                    repeat(5) { o = o.recordDelivery(DeliveryOutcome.Dot()) }
                    o
                }
            )
            val wicket10Res = ScoringEngine.applyEvent(
                simState,
                MatchEvent.Delivery(
                    id = "del_last",
                    sequenceNumber = 50L,
                    timestampEpochMs = 3000L,
                    outcome = DeliveryOutcome.Wicket(type = WicketType.BOWLED),
                    dismissal = DismissalDetails(
                        dismissedBatterId = "player_12",
                        type = WicketType.BOWLED,
                        dismissedAtEnd = PitchEnd.STRIKER_END
                    )
                ),
                rules,
                teamB
            )
            val endState = (wicket10Res as ScoringResult.Success).value
            assertTrue(endState.isInningsComplete)
            assertEquals(InningsEndReason.ALL_OUT, endState.completionReason)

            val matchState = MatchState(
                matchId = "match_1",
                rules = rules,
                teamA = teamA,
                teamB = teamB,
                tossResult = toss,
                inningsList = listOf(innings1, endState)
            )
            val matchResult = ScoringEngine.deriveMatchResult(matchState)
            assertEquals(MatchResult.WinByRuns(winningTeamId = teamA.teamId, runMargin = 1), matchResult)
        }
    }

    // Scenario h: Chase completed on a no-ball in the middle of an over
    @Test
    fun scenarioH_chaseCompletedOnNoBallMidOverEndsInningsImmediately() {
        val teamA = battingTeam // Team A bats first
        val teamB = bowlingTeam // Team B chases second
        val toss = TossResult(wonByTeamId = teamA.teamId, electedToBat = true)

        val innings1 = startInnings().copy(currentRuns = 119, isInningsComplete = true, completionReason = InningsEndReason.MAX_OVERS_REACHED)
        val innings2Start = ScoringEngine.initializeInnings(
            MatchEvent.InningsStarted("s2", 1L, 2000L, 2, teamB.teamId, teamA.teamId, "player_12", "player_13"),
            rules,
            previousInnings = innings1
        )
        assertEquals(120, innings2Start.targetRuns)

        var state = selectBowler(innings2Start, "player_1")
        val simState = state.copy(
            currentRuns = 119,
            wicketsFallen = 3,
            overState = OverState(overNumber = 15, rules = rules).let {
                var o = it
                repeat(3) { o = o.recordDelivery(DeliveryOutcome.Dot()) }
                o
            }
        )
        // No-ball gives 1 penalty run -> 120 runs -> Target achieved!
        val nbRes = ScoringEngine.applyEvent(
            simState,
            MatchEvent.Delivery(
                id = "del_nb",
                sequenceNumber = 30L,
                timestampEpochMs = 1500L,
                outcome = DeliveryOutcome.NoBall(penaltyRuns = 1, runsOffBat = 0),
                runsRan = 0
            ),
            rules,
            teamB
        )
        val endState = (nbRes as ScoringResult.Success).value
        assertEquals(120, endState.currentRuns)
        assertTrue(endState.isInningsComplete)
        assertEquals(InningsEndReason.TARGET_ACHIEVED, endState.completionReason)
        assertFalse(endState.isFreeHitActive)
        assertEquals(PendingAction.None, endState.pendingAction)

        val matchState = MatchState(
            matchId = "match_1",
            rules = rules,
            teamA = teamA,
            teamB = teamB,
            tossResult = toss,
            inningsList = listOf(innings1, endState)
        )
        val matchResult = ScoringEngine.deriveMatchResult(matchState)
        // Assert full equality: winningTeamId = teamB, wicketsMargin = 10 - 3 = 7, ballsRemaining = (20*6) - (14*6 + 3) = 120 - 87 = 33
        assertEquals(
            MatchResult.WinByWickets(
                winningTeamId = teamB.teamId,
                wicketsMargin = 7,
                ballsRemaining = 33
            ),
            matchResult
        )
    }

    // Replay version of Scenario H: full event history replayed to produce exact target achieved state
    @Test
    fun scenarioH_replayEventStreamCompletesChaseOnNoBall() {
        val teamA = battingTeam
        val teamB = bowlingTeam
        val toss = TossResult(wonByTeamId = teamA.teamId, electedToBat = true)
        val innings1 = startInnings().copy(currentRuns = 119, isInningsComplete = true, completionReason = InningsEndReason.MAX_OVERS_REACHED)

        val events = mutableListOf<MatchEvent>()
        events.add(MatchEvent.InningsStarted("s2", 1L, 1000L, 2, teamB.teamId, teamA.teamId, "player_12", "player_13"))

        var seq = 2L
        // Overs 1..14 bowled cleanly by alternating player_1, player_2, player_3
        val bowlers = listOf("player_1", "player_2", "player_3", "player_4", "player_5")
        for (over in 1..14) {
            val bowler = bowlers[(over - 1) % bowlers.size]
            events.add(MatchEvent.BowlerSelected("b_$over", seq++, 1000L + seq, bowler))
            // 4 singles (4 runs) + 1 four (4 runs) + 1 dot = 8 runs
            repeat(4) {
                events.add(MatchEvent.Delivery("del_${over}_$it", seq++, 1000L + seq, DeliveryOutcome.Runs(1), runsRan = 1))
            }
            events.add(MatchEvent.Delivery("del_${over}_four", seq++, 1000L + seq, DeliveryOutcome.Runs(4), runsRan = 0))
            events.add(MatchEvent.Delivery("del_${over}_dot", seq++, 1000L + seq, DeliveryOutcome.Dot()))
        }
        // Over 14 was bowled by index 13 % 5 = 3 -> player_4.
        // Over 15 bowled by player_5 (valid, not consecutive).
        events.add(MatchEvent.BowlerSelected("b_15", seq++, 1000L + seq, "player_5"))
        // Ball 1: 3 wickets fall or runs scored. Let's do 3 dismissals + runs:
        // Ball 1: Runs(4) -> 116 runs
        events.add(MatchEvent.Delivery("del_15_1", seq++, 1000L + seq, DeliveryOutcome.Runs(4), runsRan = 0))
        // Ball 2: Runs(2) with 2 ran -> 118 runs
        events.add(MatchEvent.Delivery("del_15_2", seq++, 1000L + seq, DeliveryOutcome.Runs(2), runsRan = 2))
        // Ball 3: Runs(1) with 1 ran -> 119 runs
        events.add(MatchEvent.Delivery("del_15_3", seq++, 1000L + seq, DeliveryOutcome.Runs(1), runsRan = 1))

        // Ball 4 (still mid-over, 3 legal balls bowled): NoBall(1) -> 120 runs -> Target achieved!
        events.add(MatchEvent.Delivery("del_15_4_nb", seq++, 1000L + seq, DeliveryOutcome.NoBall(1)))

        val derivedRes = ScoringEngine.deriveInningsState(events, rules, teamB, previousInnings = innings1)
        if (derivedRes is ScoringResult.Failure) {
            fail("Derivation failed with error: ${derivedRes.error}")
        }
        val endState = (derivedRes as ScoringResult.Success).value

        assertEquals(120, endState.currentRuns)
        assertTrue(endState.isInningsComplete)
        assertEquals(InningsEndReason.TARGET_ACHIEVED, endState.completionReason)

        val matchState = MatchState(
            matchId = "match_replay",
            rules = rules,
            teamA = teamA,
            teamB = teamB,
            tossResult = toss,
            inningsList = listOf(innings1, endState)
        )
        val matchResult = ScoringEngine.deriveMatchResult(matchState)
        assertEquals(
            MatchResult.WinByWickets(
                winningTeamId = teamB.teamId,
                wicketsMargin = 10,
                ballsRemaining = 33
            ),
            matchResult
        )
    }

    // Scenario i: Wicket (stumped) on a wide, then undo, with new batter already selected
    @Test
    fun scenarioI_stumpedOnWideWithNewBatterThenUndoRestoresExactState() {
        val initialInnings = selectBowler(startInnings(), "player_12")
        val events = mutableListOf<MatchEvent>(
            MatchEvent.InningsStarted("init", 1L, 1000L, 1, battingTeam.teamId, bowlingTeam.teamId, "player_1", "player_2"),
            MatchEvent.BowlerSelected("bowl_1", 2L, 1001L, "player_12")
        )

        // Capture initial full state before delivery
        val stateBeforeDelivery = (ScoringEngine.deriveInningsState(events, rules, battingTeam) as ScoringResult.Success).value

        // 1. Stumped on wide
        val wideStumped = MatchEvent.Delivery(
            id = "del_stumped",
            sequenceNumber = 3L,
            timestampEpochMs = 1002L,
            outcome = DeliveryOutcome.Wide(penaltyRuns = 1),
            dismissal = DismissalDetails(
                dismissedBatterId = "player_1",
                type = WicketType.STUMPED,
                dismissedAtEnd = PitchEnd.STRIKER_END
            )
        )
        events.add(wideStumped)

        // 2. New batter enters
        val newBatter = MatchEvent.NewBatter(
            id = "nb_3",
            sequenceNumber = 4L,
            timestampEpochMs = 1003L,
            batterId = "player_3"
        )
        events.add(newBatter)

        val stateBeforeUndo = (ScoringEngine.deriveInningsState(events, rules, battingTeam) as ScoringResult.Success).value
        assertEquals(1, stateBeforeUndo.currentRuns)
        assertEquals(1, stateBeforeUndo.wicketsFallen)
        assertEquals("player_3", stateBeforeUndo.currentStrikerId)

        // 3. User hits Undo
        // Compute void targets:
        val void1 = MatchEvent.EventVoided("v1", 5L, 1004L, targetEventId = "nb_3")
        val void2 = MatchEvent.EventVoided("v2", 6L, 1005L, targetEventId = "del_stumped")
        events.add(void1)
        events.add(void2)

        // 4. Replay derivation
        val stateAfterUndo = (ScoringEngine.deriveInningsState(events, rules, battingTeam) as ScoringResult.Success).value

        // Full state equality assertion
        assertEquals(stateBeforeDelivery, stateAfterUndo)
    }
}
