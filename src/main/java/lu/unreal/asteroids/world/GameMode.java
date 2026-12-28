package lu.unreal.asteroids.world;

/** What a game is about. */
public enum GameMode {
    /** Destroy all asteroids of a level to reach the next one. */
    LEVELS("levels"),
    /**
     * Stay alive. There are no levels: new asteroids keep coming at a steady rate, so the field fills up unless the
     * player destroys them. The game has only one ship, and every second gives points.
     */
    SURVIVAL("survival");

    private final String label;

    GameMode(String label) {
        this.label = label;
    }

    /** The name for the command line and the window. */
    public String label() {
        return label;
    }
}
