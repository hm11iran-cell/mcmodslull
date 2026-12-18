package dev.pipboy.pixelated.arcade;

/** Registry of installed arcade games. */
public final class ArcadeGames {
    private ArcadeGames() {}
    public static ArcadeGame[] create() { return new ArcadeGame[]{new SnakeGame(), new BreakerGame(), new DodgeGame()}; }
}
