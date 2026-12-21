package dev.pipboy.pixelated.arcade;

/** The built-in mini-games shown in the ARCADE tab. */
public final class ArcadeGames {
    private ArcadeGames() {}
    public static ArcadeGame[] create() {
        return new ArcadeGame[]{new LockpickGame(), new SwarmGame(), new CoreGuardGame(), new VaultHackerGame(), new CreeperDashGame(), new SnakeGame(), new DodgeGame()};
    }
}
