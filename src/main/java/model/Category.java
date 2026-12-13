package model;

public class Category extends BaseEntity implements Displayable {
    private String name;

    public Category(int id, String name) {
        super(id);
        this.name = name;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    @Override
    public String getDisplayName() {
        return name;
    }

    @Override
    public String toDisplayString() {
        return String.format("[%d] %s", id, name);
    }
}
