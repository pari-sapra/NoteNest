package model;

/** Abstract parent of all database-backed model classes (abstraction + inheritance). */
public abstract class BaseEntity {
    protected int id;

    protected BaseEntity() {
        this(0);
    }

    protected BaseEntity(int id) {
        this.id = id;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    /** Each subclass decides what its human-readable name is (polymorphism). */
    public abstract String getDisplayName();

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        return id == ((BaseEntity) o).id;
    }

    @Override
    public int hashCode() {
        return 31 * getClass().hashCode() + id;
    }
}
