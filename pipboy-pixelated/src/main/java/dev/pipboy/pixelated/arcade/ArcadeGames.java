package dev.pipboy.pixelated.arcade;

/** The six original mini-games included in the device's ARCADE tab. */
public final class ArcadeGames {
    private ArcadeGames() {}
    public static ArcadeGame[] create() {
        return new ArcadeGame[]{
                new BreakerGame(),
                new VaultHackerGame(),
                new CreeperDashGame(),
                new RedstoneRelayGame(),
                new GeometryRunnerGame(),
                new SpaceInvadersGame()
        };
    }
}