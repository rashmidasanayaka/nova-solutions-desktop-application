package lk.ijse.model;

/** A small id and name pair used in drop-down lists, such as product categories. */
public class LookupOption {
    private final int id;
    private final String name;

    public LookupOption(int id, String name) {
        this.id = id;
        this.name = name;
    }

    public int getId() {
        return id;
    }

    @Override
    public String toString() {
        return name;
    }
}
