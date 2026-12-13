package model;

/** Interface: anything that can describe itself for the console. */
public interface Displayable {
    /** Full multi-line description. */
    String toDisplayString();

    /** One-line description (default method, can be overridden). */
    default String shortLabel() {
        return toDisplayString();
    }
}
