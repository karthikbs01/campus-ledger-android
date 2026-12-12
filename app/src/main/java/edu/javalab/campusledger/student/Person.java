package edu.javalab.campusledger.student;

public abstract class Person {
    private final String name;

    protected Person(String name) {
        this.name = name;
    }

    public final String getName() {
        return name;
    }

    public abstract String describe();
}
