package com.itmecasey.arceffects.script;

/** What is wrong with an effect or trigger definition, and where in it. */
public final class Problem extends IllegalArgumentException {
    private final String path, problem;

    public Problem(String path, String problem) {
        super(path + ": " + problem);
        this.path = path;
        this.problem = problem;
    }

    /** The JSON path, such as {@code $.layers[2].radius}. */
    public String path() {
        return path;
    }

    public String problem() {
        return problem;
    }
}
