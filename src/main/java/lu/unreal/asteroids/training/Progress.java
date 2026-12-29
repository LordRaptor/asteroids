package lu.unreal.asteroids.training;

import java.util.OptionalInt;

/**
 * How far a run is with what it is doing.
 *
 * @param part how much is done of what a line on the screen should show, from 0 to 1: the generation, or the rounds up
 *        to the next save
 * @param done how many training games of the generation, decisions of the round or test games are done
 * @param all how many there are
 * @param tested the player whose test games are played, or nothing during training
 */
public record Progress(double part, int done, int all, OptionalInt tested) {
}
