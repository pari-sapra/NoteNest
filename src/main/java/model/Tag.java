package model;

public class Tag extends BaseEntity implements Displayable {
    private String name;

    public Tag(int id, String name) {
        super(id);
        this.name = name;
    }

    public String getName() {
        return name;
    }

    @Override
    public String getDisplayName() {
        return name;
    }

    @Override
    public String toDisplayString() {
        return String.format("[%d] #%s", id, name);
    }
}
