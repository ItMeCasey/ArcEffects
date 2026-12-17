package com.itmecasey.arceffects.script;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** An effect's layers laid out in time, with repeats written out. */
public final class Timeline {
    /** One thing to do: this layer, this many ticks after the effect was played. */
    public record Step(int tick, Layer layer) {
    }

    private final List<Step> steps;

    Timeline(List<Layer> layers) {
        List<Step> out = new ArrayList<>();
        for (Layer layer : layers) {
            for (int i = 0; i < layer.times; i++) {
                out.add(new Step(layer.at + i * layer.every, layer));
            }
        }
        // stable, so layers on the same tick run in the order they were written
        out.sort(Comparator.comparingInt(Step::tick));
        steps = Collections.unmodifiableList(out);
    }

    public List<Step> steps() {
        return steps;
    }

    /** Ticks until the last step has run and the last visual has finished, not counting visuals that last until stopped. */
    public int duration(Overrides overrides) {
        int end = 0;
        for (Step step : steps) {
            int life = step.layer().spec == null ? 0 : Math.max(0, overrides.apply(step.layer().spec).life());
            end = Math.max(end, step.tick() + life);
        }
        return end;
    }

    /** Whether something in it stays until the effect is stopped. */
    public boolean lasting(Overrides overrides) {
        for (Step step : steps) {
            if (step.layer().spec != null && overrides.apply(step.layer().spec).life() <= 0) {
                return true;
            }
        }
        return false;
    }

    public Cursor cursor() {
        return new Cursor();
    }

    /** Walks the steps once, handing out the ones that have come due. */
    public final class Cursor {
        private int next;

        public List<Step> due(int elapsed) {
            int from = next;
            while (next < steps.size() && steps.get(next).tick() <= elapsed) {
                next++;
            }
            return steps.subList(from, next);
        }

        public boolean finished() {
            return next >= steps.size();
        }
    }
}
