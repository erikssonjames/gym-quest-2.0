/**
 * Personal records and leaderboards. A personal record is the best set of an exercise among the
 * workouts that count, worked out when it is asked for and never stored. A leaderboard ranks the
 * sets a reviewer has seen on video. Records pay no XP. The analysis of a player's training, a part
 * of HeroWeight Plus, reads the same workouts ({@code docs/decisions/0052}).
 */
@org.springframework.modulith.ApplicationModule(displayName = "Records")
package com.heroweight.records;
