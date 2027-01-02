package lu.unreal.asteroids.ui.training;

import static lu.unreal.asteroids.ui.training.Records.find;
import static lu.unreal.asteroids.ui.training.Records.onSwingThread;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Rectangle;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JRadioButton;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import lu.unreal.asteroids.player.InputSet;
import lu.unreal.asteroids.training.Evolution;
import lu.unreal.asteroids.training.HitRateReward;
import lu.unreal.asteroids.training.OldRuns;
import lu.unreal.asteroids.training.Origin;
import lu.unreal.asteroids.training.Run;
import lu.unreal.asteroids.training.RunLockedException;
import lu.unreal.asteroids.training.RunSettings;
import lu.unreal.asteroids.training.Selection;
import lu.unreal.asteroids.training.TrainingRun;
import lu.unreal.asteroids.world.GameMode;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.Worlds;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

@Timeout(value = 60, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class NewTrainingPanelTest {
    @TempDir
    private Path root;
    private final CompletableFuture<Run> created = new CompletableFuture<>();

    @Test
    void rejectsBadInput() throws Exception {
        onSwingThread(() -> {
            NewTrainingPanel panel = new NewTrainingPanel(new Session(root), created::complete, () -> { });
            assertTrue(panel.check());
            type(panel, "name", "  ");
            type(panel, "seed", "abc");
            type(panel, "population", "1");
            type(panel, "games", "99999999999999");
            click(panel, "Start training");
            for (String field : new String[] {"name", "seed", "population", "games"}) {
                assertFalse(error(panel, field).isBlank(), field);
            }
            type(panel, "name", "Good");
            assertFalse(panel.check());
            assertTrue(error(panel, "name").isBlank());
            assertFalse(error(panel, "seed").isBlank());
            Records.paint(panel, 1280, 900);
            Records.paint(panel, 320, 240);
        });
        try (var files = Files.list(root)) {
            assertEquals(0, files.count());
        }
    }

    @Test
    void theOriginIsShownAndUsed() throws Exception {
        Origin player = OldRuns.player(OldRuns.FORMAT_8, 281);
        onSwingThread(() -> {
            NewTrainingPanel panel = new NewTrainingPanel(new Session(root), player, created::complete, () -> { });
            assertTrue(find(panel, JLabel.class, "origin").getText().contains("generation 281 of \u201ctough-607\u201d"));
            assertTrue(find(panel, JRadioButton.class, "inputs toughness").isSelected());
            assertFalse(find(panel, JTextField.class, "startConnections").isVisible());
            assertTrue(panel.check());
            find(panel, JRadioButton.class, "inputs basic").doClick(0);
            assertTrue(error(panel, "origin").contains("Choose the inputs toughness"), error(panel, "origin"));
            assertFalse(panel.check());
            Records.paint(panel, 1280, 900);
            Records.paint(panel, 320, 240);
            find(panel, JRadioButton.class, "inputs toughness").doClick(0);
            assertTrue(error(panel, "origin").isBlank());
            type(panel, "name", "run");
            type(panel, "population", "10");
            click(panel, "Start training");
        });
        try (TrainingRun run = (TrainingRun) created.get(20, TimeUnit.SECONDS)) {
            assertEquals(Optional.of(player), run.settings().origin());
            assertEquals(InputSet.TOUGHNESS, run.settings().evolution().inputs());
        }
    }

    @Test
    void theOriginCanBeRemoved() throws Exception {
        onSwingThread(() -> {
            NewTrainingPanel panel = new NewTrainingPanel(new Session(root), OldRuns.player(OldRuns.FORMAT_8, 281),
                    created::complete, () -> { });
            assertTrue(find(panel, JRadioButton.class, "inputs toughness").isSelected());
            click(panel, "Remove");
            assertTrue(find(panel, JRadioButton.class, "inputs basic").isSelected());
            assertFalse(find(panel, JLabel.class, "origin").getParent().isVisible());
            assertTrue(find(panel, JTextField.class, "startConnections").isVisible());
            type(panel, "name", "run");
            click(panel, "Start training");
        });
        try (TrainingRun run = (TrainingRun) created.get(20, TimeUnit.SECONDS)) {
            assertEquals(Optional.empty(), run.settings().origin());
            assertEquals(InputSet.BASIC, run.settings().evolution().inputs());
        }
    }

    @Test
    void chosenInputsStayWithoutTheOrigin() throws Exception {
        onSwingThread(() -> {
            for (String chosen : List.of("danger", "toughness", "health")) {
                NewTrainingPanel panel = new NewTrainingPanel(new Session(root), OldRuns.player(OldRuns.FORMAT_8, 281),
                        created::complete, () -> { });
                find(panel, JRadioButton.class, "inputs " + chosen).doClick(0);
                click(panel, "Remove");
                assertTrue(find(panel, JRadioButton.class, "inputs " + chosen).isSelected());
            }
        });
    }

    @Test
    void tooLargeNumbersAreExplained() throws Exception {
        onSwingThread(() -> {
            NewTrainingPanel panel = new NewTrainingPanel(new Session(root), created::complete, () -> { });
            type(panel, "population", "3000000000");
            type(panel, "games", "-99999999999999999999");
            type(panel, "seed", "9223372036854775808");
            assertFalse(panel.check());
            assertTrue(error(panel, "population").contains("3000000000"), error(panel, "population"));
            assertTrue(error(panel, "games").contains("-99999999999999999999"), error(panel, "games"));
            assertTrue(error(panel, "seed").contains("18 digits"), error(panel, "seed"));
            type(panel, "seed", "9223372036854775807");
            panel.check();
            assertTrue(error(panel, "seed").isBlank());
        });
    }

    @Test
    void takenNameIsRejected() throws Exception {
        createRun("My run");
        NewTrainingPanel[] panel = new NewTrainingPanel[1];
        onSwingThread(() -> {
            panel[0] = new NewTrainingPanel(new Session(root), created::complete, () -> { });
            type(panel[0], "name", " my run ");
            click(panel[0], "Start training");
        });
        awaitStart(panel[0]);
        onSwingThread(() -> assertTrue(error(panel[0], "name").contains("already")));
        assertEquals(1, Run.list(root).size());
        assertFalse(created.isDone());
        onSwingThread(() -> {
            type(panel[0], "name", "Another");
            click(panel[0], "Start training");
        });
        try (TrainingRun run = (TrainingRun) created.get(20, TimeUnit.SECONDS)) {
            assertEquals("Another", run.settings().name());
        }
    }

    @Test
    void proposedNameIsUnique() throws Exception {
        String[] name = new String[1];
        onSwingThread(() -> name[0] = find(new NewTrainingPanel(new Session(root.resolve("none")), created::complete, () -> { }),
                JTextField.class, "name").getText());
        createRun(name[0]);
        createRun(name[0] + " (2)");
        NewTrainingPanel[] panel = new NewTrainingPanel[1];
        onSwingThread(() -> panel[0] = new NewTrainingPanel(new Session(root), created::complete, () -> { }));
        String[] shown = {""};
        while (!shown[0].equals(name[0] + " (3)")) {
            Thread.sleep(5);
            onSwingThread(() -> shown[0] = find(panel[0], JTextField.class, "name").getText());
        }
    }

    @Test
    void proposedNameIsUniqueEvenIfTheUserIsFaster() throws Exception {
        String[] name = new String[1];
        onSwingThread(() -> name[0] = find(new NewTrainingPanel(new Session(root.resolve("none")), created::complete, () -> { }),
                JTextField.class, "name").getText());
        createRun(name[0]);
        onSwingThread(() -> click(new NewTrainingPanel(new Session(root), created::complete, () -> { }), "Start training"));
        try (TrainingRun run = (TrainingRun) created.get(20, TimeUnit.SECONDS)) {
            assertEquals(name[0] + " (2)", run.settings().name());
        }
    }

    @Test
    void anotherFolderKeepsWhatWasTyped() throws Exception {
        Path other = root.resolve("other");
        onSwingThread(() -> {
            Session session = new Session(root, (_, _) -> Optional.of(other));
            session.setThreads(1);
            NewTrainingPanel panel = new NewTrainingPanel(session, created::complete, () -> { });
            type(panel, "name", "My run");
            click(panel, "Other folder\u2026");
            assertTrue(find(panel, JTextArea.class, "message").getText().contains(other.toString()));
            click(panel, "Start training");
        });
        try (TrainingRun run = (TrainingRun) created.get(20, TimeUnit.SECONDS)) {
            assertEquals("My run", run.settings().name());
            assertEquals(other, run.folder().getParent());
            assertEquals(1, run.threads());
        }
    }

    @Test
    void createsTheRun() throws Exception {
        onSwingThread(() -> {
            NewTrainingPanel panel = new NewTrainingPanel(new Session(root), created::complete, () -> { });
            type(panel, "name", "My run");
            type(panel, "seed", "-7");
            type(panel, "population", "20");
            type(panel, "games", "3");
            click(panel, "Start training");
        });
        try (TrainingRun run = (TrainingRun) created.get(20, TimeUnit.SECONDS)) {
            assertEquals("My run", run.settings().name());
            assertEquals(-7, run.settings().seed());
            assertEquals(20, run.settings().population());
            assertEquals(3, run.settings().gamesPerPlayer());
        }
    }

    @Test
    void advancedFieldsSayHowNetworksGrow() throws Exception {
        onSwingThread(() -> {
            NewTrainingPanel panel = new NewTrainingPanel(new Session(root), created::complete, () -> { });
            type(panel, "name", "My run");
            click(panel, "Advanced");
            type(panel, "startConnections", "6");
            type(panel, "addNode", "0.25");
            type(panel, "addConnection", "0,5");
            type(panel, "weightNudge", "0.75");
            type(panel, "hitRatePower", "1,5");
            type(panel, "extraGamesFor", "12");
            type(panel, "survivors", "3");
            find(panel, JCheckBox.class, "sameGames").doClick(0);
            type(panel, "gameMinutes", "10");
            find(panel, JCheckBox.class, "risingLevels").doClick(0);
            Records.paint(panel, 1280, 900);
            click(panel, "Start training");
        });
        try (TrainingRun run = (TrainingRun) created.get(20, TimeUnit.SECONDS)) {
            assertEquals(new Evolution(Evolution.DEFAULT.inputs(), 6, 0.25, 0.5, 0.75, HitRateReward.ofPower(1.5),
                    new Selection(12, true, 3)),
                    run.settings().evolution());
            assertEquals(10, run.settings().gameMinutes());
            assertTrue(run.settings().risingStartLevels());
        }
    }

    @Test
    void theInputsCanBeChosen() throws Exception {
        onSwingThread(() -> {
            NewTrainingPanel panel = new NewTrainingPanel(new Session(root), created::complete, () -> { });
            assertTrue(choice(panel, Evolution.DEFAULT.inputs()).isSelected());
            choice(panel, InputSet.BASIC).doClick(0);
            type(panel, "startConnections", "96");
            assertFalse(panel.check());
            choice(panel, InputSet.DANGER).doClick(0);
            assertEquals(" ", error(panel, "startConnections"));
            assertFalse(choice(panel, InputSet.BASIC).isSelected());
            choice(panel, InputSet.BASIC).doClick(0);
            assertEquals("87", find(panel, JTextField.class, "startConnections").getText(), "still all of them");
            choice(panel, InputSet.HEALTH).doClick(0);
            Records.paint(panel, 1280, 900);
            click(panel, "Start training");
            assertFalse(choice(panel, InputSet.BASIC).isEnabled());
        });
        try (TrainingRun run = (TrainingRun) created.get(20, TimeUnit.SECONDS)) {
            assertEquals(InputSet.HEALTH, run.settings().evolution().inputs());
            assertTrue(run.settings().evolution().startsWithAll());
        }
    }

    @Test
    void survivalHasOtherUsualMinutesAndNoLevels() throws Exception {
        String levels = String.valueOf(RunSettings.defaultGameMinutes(GameMode.LEVELS));
        String survival = String.valueOf(RunSettings.defaultGameMinutes(GameMode.SURVIVAL));
        onSwingThread(() -> {
            NewTrainingPanel panel = new NewTrainingPanel(new Session(root), created::complete, () -> { });
            JCheckBox rising = find(panel, JCheckBox.class, "risingLevels");
            JTextField minutes = find(panel, JTextField.class, "gameMinutes");
            rising.doClick(0);
            find(panel, JRadioButton.class, "mode survival").doClick(0);
            assertFalse(rising.isSelected());
            assertFalse(rising.isEnabled());
            assertEquals(survival, minutes.getText());
            find(panel, JRadioButton.class, "mode levels").doClick(0);
            assertTrue(rising.isEnabled());
            assertEquals(levels, minutes.getText());
            type(panel, "gameMinutes", "7");
            find(panel, JRadioButton.class, "mode survival").doClick(0);
            assertEquals("7", minutes.getText(), "what the user typed stays");
            Records.paint(panel, 1280, 900);
            click(panel, "Start training");
            assertFalse(find(panel, JRadioButton.class, "mode levels").isEnabled());
        });
        try (TrainingRun run = (TrainingRun) created.get(20, TimeUnit.SECONDS)) {
            assertEquals(GameMode.SURVIVAL, run.settings().mode());
            assertEquals(7, run.settings().gameMinutes());
        }
    }

    @Test
    void unchangedAdvancedFieldsGiveTheDefaults() throws Exception {
        onSwingThread(() -> click(new NewTrainingPanel(new Session(root), created::complete, () -> { }),
                "Start training"));
        try (TrainingRun run = (TrainingRun) created.get(20, TimeUnit.SECONDS)) {
            assertEquals(Evolution.DEFAULT, run.settings().evolution());
            assertEquals(RunSettings.defaultGameMinutes(GameMode.LEVELS), run.settings().gameMinutes());
            assertFalse(run.settings().risingStartLevels());
        }
    }

    @Test
    void mistakesInHiddenFieldsAreShown() throws Exception {
        onSwingThread(() -> {
            NewTrainingPanel panel = new NewTrainingPanel(new Session(root), created::complete, () -> { });
            JTextField addNode = find(panel, JTextField.class, "addNode");
            assertFalse(addNode.getParent().isVisible());
            type(panel, "addNode", "1.5");
            type(panel, "addConnection", "often");
            type(panel, "weightNudge", "6");
            assertFalse(panel.check());
            assertTrue(addNode.getParent().isVisible());
            assertTrue(error(panel, "addNode").contains("1.5"), error(panel, "addNode"));
            assertFalse(error(panel, "addConnection").isBlank());
            assertTrue(error(panel, "weightNudge").contains("6"), error(panel, "weightNudge"));
            type(panel, "weightNudge", "0");
            type(panel, "hitRatePower", "4");
            assertFalse(panel.check());
            assertTrue(error(panel, "hitRatePower").contains("4"), error(panel, "hitRatePower"));
            type(panel, "hitRatePower", "0");
            type(panel, "addNode", "0");
            type(panel, "addConnection", "0");
            type(panel, "startConnections", "3");
            assertTrue(panel.check());
            click(panel, "Advanced");
            type(panel, "gameMinutes", "61");
            assertFalse(panel.check());
            assertTrue(addNode.getParent().isVisible());
            assertTrue(error(panel, "gameMinutes").contains("1 to 60: 61"), error(panel, "gameMinutes"));
            type(panel, "gameMinutes", "60");
            assertTrue(panel.check());
            type(panel, "startConnections", "0");
            assertFalse(panel.check());
            assertFalse(error(panel, "addConnection").isBlank());
            type(panel, "startConnections", "3000000000");
            assertFalse(panel.check());
            assertTrue(error(panel, "startConnections").contains("3000000000"), error(panel, "startConnections"));
            assertTrue(error(panel, "addConnection").isBlank());
        });
    }

    @Test
    void noMorePlayersThanThereAreCanHaveExtraGames() throws Exception {
        onSwingThread(() -> {
            NewTrainingPanel panel = new NewTrainingPanel(new Session(root), created::complete, () -> { });
            type(panel, "population", "20");
            type(panel, "extraGamesFor", "20");
            assertTrue(panel.check());
            for (String wrong : new String[] {"1", "21", "-1", "3000000000"}) {
                type(panel, "extraGamesFor", wrong);
                assertFalse(panel.check());
                assertTrue(error(panel, "extraGamesFor").endsWith(": " + wrong), error(panel, "extraGamesFor"));
            }
            type(panel, "extraGamesFor", "0");
            type(panel, "survivors", "11");
            assertFalse(panel.check());
            assertTrue(error(panel, "survivors").endsWith(": 11"), error(panel, "survivors"));
            type(panel, "survivors", "0");
            assertTrue(panel.check());
            for (String five : new String[] {"+5", "000005"}) {
                type(panel, "population", five);
                type(panel, "extraGamesFor", "10");
                assertFalse(panel.check(), five);
                assertTrue(error(panel, "population").isBlank(), five);
                assertTrue(error(panel, "extraGamesFor").endsWith(": 10"), error(panel, "extraGamesFor"));
                type(panel, "extraGamesFor", "5");
                assertTrue(panel.check(), five);
            }
            type(panel, "population", "many");
            type(panel, "extraGamesFor", "21");
            assertFalse(panel.check());
            assertTrue(error(panel, "extraGamesFor").isBlank(), "only the population is wrong");
        });
    }

    @Test
    void risingStartLevelsNeedTwoGames() throws Exception {
        onSwingThread(() -> {
            NewTrainingPanel panel = new NewTrainingPanel(new Session(root), created::complete, () -> { });
            type(panel, "games", "1");
            assertTrue(panel.check());
            find(panel, JCheckBox.class, "risingLevels").doClick(0);
            assertFalse(panel.check());
            assertEquals("The games per player must be at least 2 to also start at later levels: 1",
                    error(panel, "games"));
            find(panel, JCheckBox.class, "risingLevels").doClick(0);
            assertEquals(" ", error(panel, "games"));
            find(panel, JCheckBox.class, "risingLevels").doClick(0);
            assertFalse(panel.check());
            type(panel, "games", "2");
            assertTrue(panel.check());
            type(panel, "games", "0");
            assertFalse(panel.check());
            find(panel, JCheckBox.class, "risingLevels").doClick(0);
            assertTrue(error(panel, "games").contains("from 1 to 100: 0"), "other mistakes stay");
        });
    }

    @Test
    void failureIsExplainedAndCanBeRepeated() throws Exception {
        Path file = Files.createFile(root.resolve("not a folder"));
        NewTrainingPanel[] panel = new NewTrainingPanel[1];
        onSwingThread(() -> {
            panel[0] = new NewTrainingPanel(new Session(file), created::complete, () -> { });
            click(panel[0], "Start training");
            assertFalse(find(panel[0], JButton.class, "Start training").isEnabled());
        });
        awaitStart(panel[0]);
        onSwingThread(() -> assertTrue(find(panel[0], JTextArea.class, "message").getText().contains("try again")));
    }

    @Test
    void leavingWhileTheRunIsCreatedClosesIt() throws Exception {
        onSwingThread(() -> {
            NewTrainingPanel panel = new NewTrainingPanel(new Session(root), created::complete, () -> { });
            type(panel, "name", "run");
            click(panel, "Start training");
            click(panel, "Back");
        });
        long end = System.nanoTime() + 20_000_000_000L;
        boolean closed = false;
        while (!closed) {
            assertTrue(System.nanoTime() < end);
            Thread.sleep(20);
            if (!Run.list(root).isEmpty()) {
                try {
                    TrainingRun.open(root.resolve("run"), 1).close();
                    closed = true;
                } catch (RunLockedException e) {
                    // Not closed yet.
                }
            }
        }
        assertFalse(created.isDone());
    }

    @Test
    void smallWindowScrollsToTheMistake() throws Exception {
        NewTrainingPanel[] panel = new NewTrainingPanel[1];
        onSwingThread(() -> {
            panel[0] = new NewTrainingPanel(new Session(root), created::complete, () -> { });
            Records.paint(panel[0], 640, 480);
            click(panel[0], "Advanced");
            Records.paint(panel[0], 640, 480);
        });
        onSwingThread(() -> {
            assertInView(panel[0], "startConnections");
            type(panel[0], "seed", "x");
            type(panel[0], "addConnection", "x");
            click(panel[0], "Start training");
        });
        onSwingThread(() -> {
            assertInView(panel[0], "seed");
            type(panel[0], "seed", "1");
            click(panel[0], "Advanced");
            Records.paint(panel[0], 640, 480);
            click(panel[0], "Start training");
            Records.paint(panel[0], 640, 480);
        });
        onSwingThread(() -> assertInView(panel[0], "addConnection"));
    }

    private static void assertInView(NewTrainingPanel panel, String field) {
        JTextField input = find(panel, JTextField.class, field);
        assertEquals(new Rectangle(input.getSize()), input.getVisibleRect(), field);
    }

    private void createRun(String name) throws Exception {
        TrainingRun.create(root, new RunSettings(name, 1, 2, 1, World.RULES_VERSION, Worlds.RULES, Instant.now()), 1)
                .close();
    }

    /** Waits until the form can be used again. */
    private static void awaitStart(NewTrainingPanel panel) throws Exception {
        boolean[] enabled = new boolean[1];
        while (!enabled[0]) {
            Thread.sleep(5);
            onSwingThread(() -> enabled[0] = find(panel, JButton.class, "Start training").isEnabled());
        }
    }

    private static void type(NewTrainingPanel panel, String field, String text) {
        find(panel, JTextField.class, field).setText(text);
    }

    private static JRadioButton choice(NewTrainingPanel panel, InputSet set) {
        return find(panel, JRadioButton.class, "inputs " + set.label());
    }

    private static String error(NewTrainingPanel panel, String field) {
        return find(panel, JLabel.class, field + "Error").getText();
    }

    private static void click(NewTrainingPanel panel, String button) {
        find(panel, JButton.class, button).doClick(0);
    }
}
